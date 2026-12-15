package dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import util.OnlineStayPolicy;
import util.ReportPeriod;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class OnlineStayArrivals {

    private static final int MAX_GUESTS = 1000;
    static final String ARRIVED_PREFIX = "arrived-";

    private final List<Room> rooms;
    private final Integer previousTotal;
    private final boolean needsBaseline;

    OnlineStayArrivals(List<Room> rooms, Integer previousTotal) {
        this.rooms = List.copyOf(rooms);
        this.previousTotal = previousTotal;
        boolean hasRoomCounts = rooms.stream().anyMatch(room -> room.savedCount != null);
        this.needsBaseline = !hasRoomCounts && (rooms.size() != 1 || previousTotal == null);
    }

    static OnlineStayArrivals load(Connection c, int bookingId, Integer previousTotal) throws SQLException {
        boolean grouped = OnlineArrivalParty.installed(c);
        String sql = "SELECT d.BookingDetailID,r.RoomNumber,d.ActualGuestCount,t.Capacity,"
                + "d.BookedAdults,d.BookedChildren,t.MaxChildren,d.GuestCount,d.BookedInfants,t.MaxInfants,t.MaxTotalGuests"
                + ",d.StayStartedAt,d.CheckOutDate,d.HandedBackAt,d.PricePerNight-COALESCE(d.ChildSurchargePerNight,0) AS BasePrice"
                + (grouped ? ",d.ActualAdults,d.ActualChildren,d.ActualInfants" : "") + " FROM BookingDetail d "
                + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber AND d.IsProvisionalRoom=0 "
                + "LEFT JOIN RoomType t ON t.RoomTypeID=r.RoomTypeID "
                + "WHERE d.BookingID=? AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL ORDER BY d.BookingDetailID";
        LocalDate today = ReportPeriod.today();
        List<Room> rooms = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int booked = rs.getInt("GuestCount");
                    int limit = rs.getObject("BookedInfants") == null
                            ? roomLimit(booked, rs.getInt("Capacity"), rs.getInt("MaxChildren"), rs.getInt("BookedChildren"))
                            : roomLimitWithInfants(booked, rs.getInt("MaxTotalGuests"), rs.getInt("BookedInfants"));
                    Room room = new Room(rs.getInt("BookingDetailID"), rs.getObject("RoomNumber", Integer.class), limit,
                            booked, rs.getObject("ActualGuestCount", Integer.class),
                            grouped ? OnlineArrivalParty.read(rs, "Booked") : null,
                            grouped ? OnlineArrivalParty.read(rs, "Actual") : null,
                            rs.getInt("Capacity"), rs.getInt("MaxChildren"), rs.getInt("MaxInfants"), rs.getInt("MaxTotalGuests"));
                    LocalDate started = rs.getObject("StayStartedAt", java.time.LocalDateTime.class)
                            .atOffset(ZoneOffset.UTC).atZoneSameInstant(ReportPeriod.HOTEL_ZONE).toLocalDate();
                    if (started.isBefore(today) && rs.getObject("HandedBackAt") == null) {
                        room.nightsLeft = (int) ChronoUnit.DAYS.between(today, rs.getDate("CheckOutDate").toLocalDate());
                        room.adultRate = OnlineStayPolicy.laterAdultRate(rs.getBigDecimal("BasePrice"));
                    }
                    rooms.add(room);
                }
            }
        }
        return new OnlineStayArrivals(rooms, previousTotal);
    }

    Integer recordedTotal() {
        return previousTotal;
    }

    static int roomLimit(int bookedGuests, int adultCapacity, int childCapacity, int bookedChildren) {
        int capacity = adultCapacity + Math.min(bookedChildren, childCapacity);
        return Math.min(MAX_GUESTS, Math.min(bookedGuests, capacity));
    }

    static int roomLimitWithInfants(int bookedGuests, int capacity, int bookedInfants) {
        if (capacity <= 0) {
            return 0;
        }
        return (int) Math.min(MAX_GUESTS, Math.min(bookedGuests, (long) capacity + bookedInfants));
    }

    static int guestCount(String[] values) {
        return Arrays.equals(values, new String[]{"0"}) ? 0 : OfflineChildStayDAO.guestCount(values);
    }

    int bookedTotal() {
        return rooms.stream().mapToInt(room -> room.booked).sum();
    }

    Integer missingGuests() {
        if (needsBaseline) {
            return previousTotal == null ? null : Math.max(0, bookedTotal() - previousTotal);
        }
        return rooms.stream().mapToInt(room -> Math.max(0, room.booked - currentCount(room))).sum();
    }

    boolean needsBaseline() {
        return needsBaseline;
    }

    boolean hasRecordedOverLimit() {
        if (rooms.isEmpty() || rooms.stream().anyMatch(room -> room.number == null)) {
            return false;
        }
        if (previousTotal != null && previousTotal > rooms.stream().mapToInt(room -> room.limit).sum()) {
            return true;
        }
        return !needsBaseline && rooms.stream().anyMatch(room -> currentCount(room) > room.limit);
    }

    boolean canUpdate() {
        return !rooms.isEmpty() && rooms.stream().allMatch(room -> room.number != null && room.limit > 0)
                && !hasRecordedOverLimit()
                && (needsBaseline || rooms.stream().anyMatch(this::roomEditable));
    }

    Map<Integer, Map<String, Object>> roomViews() {
        Map<Integer, Map<String, Object>> views = new LinkedHashMap<>();
        for (Room room : rooms) {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("id", room.id);
            view.put("number", room.number);
            view.put("limit", room.limit);
            view.put("booked", room.booked);
            view.put("arrived", needsBaseline ? null : currentCount(room));
            view.put("bookedParty", room.bookedParty);
            view.put("displayParty", displayParty(room));
            if (canCharge(room)) {
                view.put("adultRate", room.adultRate);
                view.put("nightsLeft", room.nightsLeft);
            }
            view.put("editable", needsBaseline || roomEditable(room));
            views.put(room.id, view);
        }
        return views;
    }

    Map<Integer, Integer> roomNumbers() {
        Map<Integer, Integer> numbers = new LinkedHashMap<>();
        for (Room room : rooms) {
            numbers.put(room.id, room.number);
        }
        return numbers;
    }

    private boolean canCharge(Room room) {
        OnlineArrivalParty previous = displayParty(room);
        return !needsBaseline && room.nightsLeft > 0 && room.bookedParty != null
                && previous != null && previous.getAdults() > 0
                && previous.getAdults() < room.bookedParty.getAdults();
    }

    // Called only on later arrivals, under the booking lock and in the guest update transaction.
    BigDecimal postAdultFees(Connection c, int bookingId, int staff, Update update,
            Map<String, String[]> form) throws SQLException {
        BigDecimal total = BigDecimal.ZERO;
        if (!update.audit.isEmpty()) return total;
        for (Room room : rooms) {
            OnlineArrivalParty next = update.parties.get(room.id);
            if (next == null || !canCharge(room)) continue;
            int added = next.getAdults() - displayParty(room).getAdults();
            if (added <= 0) continue;
            String[] values = form.get("adult-nights-" + room.id);
            if (values == null || values.length != 1 || !values[0].matches("[1-9][0-9]{0,5}")
                    || Integer.parseInt(values[0]) > room.nightsLeft) {
                throw new IllegalArgumentException("Phòng #" + room.number + ": nhập từ 1 đến "
                        + room.nightsLeft + " đêm cho người lớn đến sau.");
            }
            int nights = Integer.parseInt(values[0]);
            int quantity = added * nights;
            BigDecimal amount = room.adultRate.multiply(BigDecimal.valueOf(quantity));
            String title = "Phụ thu người lớn đến sau · Phòng #" + room.number + " · " + added + " người × " + nights + " đêm";
            OfflineOperationsDAO.execute(c, "INSERT StayCharge(BookingID,BookingDetailID,Kind,Status,Title,"
                    + "Quantity,UnitPrice,Amount,CreatedBy,RequestKey) VALUES(?,?,'service','posted',?,?,?,?,?,NEWID())",
                    bookingId, room.id, title, quantity, room.adultRate, amount, staff);
            total = total.add(amount);
        }
        if (total.signum() > 0) {
            OfflineOperationsDAO.execute(c, "UPDATE Booking SET TotalPrice=TotalPrice+? WHERE BookingID=?", total, bookingId);
        }
        return total;
    }

    Update changes(Map<String, String[]> form) {
        boolean baselineSubmitted = Arrays.equals(form.get("arrivals-baseline"), new String[]{"yes"});
        if (baselineSubmitted != needsBaseline) {
            throw new IllegalArgumentException("Số khách vừa thay đổi. Tải lại đơn trước khi cập nhật.");
        }
        if (!canUpdate()) {
            throw new IllegalArgumentException("Không thể cập nhật khách. Kiểm tra phòng đã xếp và số khách đã đặt.");
        }
        String[] reasons = form.get("correctionReason");
        String reason = reasons != null && reasons.length == 1 ? reasons[0].trim() : "";
        if (reason.length() > 150) throw new IllegalArgumentException("Lý do tối đa 150 ký tự.");
        boolean correction = !reason.isEmpty() && !needsBaseline;
        Update update = new Update();
        Set<String> accepted = new HashSet<>();
        int legacyFields = 0;
        for (Room room : rooms) {
            if (room.bookedParty != null) {
                if (!needsBaseline && !form.containsKey("party-" + room.id + "-adults") && currentCount(room) >= room.limit) continue;
                OnlineArrivalParty party = OnlineArrivalParty.parse(form, room.id, room.bookedParty, accepted);
                party.verify(room.bookedParty, room.maxAdults, room.maxChildren, room.maxInfants, room.maxTotal, room.number);
                if (!correction && (party.total() < currentCount(room) || (room.savedParty != null && !party.includes(room.savedParty)))) {
                    throw new IllegalArgumentException("Số khách phòng #" + room.number
                            + " thấp hơn số đã ghi nhận. Tải lại đơn để kiểm tra.");
                }
                if (room.savedParty == null || party.total() != currentCount(room) || !party.includes(room.savedParty)) {
                    update.parties.put(room.id, party);
                    update.counts.put(room.id, party.total());
                }
                continue;
            }
            String[] values = form.get(ARRIVED_PREFIX + room.id);
            if (values == null) {
                if (needsBaseline) {
                    throw new IllegalArgumentException("Nhập số khách đã đến cho tất cả các phòng.");
                }
                continue;
            }
            legacyFields++;
            int count = guestCount(values);
            int current = currentCount(room);
            if (!correction && count < current) {
                throw new IllegalArgumentException("Số khách phòng #" + room.number + " thấp hơn số đã ghi nhận. Tải lại đơn.");
            }
            if (count != current) {
                if (count > room.limit) {
                    throw new IllegalArgumentException("Phòng #" + room.number + " chỉ được ghi nhận tối đa " + room.limit + " khách.");
                }
                // Phòng có 0 khách giữ NULL, vì ràng buộc hiện tại chỉ cho lưu số dương.
                update.counts.put(room.id, count);
            }
        }
        OnlineArrivalParty.rejectUnexpectedFields(form, accepted);
        if ((legacyFields == 0 && accepted.isEmpty())
                || form.keySet().stream().filter(name -> name.startsWith(ARRIVED_PREFIX)).count() != legacyFields) {
            throw new IllegalArgumentException("Thông tin khách chưa khớp với các phòng trong đơn. Vui lòng mở lại đơn.");
        }
        int total = totalAfter(update.counts);
        if (total < 1 || total > MAX_GUESTS) {
            throw new IllegalArgumentException("Tổng khách thực tế phải từ 1 đến 1000.");
        }
        if (!correction && previousTotal != null && total < previousTotal) {
            throw new IllegalArgumentException("Tổng số khách hiện tại phải ít nhất bằng số đã ghi nhận: " + previousTotal + ".");
        }
        if (correction) {
            StringBuilder audit = new StringBuilder(reason);
            for (Room room : rooms) {
                if (!update.counts.containsKey(room.id)) continue;
                audit.append(" · #").append(room.number).append(" trước ")
                        .append(room.savedParty == null ? currentCount(room) : room.savedParty.description());
            }
            if (audit.length() > 300) throw new IllegalArgumentException("Hãy sửa ít phòng hơn mỗi lần.");
            update.audit = audit.toString();
        }
        return update;
    }

    int totalAfter(Map<Integer, Integer> changes) {
        return rooms.stream().mapToInt(room -> changes.getOrDefault(room.id, currentCount(room))).sum();
    }

    private int currentCount(Room room) {
        if (room.savedParty != null) return room.savedParty.total();
        if (room.savedCount != null) {
            return room.savedCount;
        }
        // Đơn một phòng có thể lấy số khách từ lần nhận phòng, không cần nhập lại.
        return rooms.size() == 1 && previousTotal != null ? previousTotal : 0;
    }

    private boolean roomEditable(Room room) {
        return room.number != null && room.limit > 0;
    }

    private OnlineArrivalParty displayParty(Room room) {
        if (room.savedParty != null || needsBaseline || room.number == null || room.bookedParty == null) {
            return room.savedParty;
        }
        int arrived = currentCount(room);
        if (arrived == 0 || (room.bookedParty.getChildren() == 0 && room.bookedParty.getInfants() == 0
                && arrived <= room.bookedParty.getAdults())) {
            return new OnlineArrivalParty(arrived, 0, 0);
        }
        return null;
    }

    static final class Update {
        String audit = "";
        final Map<Integer, Integer> counts = new LinkedHashMap<>();
        final Map<Integer, OnlineArrivalParty> parties = new LinkedHashMap<>();

        void save(Connection c, int bookingId) throws SQLException {
            Map<Integer, Integer> totalsOnly = new LinkedHashMap<>(counts);
            for (Map.Entry<Integer, OnlineArrivalParty> entry : parties.entrySet()) {
                OnlineArrivalParty.save(c, bookingId, entry.getKey(), entry.getValue());
                totalsOnly.remove(entry.getKey());
            }
            OfflineChildStayDAO.saveArrivalGuests(c, bookingId, totalsOnly);
        }
    }

    static final class Room {

        private final int id;
        private final Integer number;
        private final int limit;
        private final int booked;
        private final Integer savedCount;
        private final OnlineArrivalParty bookedParty, savedParty;
        private final int maxAdults, maxChildren, maxInfants, maxTotal;
        private int nightsLeft;
        private BigDecimal adultRate;

        Room(int id, Integer number, int limit, int booked, Integer savedCount,
                OnlineArrivalParty bookedParty, OnlineArrivalParty savedParty,
                int maxAdults, int maxChildren, int maxInfants, int maxTotal) {
            this.id = id;
            this.number = number;
            this.limit = limit;
            this.booked = booked;
            this.savedCount = savedCount;
            this.bookedParty = bookedParty;
            this.savedParty = savedParty;
            this.maxAdults = maxAdults;
            this.maxChildren = maxChildren;
            this.maxInfants = maxInfants;
            this.maxTotal = maxTotal;
        }
    }
}
