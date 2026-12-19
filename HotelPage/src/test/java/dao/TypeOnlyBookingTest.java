package dao;

import db.DBContext;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import model.BookingContact;
import model.OnlineBookingDraft;
import model.RoomType;
import util.ReportPeriod;

/** Run with -ea and DB_URL pointing to a fresh, empty LuxeTypeTest_* schema only. */
public class TypeOnlyBookingTest {
    private static final LocalDate DAY = ReportPeriod.today();
    private static final RoomDAO ROOMS = new RoomDAO();

    private static int number(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            if (!r.next()) throw new AssertionError(sql);
            return r.getInt(1);
        }
    }

    private static int book(int customer, int quantity) throws Exception {
        RoomType type = new RoomTypeDAO().getActiveRoomTypeById(1);
        var party = new OnlineBookingDraft.RoomParty(2, 0, 0);
        var line = new OnlineBookingDraft.RoomLine(type, Collections.nCopies(quantity, party));
        var draft = new OnlineBookingDraft(DAY, DAY.plusDays(2), List.of(line));
        draft.saveContact(Map.of(), new BookingContact("Test Customer", "0900000000", "test@example.org"));
        return new BookingDAO().confirmOnlineSelection(customer, draft, 100, null, draft.getTotal());
    }

    private static int available() throws SQLException {
        return ROOMS.countAvailableRoomsByType(DAY, DAY.plusDays(2), 1);
    }

    private static void receive(Connection c, int booking, int detail, int room) throws SQLException {
        String id = Integer.toString(detail);
        Map<String,String[]> form = Map.of("partialSelection", new String[]{"1"}, "receive", new String[]{id},
                "room-" + id, new String[]{Integer.toString(room)}, "party-" + id + "-adults", new String[]{"2"});
        OnlineCheckInDAO.lockRoomTypes(c, booking);
        OnlineCheckInDAO.assignRooms(c, booking, form, null).save(c, booking);
    }

    public static void main(String[] args) throws Exception {
        if (!TypeOnlyBookingTest.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        try (Connection c = new DBContext().getConnection(); Statement s = c.createStatement()) {
            String catalog = c.getCatalog();
            if (!catalog.matches("LuxeTypeTest_[a-zA-Z0-9]+") || !catalog.equals(System.getProperty("testCatalog"))
                    || number(c, "SELECT COUNT(*) FROM RoomType") != 0 || number(c,"SELECT COUNT(*) FROM Customer") != 0)
                throw new IllegalStateException("Fresh test database required");
            s.execute("INSERT Customer(FirstName) VALUES ('A'),('B'),('C'),('D'); INSERT Wallet(CustomerID,Balance) VALUES(1,5000000)");
            s.execute("INSERT RoomType(Name,PricePerNight,Beds,Capacity,IsActive,MaxChildren,MaxInfants,ChildSurchargePerNight,MaxTotalGuests,IncludedAdults)"
                    + " VALUES ('Executive',500000,1,2,1,0,0,0,2,2),('Suite',600000,1,2,1,0,0,0,2,2)");
            s.execute("INSERT RoomFloor(FloorNumber,MaxRooms,IsActive) VALUES (1,10,1); "
                    + "INSERT Room(RoomNumber,RoomTypeID,Status,FloorNumber,NeedsCleaning) VALUES(101,1,'available',1,0),(102,1,'available',1,0),(103,1,'available',1,0),(104,2,'available',1,0)");
            assert available() == 3;
            int id = book(1, 2);
            String own = " FROM BookingDetail WHERE BookingID=" + id;
            assert number(c, "SELECT COUNT(*)" + own + " AND RoomTypeID=1 AND RoomNumber IS NULL AND AssignedRoomNumber IS NULL AND IsProvisionalRoom=0") == 2;
            assert available() == 1;
            assert ROOMS.countAvailableRoomsByType(DAY.plusDays(2),DAY.plusDays(3),1) == 3;
            assert ROOMS.relatedBookings(101,null).isEmpty();
            assert ROOMS.findAvailableTypes(DAY,DAY.plusDays(2),1,1,model.RoomPriceBand.ALL,"").get(0).getAvailable() == 1;
            assert !ROOMS.findCalendarAvailability(DAY,DAY.plusDays(4),1,1,model.RoomPriceBand.ALL,2).containsKey(DAY.toString());
            assert ROOMS.findCalendarAvailability(DAY,DAY.plusDays(4),1,1,model.RoomPriceBand.ALL,1).containsKey(DAY.toString());
            assert ROOMS.previewRemoval(101).get("remaining").equals(2);
            assert !RoomTypeInventory.load(c,1,DAY,null).canKeepHoldsWithBlockedRooms(List.of(101,102),DAY,DAY.plusDays(1));
            int payment = number(c,"SELECT PaymentID FROM Payment WHERE BookingID=" + id);
            c.setAutoCommit(false);
            WalletBookingPaymentDAO.settle(c,payment);
            c.commit();
            c.setAutoCommit(true);
            assert number(c, "SELECT COUNT(*) FROM Booking WHERE Status='confirmed' AND BookingID=" + id) == 1;
            assert number(c, "SELECT COUNT(RoomNumber)" + own) == 0 && available() == 1;
            assert ROOMS.setOperating(103,false) == 1;
            assert available() == 0;
            try { ROOMS.delete(102); throw new AssertionError("delete"); } catch (RoomDAO.InventoryConflict expected) { }
            try { ROOMS.updateType(101,2); throw new AssertionError("change type"); } catch (RoomDAO.InventoryConflict expected) { }
            try { ROOMS.setOperating(101,false); throw new AssertionError("retire"); } catch (RoomDAO.InventoryConflict expected) { }
            assert ROOMS.reopenRoom(103,false).count == 1;
            assert available() == 1;
            System.out.println("PASS booking, wallet, dates, history, inventory reduction");
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CyclicBarrier start = new CyclicBarrier(2);
            try {
                List<Future<Integer>> results = new ArrayList<>();
                for (int customer : List.of(2,3)) results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try { return book(customer,1); }
                    catch (BookingDAO.SelectionConflict e) { if (!"stock".equals(e.getReason())) throw e; return 0; }
                }));
                int a = results.get(0).get(30,TimeUnit.SECONDS), b = results.get(1).get(30,TimeUnit.SECONDS);
                assert (a == 0) != (b == 0) && available() == 0;
                s.execute("UPDATE Booking SET HoldExpiresAt=DATEADD(MINUTE,-1,SYSUTCDATETIME()) WHERE BookingID=" + (a+b));
                assert available() == 1;
            } finally { pool.shutdownNow(); }
            int cancel = book(4,1);
            assert available() == 0;
            s.execute("UPDATE Booking SET Status='cancelled' WHERE BookingID=" + cancel);
            assert available() == 1;
            System.out.println("PASS final room race, expiration, cancellation");
            int first = number(c,"SELECT MIN(BookingDetailID)" + own);
            int second = number(c,"SELECT MAX(BookingDetailID)" + own);
            s.execute("UPDATE Room SET NeedsCleaning=1 WHERE RoomNumber=101");
            c.setAutoCommit(false);
            try { receive(c,id,first,101); throw new AssertionError("dirty room"); }
            catch (IllegalArgumentException expected) { c.rollback(); }
            try { receive(c,id,first,104); throw new AssertionError("wrong type"); }
            catch (IllegalArgumentException expected) { c.rollback(); }
            assert new RoomTypeDAO().setActive(1,false) == RoomTypeDAO.SaleResult.UPDATED;
            assert available() == 0;
            receive(c,id,first,102);
            s.execute("UPDATE Booking SET Status='checked_in',ActualCheckInAt=SYSUTCDATETIME() WHERE BookingID=" + id);
            c.commit();
            assert new RoomTypeDAO().setActive(1,true) == RoomTypeDAO.SaleResult.UPDATED;
            assert number(c,"SELECT COUNT(*)" + own + " AND RoomNumber=102 AND AssignedRoomNumber=102 AND StayStartedAt IS NOT NULL") == 1;
            assert number(c,"SELECT COUNT(*)" + own + " AND RoomNumber IS NULL") == 1 && available() == 1;
            try { receive(c,id,second,102); throw new AssertionError("occupied room"); }
            catch (IllegalArgumentException expected) { c.rollback(); }
            receive(c,id,second,103);
            c.commit();
            assert available() == 1 && number(c,"SELECT COUNT(DISTINCT RoomNumber)" + own) == 2;
            assert ROOMS.relatedBookings(102,null).size() == 1;
            s.execute("UPDATE BookingDetail SET StayEndedAt=SYSUTCDATETIME() WHERE BookingDetailID=" + first);
            c.commit();
            assert available() == 2;
            assert ROOMS.relatedBookings(102,null).size() == 1;
            System.out.println("PASS search, calendar, extension, stop sale, partial departure");
            System.out.println("PASS partial check-in, dirty/occupied/wrong-type rejection, no double subtraction");
        }
    }
}
