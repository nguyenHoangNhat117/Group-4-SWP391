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
                + ",(SELECT MAX(h.ChangeID) FROM GuestStayChange h WHERE h.BookingDetailID=d.BookingDetailID) AS GuestRevision"
                + ",d.CheckOutDate,d.HandedBackAt,COALESCE(d.BookedIncludedAdults,t.Capacity) AS StandardSlots,"
                + "COALESCE(d.AllocatedIncluded,d.BookedIncludedAdults,t.Capacity) AS AssignedSlots,"
                + "(SELECT COALESCE(SUM(g.Amount),0) FROM StayCharge g LEFT JOIN StayCharge parent ON parent.ChargeID=g.OriginalChargeID "
                + "WHERE g.BookingDetailID=d.BookingDetailID AND g.Status='posted' AND (g.Kind='extra_guest' "
                + "OR (g.Kind='adjustment' AND parent.Kind='extra_guest'))) AS ExtraCharges"
                + (grouped ? ",d.ActualAdults,d.ActualChildren,d.ActualInfants" : "") + " FROM BookingDetail d "
                + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber AND d.IsProvisionalRoom=0 "
                + "LEFT JOIN RoomType t ON t.RoomTypeID=r.RoomTypeID "
                + "WHERE d.BookingID=? AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL ORDER BY d.BookingDetailID";

        List<Room> rooms = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int booked = rs.getInt("GuestCount");
                    int limit = rs.getObject("BookedInfants") == null
                            ? roomLimit(booked, rs.getInt("Capacity"), rs.getInt("MaxChildren"), rs.getInt("BookedChildren"))
                            : rs.getInt("MaxTotalGuests")+rs.getInt("MaxInfants");
                    Room room = new Room(rs.getInt("BookingDetailID"), rs.getObject("RoomNumber", Integer.class), limit,
                            booked, rs.getObject("ActualGuestCount", Integer.class),
                            grouped ? OnlineArrivalParty.read(rs, "Booked") : null,
                            grouped ? OnlineArrivalParty.read(rs, "Actual") : null,
                            rs.getInt("Capacity"), rs.getInt("MaxChildren"), rs.getInt("MaxInfants"), rs.getInt("MaxTotalGuests"));
                    room.revision=rs.getInt("GuestRevision");
                    room.standardSlots=rs.getInt("StandardSlots");
                    room.assignedSlots=rs.getInt("AssignedSlots");
                    room.extraCharges=rs.getBigDecimal("ExtraCharges");
                    room.due=rs.getDate("CheckOutDate").toLocalDate();
                    room.handed=rs.getObject("HandedBackAt")!=null;
                    rooms.add(room);
                }
            }
        }
        if (!rooms.isEmpty() && rooms.stream().allMatch(r -> r.savedCount != null))
            previousTotal = rooms.stream().mapToInt(r -> r.savedCount).sum();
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
        return Math.max(0, bookedTotal()-totalAfter(Map.of()));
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
            view.put("partyLimits",Map.of("adults",room.maxAdults,"children",Math.min(room.maxTotal-1,room.maxAdults+room.maxChildren-1),"infants",room.maxInfants));
            view.put("totalLimit",room.maxTotal);
            view.put("standardSlots",room.standardSlots);
            view.put("assignedSlots",room.assignedSlots);
            view.put("extraCharges",room.extraCharges);
            view.put("guestDue",room.due); view.put("snapshot", snapshot(room));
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
        boolean leaving = "leave".equals(form.getOrDefault("guestMode",new String[]{""})[0]);
        String mode=form.getOrDefault("guestMode",new String[]{reason.isEmpty() ? "add" : "correct"})[0];
        if ("correct".equals(mode) && reason.isEmpty()) throw new IllegalArgumentException("Nhập lý do sửa số khách.");
        if (leaving) reason="Khách rời trước";
        else if (!"correct".equals(mode)) reason="";
        boolean correction = !reason.isEmpty() && !needsBaseline;
        Update update = new Update();
        Set<String> accepted = new HashSet<>();
        int legacyFields = 0;
        for (Room room : rooms) {
            if(room.handed && !needsBaseline) continue;
            if (room.bookedParty != null) {
                String[] baseline=form.get("was-"+room.id);
                if (!needsBaseline && (baseline==null ? room.revision>0
                        : baseline.length!=1 || !snapshot(room).equals(baseline[0])))
                    throw new IllegalArgumentException("Số khách đã thay đổi. Vui lòng tải lại đơn.");
                if (!needsBaseline && !form.containsKey("party-" + room.id + "-adults") && currentCount(room) >= room.limit) continue;
                OnlineArrivalParty party = OnlineArrivalParty.parse(form, room.id, room.bookedParty, accepted);
                party.verify(room.bookedParty, room.maxAdults, room.maxChildren, room.maxInfants, room.maxTotal, room.number);
                if (!correction && (party.total() < currentCount(room) || (room.savedParty != null && !party.includes(room.savedParty)))) {
                    throw new IllegalArgumentException("Số khách phòng #" + room.number
                            + " thấp hơn số đã ghi nhận. Tải lại đơn để kiểm tra.");
                }
                if (party.total()==0 && currentCount(room)>0)
                    throw new IllegalArgumentException("Nếu cả phòng rời, chọn Trả phòng.");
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
            if (leaving && (count>current || count==0)) throw new IllegalArgumentException("Kiểm tra số khách còn ở.");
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

    private String snapshot(Room room) {
        OnlineArrivalParty p=room.savedParty;
        return room.revision+":"+currentCount(room)+":"+room.due+(p==null?"":":"+p.getAdults()+":"+p.getChildren()+":"+p.getInfants());
    }

    private boolean roomEditable(Room room) {
        return !room.handed && room.number != null && room.limit > 0;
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
        private int standardSlots, assignedSlots;
        int revision;
        private BigDecimal extraCharges;
        private LocalDate due;
        private boolean handed;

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
