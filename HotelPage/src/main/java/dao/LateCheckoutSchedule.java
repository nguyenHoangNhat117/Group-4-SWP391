package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import util.HotelStayHours;
import util.LateCheckoutPolicy;
import util.ReportPeriod;
import util.RoomOccupancySql;

final class LateCheckoutSchedule {
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    final LocalDate date;
    final BigDecimal nightlyTotal;
    final Map<Integer, List<Integer>> roomsByType;

    private LateCheckoutSchedule(LocalDate date, BigDecimal nightlyTotal, Map<Integer, List<Integer>> roomsByType) {
        this.date = date;
        this.nightlyTotal = nightlyTotal;
        this.roomsByType = roomsByType;
    }

    static LateCheckoutSchedule load(Connection c, int bookingId) throws SQLException {
        String sql = "SELECT d.CheckOutDate,"+StayExtensionDAO.LAST_RATE+",r.RoomNumber,r.RoomTypeID,d.IsProvisionalRoom "
                + "FROM BookingDetail d LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber "
                + "WHERE d.BookingID=? AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL AND d.HandedBackAt IS NULL ORDER BY d.CheckOutDate,d.BookingDetailID";
        LocalDate date = null;
        BigDecimal total = BigDecimal.ZERO;
        Map<Integer, List<Integer>> rooms = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate checkout = rs.getObject(1, LocalDate.class);
                    if (date != null && !date.equals(checkout)) break;
                    BigDecimal nightly = rs.getBigDecimal(2);
                    Integer room = rs.getObject(3, Integer.class);
                    if (checkout == null || nightly == null || room == null || rs.getBoolean(5)) {
                        return null;
                    }
                    date = checkout;
                    total = total.add(nightly);
                    rooms.computeIfAbsent(rs.getInt(4), type -> new ArrayList<>()).add(room);
                }
            }
        }
        return date == null ? null : new LateCheckoutSchedule(date, total, rooms);
    }

    static boolean installed(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT OBJECT_ID(N'dbo.BookingLateCheckout', N'U')");
                ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getObject(1) != null;
        }
    }

    static final class State {
        final LocalTime approved;
        final LocalDateTime handoverUtc;
        final BigDecimal fee;

        State(LocalTime approved, LocalDateTime handoverUtc, BigDecimal fee) {
            this.approved = approved;
            this.handoverUtc = handoverUtc;
            this.fee = fee;
        }

        LocalTime deadline() {
            return approved == null ? LateCheckoutPolicy.STANDARD : approved;
        }

        LocalDateTime handoverLocal() {
            return handoverUtc.atOffset(ZoneOffset.UTC).atZoneSameInstant(ReportPeriod.HOTEL_ZONE).toLocalDateTime();
        }
    }

    State state(Connection c, int bookingId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT ApprovedTime,HandedOverAt,Fee FROM BookingLateCheckout WHERE BookingID=? AND CheckoutDate=?")) {
            ps.setInt(1, bookingId);
            ps.setObject(2, date);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new State(rs.getObject(1, LocalTime.class), rs.getObject(2, LocalDateTime.class),
                        rs.getBigDecimal(3)) : new State(null, null, null);
            }
        }
    }

    List<String> conflicts(Connection c, int bookingId, LocalDateTime handover, LocalDateTime now) throws SQLException {
        LocalDateTime ready = handover.plusMinutes(LateCheckoutPolicy.cleaningMinutes());
        Map<LocalDate, Set<Integer>> unassignedTypes = new LinkedHashMap<>();
        Set<String> messages = new LinkedHashSet<>();
        if (ready.isAfter(date.atTime(HotelStayHours.CHECK_IN))) {
            LocalDate until = ready.toLocalDate();
            if (ready.toLocalTime().isAfter(HotelStayHours.CHECK_IN)) {
                until = until.plusDays(1);
            }
            String maintenanceSql = "SELECT d.RoomNumber FROM BookingDetail d JOIN Room r ON r.RoomNumber=d.RoomNumber "
                    + "WHERE d.BookingID=? AND d.CheckOutDate=? AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL AND d.HandedBackAt IS NULL AND NOT " + RoomOccupancySql.noMaintenance("r", "?", "?");
            try (PreparedStatement ps = c.prepareStatement(maintenanceSql)) {
                ps.setInt(1, bookingId);
                ps.setObject(2, date);
                ps.setObject(3, until);
                ps.setObject(4, date);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        messages.add("Phòng #" + rs.getInt(1) + " có lịch tạm ngừng bán để sửa chữa.");
                    }
                }
            }
        }
        String sql = "SELECT d.RoomNumber,COALESCE(r.RoomTypeID,d.RoomTypeID),d.CheckInDate,"
                + "CASE WHEN d.IsProvisionalRoom=1 AND b.Status IN ('pending','confirmed') THEN 1 ELSE 0 END "
                + "FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber "
                + "WHERE b.BookingID<>? AND d.CheckInDate BETWEEN ? AND ? "
                + "AND b.Status IN ('pending','confirmed','checked_in') AND " + RoomOccupancySql.active("b")
                + " ORDER BY d.CheckInDate,d.RoomNumber,d.BookingDetailID";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setObject(2, date);
            ps.setObject(3, ready.toLocalDate());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Integer room = rs.getObject(1, Integer.class);
                    Integer type = rs.getObject(2, Integer.class);
                    LocalDate arrival = rs.getObject(3, LocalDate.class);
                    List<Integer> currentRooms = roomsByType.get(type);
                    if (currentRooms != null && arrival.equals(date) && currentRooms.contains(room)
                            && !rs.getBoolean(4) && handover.isAfter(date.atTime(HotelStayHours.CHECK_OUT))) {
                        messages.add("Phòng #" + room + " đã xếp cho khách nhận cùng ngày.");
                        continue;
                    }
                    if (currentRooms == null || !ready.isAfter(arrival.atTime(HotelStayHours.CHECK_IN))) {
                        continue;
                    }
                    if (room == null || rs.getBoolean(4)) {
                        unassignedTypes.computeIfAbsent(arrival, day -> new LinkedHashSet<>()).add(type);
                    } else if (currentRooms.contains(room)) {
                        messages.add("Phòng #" + room + " có khách nhận lúc " + arrivalLabel(arrival) + ".");
                    }
                }
            }
        }
        for (Map.Entry<LocalDate, Set<Integer>> entry : unassignedTypes.entrySet()) {
            LocalDate arrival = entry.getKey();
            for (int type : entry.getValue()) {
                List<Integer> rooms = roomsByType.get(type);
                Set<Integer> blocked = roomsStillUnavailable(c, type, arrival, bookingId, now);
                blocked.addAll(rooms);
                RoomTypeInventory inventory = RoomTypeInventory.loadForLateCheckout(c, type, arrival, blocked);
                if (!inventory.canKeepHoldsWithBlockedRooms(new ArrayList<>(blocked), arrival, arrival.plusDays(1))) {
                    messages.add("Không đủ phòng cùng hạng với " + roomNumbers(rooms)
                            + " cho khách chưa được xếp phòng, đến lúc " + arrivalLabel(arrival) + ".");
                }
            }
        }
        return new ArrayList<>(messages);
    }

    private static Set<Integer> roomsStillUnavailable(Connection c, int type, LocalDate arrival,
            int bookingId, LocalDateTime now) throws SQLException {
        Set<Integer> rooms = new LinkedHashSet<>();
        LocalDateTime arrivalAt = arrival.atTime(HotelStayHours.CHECK_IN);
        String sql = "SELECT r.RoomNumber,r.NeedsCleaning,d.CheckOutDate,lc.ApprovedTime "
                + "FROM Room r LEFT JOIN (BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "AND b.Status='checked_in' AND b.BookingID<>?) ON d.RoomNumber=r.RoomNumber AND d.IsProvisionalRoom=0 AND d.StayEndedAt IS NULL "
                + "LEFT JOIN BookingLateCheckout lc ON lc.BookingID=b.BookingID AND lc.CheckoutDate=d.CheckOutDate "
                + "WHERE r.RoomTypeID=? AND r.Status='available' ORDER BY r.RoomNumber";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, type);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate checkout = rs.getObject(3, LocalDate.class);
                    if (checkout == null && !rs.getBoolean(2)) {
                        continue;
                    }
                    LocalTime approved = rs.getObject(4, LocalTime.class);
                    LocalDateTime release = checkout == null ? now
                            : checkout.atTime(approved == null ? LateCheckoutPolicy.STANDARD : approved);
                    LocalDateTime earliest = release.isBefore(now) ? now : release;
                    if (earliest.plusMinutes(LateCheckoutPolicy.cleaningMinutes()).isAfter(arrivalAt)) {
                        rooms.add(rs.getInt(1));
                    }
                }
            }
        }
        return rooms;
    }

    private static String arrivalLabel(LocalDate date) {
        return HotelStayHours.checkInLabel() + " ngày " + date.format(DATE);
    }

    private static String roomNumbers(List<Integer> rooms) {
        List<String> labels = new ArrayList<>();
        for (int room : rooms) {
            labels.add("#" + room);
        }
        return "phòng " + String.join(", ", labels);
    }
}
