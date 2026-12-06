package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import model.WalletTopUp;
import model.VoucherCampaign;
import util.ReportPeriod;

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
                String voucherMigration = Files.readString(Path.of("src/main/resources/db/voucher_campaign.sql"));
                exec(voucherMigration);
                exec(voucherMigration);
                scenarios();
                cancellationScenarios();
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
                + "CREATE TABLE Booking(BookingID INT PRIMARY KEY,CustomerID INT,TotalPrice DECIMAL(18,2),"
                + "Status VARCHAR(20),CreatedByUserID INT NULL,OnlineDepositPolicy BIT DEFAULT 1,"
                + "HoldExpiresAt DATETIME2,BookingDate DATETIME2 DEFAULT SYSDATETIME(),OnlinePaymentPercent INT);"
                + "CREATE TABLE BookingDetail(BookingID INT,RoomTypeID INT,CheckInDate DATE,CheckOutDate DATE,"
                + "PricePerNight DECIMAL(18,2));"
                + "CREATE TABLE Discount(DiscountID INT IDENTITY PRIMARY KEY,Code NVARCHAR(50) UNIQUE,SaleOff DECIMAL(18,2),"
                + "MaximumDiscount DECIMAL(18,2),IsActive BIT,Quantity INT,StartDate DATE,EndDate DATE,MinimumAmount DECIMAL(18,2));"
                + "CREATE TABLE Payment(PaymentID INT IDENTITY PRIMARY KEY,BookingID INT,PaymentDate DATETIME2 NULL,"
                + "Amount DECIMAL(18,2),PaymentMethod VARCHAR(20),PaymentStatus VARCHAR(20),TransactionCode VARCHAR(100),"
                + "DiscountID INT NULL,DiscountAmount DECIMAL(18,2));"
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

        voucherConditions();
    }

    private static void voucherConditions() throws Exception {
        DiscountDAO discounts = new DiscountDAO();
        LocalDate today = ReportPeriod.today();
        List<BigDecimal> roomAmounts = List.of(money(4000), money(6000));
        discounts.createDiscount("HOLIDAY", 1, money(20), today, today, money(10000), money(1800),
                true, VoucherCampaign.HOLIDAY);
        check(discounts.getActivePromotions().stream().anyMatch(voucher -> "HOLIDAY".equals(voucher.getCode())
                && voucher.getCampaign() == VoucherCampaign.HOLIDAY), "Voucher campaign and same-day validity persist");
        try {
            discounts.createDiscount("HOLIDAY", 1, money(20), today, today, null, null, true, VoucherCampaign.HOLIDAY);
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

        exec("INSERT Discount(Code,SaleOff,IsActive,Quantity) VALUES('LEGACY',100,1,1)");
        check(money(11000).equals(discounts.getOnlineVoucherTotals(roomAmounts, money(13000)).get("LEGACY")),
                "A legacy 100% code is capped at 20% of room charges");

        discounts.createDiscount("WALLET-QR", 1, money(20), today, today, null, money(18000),
                true, VoucherCampaign.GENERAL);
        seed(17, 200000, 3000);
        exec("INSERT BookingDetail VALUES(17,1,'20260101','20260102',120000)");
        WalletBookingPaymentDAO.Checkout pending = dao.start(17, 17, 100, "WALLET-QR", money(0));
        WalletTopUp qr = topUps.findForCustomer(pending.topUpId, 17);
        check(pending.isOpen() && pending.amount.intValueExact() == 182000
                && qr.getAmount() == 179000 && balance(17) == 3000,
                "Voucher and equipment checkout requests the exact wallet shortfall");
        credit(qr);
        check(dao.find(17, 17, pending.paymentId).isPaid() && balance(17) == 0,
                "Verified shortfall top-up automatically pays the discounted booking");
    }

    private interface Work { void run() throws Exception; }

    private static void cancellationScenarios() throws Exception {
        exec("ALTER TABLE Booking ADD CancellationDate DATETIME2, CancellationReason NVARCHAR(255);"
                + "IF COL_LENGTH('Payment','RefundedAmount') IS NULL "
                + "ALTER TABLE Payment ADD RefundedAmount DECIMAL(18,2) NOT NULL DEFAULT 0;"
                + "CREATE TABLE BookingDetail(BookingID INT, CheckInDate DATE);"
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

        seedCancellation(22, -1, 1000000);
        seedCancellation(23, -1, 500000);
        check(!bookings.cancelOnlineBookingAsStaff(22, 4, "Past arrival", money(1000000), money(500000)),
                "Past-arrival booking is handled by no-show instead of manual cancellation");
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

    private static void seedCancellation(int booking, int daysUntilArrival, int paid) throws Exception {
        seed(booking, 1000000, 0);
        String arrival = util.ReportPeriod.today().plusDays(daysUntilArrival).toString();
        exec("UPDATE Booking SET Status='confirmed' WHERE BookingID=" + booking
                + "; INSERT BookingDetail VALUES(" + booking + ",'" + arrival + "');"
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
