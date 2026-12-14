package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import util.ReportPeriod;

/** Runs UC-28 in a disposable SQL Server database. */
public final class StayChargeIntegrationCheck {
    private static final DBContext DB = new DBContext();
    private static final int STAFF = 4, ADMIN = 9;
    private static final LocalDate TODAY = ReportPeriod.today();

    public static void main(String[] args) throws Exception {
        String database = "StayChargesTest_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = DB.getConnection(); Statement server = admin.createStatement()) {
            server.execute("CREATE DATABASE [" + database + "]");
            try (Connection c = connect(database)) {
                schema(c);
                seed(c);
                String migration = Files.readString(Path.of("src/main/resources/db/stay_charges.sql"));
                String ratesMigration = Files.readString(Path.of("src/main/resources/db/stay_damage_rates.sql"));
                for (int i = 0; i < 2; i++) {
                    for (String batch : migration.split("(?im)^GO\\s*$")) executeSql(c, batch);
                    executeSql(c, ratesMigration);
                }
                executeSql(c,"ALTER TABLE Booking ADD ActualCheckInAt datetime2,ActualCheckOutAt datetime2,StayExtensionKey varchar(36);"
                        + "ALTER TABLE BookingDetail ADD BookedRoomTypeName nvarchar(100),PricePerNight decimal(18,2)");
                executeSql(c,Files.readString(Path.of("src/main/resources/db/room_stays.sql")));
                run(c, database);
                checkRoomEquipment(c, database);
            } finally {
                server.execute("DROP DATABASE [" + database + "]");
            }
        }
        System.out.println("PASS: UC-28 charges, default equipment inspections, capped damage review and settlement");
    }

    private static void run(Connection c, String database) throws Exception {
        StayChargeDAO dao = new StayChargeDAO() {
            @Override
            public Connection getConnection() throws SQLException {
                return connect(database);
            }
        };
        expect(number(c, "SELECT COUNT(*) FROM StayCharge WHERE BookingID=2 AND Title='Legacy minibar'") == 1,
                "Previously posted manual charges are migrated once");
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=2") == 100000, "Migration does not add legacy charges twice");
        String service = key();
        dao.service(1, STAFF, service, 101, "Minibar", 2, vnd(25000));
        dao.service(1, STAFF, service, 101, "Minibar", 2, vnd(25000));
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=1") == 150000, "Online service posts once");
        dao.service(2, STAFF, key(), null, "Giặt ủi", 1, vnd(10000));
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=2") == 110000, "Walk-in service");
        rejected(() -> dao.service(1, STAFF, key(), 102, "Sai phòng", 1, vnd(25000)));
        rejected(() -> dao.service(3, STAFF, key(), null, "Chưa nhận phòng", 1, vnd(25000)));

        int serviceId = number(c, "SELECT ChargeID FROM StayCharge WHERE BookingID=1 AND Kind='service'");
        dao.adjust(1, ADMIN, key(), serviceId, vnd(10000), "Sửa đơn giá", false);
        executeSql(c, "INSERT Payment(BookingID,Amount,PaymentStatus) VALUES(1,140000,'paid')");
        rejected(() -> dao.adjust(1, STAFF, key(), serviceId, vnd(15000), "Đã thu", false));
        dao.adjust(1, ADMIN, key(), serviceId, vnd(15000), "Duyệt hoàn phần thu thừa", false);
        expect(dao.view(1).get("refund").equals(vnd(15000).setScale(2)), "Paid adjustment exposes refund");
        rejected(() -> dao.confirmRefund(1, STAFF, key(), "cash", null, vnd(10000)));
        String refund = key();
        dao.confirmRefund(1, STAFF, refund, "bank_transfer", "TEST-UC28", vnd(15000));
        dao.confirmRefund(1, STAFF, refund, "bank_transfer", "TEST-UC28", vnd(15000));
        expect(number(c, "SELECT SUM(RefundedAmount) FROM Payment WHERE BookingID=1") == 15000, "Refund reconciles once");
        expect(dao.view(1).get("remaining").equals(BigDecimal.ZERO.setScale(2)), "Booking reconciles after payout");

        LocalDate tomorrow = TODAY.plusDays(1);
        int equipment = 1;
        rejected(() -> dao.rent(2, STAFF, key(), 102, equipment, 2, TODAY, tomorrow, vnd(30000)));
        rejected(() -> dao.rent(2, STAFF, key(), 102, equipment, 1, TODAY, tomorrow, vnd(1)));
        dao.rent(2, STAFF, key(), 102, equipment, 1, TODAY, tomorrow, vnd(30000));
        rejected(() -> dao.rent(1, STAFF, key(), 101, equipment, 1, TODAY, tomorrow, vnd(30000)));
        int rental = number(c, "SELECT ChargeID FROM StayCharge WHERE Kind='rental'");
        dao.adjust(2, ADMIN, key(), rental, vnd(30000), "Hủy thiết bị chưa giao", true);
        dao.rent(1, STAFF, key(), 101, equipment, 1, TODAY, tomorrow, vnd(30000));
        expect(number(c, "SELECT COUNT(*) FROM StayCharge WHERE Kind='rental' AND StockReleased=0") == 1,
                "Cancellation releases stock without erasing the rental");

        dao.damage(1, STAFF, key(), 101, equipment, 1, "", "Đã lập biên bản thiết bị đã thuê");
        dao.damage(2, STAFF, key(), 102, null, 1, "Gương phòng", "Tình trạng hỏng sẵn");
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=1") == 155000, "Pending damage is not charged");
        expect(vnd(55000).compareTo((BigDecimal) dao.customerStatement(1, 1).get("chargeTotal")) == 0,
                "Customer subtotal excludes damage pending approval");
        expect(List.of().equals(dao.customerStatement(1, 2).get("charges")),
                "Customer cannot read charges from another booking");
        int damage = number(c, "SELECT ChargeID FROM StayCharge WHERE BookingID=1 AND Kind='damage'");
        rejected(() -> dao.review(1, STAFF, key(), damage, true, vnd(200000), "Staff thử duyệt", true));
        rejected(() -> dao.review(1, ADMIN, key(), damage, true, vnd(200000), "Chưa báo khách", false));
        executeSql(c, "INSERT Payment(BookingID,Amount,PaymentStatus) VALUES(1,30000,'paid');"
                + " UPDATE Booking SET Status='completed' WHERE BookingID=1");
        dao.manageFolio(1,ADMIN,key(),"Đối soát sau lưu trú",TODAY.plusDays(1));
        dao.review(1, ADMIN, key(), damage, true, vnd(200000), "Đã xác minh và báo khách", true);
        expect(Boolean.TRUE.equals(dao.view(1).get("canCollectAfterDeparture")), "Confirmed post-stay compensation can be collected");
        String payment = key();
        dao.collectAfterCheckout(1, STAFF, payment, "cash", null, vnd(200000));
        dao.collectAfterCheckout(1, STAFF, payment, "cash", null, vnd(200000));
        expect(number(c, "SELECT COUNT(*) FROM Payment WHERE BookingID=1 AND Amount=200000") == 1, "Post-stay collection posts once");
        int rejectedCase = number(c, "SELECT ChargeID FROM StayCharge WHERE BookingID=2 AND Kind='damage'");
        dao.review(2, ADMIN, key(), rejectedCase, false, null, "Hao mòn", false);
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=2") == 110000, "Rejected case contributes no charge");
        expect(dao.reviewQueue().get("cases").toString().contains("BookingID=1"), "Open folio remains visible");

        expect(Boolean.TRUE.equals(dao.view(1).get("canRefundToWallet")), "Linked customer can receive a wallet refund");
        dao.adjust(1, ADMIN, key(), serviceId, vnd(10000), "Hoàn chênh lệch minibar", false);
        String walletRefund = key();
        dao.confirmRefund(1, STAFF, walletRefund, "e_wallet", null, vnd(10000));
        dao.confirmRefund(1, STAFF, walletRefund, "e_wallet", null, vnd(10000));
        rejected(() -> dao.confirmRefund(1, STAFF, key(), "e_wallet", null, vnd(10000)));
        expect(number(c, "SELECT Balance FROM Wallet WHERE CustomerID=1") == 10000, "Refund credits the customer's wallet once");
        expect(number(c, "SELECT COUNT(*) FROM WalletTransaction WHERE BookingID=1 AND TransactionType='refund'") == 1,
                "Wallet refund has one visible transaction");
        expect(number(c, "SELECT COUNT(*) FROM StayChargeRefund WHERE BookingID=1 AND Method='e_wallet'") == 1,
                "Ledger records the wallet refund once");
        expect(dao.view(1).get("refund").equals(BigDecimal.ZERO.setScale(2)), "No outstanding refund after credit");
        Map<String, Object> statement = dao.customerStatement(1, 1);
        expect(vnd(245000).compareTo((BigDecimal) statement.get("chargeTotal")) == 0,
                "Customer subtotal includes approved damage and all negative adjustments");
        expect(List.of(Map.of("Method", "bank_transfer", "Amount", vnd(15000).setScale(2)),
                Map.of("Method", "e_wallet", "Amount", vnd(10000).setScale(2))).equals(statement.get("refunds")),
                "Customer sees recorded refund amounts by method without desk references");
        expect(List.of().equals(dao.customerStatement(1, 2).get("refunds")),
                "Customer cannot read refunds from another booking");

        expect(Boolean.FALSE.equals(dao.view(2).get("canRefundToWallet")), "Walk-in without linked account has no wallet option");
        int walkinService = number(c, "SELECT ChargeID FROM StayCharge WHERE BookingID=2 AND Title=N'Giặt ủi'");
        executeSql(c, "INSERT Payment(BookingID,Amount,PaymentStatus) VALUES(2,110000,'paid')");
        dao.adjust(2, ADMIN, key(), walkinService, vnd(1000), "Điều chỉnh đơn tại quầy", false);
        rejected(() -> dao.confirmRefund(2, STAFF, key(), "e_wallet", null, vnd(1000)));
        dao.confirmRefund(2, STAFF, key(), "cash", null, vnd(1000));
        expect(number(c, "SELECT COUNT(*) FROM StayChargeRefund WHERE BookingID=2 AND Method='cash'") == 1,
                "Walk-in can still receive a cash refund");
        checkDamageRates(c, dao);
    }

    private static void checkDamageRates(Connection c, StayChargeDAO dao) throws Exception {
        rejected(() -> dao.saveDamageRate(STAFF, null, "Cốc", vnd(75000), true));
        dao.saveDamageRate(ADMIN, null, "Cốc", vnd(75000), true);
        rejected(() -> dao.saveDamageRate(ADMIN, null, "Cốc", vnd(75000), true));
        int rate = number(c, "SELECT RateID FROM StayDamageRate");
        dao.postRatedDamage(2, STAFF, key(), 102, rate, 1, vnd(75000), "Khách xác nhận khi còn ở", true);
        dao.review(2,ADMIN,key(),number(c,"SELECT ChargeID FROM StayCharge WHERE BookingID=2 AND DamageRateID="+rate),true,vnd(75000),"Duyệt theo giá",true);
        expect(number(c, "SELECT COUNT(*) FROM StayCharge WHERE BookingID=2 AND DamageRateID=" + rate
                + " AND PostedAfterCheckout=0 AND Amount=75000") == 1, "Rated damage also posts during the stay");
        rejected(() -> dao.postRatedDamage(1, STAFF, key(), 102, rate, 2, vnd(75000), "Sai phòng", true));
        rejected(() -> dao.postRatedDamage(1, STAFF, key(), 101, rate, 2, vnd(75000), "Chưa đồng ý", false));
        rejected(() -> dao.postRatedDamage(1, STAFF, key(), 101, rate, 2, vnd(50000), "Giá cũ", true));
        rejected(() -> dao.damage(3, STAFF, key(), 103, null, 1, "Vật dụng", "Chưa nhận phòng"));
        String reportKey = key();
        dao.damage(1, STAFF, reportKey, 101, null, 2, "Khăn", "Biên bản sau trả phòng");
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=1") == 345000,
                "Recording another incident after completion does not change the balance");
        int incident = number(c, "SELECT ChargeID FROM StayCharge WHERE RequestKey='" + reportKey + "'");
        dao.review(1, ADMIN, key(), incident, true, vnd(12000), "Xác minh hai vật dụng", true);
        expect(number(c, "SELECT Amount FROM StayCharge WHERE ChargeID=" + incident) == 24000,
                "Exceptional damage is priced per item");
        String directKey = key();
        dao.postRatedDamage(1, STAFF, directKey, 101, rate, 2, vnd(75000), "Khách xác nhận biên bản", true);
        dao.postRatedDamage(1, STAFF, directKey, 101, rate, 2, vnd(75000), "Khách xác nhận biên bản", true);
        expect(number(c,"SELECT TotalPrice FROM Booking WHERE BookingID=1")==369000,"Chờ duyệt chưa tính tiền");
        dao.review(1,ADMIN,key(),number(c,"SELECT ChargeID FROM StayCharge WHERE RequestKey='"+directKey+"'"),true,vnd(75000),"Duyệt biên bản",true);
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=1") == 519000,
                "Rated damage after completion posts once");
        expect(number(c, "SELECT COUNT(*) FROM StayCharge WHERE DamageRateID=" + rate
                + " AND PostedAfterCheckout=1 AND Status='posted' AND Quantity=2") == 1,
                "The ledger links the rate and marks the damage as posted after checkout");
        dao.saveDamageRate(ADMIN, rate, "Cốc", vnd(80000), false);
        rejected(() -> dao.postRatedDamage(1, STAFF, key(), 101, rate, 1, vnd(80000), "Giá ngừng áp dụng", true));
        expect(number(c, "SELECT MIN(UnitPrice) FROM StayCharge WHERE DamageRateID=" + rate) == 75000,
                "Changing the rate does not rewrite the billed price");
        expect(Boolean.TRUE.equals(dao.view(1).get("canCollectAfterDeparture")), "The existing collection flow handles damage");
        dao.collectAfterCheckout(1, STAFF, key(), "cash", null, vnd(174000));
        expect(number(c, "SELECT Balance FROM Wallet WHERE CustomerID=1") == 10000,
                "Damage is collected without debiting the customer's wallet");
    }

    private static void checkRoomEquipment(Connection c, String database) throws Exception {
        RoomEquipmentDAO equipment = new RoomEquipmentDAO() {
            @Override
            public Connection getConnection() throws SQLException {
                return connect(database);
            }
        };
        StayChargeDAO charges = new StayChargeDAO() {
            @Override
            public Connection getConnection() throws SQLException {
                return connect(database);
            }
        };
        executeSql(c, "CREATE TABLE RoomType(RoomTypeID int PRIMARY KEY,Name nvarchar(100));"
                + "ALTER TABLE Room ADD RoomTypeID int; INSERT RoomType VALUES(1,N'Deluxe');");
        String migration = Files.readString(Path.of("src/main/resources/db/room_equipment_defaults.sql"));
        executeSql(c, migration);
        executeSql(c, migration);
        executeSql(c, "UPDATE Equipment SET MaxCompensation=600000 WHERE EquipmentID=1;"
                + "INSERT Booking(BookingID,Status,TotalPrice,OnlineDepositPolicy,CustomerID)"
                + " VALUES(4,'checked_in',100000,1,1); INSERT Room(RoomNumber,RoomTypeID) VALUES(104,1),(105,1);"
                + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,StayStartedAt,IsProvisionalRoom) "
                + "VALUES(104,4,104,SYSUTCDATETIME(),0),(105,4,105,SYSUTCDATETIME(),0);");
        equipment.saveSetup(1, Map.of(1, 2), Map.of());
        rejected(() -> equipment.saveSetup(1, Map.of(1, 3), Map.of()));
        equipment.transaction(tx -> {
            RoomEquipmentDAO.capture(tx, 4, List.of(104));
            return null;
        });
        equipment.saveSetup(1, Map.of(1, 1), Map.of(1, 2));
        equipment.transaction(tx -> {
            RoomEquipmentDAO.capture(tx, 4, List.of(105));
            return null;
        });
        expect(number(c, "SELECT Quantity FROM RoomEquipmentInspectionItem WHERE BookingDetailID=104") == 2
                && number(c, "SELECT Quantity FROM RoomEquipmentInspectionItem WHERE BookingDetailID=105") == 1,
                "Each room keeps the equipment list it received at check-in");
        rejected(() -> RoomEquipmentDAO.requireChecked(c, 4, 104));
        RoomEquipmentDAO.requireChecked(c, 1, null);

        var damage = new RoomEquipmentDAO.InspectionResult("partial", 1, vnd(150000), vnd(600000), "Có báo giá sửa.");
        rejected(() -> equipment.inspect(4, 104, ADMIN, Map.of(1, damage)));
        rejected(() -> equipment.inspect(4, 104, STAFF, Map.of(1,
                new RoomEquipmentDAO.InspectionResult("partial", 3, vnd(150000), vnd(600000), "Vượt số lượng."))));
        rejected(() -> equipment.inspect(4, 104, STAFF, Map.of(1,
                new RoomEquipmentDAO.InspectionResult("partial", 1, vnd(150000), vnd(500000), "Giá đã thay đổi."))));
        equipment.inspect(4, 104, STAFF, Map.of(1, damage));
        equipment.inspect(4, 104, STAFF, Map.of(1, damage));
        RoomEquipmentDAO.requireChecked(c, 4, 104);
        rejected(() -> RoomEquipmentDAO.requireChecked(c, 4, null));
        equipment.inspect(4, 105, STAFF, Map.of(1,
                new RoomEquipmentDAO.InspectionResult("wear", 0, null, vnd(600000), "Hao mòn.")));
        RoomEquipmentDAO.requireChecked(c, 4, null);
        expect(number(c, "SELECT COUNT(*) FROM StayCharge WHERE BookingID=4 AND Status='pending'") == 1, "Wear is free and resubmitting creates only one case");
        int charge = number(c, "SELECT ChargeID FROM StayCharge WHERE BookingID=4");
        expect(number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=4") == 100000, "Report does not bill the guest");
        executeSql(c, "UPDATE Equipment SET MaxCompensation=300000 WHERE EquipmentID=1;"
                + "INSERT Payment(BookingID,Amount,PaymentStatus) VALUES(4,100000,'paid');"
                + "UPDATE Booking SET Status='checked_out' WHERE BookingID=4;");
        rejected(() -> charges.complete(4, STAFF, key()));
        rejected(() -> charges.review(4, ADMIN, key(), charge, true, vnd(600001), "Quá mức tối đa.", true));
        charges.review(4, ADMIN, key(), charge, true, vnd(150000), "Duyệt chi phí sửa.", true);
        expect(number(c, "SELECT COUNT(*) FROM StayCharge WHERE BookingID=4 AND Status='pending'") == 0
                && number(c, "SELECT MaxCompensation FROM RoomEquipmentInspectionItem WHERE BookingDetailID=104") == 600000
                && number(c, "SELECT TotalPrice FROM Booking WHERE BookingID=4") == 250000,
                "Approval uses the saved cap and only bills the approved repair");
        rejected(() -> charges.complete(4, STAFF, key()));
        charges.collectAfterCheckout(4, STAFF, key(), "cash", null, vnd(150000));
        charges.complete(4, STAFF, key());
        expect(number(c, "SELECT COUNT(*) FROM Booking WHERE BookingID=4 AND Status='completed'") == 1,
                "The folio completes after both inspection and settlement");
    }

    private static void schema(Connection c) throws SQLException {
        executeSql(c, "CREATE TABLE [User](UserID int PRIMARY KEY, Role varchar(20), AccountStatus varchar(20), DisplayName nvarchar(100));"
                + "CREATE TABLE Customer(CustomerID int PRIMARY KEY,UserID int NULL);"
                + "CREATE TABLE Wallet(WalletID int IDENTITY PRIMARY KEY,CustomerID int UNIQUE,Balance decimal(18,0));"
                + "CREATE TABLE WalletTransaction(WalletTransactionID int IDENTITY PRIMARY KEY,WalletID int,BookingID int,"
                + "Amount decimal(18,0),TransactionType varchar(20),Description nvarchar(500));"
                + "CREATE TABLE Booking(BookingID int PRIMARY KEY, Status varchar(20), TotalPrice decimal(18,2),"
                + "OfflineDepositPercent int, OfflinePromotionCode varchar(50), CreatedByUserID int,"
                + "HoldExpiresAt datetime2, OnlineDepositPolicy bit, CustomerID int);"
                + "CREATE TABLE Room(RoomNumber int PRIMARY KEY);"
                + "CREATE TABLE BookingDetail(BookingDetailID int PRIMARY KEY, BookingID int, RoomNumber int,"
                + "CheckInDate date, CheckOutDate date, IsProvisionalRoom bit);"
                + "CREATE TABLE EquipmentCategory(EquipmentCategoryID int PRIMARY KEY,Name nvarchar(100),PhotoSlot int NULL);"
                + "CREATE TABLE EquipmentBrand(EquipmentBrandID int PRIMARY KEY,Name nvarchar(100));"
                + "CREATE TABLE Equipment(EquipmentID int PRIMARY KEY,EquipmentCategoryID int,EquipmentBrandID int,"
                + "Name nvarchar(100),Description nvarchar(500),StockQuantity int,DailyRentalPrice decimal(18,2),"
                + "IsActive bit,PhotoData varbinary(max),PhotoSlot int);"
                + "CREATE TABLE BookingEquipment(BookingDetailID int,EquipmentID int,EquipmentName nvarchar(100),Quantity int,"
                + "DailyRentalPrice decimal(18,2),RentalStartDate date,RentalEndDate date);"
                + "CREATE TABLE Payment(PaymentID int IDENTITY PRIMARY KEY,BookingID int,Amount decimal(18,2),"
                + "RefundedAmount decimal(18,2) DEFAULT 0,PaymentStatus varchar(20),PaymentDate datetime2,"
                + "PaymentMethod varchar(30),TransactionCode varchar(100),CollectedByUserID int,CounterRequestKey uniqueidentifier,"
                + "CounterReference varchar(100));"
                + "CREATE TABLE CounterQrCheckout(BookingID int,Active bit,State varchar(20));"
                + "CREATE TABLE OfflineCharge(BookingID int,Description nvarchar(500),Amount decimal(18,2),"
                + "CreatedByUserID int,CreatedAt datetime2 DEFAULT SYSUTCDATETIME(),RequestKey uniqueidentifier UNIQUE);"
                + "CREATE TABLE OfflineBookingEvent(BookingID int,ActorUserID int,RequestKey uniqueidentifier PRIMARY KEY,"
                + "Action varchar(30),Note nvarchar(500),Amount decimal(18,2));"
                + "CREATE TABLE StayChargeRefund(RefundID int IDENTITY PRIMARY KEY,BookingID int,Amount decimal(18,2),"
                + "Method varchar(20) NOT NULL CHECK (Method IN ('cash','bank_transfer')),Reference nvarchar(100),"
                + "CreatedBy int,CreatedAt datetime2 DEFAULT SYSUTCDATETIME(),RequestKey uniqueidentifier UNIQUE);");
    }

    private static void seed(Connection c) throws SQLException {
        executeSql(c, "INSERT [User] VALUES(4,'staff','active','Desk'),(9,'admin','active','Reviewer'),(10,'customer','active','Guest');"
                + "INSERT Customer VALUES(1,10),(2,NULL);"
                + "INSERT Booking VALUES(1,'checked_in',100000,NULL,NULL,NULL,NULL,1,1),"
                + "(2,'checked_in',100000,50,NULL,4,NULL,0,2),(3,'confirmed',100000,NULL,NULL,NULL,NULL,1,1);"
                + "INSERT Room VALUES(101),(102),(103); DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail VALUES(101,1,101,@today,DATEADD(day,2,@today),0),"
                + "(102,2,102,@today,DATEADD(day,2,@today),0),(103,3,103,@today,DATEADD(day,2,@today),0);"
                + "INSERT EquipmentCategory VALUES(1,'AV',NULL); INSERT EquipmentBrand VALUES(1,'Brand');"
                + "INSERT Equipment VALUES(1,1,1,'Projector','',2,30000,1,NULL,NULL);"
                + "INSERT BookingEquipment VALUES(101,1,'Projector',1,30000,@today,DATEADD(day,1,@today));"
                + " DECLARE @legacy uniqueidentifier=NEWID();"
                + " INSERT OfflineCharge(BookingID,Description,Amount,CreatedByUserID,RequestKey)"
                + " VALUES(2,'Legacy minibar',5000,4,@legacy);"
                + " INSERT OfflineBookingEvent VALUES(2,4,@legacy,'charge','Legacy minibar',5000);");
    }

    private static Connection connect(String db) throws SQLException {
        Connection c = DB.getConnection();
        try {
            c.setCatalog(db);
            return c;
        } catch (SQLException ex) {
            c.close();
            throw ex;
        }
    }

    private static void executeSql(Connection c, String sql) throws SQLException {
        if (!sql.isBlank()) {
            try (Statement s = c.createStatement()) { s.execute(sql); }
        }
    }

    private static int number(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            expect(rs.next(), "Expected a SQL result");
            return rs.getInt(1);
        }
    }

    private static String key() { return UUID.randomUUID().toString(); }
    private static BigDecimal vnd(int amount) { return BigDecimal.valueOf(amount); }

    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void rejected(CheckedAction work) throws Exception {
        try {
            work.run();
        } catch (IllegalArgumentException ex) {
            return;
        }
        throw new AssertionError("Expected rejection");
    }

    @FunctionalInterface
    private interface CheckedAction { void run() throws Exception; }
}
