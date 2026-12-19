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

    static RoomTypeInventory load(Connection conn, int typeId, LocalDate from, Integer removedRoom)
            throws SQLException {
        RoomTypeInventory inventory = new RoomTypeInventory();
        String usable=RoomOperationsDAO.availableWithoutIssues(conn,"r");
        Set<Integer> unavailableRooms=new HashSet<>();
        String sql = "SELECT r.RoomNumber,CASE WHEN r.NeedsCleaning=0"+usable+" THEN 1 ELSE 0 END AS Ready "
                +"FROM Room r WHERE r.RoomTypeID=? AND r.Status='available' ORDER BY r.RoomNumber";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    int room = rows.getInt(1);
                    if (!rows.getBoolean("Ready")) unavailableRooms.add(room);
                    else if (!Integer.valueOf(room).equals(removedRoom)) {
                        inventory.rooms.put(room, new ArrayList<>());
                    }
                }
            }
        }
        Map<Integer, List<Stay>> lateBlocks = checkoutBlocks(conn, typeId, from);
        lateBlocks.forEach((room, blocks) -> {
            List<Stay> schedule = inventory.rooms.get(room);
            if (schedule != null) {
                schedule.addAll(blocks);
            }
        });
        String end = RoomOccupancySql.endDate("b", "d");
        // Legacy provisional numbers never constrain a physical room.
        sql = "SELECT CASE WHEN d.IsProvisionalRoom=0 THEN d.RoomNumber END,d.CheckInDate,"
                + end + " AS EndDate,b.BookingID,CASE WHEN b.Status IN ('pending','confirmed') "
                + "OR (b.Status='checked_in' AND d.StayStartedAt IS NULL) THEN 1 ELSE 0 END AS FutureArrival "
                + "FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber WHERE COALESCE(d.RoomTypeID,r.RoomTypeID)=? "
                + "AND b.Status IN ('pending','confirmed','checked_in') AND d.StayEndedAt IS NULL AND d.MissedAt IS NULL "
                + "AND " + RoomOccupancySql.active("b") + " AND " + end + ">? "
                + "AND " + end + ">d.CheckInDate ORDER BY d.CheckInDate,d.BookingDetailID";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            ps.setObject(2, from);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    Integer room = rows.getObject(1, Integer.class);
                    Stay stay = new Stay(rows.getObject(2, LocalDate.class), rows.getObject(3, LocalDate.class), rows.getInt(4));
                    if (room == null || (rows.getBoolean("FutureArrival") && unavailableRooms.contains(room))) {
                        inventory.unassigned.add(stay);
                    } else if (inventory.rooms.containsKey(room)) {
                        inventory.rooms.get(room).add(stay);
                    }
                }
            }
        }
        return inventory;
    }

    List<Integer> affectedBookings(Stay conflict) {
        return connectedHolds(conflict.from, conflict.to).stream()
                .map(stay -> stay.bookingId).distinct().collect(java.util.stream.Collectors.toList());
    }

    static LocalDate blockedUntil(LocalDate checkout, LocalTime approved, LocalDateTime now) {
        LocalDateTime due = checkout.atTime(approved == null ? HotelStayHours.CHECK_OUT : approved);
        // Quầy vẫn chặn giao phòng nếu đã ghi giờ bàn giao nhưng chưa kết thúc lượt ở.
        if (now.isAfter(due)) {
            return now.toLocalDate().plusDays(1);
        }
        if (approved == null) return checkout;
        LocalDateTime ready = due.plusMinutes(LateCheckoutPolicy.cleaningMinutes());
        return ready.toLocalTime().isAfter(HotelStayHours.CHECK_IN)
                ? ready.toLocalDate().plusDays(1) : ready.toLocalDate();
    }

    private static Map<Integer, List<Stay>> checkoutBlocks(Connection conn, int typeId, LocalDate from)
            throws SQLException {
        Map<Integer, List<Stay>> blocks = new LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now(util.ReportPeriod.HOTEL_ZONE);
        boolean hasApprovals = LateCheckoutSchedule.installed(conn);
        String sql = "SELECT d.RoomNumber,d.CheckOutDate,"
                + (hasApprovals ? "l.ApprovedTime" : "CAST(NULL AS time)") + ",b.BookingID "
                + "FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + (hasApprovals ? "LEFT JOIN BookingLateCheckout l ON l.BookingID=b.BookingID AND l.CheckoutDate=d.CheckOutDate " : "")
                + "JOIN Room r ON r.RoomNumber=d.RoomNumber "
                + "WHERE r.RoomTypeID=? AND d.IsProvisionalRoom=0 AND b.Status='checked_in' "
                + "AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL "
                + "AND d.MissedAt IS NULL";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, typeId);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    LocalDate checkout = rows.getObject(2, LocalDate.class);
                    LocalTime approved = rows.getObject(3, LocalTime.class);
                    LocalDate until = blockedUntil(checkout, approved, now);
                    if (checkout.isBefore(until) && from.isBefore(until)) {
                        blocks.computeIfAbsent(rows.getInt(1), room -> new ArrayList<>())
                                .add(new Stay(checkout, until, rows.getInt(4)));
                    }
                }
            }
        }
        return blocks;
    }

    int available(LocalDate from, LocalDate to) {
        Stay stay = new Stay(from, to, 0);
        int high = (int) rooms.values().stream().filter(schedule -> isFree(schedule, stay)).count();
        int low = 0;
        while (low < high) {
            int quantity = low + (high - low + 1) / 2;
            if (canReserve(from, to, quantity)) {
                low = quantity;
            } else {
                high = quantity - 1;
            }
        }
        return low;
    }

    boolean canReserve(LocalDate from, LocalDate to, int quantity) {
        if (quantity < 1 || quantity > rooms.size() || !from.isBefore(to)) return false;
        List<Stay> pending = connectedHolds(from, to);
        for (int i = 0; i < quantity; i++) pending.add(new Stay(from, to, 0));
        return fits(pending);
    }

    boolean canKeepHolds(LocalDate from, LocalDate to) {
        return fits(connectedHolds(from, to));
    }

    boolean canKeepHoldsWithBlockedRooms(List<Integer> roomNumbers, LocalDate from, LocalDate to) {
        Stay extension = new Stay(from, to, 0);
        if (!rooms.keySet().containsAll(roomNumbers)) return false;
        for (int room : roomNumbers) rooms.get(room).add(extension);
        try {
            return canKeepHolds(from, to);
        } finally {
            for (int room : roomNumbers) rooms.get(room).remove(extension);
        }
    }

    Map<String, Object> previewRemoval() {
        return Map.of("remaining", rooms.size());
    }

    Stay firstConflict() {
        Set<Stay> included = new HashSet<>();
        for (Stay hold : unassigned) {
            if (!included.contains(hold)) {
                List<Stay> group = connectedHolds(hold.from, hold.to);
                if (!fits(group)) return hold;
                included.addAll(group);
            }
        }
        return null;
    }

    // An interval can reuse a room on its departure date. With no future fixed
    // blocks, chronological allocation is exact and avoids exponential searches.
    private boolean fits(List<Stay> pending) {
        if (pending.isEmpty()) return true;
        pending.sort(java.util.Comparator.comparing(stay -> stay.from));
        LocalDate first = pending.get(0).from;
        java.util.PriorityQueue<LocalDate> free = new java.util.PriorityQueue<>();
        for (List<Stay> schedule : rooms.values()) {
            LocalDate ready = first;
            for (Stay block : schedule) {
                if (block.from.isAfter(first)) return assign(pending);
                if (block.to.isAfter(ready)) ready = block.to;
            }
            free.add(ready);
        }
        for (Stay stay : pending) {
            if (free.isEmpty() || free.remove().isAfter(stay.from)) return false;
            free.add(stay.to);
        }
        return true;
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

    private boolean assign(List<Stay> pending) {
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
                boolean fits = assign(pending);
                schedule.remove(schedule.size() - 1);
                if (fits) {
                    return true;
                }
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
        private final int bookingId;

        private Stay(LocalDate from, LocalDate to, int bookingId) {
            this.bookingId = bookingId;
            this.from = from;
            this.to = to;
        }
    }
}
