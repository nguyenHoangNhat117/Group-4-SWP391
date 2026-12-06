package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;
import util.HotelStayHours;
import util.LateCheckoutPolicy;
import util.ReportPeriod;

/** Standalone SQL Server check. Creates and drops its own isolated database. */
public final class LateCheckoutIntegrationCheck {
    private static final DBContext DB = new DBContext();
    private static final LocalDate TODAY = ReportPeriod.today();
    private static final int STAFF = 4;

    public static void main(String[] args) throws Exception {
        expect(LateCheckoutPolicy.fee(BigDecimal.valueOf(400000), LocalTime.NOON).signum() == 0, "12:00 inclusive");
        expect(LateCheckoutPolicy.fee(BigDecimal.valueOf(400000), LocalTime.NOON.plusSeconds(1)).intValueExact() == 200000, "After 12:00");
        expect(LateCheckoutPolicy.fee(BigDecimal.valueOf(400000), LocalTime.of(18, 0)).intValueExact() == 200000, "18:00 inclusive");
        expect(LateCheckoutPolicy.fee(BigDecimal.valueOf(400000), LocalTime.of(18, 0, 1)).intValueExact() == 400000, "After 18:00");
        expect(HotelStayHours.CHECK_IN.equals(LocalTime.of(15, 0)) && LateCheckoutPolicy.cleaningMinutes() == 45,
                "Run with -Dhotel.stay.checkIn=15:00 and the standard 45-minute buffer");
        String name = "LateCheckoutTest_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = DB.getConnection(); Statement server = admin.createStatement()) {
            server.execute("CREATE DATABASE [" + name + "]");
            try (Connection c = connection(name)) {
                createSchema(c);
                for (int i = 0; i < 2; i++) {
                    for (String file : new String[]{"late_checkout.sql", "departure_follow_up.sql"}) {
                        String migration = Files.readString(Path.of("src/main/resources/db", file));
                        for (String batch : migration.split("(?im)^GO\\s*$")) execute(c, batch);
                    }
                }
                seed(c);
                scenarios(c, name);
                followUpScenarios(c, name);
                availabilityAfterApproval(c, name);
                completionAndCleaning(c, name);
            } finally {
                server.execute("DROP DATABASE [" + name + "]");
            }
        }
        System.out.println("PASS: late checkout fees, both booking orders, replay, settlement, and room cleaning");
    }

    private static void scenarios(Connection c, String name) throws Exception {
        OfflineOperationsDAO noon = desk(name, LocalTime.NOON);
        LocalTime latest = LocalTime.of(14, 15);
        Map<String, Object> quote = noon.quoteLateCheckout(1, STAFF, latest);
        expect(((BigDecimal) quote.get("fee")).intValueExact() == 300000, "Fee uses both saved nightly rates");
        rejected(() -> noon.quoteLateCheckout(1, 9, latest), "Chỉ nhân viên");
        rejected(() -> noon.quoteLateCheckout(1, STAFF, latest.plusMinutes(1)), "#101");
        rejected(() -> noon.quoteLateCheckout(3, STAFF, latest.plusMinutes(1)), "cùng hạng");
        execute(c, "DELETE BookingDetail WHERE BookingDetailID=7; "
                + "UPDATE BookingDetail SET RoomNumber=201,IsProvisionalRoom=1 WHERE BookingDetailID=6;");
        noon.quoteLateCheckout(3, STAFF, latest.plusMinutes(1));
        String approve = key();
        noon.approveLateCheckout(1, STAFF, approve, TODAY, latest, (BigDecimal) quote.get("fee"));
        noon.approveLateCheckout(1, STAFF, approve, TODAY, latest, (BigDecimal) quote.get("fee"));
        expect(value(c, "SELECT COUNT(*) FROM OfflineBookingEvent WHERE BookingID=1 AND Action='late_checkout_approval'") == 1,
                "Repeated approval only logs once");

        OfflineOperationsDAO atNextArrival = desk(name, LocalTime.of(15, 0));
        Map<String, Object> overdue = atNextArrival.lateCheckoutView(1);
        expect(Boolean.TRUE.equals(overdue.get("overdue")) && overdue.get("warnings").toString().contains("#101"),
                "Overdue and risk for next guest");
        rejected(() -> atNextArrival.checkOut(1, STAFF, key()), "Ghi nhận giờ bàn giao");
        String handover = key();
        expect(atNextArrival.recordLateCheckoutHandover(1, STAFF, handover).intValueExact() == 300000,
                "Guest can hand over even with a waiting arrival");
        OfflineOperationsDAO afterPaymentDelay = desk(name, LocalTime.of(19, 0));
        expect(afterPaymentDelay.recordLateCheckoutHandover(1, STAFF, handover).intValueExact() == 300000,
                "Retry retains handover time and fee even after 18:00");
        expect(afterPaymentDelay.recordLateCheckoutHandover(1, STAFF, key()).intValueExact() == 300000,
                "A fresh tab cannot post the fee twice");
        expect(value(c, "SELECT COUNT(*) FROM OfflineCharge WHERE BookingID=1") == 1, "One fee row");
        expect(value(c, "SELECT COUNT(*) FROM OfflineBookingEvent WHERE BookingID=1 AND Action='late_checkout_handover'") == 1,
                "One handover audit event");
        expect(value(c, "SELECT TotalPrice FROM Booking WHERE BookingID=1") == 900000, "Existing amount due includes fee");
        rejected(() -> afterPaymentDelay.checkOut(1, STAFF, key()), "Còn công nợ");
        execute(c, "INSERT Payment VALUES(1,300000,0,'paid')");
        afterPaymentDelay.checkOut(1, STAFF, key());
        expect(value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber IN (101,102) AND NeedsCleaning=1") == 2,
                "All booked rooms need cleaning");
        expect(value(c, "SELECT COUNT(*) FROM Booking WHERE BookingID=1 AND Status='checked_out'") == 1,
                "Online checkout awaits independent staff completion");

        expect(noon.recordLateCheckoutHandover(3, STAFF, key()).signum() == 0, "Offline handover at noon");
        expect(value(c, "SELECT COUNT(*) FROM OfflineCharge WHERE BookingID=3") == 0, "No charge for zero fee");
        noon.checkOut(3, STAFF, key());
        expect(value(c, "SELECT COUNT(*) FROM Booking WHERE BookingID=3 AND Status='checked_out'") == 1, "Counter checkout");

        rejected(() -> afterPaymentDelay.checkOut(5, STAFF, key()), "Khách trả sớm");
        afterPaymentDelay.checkOut(5, STAFF, key(), true);
        noon.checkOut(6, STAFF, key());
        expect(value(c, "SELECT COUNT(*) FROM BookingLateCheckout WHERE BookingID IN (5,6)") == 0,
                "Early and on-time checkout paths still work without a UC-27 record");
    }

    private static void followUpScenarios(Connection c, String name) throws Exception {
        execute(c, "INSERT Booking(BookingID,Status,TotalPrice,OnlineDepositPolicy)"
                + " VALUES(7,'checked_in',400000,1),(8,'checked_in',400000,1);"
                + "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES(303,4,'available'),(304,4,'available');"
                + "DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail VALUES(10,7,303,4,DATEADD(day,-1,@today),@today,400000,0),"
                + "(11,8,304,4,DATEADD(day,-1,@today),@today,400000,0);"
                + "INSERT Payment VALUES(7,400000,0,'paid'),(8,400000,0,'paid');");
        OfflineOperationsDAO afternoon = desk(name, LocalTime.of(14, 10));
        OfflineOperationsDAO nextDay = desk(name, TODAY.plusDays(1).atTime(9, 0));
        rejected(() -> nextDay.checkOut(7, STAFF, key()), "Ghi nhận giờ bàn giao");
        expect(nextDay.departureFollowUpQueue(false).get("cases").toString().contains("id=7"), "Overdue case survives next day");

        String unknown = key();
        afternoon.recordDepartureFollowUp(7, STAFF, unknown, null, "vacant_unknown", "Đã xác nhận phòng trống", null, TODAY.atTime(14, 5));
        afternoon.recordDepartureFollowUp(7, STAFF, unknown, null, "vacant_unknown", "Đã xác nhận phòng trống", null, TODAY.atTime(14, 5));
        expect(nextDay.departureFollowUpQueue(true).get("cases").toString().contains("id=7"), "Unknown handover requires review");
        rejected(() -> afternoon.reviewUnverifiedDeparture(7, STAFF, key(), unknown, "Thiếu căn cứ"), "không có quyền");
        rejected(() -> afternoon.reviewUnverifiedDeparture(7, 9, key(), key(), "Thiếu căn cứ"), "đã thay đổi");
        rejected(() -> afternoon.recordLateCheckoutHandover(7, STAFF, key()), "xác nhận trống");
        String review = key();
        nextDay.reviewUnverifiedDeparture(7, 9, review, unknown, "Thiếu căn cứ tính phí");
        nextDay.reviewUnverifiedDeparture(7, 9, review, unknown, "Thiếu căn cứ tính phí");
        expect(value(c, "SELECT COUNT(*) FROM OfflineBookingEvent WHERE BookingID=7 AND Action='departure_fee_waived'") == 1,
                "Approval retries only log once");
        expect(value(c, "SELECT COUNT(*) FROM BookingLateCheckout WHERE BookingID=7") == 0, "No invented handover time");
        expect(value(c, "SELECT COUNT(*) FROM OfflineCharge WHERE BookingID=7") == 0, "No charge without evidence");
        nextDay.checkOut(7, STAFF, key());
        expect(value(c, "SELECT CAST(NeedsCleaning AS int) FROM Room WHERE RoomNumber=303") == 1, "Vacated room still waits for cleaning");

        String known = key();
        afternoon.recordDepartureFollowUp(8, STAFF, known, null, "vacant_verified", "Đã đối chiếu giờ bàn giao",
                TODAY.atTime(12, 36), null);
        afternoon.recordDepartureFollowUp(8, STAFF, known, null, "vacant_verified", "Đã đối chiếu giờ bàn giao",
                TODAY.atTime(12, 36), null);
        expect(value(c, "SELECT COUNT(*) FROM OfflineCharge WHERE BookingID=8 AND Amount=200000") == 1,
                "Verified handover charges once using the observed time");
        rejected(() -> nextDay.checkOut(8, STAFF, key()), "Còn công nợ");
        execute(c, "INSERT Payment VALUES(8,200000,0,'paid')");
        nextDay.checkOut(8, STAFF, key());
    }

    private static void availabilityAfterApproval(Connection c, String name) throws Exception {
        execute(c, "INSERT Booking(BookingID,Status,TotalPrice,OnlineDepositPolicy)"
                + " VALUES(9,'checked_in',400000,1),(10,'checked_in',400000,1);"
                + "INSERT RoomType VALUES(5),(6);"
                + "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES(501,5,'available'),(601,6,'available');"
                + "DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail VALUES(12,9,501,5,DATEADD(day,-1,@today),@today,400000,0),"
                + "(13,10,601,6,DATEADD(day,-1,@today),@today,400000,0);");
        OfflineOperationsDAO noon = desk(name, LocalTime.NOON);
        LocalDate tomorrow = TODAY.plusDays(1);
        expect(RoomTypeInventory.load(c, 5, TODAY, null).available(TODAY, tomorrow) == 1,
                "Scheduled noon departure leaves enough time for a same-day booking");
        LocalTime late = LocalTime.of(14, 30);
        Map<String, Object> quote = noon.quoteLateCheckout(9, STAFF, late);
        noon.approveLateCheckout(9, STAFF, key(), TODAY, late, (BigDecimal) quote.get("fee"));
        RoomTypeInventory inventory = RoomTypeInventory.load(c, 5, TODAY, null);
        expect(inventory.available(TODAY, tomorrow) == 0, "Search excludes a room that will be ready after check-in");
        expect(inventory.reserve(TODAY, tomorrow, 1).isEmpty(), "Booking cannot reserve the last blocked room");
        expect(RoomTypeInventory.load(c, 5, tomorrow, null).reserve(tomorrow, tomorrow.plusDays(1), 1).contains(501),
                "Same-day cleaning buffer does not block the next day's arrivals");

        LocalTime exact = LocalTime.of(14, 15);
        quote = noon.quoteLateCheckout(10, STAFF, exact);
        noon.approveLateCheckout(10, STAFF, key(), TODAY, exact, (BigDecimal) quote.get("fee"));
        expect(RoomTypeInventory.load(c, 6, TODAY, null).reserve(TODAY, tomorrow, 1).contains(601),
                "A room ready exactly at check-in remains bookable");

        execute(c, "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES(502,5,'available')");
        expect(RoomTypeInventory.load(c, 5, TODAY, null).reserve(TODAY, tomorrow, 1).equals(java.util.List.of(502)),
                "The same room type can be booked when an alternate room is available");
        execute(c, "INSERT Booking(BookingID,Status,TotalPrice,OnlineDepositPolicy) VALUES(11,'confirmed',400000,1);"
                + "DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail VALUES(14,11,501,5,@today,DATEADD(day,1,@today),400000,1)");
        expect(RoomTypeInventory.load(c, 5, TODAY, null).reserve(TODAY, tomorrow, 1).isEmpty(),
                "A provisional arrival on a blocked room uses the one remaining alternate, so it cannot be sold twice");
    }

    private static void completionAndCleaning(Connection c, String name) throws Exception {
        OfflineOperationsDAO staffDesk = desk(name, LocalTime.NOON);
        rejected(() -> staffDesk.clean(1, STAFF, key(), 201), "không thuộc");
        String clean = key();
        staffDesk.clean(1, STAFF, clean, 101);
        staffDesk.clean(1, STAFF, clean, 101);
        staffDesk.clean(1, STAFF, key(), 101);
        expect(value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=101 AND NeedsCleaning=0 AND Status='available'") == 1
                && value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=102 AND NeedsCleaning=1") == 1,
                "Separate room confirmations work before completion");
        expect(value(c, "SELECT COUNT(*) FROM RoomServiceEvent WHERE RoomNumber=101") == 1,
                "Cleaning a room twice produces one audit record");

        execute(c, "INSERT Payment VALUES(1,10000,0,'pending')");
        rejected(() -> staffDesk.complete(1, STAFF, key()), "giao dịch chờ");
        execute(c, "UPDATE Payment SET PaymentStatus='paid' WHERE BookingID=1 AND Amount=10000");
        rejected(() -> staffDesk.complete(1, STAFF, key()), "Còn tiền cần hoàn");
        execute(c, "UPDATE Payment SET PaymentStatus='refunded' WHERE BookingID=1 AND Amount=10000;"
                + "UPDATE Booking SET TotalPrice=910000 WHERE BookingID=1");
        rejected(() -> staffDesk.complete(1, STAFF, key()), "Còn tiền phải thu");
        execute(c, "UPDATE Booking SET TotalPrice=900000 WHERE BookingID=1;"
                + "CREATE TABLE StayCharge(BookingID int,Kind varchar(20),Status varchar(20));"
                + "INSERT StayCharge VALUES(1,'damage','pending')");
        rejected(() -> staffDesk.complete(1, STAFF, key()), "chờ duyệt");
        execute(c, "UPDATE StayCharge SET Status='rejected' WHERE BookingID=1");
        String complete = key();
        staffDesk.complete(1, STAFF, complete);
        staffDesk.complete(1, STAFF, complete);
        expect(value(c, "SELECT COUNT(*) FROM Booking WHERE BookingID=1 AND Status='completed'") == 1
                && value(c, "SELECT COUNT(*) FROM OfflineBookingEvent WHERE BookingID=1 AND Action='complete' AND ActorUserID=4") == 1
                && value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=102 AND NeedsCleaning=1") == 1,
                "Closing the folio records an audit event and leaves cleaning independent");
        execute(c, "UPDATE Room SET Status='maintenance' WHERE RoomNumber=102");
        staffDesk.clean(1, STAFF, key(), 102);
        expect(value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=102 AND NeedsCleaning=0 AND Status='maintenance'") == 1,
                "Cleaning does not change the maintenance status");

        execute(c, "UPDATE Booking SET Status='checked_in' WHERE BookingID=2;"
                + "UPDATE BookingDetail SET IsProvisionalRoom=0 WHERE BookingID=2");
        rejected(() -> staffDesk.clean(1, STAFF, key(), 101), "đang có khách");
        execute(c, "UPDATE Booking SET Status='checked_out',ActualCheckOutAt=DATEADD(second,1,"
                + "(SELECT ActualCheckOutAt FROM Booking WHERE BookingID=1)) WHERE BookingID=2;"
                + "UPDATE Room SET NeedsCleaning=1 WHERE RoomNumber=101");
        rejected(() -> staffDesk.clean(1, STAFF, key(), 101), "lượt trả phòng mới hơn");
        expect(value(c, "SELECT CAST(NeedsCleaning AS int) FROM Room WHERE RoomNumber=101") == 1,
                "Old booking cannot clear a later checkout");
    }

    private static void createSchema(Connection c) throws Exception {
        execute(c, "CREATE TABLE [User](UserID int PRIMARY KEY, Role varchar(20), AccountStatus varchar(20));"
                + "CREATE TABLE Booking(BookingID int PRIMARY KEY, Status varchar(20), TotalPrice decimal(18,2),"
                + "OfflineDepositPercent int, OfflinePromotionCode varchar(50), CreatedByUserID int, HoldExpiresAt datetime2,"
                + "OnlineDepositPolicy bit, BookingDate datetime2 DEFAULT SYSDATETIME(), ActualCheckOutAt datetime2,"
                + "StayExtensionExpiresAt datetime2, StayExtensionFrom date, StayExtensionTo date);"
                + "CREATE TABLE RoomType(RoomTypeID int PRIMARY KEY);"
                + "CREATE TABLE Room(RoomNumber int PRIMARY KEY, RoomTypeID int, Status varchar(20), NeedsCleaning bit DEFAULT 0);"
                + "CREATE TABLE RoomServiceEvent(RoomNumber int,ActorUserID int,CreatedAt datetime2 DEFAULT SYSUTCDATETIME());"
                + "CREATE TABLE BookingDetail(BookingDetailID int PRIMARY KEY, BookingID int, RoomNumber int, RoomTypeID int,"
                + "CheckInDate date, CheckOutDate date, PricePerNight decimal(18,2), IsProvisionalRoom bit);"
                + "CREATE TABLE Payment(BookingID int, Amount decimal(18,2), RefundedAmount decimal(18,2), PaymentStatus varchar(20));"
                + "CREATE TABLE CounterQrCheckout(BookingID int, Active bit, State varchar(20));"
                + "CREATE TABLE OfflineCharge(BookingID int, Description nvarchar(500), Amount decimal(18,2),"
                + "CreatedByUserID int, RequestKey varchar(36) PRIMARY KEY);"
                + "CREATE TABLE OfflineBookingEvent(BookingID int, ActorUserID int, RequestKey varchar(36) PRIMARY KEY,"
                + "Action varchar(30), Note nvarchar(500), Amount decimal(18,2));");
    }

    private static void seed(Connection c) throws Exception {
        execute(c, "INSERT [User] VALUES(4,'staff','active'),(9,'admin','active');"
                + "INSERT Booking(BookingID,Status,TotalPrice,OfflineDepositPercent,CreatedByUserID,OnlineDepositPolicy) VALUES"
                + "(1,'checked_in',600000,NULL,NULL,1),(2,'confirmed',400000,NULL,NULL,1),"
                + "(3,'checked_in',400000,50,4,0),(4,'confirmed',800000,50,4,0),"
                + "(5,'checked_in',400000,NULL,NULL,1),(6,'checked_in',400000,NULL,NULL,1);"
                + "INSERT RoomType VALUES(1),(2),(3),(4);"
                + "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES"
                + "(101,1,'available'),(102,2,'available'),(201,3,'available'),(202,3,'available'),"
                + "(301,4,'available'),(302,4,'available');"
                + "DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail VALUES(1,1,101,1,DATEADD(day,-1,@today),@today,400000,0),"
                + "(2,1,102,2,DATEADD(day,-1,@today),@today,200000,0),"
                + "(3,2,101,1,@today,DATEADD(day,1,@today),400000,0),"
                + "(4,3,201,3,DATEADD(day,-1,@today),@today,400000,0),"
                + "(6,4,NULL,3,@today,DATEADD(day,1,@today),400000,0),"
                + "(7,4,NULL,3,@today,DATEADD(day,1,@today),400000,0),"
                + "(8,5,301,4,DATEADD(day,-1,@today),DATEADD(day,1,@today),400000,0),"
                + "(9,6,302,4,DATEADD(day,-1,@today),@today,400000,0);"
                + "INSERT Payment VALUES(1,600000,0,'paid'),(3,400000,0,'paid'),(5,400000,0,'paid'),(6,400000,0,'paid');");
    }

    private static OfflineOperationsDAO desk(String name, LocalTime time) {
        return desk(name, TODAY.atTime(time));
    }

    private static OfflineOperationsDAO desk(String name, LocalDateTime time) {
        Clock clock = Clock.fixed(time.atZone(ReportPeriod.HOTEL_ZONE).toInstant(), ReportPeriod.HOTEL_ZONE);
        return new OfflineOperationsDAO(clock) {
            @Override
            public Connection getConnection() throws java.sql.SQLException {
                return connection(name);
            }
        };
    }

    private static Connection connection(String name) throws java.sql.SQLException {
        Connection c = DB.getConnection();
        try {
            c.setCatalog(name);
            return c;
        } catch (java.sql.SQLException ex) {
            c.close();
            throw ex;
        }
    }

    private static void execute(Connection c, String sql) throws Exception {
        if (!sql.isBlank()) {
            try (Statement s = c.createStatement()) { s.execute(sql); }
        }
    }

    private static int value(Connection c, String sql) throws Exception {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            expect(rs.next(), "Missing SQL result");
            return rs.getInt(1);
        }
    }

    private static String key() {
        return UUID.randomUUID().toString();
    }

    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void rejected(CheckedAction work, String message) throws Exception {
        try {
            work.run();
        } catch (IllegalArgumentException ex) {
            expect(ex.getMessage().contains(message), ex.getMessage());
            return;
        }
        throw new AssertionError("Expected rejection: " + message);
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }
}
