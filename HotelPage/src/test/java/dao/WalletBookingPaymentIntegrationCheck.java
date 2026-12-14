package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import model.WalletTopUp;
import model.Discount;
import model.OnlineBookingDraft;
import model.Booking;
import model.BookingHistoryDetails;
import model.Payment;
import model.RoomType;
import model.VoucherCampaign;
import util.ReportPeriod;
import util.OnlineStayPolicy;

/** Standalone SQL Server integration checks. Uses and removes its own isolated database. */
public final class WalletBookingPaymentIntegrationCheck {
    private static final WalletBookingPaymentDAO dao = new WalletBookingPaymentDAO();
    private static final WalletTopUpDAO topUps = new WalletTopUpDAO();
    private static int checks;

    public static void main(String[] args) throws Exception {
        String database = "WalletBookingTest_" + UUID.randomUUID().toString().replace("-", "");
        if (!database.matches("WalletBookingTest_[a-f0-9]{32}")) throw new IllegalStateException();
        String previous = System.getProperty("DB_URL");
        try (Connection admin = new DBContext().getConnection()) {
            String url = admin.getMetaData().getURL().replaceAll("(?i)databaseName=[^;]*", "databaseName=" + database);
            try (Statement s = admin.createStatement()) { s.execute("CREATE DATABASE [" + database + "]"); }
            try {
                System.setProperty("DB_URL", url);
                schema();
                String migration = Files.readString(Path.of("src/main/resources/db/wallet_booking_payment.sql"));
                for (int i = 0; i < 2; i++) for (String batch : migration.split("(?im)^GO\\s*$")) exec(batch);
                // Keep the script in the disposable test database, never switch to HotelDB.
                String voucherMigration = Files.readString(Path.of("src/main/resources/db/voucher_campaign.sql"))
                        .replaceFirst("(?i)^\\uFEFF?USE \\[HotelDB\\];\\s*GO\\s*", "");
                exec("INSERT Payment(BookingID,Amount,PaymentStatus) VALUES(0,1000,'paid')");
                exec(voucherMigration);
                exec(voucherMigration);
                check(scalar("SELECT COUNT(*) FROM Payment WHERE BookingID=0 AND Amount=1000 "
                        + "AND DiscountID IS NULL AND DiscountAmount IS NULL") == 1,
                        "Voucher migration preserves payments created before discount columns existed");
                check(scalar("SELECT COUNT(*) FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.Payment') "
                        + "AND name='IX_Payment_DiscountUsage'") == 1,
                        "Voucher migration adds the usage index once on the upgraded schema");
                scenarios();
                cancellationScenarios();
                onlineBookingBoundaries();
                System.out.println("PASS: " + checks + " wallet booking integration assertions");
            } finally {
                if (previous == null) System.clearProperty("DB_URL"); else System.setProperty("DB_URL", previous);
                try (Statement s = admin.createStatement()) {
                    s.execute("ALTER DATABASE [" + database + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE");
                    s.execute("DROP DATABASE [" + database + "]");
                }
            }
        }
    }

    private static void schema() throws Exception {
        exec("CREATE TABLE Customer(CustomerID INT PRIMARY KEY,UserID INT NOT NULL);"
                + "CREATE TABLE RoomType(RoomTypeID INT PRIMARY KEY,Name NVARCHAR(50),IsActive BIT NOT NULL,"
                + "PricePerNight DECIMAL(18,2) NOT NULL);"
                + "CREATE TABLE Booking(BookingID INT PRIMARY KEY,CustomerID INT,TotalPrice DECIMAL(18,2),"
                + "Status VARCHAR(20),CreatedByUserID INT NULL,OnlineDepositPolicy BIT DEFAULT 1,"
                + "HoldExpiresAt DATETIME2,BookingDate DATETIME2 DEFAULT SYSDATETIME(),OnlinePaymentPercent INT);"
                + "CREATE TABLE BookingDetail(BookingID INT,RoomTypeID INT,CheckInDate DATE,CheckOutDate DATE,"
                + "PricePerNight DECIMAL(18,2));"
                + "CREATE TABLE Discount(DiscountID INT IDENTITY PRIMARY KEY,Code NVARCHAR(50) UNIQUE,SaleOff DECIMAL(18,2),"
                + "MaximumDiscount DECIMAL(18,2),IsActive BIT,Quantity INT,StartDate DATE,EndDate DATE,MinimumAmount DECIMAL(18,2),"
                + "CONSTRAINT UQ_TestDiscountCode UNIQUE(Code));"
                + "CREATE TABLE Payment(PaymentID INT IDENTITY PRIMARY KEY,BookingID INT,PaymentDate DATETIME2 NULL,"
                + "Amount DECIMAL(18,2),PaymentMethod VARCHAR(20),PaymentStatus VARCHAR(20),TransactionCode VARCHAR(100));"
                + "CREATE TABLE Wallet(WalletID INT IDENTITY PRIMARY KEY,CustomerID INT UNIQUE,Balance DECIMAL(18,0));"
                + "CREATE TABLE WalletTopUp(TopUpID INT IDENTITY PRIMARY KEY,WalletID INT,Amount DECIMAL(18,0),"
                + "Status VARCHAR(20),OrderCode BIGINT UNIQUE,CheckoutUrl NVARCHAR(2048),PaymentLinkId NVARCHAR(100),"
                + "CreatedAt DATETIME2 DEFAULT SYSUTCDATETIME(),ExpiredAt DATETIME2 DEFAULT DATEADD(MINUTE,30,SYSUTCDATETIME()),"
                + "PaidAt DATETIME2,FailureReason NVARCHAR(500),CHECK(ExpiredAt>CreatedAt));"
                + "CREATE TABLE WalletTransaction(WalletTransactionID INT IDENTITY PRIMARY KEY,WalletID INT,BookingID INT NULL,"
                + "Amount DECIMAL(18,0),TransactionType NVARCHAR(30),Description NVARCHAR(500),CreatedAt DATETIME2,TopUpID INT NULL);"
                + "CREATE UNIQUE INDEX UX_TestTopUp ON WalletTransaction(TopUpID) WHERE TopUpID IS NOT NULL;");
    }

    private static void scenarios() throws Exception {
        seed(1, 1000, 1500);
        WalletBookingPaymentDAO.Checkout full = dao.start(1, 1, 100, null, money(0));
        check(full.isPaid() && full.balance.intValueExact() == 500, "Enough funds pays immediately");
        check(full.topUpId == null && scalar("SELECT COUNT(*) FROM WalletTopUp") == 0, "Enough funds needs no gateway");
        dao.start(1, 1, 100, null, money(0));
        check(scalar("SELECT COUNT(*) FROM WalletTransaction WHERE TransactionType='payment' AND BookingID=1") == 1,
                "Repeated confirmation cannot debit twice");

        seed(2, 10000, 3000);
        WalletBookingPaymentDAO.Checkout shortfall = dao.start(2, 2, 100, null, money(0));
        WalletTopUp topUp = topUps.findForCustomer(shortfall.topUpId, 2);
        check(topUp.getAmount() == 7000 && shortfall.balance.intValueExact() == 3000, "QR contains shortage, no early debit");
        check(scalar("SELECT DATEDIFF(SECOND,p.WalletExpiresAt,u.ExpiredAt) FROM WalletTopUp u JOIN Payment p "
                + "ON p.PaymentID=u.PaymentID WHERE u.TopUpID=" + topUp.getTopUpId()) == 0, "QR uses payment expiry");
        check(scalar("SELECT DATEDIFF(SECOND,b.HoldExpiresAt,u.ExpiredAt) FROM WalletTopUp u JOIN Payment p "
                + "ON p.PaymentID=u.PaymentID JOIN Booking b ON b.BookingID=p.BookingID WHERE u.TopUpID=" + topUp.getTopUpId()) == 0,
                "Initial QR expires with room hold");
        dao.start(2, 2, 100, null, money(0));
        check(scalar("SELECT COUNT(*) FROM WalletTopUp WHERE PaymentID=" + shortfall.paymentId) == 1, "Repeated click reuses top-up");
        credit(topUp);
        check(dao.find(2, 2, shortfall.paymentId).isPaid() && balance(2) == 0, "Verified top-up auto-pays without browser");
        credit(topUp);
        check(balance(2) == 0 && scalar("SELECT COUNT(*) FROM WalletTransaction WHERE TopUpID=" + topUp.getTopUpId()) == 1,
                "Duplicate verification does not credit again");

        seed(3, 500000, 499000);
        WalletBookingPaymentDAO.Checkout minimum = dao.start(3, 3, 100, null, money(0));
        topUp = topUps.findForCustomer(minimum.topUpId, 3);
        check(topUp.getAmount() == 2000, "Minimum QR is 2,000 VND"); credit(topUp);
        check(balance(3) == 1000, "Excess remains in wallet");

        seed(4, 10000, 1000);
        WalletBookingPaymentDAO.Checkout late = dao.start(4, 4, 100, null, money(0));
        exec("UPDATE Booking SET HoldExpiresAt=DATEADD(SECOND,-1,SYSUTCDATETIME()) WHERE BookingID=4");
        credit(topUps.findForCustomer(late.topUpId, 4));
        check(balance(4) == 10000 && !dao.find(4, 4, late.paymentId).isPaid(), "Late verification credits only");
        check(scalar("SELECT COUNT(*) FROM Booking WHERE BookingID=4 AND Status='confirmed'") == 0, "Expired booking never revived");

        seed(5, 10000, 1000);
        WalletBookingPaymentDAO.Checkout cancelled = dao.start(5, 5, 100, null, money(0));
        exec("UPDATE Booking SET Status='cancelled' WHERE BookingID=5");
        credit(topUps.findForCustomer(cancelled.topUpId, 5));
        check(balance(5) == 10000 && !dao.find(5, 5, cancelled.paymentId).isPaid(), "Cancelled booking credits only");

        seed(6, 10001, 20000);
        WalletBookingPaymentDAO.Checkout deposit = dao.start(6, 6, 50, null, money(0));
        check(deposit.amount.intValueExact() == 5001 && balance(6) == 14999, "50% deposit rounds up");
        dao.start(6, 6, 50, null, money(0));
        check(balance(6) == 14999, "Repeated deposit request cannot pay remaining balance");
        WalletBookingPaymentDAO.Checkout remainder = dao.start(6, 6, 50, null, money(5001));
        check(remainder.isPaid() && remainder.amount.intValueExact() == 5000 && balance(6) == 9999,
                "History payment pays remaining balance");

        seed(7, 10000, 0);
        exec("INSERT Discount(Code,SaleOff,MaximumDiscount,IsActive,Quantity) VALUES('TEST',10,NULL,1,10)");
        exec("INSERT BookingDetail VALUES(7,1,'20260101','20260102',10000)");
        WalletBookingPaymentDAO.Checkout discounted = dao.start(7, 7, 50, "TEST", money(0));
        check(discounted.amount.intValueExact() == 4500 && scalar("SELECT Quantity FROM Discount WHERE DiscountID=1") == 9,
                "Discount applied before calculating deposit");
        credit(topUps.findForCustomer(discounted.topUpId, 7));
        check(scalar("SELECT TotalPrice FROM Booking WHERE BookingID=7") == 9000, "Discount changes booking total once");

        seed(8, 10000, 0);
        WalletBookingPaymentDAO.Checkout concurrent = dao.start(8, 8, 100, null, money(0));
        WalletTopUp concurrentTopUp = topUps.findForCustomer(concurrent.topUpId, 8);
        race(() -> credit(concurrentTopUp), () -> credit(concurrentTopUp));
        check(balance(8) == 0 && scalar("SELECT COUNT(*) FROM WalletTransaction WHERE BookingID=8 AND TransactionType='payment'") == 1,
                "Concurrent verification settles exactly once");

        seed(9, 10000, 1000);
        WalletBookingPaymentDAO.Checkout rollback = dao.start(9, 9, 100, null, money(0));
        WalletTopUp rollbackTopUp = topUps.findForCustomer(rollback.topUpId, 9);
        exec("CREATE TRIGGER TestLedgerFailure ON WalletTransaction AFTER INSERT AS "
                + "IF EXISTS(SELECT 1 FROM inserted WHERE BookingID=9) THROW 50001,'Simulated ledger failure',1;");
        boolean rejected = false;
        try { credit(rollbackTopUp); } catch (SQLException ex) { rejected = true; }
        check(rejected && balance(9) == 1000 && "pending".equals(topUps.findForCustomer(rollback.topUpId, 9).getStatus()),
                "Ledger failure rolls back credit and debit together");
        exec("DROP TRIGGER TestLedgerFailure"); credit(rollbackTopUp);
        check(balance(9) == 0 && dao.find(9, 9, rollback.paymentId).isPaid(), "Verification retry recovers atomically");

        seed(10, 10000, 0);
        WalletBookingPaymentDAO.Checkout mismatch = dao.start(10, 10, 100, null, money(0));
        WalletTopUp mismatchTopUp = topUps.findForCustomer(mismatch.topUpId, 10);
        check(!topUps.creditVerified(mismatchTopUp.getOrderCode(), 9999, "0123456789abcdef0123456789abcdef")
                && balance(10) == 0, "Wrong verified amount cannot credit wallet");
        check(dao.find(10, 1, mismatch.paymentId) == null, "Other customer cannot read checkout");

        seed(11, 10000, 1000);
        WalletBookingPaymentDAO.Checkout closed = dao.start(11, 11, 100, null, money(0));
        WalletTopUp old = topUps.findForCustomer(closed.topUpId, 11);
        topUps.markFailed(old.getOrderCode(), "LINK_CANCELLED");
        WalletBookingPaymentDAO.Checkout retry = dao.start(11, 11, 100, null, money(0));
        check(!retry.topUpId.equals(closed.topUpId) && balance(11) == 1000, "Explicit QR retry leaves wallet untouched");
        credit(old);
        credit(topUps.findForCustomer(retry.topUpId, 11));
        check(balance(11) == 9000, "Late payment on old QR and new QR debit booking only once");

        seed(12, 10000, 5000);
        dao.start(12, 12, 50, null, money(0));
        exec("UPDATE Booking SET HoldExpiresAt=DATEADD(MINUTE,-1,SYSUTCDATETIME()) WHERE BookingID=12");
        WalletBookingPaymentDAO.Checkout remainingQr = dao.start(12, 12, 50, null, money(5000));
        check(remainingQr.isOpen() && remainingQr.amount.intValueExact() == 5000,
                "Confirmed booking can pay remainder after original hold expired");
        credit(topUps.findForCustomer(remainingQr.topUpId, 12));
        check(balance(12) == 0 && dao.find(12, 12, remainingQr.paymentId).isPaid(), "Remaining balance auto-pays after top-up");

        seed(13, 10000, 10000);
        race(() -> dao.start(13, 13, 50, null, money(0)), () -> dao.start(13, 13, 50, null, money(0)));
        check(balance(13) == 5000 && scalar("SELECT COUNT(*) FROM Payment WHERE BookingID=13") == 1,
                "Concurrent initial confirmations cannot charge the remainder");

        seed(14, 10000, 0);
        exec("INSERT BookingDetail VALUES(14,1,'20260101','20260102',10000)");
        WalletBookingPaymentDAO.Checkout expiredVoucher = dao.start(14, 14, 50, "TEST", money(0));
        exec("UPDATE Booking SET HoldExpiresAt=DATEADD(SECOND,-1,SYSUTCDATETIME()) WHERE BookingID=14");
        credit(topUps.findForCustomer(expiredVoucher.topUpId, 14));
        check(scalar("SELECT Quantity FROM Discount WHERE DiscountID=1") == 9,
                "Expired payment releases its voucher without undoing a used voucher");

        seed(15, 10000, 3000);
        WalletBookingPaymentDAO.Checkout spent = dao.start(15, 15, 100, null, money(0));
        exec("UPDATE Wallet SET Balance=0 WHERE CustomerID=15");
        credit(topUps.findForCustomer(spent.topUpId, 15));
        check(balance(15) == 7000 && !dao.find(15, 15, spent.paymentId).isPaid(),
                "Concurrent wallet spending cannot cause a negative balance");
        WalletBookingPaymentDAO.Checkout furtherTopUp = dao.start(15, 15, 100, null, money(0));
        check(topUps.findForCustomer(furtherTopUp.topUpId, 15).getAmount() == 3000,
                "Explicit retry can top up the new shortage");
        credit(topUps.findForCustomer(furtherTopUp.topUpId, 15));
        check(balance(15) == 0 && dao.find(15, 15, spent.paymentId).isPaid(), "New shortage settles original payment once");

        exec("INSERT RoomType VALUES (1,N'Standard',1,100000),(2,N'Deluxe',1,200000),(3,N'Inactive',0,120000);");
        voucherConditions();
        createdVoucherConditions();
        voucherForExecutiveAndPremier();
        multipleRoomTypesVoucher();
    }

    private static void multipleRoomTypesVoucher() throws Exception {
        DiscountDAO discounts = new DiscountDAO();
        LocalDate today = ReportPeriod.today();
        LocalDate checkIn = today.plusDays(1);
        LocalDate checkOut = checkIn.plusDays(1);
        Discount voucher = new Discount(0, "MIXED10", 2, money(10), today, today, null, null, true);
        voucher.setProgramName("Ưu đãi nhiều hạng phòng");
        voucher.setPerCustomerLimit(1);
        discounts.createDiscount(voucher, Set.of(1, 2));
        check(scalar("SELECT COUNT(*) FROM DiscountRoomType dr JOIN Discount d ON dr.DiscountID=d.DiscountID "
                + "WHERE d.Code='MIXED10'") == 2, "Voucher persists both selected room types");

        List<OnlineBookingDraft.RoomParty> guests = List.of(new OnlineBookingDraft.RoomParty(1, 0, 0));
        OnlineBookingDraft draft = new OnlineBookingDraft(checkIn, checkOut, List.of(
                new OnlineBookingDraft.RoomLine(new RoomType(1, "Standard", "", money(100000), 1, 2), guests),
                new OnlineBookingDraft.RoomLine(new RoomType(2, "Deluxe", "", money(200000), 1, 2), guests)));
        var preview = discounts.getOnlineVoucherTotals(draft, 25);
        check(money(270000).equals(preview.get("MIXED10")) && !preview.containsKey("SUMMER50"),
                "Mixed-room checkout offers a voucher covering both types and excludes a partial match");

        seed(25, 300000, 300000);
        exec("INSERT BookingDetail VALUES(25,1,'" + checkIn + "','" + checkOut + "',100000,NULL),"
                + "(25,2,'" + checkIn + "','" + checkOut + "',200000,NULL)");
        WalletBookingPaymentDAO.Checkout paid = dao.start(25, 25, 100, "MIXED10", money(0));
        check(paid.isPaid() && paid.amount.intValueExact() == 270000
                && scalar("SELECT Quantity FROM Discount WHERE Code='MIXED10'") == 1,
                "The two-room booking is charged at the quoted price and consumes one voucher use");
    }

    private static void createdVoucherConditions() throws Exception {
        DiscountDAO discounts = new DiscountDAO();
        LocalDate today = ReportPeriod.today();
        LocalDate checkIn = today.plusDays(1);
        exec("ALTER TABLE BookingDetail ADD ChildSurchargePerNight DECIMAL(18,2) NULL;");
        Discount voucher = new Discount(0, "SUMMER50", 3, money(50), today, today,
                money(100000), money(60000), true);
        voucher.setProgramName("Ưu đãi mùa hè");
        voucher.setPerCustomerLimit(1);
        int roomLinksBeforeCreate = scalar("SELECT COUNT(*) FROM DiscountRoomType");
        try {
            discounts.createDiscount(voucher, Set.of(1, 3));
            throw new AssertionError("Inactive room type was accepted");
        } catch (DiscountDAO.InvalidRoomTypesException expected) {
            check(scalar("SELECT COUNT(*) FROM Discount WHERE Code='SUMMER50'") == 0
                    && scalar("SELECT COUNT(*) FROM DiscountRoomType") == roomLinksBeforeCreate,
                    "Invalid room selection rolls back the voucher and its room links");
        }
        discounts.createDiscount(voucher, Set.of(1));
        check(money(50000).equals(discounts.getOnlineVoucherTotals(money(100000), 1, 18).get("SUMMER50")),
                "50% voucher applies below the cap in the checkout preview");
        check(!discounts.getOnlineVoucherTotals(money(100000), 2, 18).containsKey("SUMMER50"),
                "Checkout preview excludes room types outside the voucher selection");
        seed(18, 150000, 150000);
        exec("INSERT BookingDetail VALUES(18,1,'" + checkIn + "','" + checkIn.plusDays(1) + "',150000,40000)");
        WalletBookingPaymentDAO.Checkout paid = dao.start(18, 18, 100, "SUMMER50", money(0));
        check(paid.isPaid() && paid.amount.intValueExact() == 95000,
                "Voucher valid today applies to tomorrow's stay and discounts only the base room price");
        check(!discounts.getOnlineVoucherTotals(money(150000), 1, 18).containsKey("SUMMER50")
                && money(90000).equals(discounts.getOnlineVoucherTotals(money(150000), 1, 19).get("SUMMER50")),
                "Usage limit is per account and eligible users receive the capped price");
        seed(19, 150000, 150000);
        exec("UPDATE Booking SET CustomerID=18 WHERE BookingID=19;"
                + "INSERT BookingDetail VALUES(19,1,'" + checkIn + "','" + checkIn.plusDays(1) + "',150000,NULL)");
        try (Connection conn = new DBContext().getConnection()) {
            conn.setAutoCommit(false);
            check(DiscountDAO.quoteForBooking(conn, 19, "SUMMER50", money(150000)) == null,
                    "Authoritative quote rejects a second booking after account limit is reached");
            conn.rollback();
        }
        seed(24, 150000, 150000);
        exec("UPDATE Booking SET CustomerID=19 WHERE BookingID IN(19,24);"
                + "INSERT BookingDetail VALUES(24,1,'" + checkIn + "','" + checkIn.plusDays(1) + "',150000,NULL)");
        race(() -> tryVoucherPayment(19), () -> tryVoucherPayment(24));
        check(scalar("SELECT COUNT(*) FROM Payment WHERE BookingID IN(19,24) AND DiscountID IS NOT NULL") == 1
                && scalar("SELECT Quantity FROM Discount WHERE Code='SUMMER50'") == 1,
                "Concurrent checkouts on separate bookings consume at most one use for the same account");
    }

    private static void voucherForExecutiveAndPremier() throws Exception {
        DiscountDAO discounts = new DiscountDAO();
        LocalDate today = ReportPeriod.today();
        LocalDate checkIn = today.plusDays(1);
        exec("INSERT RoomType VALUES (4,N'Executive',1,180000),(5,N'Premier',1,140000);");
        Discount voucher = new Discount(0, "EXECPREM20", 1, money(20), today, today,
                money(250000), money(100000), true);
        voucher.setProgramName("Ưu đãi Executive và Premier");
        voucher.setPerCustomerLimit(1);
        voucher.setCampaign(VoucherCampaign.HOLIDAY);

        try {
            discounts.createDiscount(voucher, Set.of(4, 999));
            throw new AssertionError("Created voucher with an unknown room type");
        } catch (DiscountDAO.InvalidRoomTypesException expected) {
            check(scalar("SELECT COUNT(*) FROM Discount WHERE Code='EXECPREM20'") == 0
                    && scalar("SELECT COUNT(*) FROM DiscountRoomType WHERE RoomTypeID=4") == 0,
                    "An invalid room type rolls back the voucher and all its room links");
        }
        discounts.createDiscount(voucher, Set.of(4, 5));
        check(!discounts.getOnlineVoucherTotals(money(180000), 4, 26).containsKey("EXECPREM20"),
                "A minimum above one night's price excludes that stay without blocking creation");
        check(scalar("SELECT COUNT(*) FROM Discount WHERE Code='EXECPREM20'") == 1
                && scalar("SELECT COUNT(*) FROM DiscountRoomType dr JOIN Discount d ON d.DiscountID=dr.DiscountID "
                        + "WHERE d.Code='EXECPREM20'") == 2
                && scalar("SELECT COUNT(*) FROM DiscountRoomType dr JOIN Discount d ON d.DiscountID=dr.DiscountID "
                        + "JOIN RoomType r ON r.RoomTypeID=dr.RoomTypeID "
                        + "WHERE d.Code='EXECPREM20' AND r.Name IN (N'Executive',N'Premier')") == 2,
                "A single create saves one voucher linked to Executive and Premier");
        int voucherId = discounts.getDiscountIDByCode("EXECPREM20");
        check(discounts.getDiscountById(voucherId).getCampaign() == VoucherCampaign.HOLIDAY,
                "A created voucher retains the selected campaign group");
        DiscountDAO.EditState edit = discounts.getEditState(voucherId);
        Discount revision = edit.getVoucher();
        String version = edit.getVersion();
        revision.setMinimumAmount(money(140000));
        check(discounts.updateDiscount(revision, Set.of(4, 5), version, false, false, false),
                "An admin can adjust the minimum to a selected room's nightly rate");
        check(money(144000).equals(discounts.getOnlineVoucherTotals(money(180000), 4, 26).get("EXECPREM20"))
                && money(112000).equals(discounts.getOnlineVoucherTotals(money(140000), 5, 26).get("EXECPREM20")),
                "One night in either selected room qualifies, including a price equal to the threshold");
        List<OnlineBookingDraft.RoomParty> guests = List.of(new OnlineBookingDraft.RoomParty(1, 0, 0));
        OnlineBookingDraft twoNights = new OnlineBookingDraft(checkIn, checkIn.plusDays(2), List.of(
                new OnlineBookingDraft.RoomLine(new RoomType(4, "Executive", "", money(180000), 1, 2), guests),
                new OnlineBookingDraft.RoomLine(new RoomType(5, "Premier", "", money(140000), 1, 2), guests)));
        check(money(540000).equals(discounts.getOnlineVoucherTotals(twoNights, 26).get("EXECPREM20")),
                "The two-night subtotal of 640000 is discounted by the cap of 100000");

        seed(26, 320000, 320000);
        String stay = ",'" + checkIn + "','" + checkIn.plusDays(1) + "',";
        exec("INSERT BookingDetail VALUES(26,4" + stay + "180000,NULL),(26,1" + stay + "140000,NULL)");
        try (Connection conn = new DBContext().getConnection()) {
            conn.setAutoCommit(false);
            check(DiscountDAO.quoteForBooking(conn, 26, "EXECPREM20", money(320000)) == null,
                    "A booking with Executive and an unselected room type is ineligible");
            conn.rollback();
        }
        exec("UPDATE BookingDetail SET RoomTypeID=5 WHERE BookingID=26 AND RoomTypeID=1");
        WalletBookingPaymentDAO.Checkout paid = dao.start(26, 26, 100, "EXECPREM20", money(0));
        check(paid.isPaid() && paid.amount.intValueExact() == 256000
                && scalar("SELECT Quantity FROM Discount WHERE Code='EXECPREM20'") == 0,
                "Executive and Premier in the same booking receive a 64000 discount and consume one use");

        edit = discounts.getEditState(voucherId);
        revision = edit.getVoucher();
        version = edit.getVersion();
        revision.setQuantity(2);
        revision.setCode("IGNORED");
        revision.setProgramName("Executive sau cập nhật");
        revision.setPerCustomerLimit(2);
        revision.setSaleOff(money(35));
        revision.setStartDate(today.plusDays(1));
        revision.setEndDate(today.plusDays(1));
        expectVoucherConflict(discounts, revision, Set.of(4), version, false, false, false, "start-locked");
        revision.setStartDate(null); // A disabled form field is omitted.
        expectVoucherConflict(discounts, revision, Set.of(4), version, false, false, false, "confirm-high-rate");
        expectVoucherConflict(discounts, revision, Set.of(4), version, true, false, false, "confirm-room-removal");
        try {
            discounts.updateDiscount(revision, Set.of(4, 999), version, true, true, false);
            throw new AssertionError("Updated voucher with an unknown room type");
        } catch (DiscountDAO.InvalidRoomTypesException expected) {
            check(version.equals(discounts.getEditState(voucherId).getVersion()),
                    "Rejected room links roll back all voucher fields and room selections");
        }
        check(discounts.updateDiscount(revision, Set.of(4), version, true, true, false),
                "An admin can confirm and save the revised conditions");
        expectVoucherConflict(discounts, revision, Set.of(4), version, true, true, false, "stale-update");
        DiscountDAO.EditState saved = discounts.getEditState(voucherId);
        check(saved.getRoomTypeIds().equals(Set.of(4)) && saved.getVoucher().getTotalQuantity() == 2
                && today.equals(saved.getVoucher().getStartDate()) && saved.getVoucher().getPerCustomerLimit() == 2
                && saved.getVoucher().getCode().equals("EXECPREM20")
                && saved.getVoucher().getProgramName().equals("Executive sau cập nhật")
                && scalar("SELECT DiscountAmount FROM Payment WHERE BookingID=26") == 64000,
                "The update keeps the original code, start date and payment discount");
        check(money(117000).equals(discounts.getOnlineVoucherTotals(money(180000), 4, 26).get("EXECPREM20"))
                && !discounts.getOnlineVoucherTotals(money(140000), 5, 26).containsKey("EXECPREM20"),
                "New voucher quotes use the revised rate and room eligibility");

        Discount threeTypes = new Discount(0, "THREEROOMS20", 3, money(20), today, today,
                money(100000), money(100000), true);
        threeTypes.setProgramName("Standard, Deluxe và Premier");
        threeTypes.setPerCustomerLimit(1);
        discounts.createDiscount(threeTypes, Set.of(1, 2, 5));
        check(money(80000).equals(discounts.getOnlineVoucherTotals(money(100000), 1, 26).get("THREEROOMS20"))
                && money(160000).equals(discounts.getOnlineVoucherTotals(money(200000), 2, 26).get("THREEROOMS20"))
                && money(112000).equals(discounts.getOnlineVoucherTotals(money(140000), 5, 26).get("THREEROOMS20")),
                "A minimum equal to the cheapest room lets each of the three selected room types qualify separately");
        OnlineBookingDraft threeRooms = new OnlineBookingDraft(checkIn, checkIn.plusDays(1), List.of(
                new OnlineBookingDraft.RoomLine(new RoomType(1, "Standard", "", money(100000), 1, 2), guests),
                new OnlineBookingDraft.RoomLine(new RoomType(2, "Deluxe", "", money(200000), 1, 2), guests),
                new OnlineBookingDraft.RoomLine(new RoomType(5, "Premier", "", money(140000), 1, 2), guests)));
        check(money(352000).equals(discounts.getOnlineVoucherTotals(threeRooms, 26).get("THREEROOMS20")),
                "The same voucher also applies across a booking containing all three selected room types");
    }

    private static void tryVoucherPayment(int bookingId) throws SQLException {
        try {
            dao.start(bookingId, 19, 100, "SUMMER50", money(0));
        } catch (PaymentDAO.VoucherUnavailableException exhausted) {
            // The other checkout consumed this account's remaining use.
        }
    }

    private static void voucherConditions() throws Exception {
        DiscountDAO discounts = new DiscountDAO();
        LocalDate today = ReportPeriod.today();
        List<BigDecimal> roomAmounts = List.of(money(4000), money(6000));
        discounts.createDiscount("HOLIDAY", 1, money(20), today, today, money(10000), money(1800), true);
        check(discounts.getActivePromotions().stream().anyMatch(voucher -> "HOLIDAY".equals(voucher.getCode())
                && today.equals(voucher.getStartDate()) && today.equals(voucher.getEndDate())),
                "Same-day voucher can be created and read after migration");
        try {
            discounts.createDiscount("HOLIDAY", 1, money(20), today, today, null, null, true);
            throw new AssertionError("Duplicate voucher was inserted");
        } catch (SQLException ex) {
            check(ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627, "Database rejects duplicate voucher codes");
        }
        check(!discounts.getOnlineVoucherTotals(List.of(money(9000)), money(13000)).containsKey("HOLIDAY"),
                "Equipment fees cannot meet the minimum room amount");
        check(money(11200).equals(discounts.getOnlineVoucherTotals(roomAmounts, money(13000)).get("HOLIDAY")),
                "Voucher cap applies to room charges in the online quote");

        seed(16, 13000, 13000);
        exec("INSERT BookingDetail VALUES(16,1,'20260101','20260102',4000),(16,2,'20260101','20260102',6000)");
        WalletBookingPaymentDAO.Checkout paid = dao.start(16, 16, 100, "HOLIDAY", money(0));
        check(paid.amount.intValueExact() == 11200 && balance(16) == 1800
                && scalar("SELECT Quantity FROM Discount WHERE Code='HOLIDAY'") == 0,
                "Wallet charges the same room-only price and consumes one use");
        int originalId = discounts.getDiscountIDByCode("HOLIDAY");
        DiscountDAO.EditState legacyEdit = discounts.getEditState(originalId);
        String legacyVersion = legacyEdit.getVersion();
        Discount legacyRevision = legacyEdit.getVoucher();
        legacyRevision.setQuantity(0);
        legacyRevision.setProgramName("Ưu đãi ngày lễ");
        legacyRevision.setPerCustomerLimit(1);
        legacyRevision.setMaximumDiscount(money(10000));
        expectVoucherConflict(discounts, legacyRevision, Set.of(1, 2), legacyVersion,
                false, false, false, "invalid-total");
        check(discounts.getDiscountById(originalId).getTotalQuantity() == 1,
                "Rejected edit preserves total voucher quantity");
        legacyRevision.setQuantity(3);
        check(discounts.updateDiscount(legacyRevision, Set.of(1, 2), legacyVersion, false, false, false)
                && discounts.getDiscountById(originalId).getQuantity() == 2,
                "Editing the total preserves already consumed uses");
        check(discounts.setActive(originalId, false) && !discounts.getDiscountById(originalId).isActive()
                && discounts.getAll().stream().anyMatch(v -> v.getId() == originalId)
                && discounts.setActive(originalId, true),
                "Temporarily disabled vouchers remain listed and can be reactivated");
        check(discounts.setActive(originalId, false), "Original voucher can be disabled before code reuse");
        discounts.createDiscount("HOLIDAY", 1, money(10), today, today, null, null, true);
        int replacementId = discounts.getDiscountIDByCode("HOLIDAY");
        check(replacementId != originalId && scalar("SELECT DiscountID FROM Payment WHERE BookingID=16") == originalId,
                "Reusing an inactive code preserves existing payment references");
        try {
            discounts.setActive(originalId, true);
            throw new AssertionError("Reactivated a duplicate voucher code");
        } catch (SQLException ex) {
            check((ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627)
                    && !discounts.getDiscountById(originalId).isActive(),
                    "Reactivation rejects an active duplicate and preserves the original status");
        }
        DiscountDAO.EditState beforeRemoval = discounts.getEditState(originalId);
        String deleteVersion = beforeRemoval.getDeactivationVersion();
        check(discounts.deleteDiscount(originalId, deleteVersion) && discounts.getDiscountById(originalId).isArchived()
                && discounts.getAll().stream().noneMatch(v -> v.getId() == originalId),
                "Removing a disabled voucher hides it from the list and preserves its row");
        check(discounts.deleteDiscount(originalId, deleteVersion), "Retrying a successful removal is safe");
        check(!discounts.setActive(originalId, true)
                && !discounts.updateDiscount(beforeRemoval.getVoucher(), beforeRemoval.getRoomTypeIds(),
                        beforeRemoval.getVersion(), false, false, false)
                && scalar("SELECT DiscountID FROM Payment WHERE BookingID=16") == originalId,
                "Removed vouchers cannot be reactivated or edited and remain linked to their payments");

        exec("INSERT Discount(Code,SaleOff,IsActive,Quantity) VALUES('LEGACY',100,1,1)");
        check(money(11000).equals(discounts.getOnlineVoucherTotals(roomAmounts, money(13000)).get("LEGACY")),
                "A legacy 100% code is capped at 20% of room charges");

        discounts.createDiscount("WALLET-QR", 1, money(20), today, today, null, money(18000), true);
        int reservedId = discounts.getDiscountIDByCode("WALLET-QR");
        DiscountDAO.EditState beforeCheckout = discounts.getEditState(reservedId);
        seed(17, 200000, 3000);
        exec("INSERT BookingDetail VALUES(17,1,'20260101','20260102',120000)");
        WalletBookingPaymentDAO.Checkout pending = dao.start(17, 17, 100, "WALLET-QR", money(0));
        WalletTopUp qr = topUps.findForCustomer(pending.topUpId, 17);
        check(pending.isOpen() && pending.amount.intValueExact() == 182000
                && qr.getAmount() == 179000 && balance(17) == 3000,
                "Voucher and equipment checkout requests the exact wallet shortfall");
        DiscountDAO.EditState pendingEdit = discounts.getEditState(reservedId);
        String pendingVersion = pendingEdit.getVersion();
        check(beforeCheckout.getVersion().equals(pendingVersion) && pendingEdit.getVoucher().getReservedQuantity() == 1,
                "A checkout hold counts immediately without changing the configured voucher version");
        expectStaleVoucherDeletion(discounts, reservedId, beforeCheckout.getDeactivationVersion());
        Discount pendingRevision = pendingEdit.getVoucher();
        pendingRevision.setQuantity(2);
        pendingRevision.setProgramName("Ưu đãi thanh toán ví");
        pendingRevision.setPerCustomerLimit(1);
        pendingRevision.setSaleOff(money(10));
        pendingRevision.setActive(false);
        expectVoucherConflict(discounts, pendingRevision, Set.of(1), pendingVersion,
                false, false, false, "confirm-deactivation");
        try {
            discounts.setActive(reservedId, false);
            throw new AssertionError("Turned off a voucher with a reservation without confirmation");
        } catch (DiscountDAO.UpdateConflictException expected) {
            check("confirm-deactivation".equals(expected.getReason()), "Status-only updates also check for reservations");
        }
        check(discounts.updateDiscount(pendingRevision, Set.of(1), pendingVersion, false, false, true)
                && discounts.getDiscountById(reservedId).getQuantity() == 1,
                "Editing a voucher total preserves the use reserved by a pending payment");
        check(discounts.setActive(reservedId, true), "Voucher can be activated before testing deletion with a hold");
        expectStaleVoucherDeletion(discounts, reservedId, pendingEdit.getDeactivationVersion());
        check(discounts.deleteDiscount(reservedId, discounts.getEditState(reservedId).getDeactivationVersion())
                && !discounts.getDiscountById(reservedId).isActive()
                && discounts.getDiscountById(reservedId).getReservedQuantity() == 1,
                "Deleting a voucher with current confirmation preserves the pending payment's reservation");
        credit(qr);
        check(dao.find(17, 17, pending.paymentId).isPaid() && balance(17) == 0,
                "Verified shortfall top-up automatically pays the discounted booking");
    }

    private static void expectStaleVoucherDeletion(DiscountDAO discounts, int id, String version) throws SQLException {
        try {
            discounts.deleteDiscount(id, version);
            throw new AssertionError("Deactivated a voucher using an outdated confirmation");
        } catch (DiscountDAO.UpdateConflictException expected) {
            check("stale-deactivation".equals(expected.getReason()) && discounts.getDiscountById(id).isActive(),
                    "An outdated deletion confirmation leaves the voucher active");
        }
    }

    private static void expectVoucherConflict(DiscountDAO discounts, Discount revision, Set<Integer> roomTypes,
            String version, boolean confirmRate, boolean confirmRemoval, boolean confirmDeactivation,
            String reason) throws SQLException {
        try {
            discounts.updateDiscount(revision, roomTypes, version, confirmRate, confirmRemoval, confirmDeactivation);
            throw new AssertionError("Expected voucher update conflict: " + reason);
        } catch (DiscountDAO.UpdateConflictException expected) {
            check(reason.equals(expected.getReason()), "Expected voucher conflict " + reason + ", got " + expected.getReason());
        }
    }

    private interface Work { void run() throws Exception; }

    private static void cancellationScenarios() throws Exception {
        exec("ALTER TABLE Booking ADD CancellationDate DATETIME2, CancellationReason NVARCHAR(255);"
                + "IF COL_LENGTH('Payment','RefundedAmount') IS NULL "
                + "ALTER TABLE Payment ADD RefundedAmount DECIMAL(18,2) NOT NULL DEFAULT 0;"
                + "CREATE TABLE CounterQrCheckout(BookingID INT, Active BIT, State VARCHAR(20));"
                + "CREATE TABLE OfflineBookingEvent(BookingID INT, ActorUserID INT, RequestKey UNIQUEIDENTIFIER,"
                + " Action NVARCHAR(30), Note NVARCHAR(500), Amount DECIMAL(18,2));");
        BookingDAO bookings = new BookingDAO();
        seedCancellation(20, 7, 1000000);
        check(!bookings.cancelOnlineBookingAsStaff(20, 4, "Invalid old quote", money(1000000), money(500000)),
                "Staff cannot apply a stale refund quote");
        exec("INSERT CounterQrCheckout VALUES(20,1,'open')");
        check(!bookings.cancelOnlineBookingAsStaff(20, 4, "Guest request", money(1000000), money(1000000)),
                "Staff waits for counter QR reconciliation");
        exec("UPDATE CounterQrCheckout SET Active=0,State='closed' WHERE BookingID=20");
        check(bookings.cancelOnlineBookingAsStaff(20, 4, "Guest request", money(1000000), money(1000000)),
                "Seven-day cutoff refunds in full");
        check(!bookings.cancelOnlineBookingAsStaff(20, 4, "Guest request", money(1000000), money(1000000))
                && balance(20) == 1000000
                && scalar("SELECT COUNT(*) FROM OfflineBookingEvent WHERE BookingID=20 AND ActorUserID=4") == 1,
                "Repeated staff cancellation credits and logs only once");
        check(scalar("SELECT COUNT(*) FROM Booking b WHERE BookingID=20 AND " + util.RoomOccupancySql.active("b")) == 0,
                "Cancelled booking leaves shared inventory rule");

        seedCancellation(21, 0, 700000);
        check(bookings.cancelOnlineBookingAsStaff(21, 4, "Same-day cancellation", money(700000), money(200000))
                && balance(21) == 200000
                && scalar("SELECT SUM(RefundedAmount) FROM Payment WHERE BookingID=21") == 200000,
                "Late cancellation keeps half of the order total");

        seedCancellation(22, -2, 1000000);
        seedCancellation(23, -2, 500000);
        check(!bookings.cancelOnlineBookingAsStaff(22, 4, "Past arrival", money(1000000), money(500000)),
                "Past-arrival booking is handled by no-show instead of manual cancellation");
        exec("ALTER TABLE BookingDetail ADD StayStartedAt datetime2,MissedAt datetime2,ArrivalUntil datetime2");
        bookings.expireOnlineNoShows();
        bookings.expireOnlineNoShows();
        check(scalar("SELECT COUNT(*) FROM Booking WHERE BookingID IN(22,23) AND Status='cancelled'"
                + " AND CancellationReason='" + model.Booking.NO_SHOW_REASON + "'") == 2
                && balance(22) == 500000 && balance(23) == 0,
                "No-show retains deposit and refunds excess only once");

        exec("UPDATE Booking SET CancellationDate=DATEADD(SECOND,-10,SYSDATETIME()) WHERE BookingID=20;"
                + "INSERT Payment(BookingID,Amount,PaymentStatus,PaymentMethod,PaymentDate,RefundedAmount)"
                + " VALUES(20,200000,'paid','bank_transfer',SYSDATETIME(),0)");
        bookings.refundLateOnlinePayments();
        bookings.refundLateOnlinePayments();
        check(balance(20) == 1200000, "Late bank transfer after cancellation is refunded only once");
    }

    private static void onlineBookingBoundaries() throws Exception {
        LocalDate today = ReportPeriod.today();
        check(OnlineStayPolicy.lastNoShowCheckInDate(today.atTime(11, 59)).equals(today.minusDays(2)),
                "An arrival from yesterday can still check in before noon");
        check(OnlineStayPolicy.lastNoShowCheckInDate(today.atTime(LocalTime.NOON)).equals(today.minusDays(1)),
                "An arrival from yesterday becomes no-show at noon");

        seed(81, 10000, 0);
        WalletBookingPaymentDAO.Checkout midnight = dao.start(81, 81, 100, null, money(0));
        exec("INSERT BookingDetail(BookingID,CheckInDate,CheckOutDate) VALUES(81,'"
                + today.minusDays(1) + "','" + today + "')");
        credit(topUps.findForCustomer(midnight.topUpId, 81));
        check(dao.find(81, 81, midnight.paymentId).isPaid(), "An active hold can settle after the arrival date changes");
        seed(83, 10000, 10000);
        exec("INSERT BookingDetail(BookingID,CheckInDate,CheckOutDate) VALUES(83,'"
                + today.minusDays(1) + "','" + today + "')");
        check(dao.start(83, 83, 100, null, money(0)).isPaid(),
                "A customer may confirm with wallet balance after midnight while the hold is active");

        seed(82, 10000, 0);
        exec("ALTER TABLE Booking ADD OnlineRequestKey VARCHAR(36)");
        BookingDAO bookings = new BookingDAO();
        List<OnlineBookingDraft.RoomParty> guests = List.of(new OnlineBookingDraft.RoomParty(1, 0, 0));
        OnlineBookingDraft.RoomLine room = new OnlineBookingDraft.RoomLine(
                new RoomType(1, "Standard", "", money(10000), 1, 2), guests);
        OnlineBookingDraft original = new OnlineBookingDraft(today, today.plusDays(1), List.of(room));
        exec("UPDATE Booking SET OnlineRequestKey='" + original.getToken() + "' WHERE BookingID=82");
        check(bookings.confirmOnlineSelection(82, original, 50, null, money(10000)) == 82,
                "Retrying the original confirmation resumes the pending booking");
        OnlineBookingDraft another = new OnlineBookingDraft(today, today.plusDays(1), List.of(room));
        try {
            bookings.confirmOnlineSelection(82, another, 50, null, money(10000));
            throw new AssertionError("A second live hold must be rejected");
        } catch (BookingDAO.PendingOnlineBooking expected) {
            check(expected.getBookingId() == 82, "The conflict identifies the existing pending booking");
        }

        Booking pending = new Booking();
        pending.setOnlineDepositPolicy(true);
        pending.setStatus("pending");
        pending.setTotalPrice(money(10001));
        pending.setOnlinePaymentPercent(50);
        pending.setHoldExpiresAt(Instant.parse("2026-12-12T17:10:00Z"));
        Payment reserved = new Payment();
        reserved.setPaymentStatus("pending");
        reserved.setDiscountAmount(money(1000));
        BookingHistoryDetails deposit = new BookingHistoryDetails(pending, List.of(reserved));
        check(deposit.getRequiredNowAmount().compareTo(money(4501)) == 0
                && deposit.getRemainingAtCheckInAmount().compareTo(money(4500)) == 0
                && "00:10 · 13/12/2026".equals(deposit.getHoldExpiresLabel()),
                "History calculates the deposit after voucher and displays the local hold deadline");
        pending.setOnlinePaymentPercent(100);
        BookingHistoryDetails full = new BookingHistoryDetails(pending, List.of(reserved));
        check(full.getRequiredNowAmount().compareTo(money(9001)) == 0
                && full.getRemainingAtCheckInAmount().signum() == 0, "Full payment leaves no check-in balance");
    }

    private static void seedCancellation(int booking, int daysUntilArrival, int paid) throws Exception {
        seed(booking, 1000000, 0);
        String arrival = util.ReportPeriod.today().plusDays(daysUntilArrival).toString();
        exec("UPDATE Booking SET Status='confirmed' WHERE BookingID=" + booking
                + "; INSERT BookingDetail(BookingID,CheckInDate) VALUES(" + booking + ",'" + arrival + "');"
                + "INSERT Payment(BookingID,Amount,PaymentStatus,PaymentMethod,PaymentDate,RefundedAmount) VALUES("
                + booking + "," + paid + ",'paid','e_wallet',SYSDATETIME(),0)");
    }
    private static void race(Work first, Work second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Future<?> a = pool.submit(() -> { go.await(); first.run(); return null; });
            Future<?> b = pool.submit(() -> { go.await(); second.run(); return null; });
            go.countDown(); a.get(20, TimeUnit.SECONDS); b.get(20, TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
    }
    private static void seed(int id, int total, int balance) throws Exception {
        exec("INSERT Customer VALUES(" + id + "," + id + "); INSERT Wallet(CustomerID,Balance) VALUES(" + id + "," + balance + ");"
                + "INSERT Booking(BookingID,CustomerID,TotalPrice,Status,HoldExpiresAt,OnlinePaymentPercent) VALUES("
                + id + "," + id + "," + total + ",'pending',DATEADD(MINUTE,15,SYSUTCDATETIME()),100)");
    }
    private static void credit(WalletTopUp row) throws Exception {
        check(topUps.creditVerified(row.getOrderCode(), row.getAmount(), "0123456789abcdef0123456789abcdef"), "Verified credit accepted");
    }
    private static int balance(int customer) throws Exception { return scalar("SELECT Balance FROM Wallet WHERE CustomerID=" + customer); }
    private static BigDecimal money(long amount) { return BigDecimal.valueOf(amount); }
    private static void exec(String sql) throws Exception {
        try (Connection c = new DBContext().getConnection(); Statement s = c.createStatement()) { s.execute(sql); }
    }
    private static int scalar(String sql) throws Exception {
        try (Connection c = new DBContext().getConnection(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next(); return rs.getBigDecimal(1).intValueExact();
        }
    }
    private static synchronized void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        checks++;
    }
}
