package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import util.HotelStayHours;
import util.LateCheckoutPolicy;
import util.RoomOccupancySql;

/** Kỳ lưu trú dùng khoảng [ngày nhận, ngày trả). */
final class RoomTypeInventory {
    private final Map<Integer, List<Stay>> rooms = new LinkedHashMap<>();
    private final List<Stay> unassigned = new ArrayList<>();
    private final Map<Integer, List<Stay>> maintenance = new LinkedHashMap<>();

    static RoomTypeInventory load(Connection conn, int typeId, LocalDate from, Integer removedRoom)
            throws SQLException {
        return load(conn, typeId, from, removedRoom, Set.of());
    }

    static RoomTypeInventory loadForLateCheckout(Connection conn, int typeId, LocalDate arrival, Set<Integer> blockedRooms)
            throws SQLException {
        return load(conn, typeId, arrival, null, blockedRooms);
    }

    private static RoomTypeInventory load(Connection conn, int typeId, LocalDate from, Integer removedRoom,
            Set<Integer> blockedRooms) throws SQLException {
        RoomTypeInventory inventory = new RoomTypeInventory();
        String sql = "SELECT RoomNumber FROM Room WHERE RoomTypeID=? AND Status='available' ORDER BY RoomNumber";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    int room = rows.getInt(1);
                    if (!Integer.valueOf(room).equals(removedRoom)) {
                        inventory.rooms.put(room, new ArrayList<>());
                    }
                }
            }
        }
        inventory.loadMaintenance(conn, typeId, from);
        Map<Integer, List<Stay>> lateBlocks = approvedLateCheckoutBlocks(conn, typeId, from);
        lateBlocks.forEach((room, blocks) -> {
            List<Stay> schedule = inventory.rooms.get(room);
            if (schedule != null) {
                schedule.addAll(blocks);
            }
        });
        String end = RoomOccupancySql.endDate("b", "d");
        sql = "SELECT d.BookingDetailID,d.RoomNumber,d.CheckInDate," + end + " AS EndDate,"
                + "CASE WHEN d.IsProvisionalRoom=1 AND b.Status IN ('pending','confirmed') THEN 1 ELSE 0 END,"
                + "b.BookingID FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber WHERE COALESCE(d.RoomTypeID,r.RoomTypeID)=? "
                + "AND " + RoomOccupancySql.active("b") + " AND " + end + ">? "
                + "AND " + end + ">d.CheckInDate ORDER BY d.CheckInDate,d.BookingDetailID";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            ps.setObject(2, from);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    Integer room = rows.getObject(2, Integer.class);
                    LocalDate arrival = rows.getObject(3, LocalDate.class);
                    LocalDate departure = rows.getObject(4, LocalDate.class);
                    Stay stay = new Stay(arrival, departure, rows.getInt(1), null, rows.getInt(6));
                    boolean moving = room != null && rows.getBoolean(5)
                            && (room.equals(removedRoom)
                            || !isFree(inventory.maintenance.getOrDefault(room, List.of()), stay));
                    if (moving) {
                        stay = new Stay(arrival, departure, stay.id, room, stay.bookingId);
                    }
                    // A provisional assignment can use another room of the same type.
                    boolean flexibleArrival = room != null && rows.getBoolean(5)
                            && ((blockedRooms.contains(room) && !stay.from.isAfter(from) && stay.to.isAfter(from))
                            || !isFree(lateBlocks.getOrDefault(room, List.of()), stay));
                    if (room == null || moving || flexibleArrival) {
                        inventory.unassigned.add(stay);
                    } else if (inventory.rooms.containsKey(room)) {
                        inventory.rooms.get(room).add(stay);
                    }
                }
            }
        }
        return inventory;
    }

    private void loadMaintenance(Connection conn, int typeId, LocalDate from) throws SQLException {
        String sql = "SELECT m.RoomNumber,m.StartsOn,m.ReopensOn FROM RoomMaintenance m "
                + "JOIN Room r ON r.RoomNumber=m.RoomNumber WHERE r.RoomTypeID=? "
                + "AND m.CancelledAt IS NULL AND m.EndedAt IS NULL AND m.ReopensOn>? ORDER BY m.StartsOn";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            ps.setObject(2, from);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    int room = rows.getInt(1);
                    List<Stay> schedule = rooms.get(room);
                    if (schedule != null) {
                        Stay block = new Stay(rows.getObject(2, LocalDate.class), rows.getObject(3, LocalDate.class),
                                0, null);
                        maintenance.computeIfAbsent(room, number -> new ArrayList<>()).add(block);
                        schedule.add(block);
                    }
                }
            }
        }
    }

    static List<Integer> lateCheckoutConflicts(Connection conn, int typeId, int roomNumber,
            LocalDate from, LocalDate to) throws SQLException {
        return approvedLateCheckoutBlocks(conn, typeId, from).getOrDefault(roomNumber, List.of()).stream()
                .filter(block -> from.isBefore(block.to) && block.from.isBefore(to))
                .map(block -> block.bookingId).distinct().collect(java.util.stream.Collectors.toList());
    }

    List<Integer> affectedBookings(Stay conflict) {
        return connectedHolds(conflict.from, conflict.to).stream()
                .map(stay -> stay.bookingId).distinct().collect(java.util.stream.Collectors.toList());
    }

    private static Map<Integer, List<Stay>> approvedLateCheckoutBlocks(Connection conn, int typeId, LocalDate from)
            throws SQLException {
        Map<Integer, List<Stay>> blocks = new LinkedHashMap<>();
        if (!LateCheckoutSchedule.installed(conn)) {
            return blocks;
        }
        String sql = "SELECT d.RoomNumber,l.CheckoutDate,l.ApprovedTime,b.BookingID "
                + "FROM BookingLateCheckout l JOIN Booking b ON b.BookingID=l.BookingID AND b.Status='checked_in' "
                + "JOIN BookingDetail d ON d.BookingID=b.BookingID AND d.CheckOutDate=l.CheckoutDate AND d.StayEndedAt IS NULL AND d.StayStartedAt IS NOT NULL "
                + "JOIN Room r ON r.RoomNumber=d.RoomNumber "
                + "WHERE r.RoomTypeID=? AND d.IsProvisionalRoom=0 AND l.ApprovedTime IS NOT NULL";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    LocalDate checkout = rows.getObject(2, LocalDate.class);
                    LocalTime approved = rows.getObject(3, LocalTime.class);
                    LocalDateTime readyAt = checkout.atTime(approved).plusMinutes(LateCheckoutPolicy.cleaningMinutes());
                    LocalDate until = readyAt.toLocalDate();
                    if (readyAt.toLocalTime().isAfter(HotelStayHours.CHECK_IN)) {
                        until = until.plusDays(1);
                    }
                    if (checkout.isBefore(until) && from.isBefore(until)) {
                        blocks.computeIfAbsent(rows.getInt(1), room -> new ArrayList<>())
                                .add(new Stay(checkout, until, 0, null, rows.getInt(4)));
                    }
                }
            }
        }
        return blocks;
    }

    int available(LocalDate from, LocalDate to) {
        Stay stay = new Stay(from, to, 0, null);
        int high = (int) rooms.values().stream().filter(schedule -> isFree(schedule, stay)).count();
        int low = 0;
        while (low < high) {
            int quantity = low + (high - low + 1) / 2;
            if (reserve(from, to, quantity).size() == quantity) {
                low = quantity;
            } else {
                high = quantity - 1;
            }
        }
        return low;
    }

    List<Integer> reserve(LocalDate from, LocalDate to, int quantity) {
        Stay target = new Stay(from, to, 0, null);
        if (rooms.values().stream().filter(schedule -> isFree(schedule, target)).count() < quantity) {
            return List.of();
        }
        List<Stay> requested = new ArrayList<>();
        for (int i = 0; i < quantity; i++) {
            requested.add(new Stay(from, to, 0, null));
        }
        List<Stay> pending = connectedHolds(from, to);
        pending.addAll(requested);
        Map<Stay, Integer> plan = new LinkedHashMap<>();
        if (!assign(pending, plan)) {
            return List.of();
        }
        List<Integer> result = new ArrayList<>();
        for (Stay stay : requested) {
            result.add(plan.get(stay));
        }
        return result;
    }

    boolean canKeepHolds(LocalDate from, LocalDate to) {
        return assign(connectedHolds(from, to), new LinkedHashMap<>());
    }

    boolean canExtendRooms(List<Integer> roomNumbers, LocalDate from, LocalDate to) {
        Stay extension = new Stay(from, to, 0, null);
        for (int room : roomNumbers) {
            if (!isFree(maintenance.getOrDefault(room, List.of()), extension)) {
                return false;
            }
        }
        return canKeepHoldsWithBlockedRooms(roomNumbers, from, to);
    }

    boolean canKeepHoldsWithBlockedRooms(List<Integer> roomNumbers, LocalDate from, LocalDate to) {
        Stay extension = new Stay(from, to, 0, null);
        for (int room : roomNumbers) {
            List<Stay> schedule = rooms.get(room);
            if (schedule == null) {
                return false;
            }
            schedule.add(extension);
        }
        return canKeepHolds(from, to);
    }

    Stay moveHolds(Connection conn) throws SQLException {
        Map<Stay, Integer> plan = new LinkedHashMap<>();
        Set<Stay> included = new HashSet<>();
        for (Stay hold : unassigned) {
            if (included.contains(hold)) {
                continue;
            }
            List<Stay> group = connectedHolds(hold.from, hold.to);
            included.addAll(group);
            if (!assign(group, plan)) {
                return hold;
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE BookingDetail SET RoomNumber=? "
                + "WHERE BookingDetailID=? AND RoomNumber=? AND IsProvisionalRoom=1")) {
            for (Map.Entry<Stay, Integer> assignment : plan.entrySet()) {
                Stay stay = assignment.getKey();
                if (stay.sourceRoom != null) {
                    ps.setInt(1, assignment.getValue());
                    ps.setInt(2, stay.id);
                    ps.setInt(3, stay.sourceRoom);
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Provisional room changed while relocating it");
                    }
                }
            }
        }
        return null;
    }

    private List<Stay> connectedHolds(LocalDate from, LocalDate to) {
        List<Stay> remaining = new ArrayList<>(unassigned);
        List<Stay> connected = new ArrayList<>();
        boolean expanded;
        do {
            expanded = false;
            for (var iterator = remaining.iterator(); iterator.hasNext();) {
                Stay stay = iterator.next();
                if (stay.from.isBefore(to) && from.isBefore(stay.to)) {
                    connected.add(stay);
                    iterator.remove();
                    if (stay.from.isBefore(from)) {
                        from = stay.from;
                        expanded = true;
                    }
                    if (stay.to.isAfter(to)) {
                        to = stay.to;
                        expanded = true;
                    }
                }
            }
        } while (expanded);
        return connected;
    }

    private boolean assign(List<Stay> pending, Map<Stay, Integer> plan) {
        if (pending.isEmpty()) {
            return true;
        }
        int constrained = 0;
        List<Integer> options = null;
        for (int index = 0; index < pending.size(); index++) {
            Stay stay = pending.get(index);
            List<Integer> candidates = new ArrayList<>();
            Set<List<Stay>> equivalent = new HashSet<>();
            for (Map.Entry<Integer, List<Stay>> room : rooms.entrySet()) {
                List<Stay> schedule = room.getValue();
                if (isFree(schedule, stay) && equivalent.add(schedule)) {
                    candidates.add(room.getKey());
                }
            }
            if (candidates.isEmpty()) {
                return false;
            }
            if (options == null || candidates.size() < options.size()) {
                options = candidates;
                constrained = index;
            }
        }
        Stay stay = pending.remove(constrained);
        try {
            for (int room : options) {
                List<Stay> schedule = rooms.get(room);
                schedule.add(stay);
                plan.put(stay, room);
                boolean fits = assign(pending, plan);
                schedule.remove(schedule.size() - 1);
                if (fits) {
                    return true;
                }
                plan.remove(stay);
            }
            return false;
        } finally {
            pending.add(constrained, stay);
        }
    }

    private static boolean isFree(List<Stay> schedule, Stay stay) {
        return schedule.stream().noneMatch(other -> stay.from.isBefore(other.to) && other.from.isBefore(stay.to));
    }

    static final class Stay {
        final LocalDate from;
        final LocalDate to;
        private final int id;
        private final Integer sourceRoom;

        private final int bookingId;

        private Stay(LocalDate from, LocalDate to, int id, Integer sourceRoom) {
            this(from, to, id, sourceRoom, 0);
        }

        private Stay(LocalDate from, LocalDate to, int id, Integer sourceRoom, int bookingId) {
            this.bookingId = bookingId;
            this.from = from;
            this.to = to;
            this.id = id;
            this.sourceRoom = sourceRoom;
        }
    }
}
