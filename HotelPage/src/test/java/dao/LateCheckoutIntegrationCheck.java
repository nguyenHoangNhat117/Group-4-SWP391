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
import java.util.List;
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
        expect(LateCheckoutPolicy.fee(BigDecimal.valueOf(400000), LocalTime.of(12,15,1)).intValueExact() == 200000, "After grace");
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
                    for (String file : new String[]{"late_checkout.sql", "departure_follow_up.sql", "room_operations.sql", "room_lifecycle.sql", "admin_room_management.sql"}) {
                        String migration = Files.readString(Path.of("src/main/resources/db", file));
                        for (String batch : migration.split("(?im)^GO\\s*$")) execute(c, batch);
                    }
                }
                execute(c, "ALTER TABLE BookingDepartureFollowUp ADD ResolvedByExtension bit NOT NULL DEFAULT 0");
                seed(c);
                execute(c,"ALTER TABLE Booking ADD ActualCheckInAt datetime2,OnlinePaymentPercent int,StayExtensionKey varchar(36),ExtensionReview bit,FolioOwner int,FolioDue date,FolioReason nvarchar(300);"
                        + "ALTER TABLE BookingDetail ADD StayStartedAt datetime2,StayEndedAt datetime2,HandedBackAt datetime2,MissedAt datetime2,MissedReduction decimal(18,2),ArrivalUntil datetime2,ExtensionToken varchar(36)");
                execute(c,"UPDATE BookingDetail SET StayStartedAt=DATEADD(day,-1,SYSUTCDATETIME()) WHERE BookingID IN (1,3,5,6)");
                if (args.length == 1 && "--later-adults".equals(args[0])) {
                    execute(c, "ALTER TABLE Booking ADD ActualGuestCount int,Adults int;"
                            + "ALTER TABLE BookingDetail ADD ActualGuestCount int,GuestCount int,BookedAdults int,"
                            + "BookedChildren int,BookedInfants int,ChildSurchargePerNight decimal(18,2)");
                    execute(c, Files.readString(Path.of("src/main/resources/db/online_arrival_party.sql")));
                    execute(c, "INSERT RoomType(RoomTypeID,Name,Capacity,MaxChildren,MaxInfants,MaxTotalGuests) VALUES(60,'Family',6,1,0,7);"
                            + "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES(903,60,'available');"
                            + "INSERT Booking(BookingID,Status,TotalPrice,OnlineDepositPolicy) VALUES(21,'checked_in',7000000,1);"
                            + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,RoomTypeID,IsProvisionalRoom,BookedChildren,BookedInfants)"
                            + " VALUES(22,21,903,60,0,0,0)");
                    laterAdults(c, name);
                    System.out.println("PASS: later adults billing and replay");
                    return;
                }
                scenarios(c, name);
                followUpScenarios(c, name);
                availabilityAfterApproval(c, name);
                completionAndCleaning(c, name);
                groupArrivals(c, name);
                roomOperations(c, name);
            } finally {
                server.execute("DROP DATABASE [" + name + "]");
            }
        }
        System.out.println("PASS: late checkout, settlement, room cleaning, grouped online arrivals, and room operations");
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
                + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,RoomTypeID,CheckInDate,CheckOutDate,PricePerNight,IsProvisionalRoom) VALUES(10,7,303,4,DATEADD(day,-1,@today),@today,400000,0),"
                + "(11,8,304,4,DATEADD(day,-1,@today),@today,400000,0);"
                + "INSERT Payment VALUES(7,400000,0,'paid'),(8,400000,0,'paid');");
        execute(c,"UPDATE BookingDetail SET StayStartedAt=DATEADD(day,-1,SYSUTCDATETIME()) WHERE BookingID IN (7,8)");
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
                + "INSERT RoomType(RoomTypeID) VALUES(5),(6);"
                + "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES(501,5,'available'),(601,6,'available');"
                + "DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,RoomTypeID,CheckInDate,CheckOutDate,PricePerNight,IsProvisionalRoom) VALUES(12,9,501,5,DATEADD(day,-1,@today),@today,400000,0),"
                + "(13,10,601,6,DATEADD(day,-1,@today),@today,400000,0);");
        OfflineOperationsDAO noon = desk(name, LocalTime.NOON);
        execute(c,"UPDATE BookingDetail SET StayStartedAt=DATEADD(day,-1,SYSUTCDATETIME()) WHERE BookingID IN (9,10)");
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
                + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,RoomTypeID,CheckInDate,CheckOutDate,PricePerNight,IsProvisionalRoom) VALUES(14,11,501,5,@today,DATEADD(day,1,@today),400000,1)");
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
                + "INSERT StayCharge(BookingID,Kind,Status) VALUES(1,'damage','pending')");
        rejected(() -> staffDesk.complete(1, STAFF, key()), "chờ duyệt");
        execute(c, "UPDATE StayCharge SET Status='rejected' WHERE BookingID=1");
        String complete = key();
        staffDesk.complete(1, STAFF, complete);
        staffDesk.complete(1, STAFF, complete);
        expect(value(c, "SELECT COUNT(*) FROM Booking WHERE BookingID=1 AND Status='completed'") == 1
                && value(c, "SELECT COUNT(*) FROM OfflineBookingEvent WHERE BookingID=1 AND Action='complete' AND ActorUserID=4") == 1
                && value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=102 AND NeedsCleaning=1") == 1,
                "Closing the folio records an audit event and leaves cleaning independent");
        execute(c, "INSERT RoomMaintenance(RoomNumber,StartsOn,ReopensOn,Reason) VALUES(102,'"
                + TODAY + "','" + TODAY.plusDays(1) + "',N'Test')");
        staffDesk.clean(1, STAFF, key(), 102);
        expect(value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=102 AND NeedsCleaning=0 AND Status='available' AND EXISTS (SELECT 1 FROM RoomMaintenance WHERE RoomNumber=102 AND EndedAt IS NULL)") == 1,
                "Cleaning does not change the maintenance status");

        execute(c, "UPDATE RoomMaintenance SET EndedAt=SYSUTCDATETIME() WHERE RoomNumber=102");
        execute(c, "UPDATE Booking SET Status='checked_in' WHERE BookingID=2;"
                + "UPDATE BookingDetail SET IsProvisionalRoom=0 WHERE BookingID=2");
        rejected(() -> staffDesk.clean(1, STAFF, key(), 101), "đang có khách");
        execute(c, "UPDATE Booking SET Status='checked_out',ActualCheckOutAt=DATEADD(second,1,"
                + "(SELECT ActualCheckOutAt FROM Booking WHERE BookingID=1)) WHERE BookingID=2;"
                + "UPDATE BookingDetail SET StayEndedAt=(SELECT ActualCheckOutAt FROM Booking WHERE BookingID=2) WHERE BookingID=2;UPDATE Room SET NeedsCleaning=1 WHERE RoomNumber=101");
        rejected(() -> staffDesk.clean(1, STAFF, key(), 101), "lượt trả phòng mới hơn");
        expect(value(c, "SELECT CAST(NeedsCleaning AS int) FROM Room WHERE RoomNumber=101") == 1,
                "Old booking cannot clear a later checkout");
    }

    private static void groupArrivals(Connection c, String name) throws Exception {
        execute(c, "ALTER TABLE Booking ADD ActualGuestCount int, Adults int, Children int, Infants int,"
                + " IdentityVerifiedBy int;"
                + "ALTER TABLE BookingDetail ADD ActualGuestCount int CHECK(ActualGuestCount BETWEEN 1 AND 1000),"
                + " GuestCount int, BookedAdults int, BookedChildren int, BookedInfants int, SpecialRequest nvarchar(250), ChildSurchargePerNight decimal(18,2);");
        String migration = Files.readString(Path.of("src/main/resources/db/online_arrival_party.sql"));
        execute(c, migration);
        execute(c, migration);
        execute(c, "INSERT RoomType(RoomTypeID,Name,Capacity,MaxChildren,MaxInfants,MaxTotalGuests) VALUES(60,'Family',2,2,1,3);"
                + "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES(901,60,'available'),(902,60,'available'),(903,60,'available');"
                + "INSERT Booking(BookingID,Status,TotalPrice,OnlineDepositPolicy,Adults,Children,Infants,ActualGuestCount)"
                + " VALUES(20,'confirmed',800000,1,2,1,1,NULL),(21,'checked_in',400000,1,1,1,0,2);"
                + "DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,RoomTypeID,CheckInDate,CheckOutDate,"
                + " PricePerNight,IsProvisionalRoom,GuestCount,BookedAdults,BookedChildren,BookedInfants,ActualGuestCount)"
                + " VALUES(20,20,NULL,60,@today,DATEADD(day,1,@today),400000,1,1,1,0,0,NULL),"
                + " (21,20,NULL,60,@today,DATEADD(day,1,@today),400000,1,3,1,1,1,NULL),"
                + " (22,21,903,60,@today,DATEADD(day,1,@today),400000,0,2,1,1,0,2);");
        OfflineOperationsDAO staffDesk = desk(name, LocalTime.NOON);
        execute(c,"INSERT Payment VALUES(20,400000,0,'paid'); UPDATE BookingDetail SET StayStartedAt=SYSUTCDATETIME() WHERE BookingID=21");
        Map<String, String[]> checkIn = new java.util.HashMap<>();
        checkIn.put("room-20", new String[]{"901"});
        checkIn.put("room-21", new String[]{"902"});
        checkIn.put("documentType", new String[]{"cccd"});
        checkIn.put("party-20-adults", new String[]{"1"});
        checkIn.put("party-21-adults", new String[]{"0"});
        checkIn.put("party-21-children", new String[]{"1"});
        checkIn.put("party-21-infants", new String[]{"0"});
        rejected(() -> staffDesk.checkIn(20, STAFF, key(), true, checkIn), "người lớn đi cùng");
        checkIn.put("party-21-children", new String[]{"0"});
        checkIn.put("partialSelection", new String[]{"yes"});
        checkIn.put("receive", new String[]{"20"});
        staffDesk.checkIn(20, STAFF, key(), true, checkIn);
        expect(value(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=20 AND StayStartedAt IS NULL")==1,
                "Phòng chưa chọn vẫn chờ nhận");
        checkIn.put("receive",new String[]{"21"});
        checkIn.put("party-21-adults",new String[]{"1"});
        staffDesk.checkIn(20, STAFF, key(), true, checkIn);
        expect(value(c, "SELECT ActualGuestCount FROM Booking WHERE BookingID=20") == 2
                && value(c, "SELECT COUNT(*) FROM BookingDetail WHERE BookingDetailID=21"
                + " AND ActualAdults=1 AND ActualChildren=0 AND ActualInfants=0 AND ActualGuestCount=1") == 1,
                "Nhận tiếp phòng thứ hai giữ nguyên phòng thứ nhất");

        Map<String, String[]> arriving = new java.util.HashMap<>();
        arriving.put("party-21-adults", new String[]{"1"});
        arriving.put("party-21-children", new String[]{"2"});
        arriving.put("party-21-infants", new String[]{"0"});
        rejected(() -> staffDesk.updateArrivedGuests(20, STAFF, key(), true, arriving), "vượt số đã đặt");
        arriving.put("party-21-children", new String[]{"1"});
        staffDesk.updateArrivedGuests(20, STAFF, key(), true, arriving);
        expect(value(c, "SELECT ActualGuestCount FROM Booking WHERE BookingID=20") == 3,
                "Adult and child arrive later in the second room");
        arriving.put("party-21-infants", new String[]{"1"});
        String infantArrival = key();
        staffDesk.updateArrivedGuests(20, STAFF, infantArrival, true, arriving);
        staffDesk.updateArrivedGuests(20, STAFF, infantArrival, true, arriving);
        expect(value(c, "SELECT ActualGuestCount FROM Booking WHERE BookingID=20") == 4
                && value(c, "SELECT ActualInfants FROM BookingDetail WHERE BookingDetailID=21") == 1
                && value(c, "SELECT COUNT(*) FROM OfflineBookingEvent WHERE BookingID=20 AND Action='update_arrived_guests'") == 2,
                "Infant is counted separately and replay is harmless");
        expect(value(c, "SELECT COUNT(*) FROM BookingDetail WHERE BookingDetailID=22 AND ActualAdults IS NULL AND ActualGuestCount=2") == 1,
                "Migration preserves old unclassified totals");
        expect(OnlineStayArrivals.load(c, 21, 2).roomViews().get(22).get("displayParty") == null,
                "A historical total for multiple groups still requires verification");
        staffDesk.updateArrivedGuests(21, STAFF, key(), true,
                Map.of("party-22-adults", new String[]{"1"}, "party-22-children", new String[]{"1"}));
        expect(value(c, "SELECT COUNT(*) FROM BookingDetail WHERE BookingDetailID=22 AND ActualAdults=1"
                + " AND ActualChildren=1 AND ActualInfants=0 AND ActualGuestCount=2") == 1,
                "Staff can classify old totals without resetting them");
        execute(c, "UPDATE BookingDetail SET GuestCount=1,BookedChildren=0,ActualGuestCount=1,"
                + " ActualAdults=NULL,ActualChildren=NULL,ActualInfants=NULL WHERE BookingDetailID=22;"
                + "UPDATE Booking SET ActualGuestCount=1 WHERE BookingID=21");
        String handover = key();
        OfflineOperationsDAO later = desk(name, LocalTime.of(23,59,59));
        later.returnRooms(20,STAFF,handover,new String[]{"20"},true,false,null,null);
        later.returnRooms(20,STAFF,handover,new String[]{"20"},true,false,null,null);
        expect(value(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=20 AND StayEndedAt IS NOT NULL")==1
                && value(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=20 AND Status='checked_in'")==1,
                "Trả một phòng hai lần không kết thúc cả đoàn");
        OnlineStayArrivals oneAdult = OnlineStayArrivals.load(c, 21, 1);
        OnlineArrivalParty displayed = (OnlineArrivalParty) oneAdult.roomViews().get(22).get("displayParty");
        expect(displayed.getAdults() == 1 && oneAdult.canUpdate()
                && value(c, "SELECT COUNT(*) FROM BookingDetail WHERE BookingDetailID=22 AND ActualAdults IS NULL") == 1,
                "A fully arrived one-adult legacy room is displayed without another confirmation or a database write");
    }

    private static void laterAdults(Connection c, String name) throws Exception {
        execute(c, "UPDATE RoomType SET Capacity=6,MaxTotalGuests=7 WHERE RoomTypeID=60;"
                + "UPDATE Booking SET ActualGuestCount=4,Adults=6,TotalPrice=7000000 WHERE BookingID=21;"
                + "UPDATE BookingDetail SET StayStartedAt=DATEADD(day,-2,SYSUTCDATETIME()),"
                + "CheckInDate='" + TODAY.minusDays(2) + "',CheckOutDate='" + TODAY.plusDays(5) + "',"
                + "PricePerNight=1000000,BookedAdults=6,GuestCount=6,ActualAdults=4,ActualChildren=0,"
                + "ActualInfants=0,ActualGuestCount=4 WHERE BookingDetailID=22");
        OfflineOperationsDAO staff = desk(name, LocalTime.NOON);
        Map<String,String[]> form = new java.util.HashMap<>();
        form.put("party-22-adults", new String[]{"6"});
        execute(c, "UPDATE BookingDetail SET StayStartedAt=SYSUTCDATETIME() WHERE BookingDetailID=22");
        expect(!OnlineStayArrivals.load(c, 21, 4).roomViews().get(22).containsKey("adultRate"),
                "No fees on the check-in date");
        execute(c, "UPDATE BookingDetail SET StayStartedAt=DATEADD(day,-2,SYSUTCDATETIME()),"
                + " PricePerNight=1100000,ChildSurchargePerNight=100000 WHERE BookingDetailID=22");
        expect(((BigDecimal) OnlineStayArrivals.load(c, 21, 4).roomViews().get(22).get("adultRate")).intValueExact() == 200000,
                "Exclude child fees from the booked price");
        execute(c, "UPDATE BookingDetail SET PricePerNight=1000000,ChildSurchargePerNight=0 WHERE BookingDetailID=22");
        form.put("adult-nights-22", new String[]{"6"});
        rejected(() -> staff.updateArrivedGuests(21, STAFF, key(), true, form), "đêm");
        form.put("adult-nights-22", new String[]{"4"});
        String request = key();
        staff.updateArrivedGuests(21, STAFF, request, true, form);
        staff.updateArrivedGuests(21, STAFF, request, true, form);
        staff.updateArrivedGuests(21, STAFF, key(), true, form);
        expect(value(c, "SELECT COUNT(*) FROM StayCharge WHERE BookingDetailID=22 AND Amount=1600000"
                + " AND Quantity=8 AND UnitPrice=200000") == 1
                && value(c, "SELECT TotalPrice FROM Booking WHERE BookingID=21") == 8600000,
                "Only two later adults pay four nights once");
    }

    private static void roomOperations(Connection c, String name) throws Exception {
        RoomDAO rooms = new RoomDAO() {
            @Override
            public Connection getConnection() throws java.sql.SQLException {
                return connection(name);
            }
        };
        expect(rooms.listFloorPlans().size() == 6, "Exactly the six hotel floors can allocate rooms");
        // Use a dedicated hạng phòng so maintenance checks do not depend on the preceding test fixtures.
        execute(c, "INSERT RoomType(RoomTypeID,Name) VALUES(77,N'Standard'),(78,N'Deluxe');"
                + "INSERT Room(RoomNumber,RoomTypeID,Status,FloorNumber) VALUES(605,77,'available',6);");
        RoomDAO.FloorPlan six = rooms.listFloorPlans().get(6);
        expect(six.getMaxRooms() == 10, "Migration corrects the seed");
        execute(c, "UPDATE RoomFloor SET MaxRooms=2 WHERE FloorNumber=6");
        expect(rooms.listFloorPlans().get(6).getAvailableNumbers().size() == 1, "Use database floor capacity");
        rejected(() -> rooms.create(Map.of(6, List.of(77)), Map.of(6, six.getVersion())), "floor-changed");
        execute(c, "UPDATE RoomFloor SET MaxRooms=10 WHERE FloorNumber=6");
        int nextSix = six.getAvailableNumbers().get(0);
        int nextOne = rooms.listFloorPlans().get(1).getAvailableNumbers().get(0);
        Map<Integer, List<Integer>> input = new java.util.LinkedHashMap<>();
        input.put(1, List.of(78));
        input.put(6, List.of(77));
        rejected(() -> rooms.create(input, Map.of(1, rooms.listFloorPlans().get(1).getVersion(),
                6, six.getVersion() + 1)), "floor-changed");
        expect(value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=" + nextOne) == 0,
                "A stale floor rolls back every other floor in the submission");
        List<Integer> created = rooms.create(input, Map.of(1, rooms.listFloorPlans().get(1).getVersion(),
                6, six.getVersion()));
        expect(created.equals(List.of(nextOne, nextSix)), "Each floor issues the smallest free number");
        expect(value(c, "SELECT RoomTypeID FROM Room WHERE RoomNumber=" + nextOne) == 78,
                "Mixed room types are stored alongside their allocated numbers");
        expect(rooms.delete(nextOne) == 1, "A room with no history can be hard deleted");
        expect(rooms.create(Map.of(1, List.of(78)), Map.of(1, rooms.listFloorPlans().get(1).getVersion()))
                .equals(List.of(nextOne)), "The next allocation reuses a freed number");

        LocalDate start = TODAY.plusDays(30);
        LocalDate reopen = start.plusDays(3);
        execute(c, "INSERT Booking(BookingID,Status) VALUES(77,'confirmed'),(78,'completed');"
                + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,RoomTypeID,CheckInDate,CheckOutDate,"
                + "IsProvisionalRoom,PricePerNight,BookedRoomTypeName,AssignedRoomNumber) "
                + "VALUES(77,77,605,77,'" + start + "','" + reopen + "',1,400000,N'Standard',NULL),"
                + "(78,78,605,77,'" + TODAY.minusDays(5) + "','" + TODAY.minusDays(4) + "',0,350000,N'Standard',605);");
        rejected(() -> rooms.scheduleMaintenance(605, start, TODAY.plusYears(1).plusDays(1), "Test"), "maintenance-input");
        rooms.scheduleMaintenance(605, start.minusDays(1), start, "Test");
        int editId = rooms.listMaintenance(605).get(0).getId();
        rooms.scheduleMaintenance(605, reopen, reopen.plusDays(1), "Next");
        rejected(() -> rooms.updateMaintenance(605, editId, reopen.plusDays(1), "Overlap"), "maintenance-unavailable");
        expect(rooms.closeMaintenance(605, rooms.listMaintenance(605).get(1).getId(), false), "Cancel next period");
        rooms.updateMaintenance(605, editId, reopen, "Sửa điều hòa");
        expect(rooms.listMaintenance(605).get(0).getId() == editId
                && "Sửa điều hòa".equals(rooms.listMaintenance(605).get(0).getReason()), "BT13 edits in place");
        expect(value(c, "SELECT RoomNumber FROM BookingDetail WHERE BookingDetailID=77") == nextSix,
                "An overlapping provisional hold moves to a room of the same type");
        expect(RoomTypeInventory.load(c, 77, start, null).available(start, reopen) == 0,
                "Repair blocks availability only for the selected nights");
        rejected(() -> rooms.setOperating(605, false), "maintenance-open");
        int period = rooms.listMaintenance(605).get(0).getId();
        expect(!rooms.closeMaintenance(605, period, true)
                && value(c, "SELECT NeedsCleaning FROM Room WHERE RoomNumber=605") == 0,
                "BT12 rejected early completion leaves the room clean");
        expect(rooms.closeMaintenance(605, period, false)
                && value(c, "SELECT NeedsCleaning FROM Room WHERE RoomNumber=605") == 0,
                "BT11 cancelling future maintenance leaves the room clean");
        rejected(() -> rooms.updateMaintenance(605, editId, reopen, "Closed"), "maintenance-changed");
        rooms.scheduleMaintenance(605, TODAY, TODAY.plusDays(2), "Kiểm tra cửa");
        period = rooms.listMaintenance(605).get(0).getId();
        rooms.updateMaintenance(605, period, TODAY.plusYears(1), "BT03");
        expect(rooms.listMaintenance(605).get(0).getReopen().equals(TODAY.plusYears(1)), "Inclusive limit");
        expect(!rooms.closeMaintenance(605, period, false), "Current maintenance cannot be cancelled");
        // Force the second write to fail in the disposable database and verify both writes roll back.
        execute(c, "ALTER TABLE Room ADD CONSTRAINT TestClean605 CHECK (RoomNumber<>605 OR NeedsCleaning=0)");
        try {
            rooms.closeMaintenance(605, period, true);
            throw new AssertionError("Expected the cleaning update to fail");
        } catch (java.sql.SQLException ex) {
            expect(ex.getErrorCode() == 547 && value(c, "SELECT COUNT(*) FROM RoomMaintenance WHERE MaintenanceID="
                    + period + " AND EndedAt IS NULL") == 1, "BT12 cleaning failure rolls back EndedAt");
        } finally {
            execute(c, "ALTER TABLE Room DROP CONSTRAINT TestClean605");
        }
        expect(rooms.closeMaintenance(605, period, true)
                && value(c, "SELECT NeedsCleaning FROM Room WHERE RoomNumber=605") == 1
                && value(c, "SELECT COUNT(*) FROM RoomMaintenance WHERE MaintenanceID=" + period + " AND EndedAt IS NOT NULL") == 1,
                "BT12 early completion marks the room for cleaning");
        expect(value(c, "SELECT RoomNumber FROM BookingDetail WHERE BookingDetailID=77") == nextSix,
                "Closing maintenance keeps the relocated provisional booking in place");
        execute(c, "UPDATE Room SET NeedsCleaning=0 WHERE RoomNumber=605");
        expect(!rooms.closeMaintenance(605, period, true)
                && value(c, "SELECT NeedsCleaning FROM Room WHERE RoomNumber=605") == 0,
                "BT12 duplicate request does not mark a cleaned room dirty again");
        execute(c, "UPDATE BookingDetail SET RoomTypeID=NULL,BookedRoomTypeName=NULL,AssignedRoomNumber=NULL "
                + "WHERE BookingDetailID=78");
        execute(c, Files.readString(Path.of("src/main/resources/db/room_lifecycle.sql")));
        expect(rooms.updateType(605, 78) == 1, "Completed orders do not block reclassification");
        var historical = new BookingDAO().getBookingDetails(c, 78).get(0);
        expect("Standard".equals(historical.getRoomTypeName()) && historical.getRoomNumber() == 605
                && historical.getPricePerNight().intValueExact() == 350000,
                "Completed booking keeps the assigned number, booked type and price");
        RoomDAO.AdminRoom protectedRoom = rooms.findAdminRooms(null, 605, null, null).get(0);
        expect(!protectedRoom.isCanDelete() && protectedRoom.getBookingCount() == 1
                && protectedRoom.getMaintenanceCount() == 3, "History includes cancelled and ended maintenance");
        execute(c, "UPDATE BookingDetail SET IsProvisionalRoom=0,AssignedRoomNumber=RoomNumber WHERE BookingDetailID=77;");
        try {
            rooms.updateType(nextSix, 78);
            throw new AssertionError("A fixed future reservation must block reclassification");
        } catch (RoomDAO.InventoryConflict expected) {
            expect(expected.getBookingIds().equals(List.of(77)) && start.equals(expected.getFrom()), "The conflict points to the affected reservation");
        }
        try {
            rooms.delete(605);
            throw new AssertionError("History must prevent hard deletion");
        } catch (RoomDAO.RoomHistoryConflict expected) {
            // The room stays available for historical records.
        }

        execute(c, "UPDATE Room SET FloorNumber=2 WHERE RoomNumber BETWEEN 201 AND 210;");
        RoomDAO.FloorPlan two = rooms.listFloorPlans().get(2);
        rooms.create(Map.of(2, java.util.Collections.nCopies(two.getAvailableNumbers().size(), 78)),
                Map.of(2, two.getVersion()));
        RoomDAO.FloorPlan full = rooms.listFloorPlans().get(2);
        expect(full.getRegistered() == 10 && full.getAvailableNumbers().isEmpty(), "Ten physical rooms fill the floor");
        int last = 210;
        expect(rooms.setOperating(last, false) == 1, "A room without obligations can be retired");
        RoomDAO.FloorPlan retired = rooms.listFloorPlans().get(2);
        expect(retired.getRegistered() == 10 && retired.getRetired() == 1, "Retired rooms still consume physical capacity");
        rejected(() -> rooms.create(Map.of(2, List.of(78)), Map.of(2, retired.getVersion())), "floor-full");
        execute(c, "UPDATE RoomType SET IsActive=0 WHERE RoomTypeID=78");
        RoomDAO.RoomChange reopened = rooms.changeOperating(last, true);
        expect(reopened.count == 1 && reopened.roomTypeInactive
                && value(c, "SELECT COUNT(*) FROM Room WHERE RoomNumber=210 AND NeedsCleaning=1 AND Status='available'") == 1,
                "V07 marks reopened rooms dirty and reports hidden type");

        execute(c, "UPDATE BookingDetail SET RoomNumber=NULL,AssignedRoomNumber=210 WHERE BookingDetailID=78");
        expect(!rooms.findAdminRooms(null, 210, null, null).get(0).isCanDelete(), "Snapshot blocks delete button");
        try {
            rooms.delete(210);
            throw new AssertionError("Snapshot must prevent deletion");
        } catch (RoomDAO.RoomHistoryConflict expected) {
            // Only AssignedRoomNumber still points at this room.
        }

        execute(c, "UPDATE BookingDetail SET IsProvisionalRoom=1,AssignedRoomNumber=NULL WHERE BookingDetailID=77");
        rooms.scheduleMaintenance(nextSix, start.minusDays(1), start, "Original");
        int blocked = rooms.listMaintenance(nextSix).get(0).getId();
        try {
            rooms.updateMaintenance(nextSix, blocked, reopen, "Fail");
            throw new AssertionError("No second room for hold");
        } catch (RoomDAO.InventoryConflict expected) {
            expect(expected.getBookingIds().equals(List.of(77)), "K07 reports booking IDs");
            expect(rooms.listMaintenance(nextSix).get(0).getReopen().equals(start), "BT13 rolls back extension");
        }
        execute(c, "UPDATE Booking SET Status='checked_in' WHERE BookingID=77;"
                + "UPDATE BookingDetail SET BookedAdults=2,BookedChildren=0,BookedInfants=0,IsProvisionalRoom=0,"
                + "CheckInDate='" + TODAY.minusDays(1) + "',CheckOutDate='" + TODAY + "' WHERE BookingDetailID=77");
        RoomTypeDAO types = new RoomTypeDAO() {
            @Override public Connection getConnection() throws java.sql.SQLException { return connection(name); }
        };
        expect(types.getAdminRoomType(77).getActiveBookingCount() == 1, "H19 agrees with the admin list");
        model.RoomType proposed = new model.RoomType(77, "Standard", "Test", BigDecimal.valueOf(100000), 1, 1);
        proposed.setMaxTotalGuests(1);
        try {
            types.saveRoomType(proposed);
            throw new AssertionError("H19 must check occupied rooms on departure day");
        } catch (RoomTypeDAO.CapacityConflict expected) {
            expect(expected.getBookingIds().equals(List.of(77)), "H19 lists checked-in booking");
        }

        execute(c, "INSERT RoomType(RoomTypeID,Name,Picture) VALUES(79,N'Photo',N'roomType/room-type-1.jpg')");
        model.RoomType photo = types.getAdminRoomType(79);
        expect(types.setActive(79, true) == RoomTypeDAO.SaleResult.NO_ROOMS, "No operating room to sell");
        photo.setPicture("roomType/room-type-2.jpg");
        List<String> replaced = new java.util.ArrayList<>();
        expect(types.saveRoomType(photo, replaced::add) == RoomTypeDAO.SaveResult.SAVED
                && replaced.equals(List.of("roomType/room-type-1.jpg"))
                && !types.pictureInUse(replaced.get(0)), "H15 returns the replaced picture");
        expect(types.deleteRoomType(79, replaced::add) == RoomTypeDAO.DeleteResult.DELETED
                && replaced.get(1).equals(photo.getPicture()) && !types.pictureInUse(photo.getPicture()),
                "H15 delete returns the last picture");
    }

    private static void createSchema(Connection c) throws Exception {
        execute(c, "CREATE TABLE [User](UserID int PRIMARY KEY, Role varchar(20), AccountStatus varchar(20));"
                + "CREATE TABLE Booking(BookingID int PRIMARY KEY, Status varchar(20), TotalPrice decimal(18,2),"
                + "OfflineDepositPercent int, OfflinePromotionCode varchar(50), CreatedByUserID int, HoldExpiresAt datetime2,"
                + "OnlineDepositPolicy bit, BookingDate datetime2 DEFAULT SYSDATETIME(), ActualCheckOutAt datetime2,"
                + "StayExtensionExpiresAt datetime2, StayExtensionFrom date, StayExtensionTo date);"
                + "CREATE TABLE RoomType(RoomTypeID int PRIMARY KEY,Name nvarchar(50),IsActive bit DEFAULT 1,"
                + "Description nvarchar(250),Picture nvarchar(250),PricePerNight decimal(18,2) DEFAULT 100000,"
                + "Beds int DEFAULT 1,Capacity int DEFAULT 2,MaxChildren int DEFAULT 0,MaxInfants int DEFAULT 0,"
                + "MaxTotalGuests int DEFAULT 2,ChildSurchargePerNight decimal(18,2) DEFAULT 0);"
                + "CREATE TABLE RoomFloor(FloorNumber int PRIMARY KEY, MaxRooms int NOT NULL);"
                + "INSERT RoomFloor VALUES(6,1),(7,0);"
                + "CREATE TABLE Room(RoomNumber int PRIMARY KEY, RoomTypeID int, Status varchar(20), NeedsCleaning bit DEFAULT 0,"
                + "FloorNumber int NULL REFERENCES RoomFloor(FloorNumber));"
                + "CREATE TABLE RoomServiceEvent(RoomNumber int,ActorUserID int,CreatedAt datetime2 DEFAULT SYSUTCDATETIME());"
                + "CREATE TABLE BookingDetail(BookingDetailID int PRIMARY KEY, BookingID int, RoomNumber int, RoomTypeID int,"
                + "CheckInDate date, CheckOutDate date, PricePerNight decimal(18,2), IsProvisionalRoom bit);"
                + "CREATE TABLE BookingEquipment(BookingDetailID int,EquipmentID int,EquipmentName nvarchar(150),"
                + "Quantity int,DailyRentalPrice decimal(18,2),RentalStartDate date,RentalEndDate date);"
                + "CREATE TABLE Payment(BookingID int, Amount decimal(18,2), RefundedAmount decimal(18,2), PaymentStatus varchar(20));"
                + "CREATE TABLE CounterQrCheckout(BookingID int, Active bit, State varchar(20));"
                + "CREATE TABLE StayCharge(ChargeID int IDENTITY,BookingID int,BookingDetailID int,Kind varchar(20),"
                + "Status varchar(20),Title nvarchar(250),Quantity int,UnitPrice decimal(18,2),Amount decimal(18,2),"
                + "CreatedBy int,RequestKey uniqueidentifier,ExtensionTo date,OriginalChargeID int,StockReleased bit);"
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
                + "INSERT RoomType(RoomTypeID) VALUES(1),(2),(3),(4);"
                + "INSERT Room(RoomNumber,RoomTypeID,Status) VALUES"
                + "(101,1,'available'),(102,2,'available'),(201,3,'available'),(202,3,'available'),"
                + "(301,4,'available'),(302,4,'available');"
                + "DECLARE @today date='" + TODAY + "';"
                + "INSERT BookingDetail(BookingDetailID,BookingID,RoomNumber,RoomTypeID,CheckInDate,CheckOutDate,PricePerNight,IsProvisionalRoom) VALUES(1,1,101,1,DATEADD(day,-1,@today),@today,400000,0),"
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
            try (Statement s = c.createStatement()) {
                boolean resultSet = s.execute(sql);
                while (resultSet || s.getUpdateCount() != -1) {
                    resultSet = s.getMoreResults();
                }
            }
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
