package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import util.LateCheckoutPolicy;
import util.ReportPeriod;
import util.RoomOccupancySql;

/**
 * Counter operations lock the booking before payments, refunds and room
 * records.
 */
public class OfflineOperationsDAO extends DBContext {
    private final Clock lateCheckoutClock;

    public OfflineOperationsDAO() {
        this(Clock.system(ReportPeriod.HOTEL_ZONE));
    }

    OfflineOperationsDAO(Clock lateCheckoutClock) {
        this.lateCheckoutClock = lateCheckoutClock;
    }

    @FunctionalInterface
    interface Work<T> {

        T run(Connection c) throws SQLException;
    }

    final <T> T transaction(Work<T> work) throws SQLException {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    static void require(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }

    static void bind(PreparedStatement ps, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
    }

    static int execute(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            return ps.executeUpdate();
        }
    }

    static BigDecimal money(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    static BigDecimal paid(Connection c, int id) throws SQLException {
        return money(c, "SELECT COALESCE(SUM(Amount-COALESCE(RefundedAmount,0)),0) FROM Payment WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND PaymentStatus='paid'", id);
    }

    static void requireSettledPayments(Connection c, int id) throws SQLException {
        require(money(c, "SELECT COUNT_BIG(*) FROM Payment WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND PaymentStatus='pending'", id).signum() == 0,
                "Đang có giao dịch chờ. Cần đối soát trước khi thao tác.");
        require(money(c, "SELECT COUNT_BIG(*) FROM CounterQrCheckout WITH(HOLDLOCK) WHERE BookingID=? AND (Active=1 OR State='review')", id).signum() == 0,
                "QR đang chờ hoặc cần đối soát.");
    }

    private static void actor(Connection c, int staff) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM [User] WITH(HOLDLOCK) WHERE UserID=? AND Role IN ('staff','admin') AND AccountStatus='active'")) {
            ps.setInt(1, staff);
            try (ResultSet rs = ps.executeQuery()) {
                require(rs.next(), "Tài khoản không có quyền thao tác tại quầy.");
            }
        }
    }

    static final class BookingRow {

        String status, promotion;
        BigDecimal total;
        int percent;
        boolean expired;
        boolean offline;
    }

    private static BookingRow booking(Connection c, int id) throws SQLException {
        return booking(c, id, false);
    }

    static BookingRow booking(Connection c, int id, boolean includeOnline) throws SQLException {
        String sql = "SELECT Status,TotalPrice,OfflineDepositPercent,OfflinePromotionCode,CreatedByUserID, "
                + "CASE WHEN HoldExpiresAt IS NULL OR HoldExpiresAt<=SYSUTCDATETIME() THEN 1 ELSE 0 END Expired "
                + "FROM Booking WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND "
                + (includeOnline ? "(CreatedByUserID IS NOT NULL OR OnlineDepositPolicy=1)" : "CreatedByUserID IS NOT NULL");
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                require(rs.next(), "Không tìm thấy đơn đặt phòng.");
                BookingRow b = new BookingRow();
                b.status = rs.getString(1);
                b.total = rs.getBigDecimal(2);
                b.percent = rs.getInt(3);
                b.promotion = rs.getString(4);
                b.expired = rs.getBoolean("Expired");
                b.offline = rs.getObject("CreatedByUserID") != null;
                require(!b.offline || (b.percent >= 1 && b.percent <= 100), "Chính sách tiền cọc chưa hợp lệ.");
                return b;
            }
        }
    }

    static String requestKey(String key) {
        try {
            return UUID.fromString(key).toString();
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Yêu cầu không hợp lệ. Tải lại trang.");
        }
    }

    static boolean already(Connection c, int id, int staff, String key, String action) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT BookingID,ActorUserID,Action FROM OfflineBookingEvent WITH(UPDLOCK,HOLDLOCK) WHERE RequestKey=?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                require(rs.getInt(1) == id && rs.getInt(2) == staff && action.equals(rs.getString(3)), "Mã yêu cầu đã được sử dụng.");
                return true;
            }
        }
    }

    static void event(Connection c, int id, int staff, String key, String action, String note, BigDecimal amount) throws SQLException {
        execute(c, "INSERT OfflineBookingEvent(BookingID,ActorUserID,RequestKey,Action,Note,Amount) VALUES(?,?,?,?,?,?)", id, staff, key, action, note, amount);
    }

    static String note(String input) {
        String s = input == null ? "" : input.trim();
        require(!s.isEmpty() && s.length() <= 500 && s.chars().noneMatch(Character::isISOControl), "Nhập lý do/nội dung từ 1 đến 500 ký tự.");
        return s;
    }

    static String reference(String method, String ref) {
        require("cash".equals(method) || "bank_transfer".equals(method), "Phương thức không hợp lệ.");
        String value = ref == null ? "" : ref.trim();
        require(value.length() <= 100 && value.chars().noneMatch(Character::isISOControl), "Mã giao dịch không hợp lệ.");
        require(!"bank_transfer".equals(method) || !value.isEmpty(), "Nhập mã giao dịch ngân hàng đã đối chiếu.");
        return value.isEmpty() ? null : value;
    }

    public void pay(int id, int staff, String method, int percent, String key, BigDecimal quotedPaid,
            BigDecimal quotedTotal, BigDecimal quotedPayable, String bankReference) throws SQLException {
        recordCounterPayment(id, staff, method, percent, key, quotedPaid, quotedTotal, quotedPayable,
                reference(method, bankReference), false);
    }

    public void confirmOnlineBalanceTransfer(int id, int staff, String key, BigDecimal quotedPaid,
            BigDecimal quotedTotal, BigDecimal quotedPayable) throws SQLException {
        recordCounterPayment(id, staff, "bank_transfer", 100, key, quotedPaid, quotedTotal, quotedPayable, null, true);
    }

    private void recordCounterPayment(int id, int staff, String method, int percent, String key, BigDecimal quotedPaid,
            BigDecimal quotedTotal, BigDecimal quotedPayable, String ref, boolean onlineBalanceTransfer) throws SQLException {
        final String token = requestKey(key);
        transaction(c -> {
            actor(c, staff);
            BookingRow b = booking(c, id, true);
            require(!onlineBalanceTransfer || !b.offline, "Thanh toán chuyển khoản cho đơn tại quầy phải qua QR payOS.");
            if (already(c, id, staff, token, "payment")) {
                require(money(c, "SELECT COUNT_BIG(*) FROM Payment WHERE BookingID=? AND CounterRequestKey=? AND PaymentMethod=?",
                        id, token, method).signum() == 1, "Yêu cầu này đã ghi nhận một phương thức thanh toán khác.");
                return null;
            }
            require(Arrays.asList("pending", "confirmed", "checked_in").contains(b.status), "Trạng thái không cho phép thu tiền.");
            require(b.offline || (percent == 100 && !"pending".equals(b.status)),
                    "Chỉ thu phần còn lại cho đơn online đã xác nhận.");
            require(!"pending".equals(b.status) || !b.expired, "Đã hết hạn giữ phòng; không được thu tiền cho đơn này.");
            BigDecimal received = paid(c, id);
            DiscountDAO.DiscountQuote quote = received.signum() == 0 && "pending".equals(b.status)
                    ? OfflineBookingDAO.requiredDiscountQuote(c, id, b.promotion, b.total) : null;
            BigDecimal payable = quote == null ? b.total : b.total.subtract(quote.amount);
            require(quotedPaid != null && quotedTotal != null && quotedPayable != null
                    && received.compareTo(quotedPaid) == 0 && b.total.compareTo(quotedTotal) == 0
                    && payable.compareTo(quotedPayable) == 0, "Số tiền hoặc khuyến mãi đã thay đổi. Tải lại màn thu tiền.");
            require(percent == 100 || (received.signum() == 0 && percent == b.percent), "Tỷ lệ thu tiền không đúng chính sách của đơn.");
            requireSettledPayments(c, id);
            BigDecimal amount = percent == 100 ? payable.subtract(received)
                    : payable.multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING);
            require((amount.signum() > 0 || (amount.signum() == 0 && payable.signum() == 0 && "pending".equals(b.status)))
                    && amount.compareTo(payable.subtract(received)) <= 0, "Đơn đã thanh toán đủ hoặc số tiền không hợp lệ.");
            require(amount.stripTrailingZeros().scale() <= 0, "Số tiền thu phải là số nguyên VND.");
            Integer discountId = quote == null ? null : quote.id;
            if (discountId != null) {
                require(execute(c, "UPDATE Discount SET Quantity=Quantity-1 WHERE DiscountID=? AND Quantity>0", discountId) == 1, "Khuyến mãi đã hết lượt.");
            }
            execute(c, "INSERT Payment(BookingID,PaymentDate,Amount,PaymentMethod,PaymentStatus,TransactionCode,DiscountID,DiscountAmount,CollectedByUserID,CounterRequestKey,CounterReference) VALUES(?,SYSDATETIME(),?,?,'paid',?,?,?,?,?,?)",
                    id, amount, method, "COUNTER-" + token, discountId, b.total.subtract(payable), staff, token, ref);
            execute(c, "UPDATE Booking SET TotalPrice=?,Status=CASE WHEN Status='pending' THEN 'confirmed' ELSE Status END WHERE BookingID=?", payable, id);
            event(c, id, staff, token, "payment", method + (ref == null ? "" : " / " + ref), amount);
            return null;
        });
    }

    public void checkIn(int id, int staff, String key, boolean identityVerified,
            Map<String, String[]> requestedRooms) throws SQLException {
        String token = requestKey(key);
        try {
            checkInTransaction(id, staff, token, identityVerified, requestedRooms);
        } catch (SQLException ex) {
            if (ex.getErrorCode() != 1205) {
                throw ex;
            }
            checkInTransaction(id, staff, token, identityVerified, requestedRooms);
        }
    }

    private void checkInTransaction(int id, int staff, String token, boolean identityVerified,
            Map<String, String[]> requestedRooms) throws SQLException {
        transaction(c -> {
            require(money(c, "SELECT COUNT_BIG(*) FROM [User] WITH(HOLDLOCK) "
                    + "WHERE UserID=? AND Role='staff' AND AccountStatus='active'", staff).signum() == 1,
                    "Chỉ nhân viên đang hoạt động được nhận phòng.");
            OnlineCheckInDAO.lockRoomTypes(c, id);
            String sql = "SELECT Status,TotalPrice,CreatedByUserID,OfflineDepositPercent,OnlinePaymentPercent,OnlineDepositPolicy "
                    + "FROM Booking WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=?";
            String status;
            BigDecimal total;
            boolean offline;
            int percent;
            int onlinePercent;
            boolean onlinePolicy;
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    require(rs.next(), "Không tìm thấy đơn đặt phòng.");
                    status = rs.getString(1);
                    total = rs.getBigDecimal(2);
                    offline = rs.getObject(3) != null;
                    percent = rs.getInt(4);
                    onlinePercent = rs.getInt(5);
                    onlinePolicy = rs.getBoolean(6);
                }
            }
            if (already(c, id, staff, token, "check_in")) {
                return null;
            }
            boolean continuing = !offline && "checked_in".equals(status);
            require(continuing || "confirmed".equals(status), "Đơn không còn chờ nhận phòng.");
            if (!offline && !continuing && onlinePolicy) {
                require(paid(c,id).compareTo(util.OnlineStayPolicy.paymentAmount(total,onlinePercent == 100 ? 100 : 50)) >= 0, "Chưa xác minh đủ tiền cọc.");
            }
            require(identityVerified, "Cần đối chiếu giấy tờ và thông tin khách trước khi nhận phòng.");
            String documentType = checkInDocumentLabel(requestedRooms);
            if (offline) {
                require(percent >= 1 && percent <= 100, "Chính sách tiền cọc chưa hợp lệ.");
                BigDecimal minimum = total.multiply(BigDecimal.valueOf(percent))
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING);
                require(paid(c, id).compareTo(minimum) >= 0, "Chưa thu đủ tiền cọc.");
            }
            require(money(c, "SELECT COUNT_BIG(*) FROM CounterQrCheckout WITH(HOLDLOCK) WHERE BookingID=? "
                    + "AND (Active=1 OR State='review')", id).signum() == 0,
                    "Đang đối soát QR. Kiểm tra kết quả trước khi nhận phòng.");
            require(OfflineChildStayDAO.hasActualRoomGuestCount(c),
                    "Cơ sở dữ liệu chưa có cột lưu số khách từng phòng. Báo quản trị viên cập nhật trước khi nhận phòng.");
            BigDecimal guestFees=BigDecimal.ZERO;
            int guests;
            if (offline) {
                Map<Integer, Integer> guestsByRoom = OfflineChildStayDAO.arrivalGuestsByRoom(c, id, requestedRooms);
                guests = guestsByRoom.values().stream().mapToInt(Integer::intValue).sum();
                OnlineCheckInDAO.assignRooms(c, id, requestedRooms, guests);
                OfflineChildStayDAO.saveArrivalGuests(c, id, guestsByRoom);
            } else {
                OnlineStayArrivals.Update arrivals = OnlineCheckInDAO.assignRooms(c, id, requestedRooms, null);
                guestFees=GuestFees.post(c,id,staff,arrivals,requestedRooms,true);
                arrivals.save(c, id);
                guests = arrivals.counts.values().stream().mapToInt(Integer::intValue).sum();
                if (continuing) guests += money(c, "SELECT COALESCE(ActualGuestCount,0) FROM Booking WHERE BookingID=?", id).intValueExact();
                require(guests <= 1000, "Vượt số khách cho phép.");
            }
            require(execute(c, "UPDATE Booking SET Status='checked_in',ActualCheckInAt=COALESCE(ActualCheckInAt,SYSUTCDATETIME()),"
                    + "IdentityVerifiedBy=?,ActualGuestCount=? WHERE BookingID=? AND Status IN ('confirmed','checked_in')",
                    staff, guests, id) == 1, "Trạng thái đơn vừa thay đổi. Vui lòng mở lại đơn.");
            RoomOperationsDAO.capture(c,id,rows(c,"SELECT BookingDetailID FROM dbo.BookingDetail WHERE BookingID=? AND StayStartedAt IS NOT NULL AND StayEndedAt IS NULL",id).stream().map(row -> (Integer)row.get("BookingDetailID")).collect(java.util.stream.Collectors.toList()),staff);
            String note = "Đã đối chiếu " + documentType + "; số khách: " + guests;
            if (offline) {
                note += "; đã đối chiếu và xác nhận mỗi phòng có người từ đủ 18 tuổi.";
            }
            event(c, id, staff, token, "check_in", note, guestFees);
            return null;
        });
    }

    private static String checkInDocumentLabel(Map<String, String[]> form) {
        String[] values = form.get("documentType");
        require(values != null && values.length == 1, "Chọn loại giấy tờ đã đối chiếu.");
        switch (values[0]) {
            case "cccd": return "CCCD";
            case "passport": return "hộ chiếu";
            default: throw new IllegalArgumentException("Chọn loại giấy tờ đã đối chiếu.");
        }
    }

    public void updateArrivedGuests(int id, int staff, String key, boolean identityVerified,
            Map<String, String[]> form) throws SQLException {
        String token = requestKey(key);
        transaction(c -> {
            actor(c, staff);
            List<Map<String, Object>> bookings = rows(c,
                    "SELECT Status,ActualGuestCount,CreatedByUserID FROM Booking WITH(UPDLOCK,HOLDLOCK) "
                    + "WHERE BookingID=?", id);
            require(!bookings.isEmpty(), "Không tìm thấy đơn đặt phòng.");
            if (already(c, id, staff, token, "update_arrived_guests")) {
                return null;
            }
            Map<String, Object> booking = bookings.get(0);
            require("checked_in".equals(booking.get("Status")), "Chỉ cập nhật khách cho đơn đang lưu trú.");
            require(identityVerified, "Cần đối chiếu giấy tờ của khách trước khi cập nhật.");
            require(OfflineChildStayDAO.hasActualRoomGuestCount(c),
                    "Cơ sở dữ liệu chưa có cột lưu số khách từng phòng.");

            if (booking.get("CreatedByUserID") == null) {
                require(money(c, "SELECT COUNT_BIG(*) FROM CounterQrCheckout WITH(HOLDLOCK) WHERE BookingID=? "
                        + "AND (Active=1 OR State='review')", id).signum() == 0,
                        "QR đang chờ hoặc cần đối soát.");
                OnlineStayArrivals arrivals = OnlineStayArrivals.load(c, id, (Integer) booking.get("ActualGuestCount"));
                OnlineStayArrivals.Update changes = arrivals.changes(form);
                if (!changes.counts.isEmpty()) {
                    BigDecimal fees = GuestFees.post(c,id,staff,changes,form,false);
                    changes.save(c, id);
                    RoomOperationsDAO.guestsChanged(c,id,changes.counts.keySet(),staff);
                    recordArrivalUpdate(c, id, staff, token, arrivals.totalAfter(changes.counts),
                            changes.counts, arrivals.roomNumbers(), changes.parties, changes.audit, fees);
                }
                return null;
            }

            Map<Integer, Map<String, Object>> rooms = OfflineChildStayDAO.roomGuests(c, id, true);
            Map<Integer, Integer> changes = new LinkedHashMap<>();
            int total = 0;
            int submitted = 0;
            for (Map.Entry<Integer, Map<String, Object>> entry : rooms.entrySet()) {
                int detailId = entry.getKey();
                Map<String, Object> room = entry.getValue();
                Object roomNumber = room.get("roomNumber");
                require(roomNumber != null, "Đơn còn phòng chưa được xếp. Kiểm tra lại đơn.");
                Integer current = (Integer) room.get("actualGuests");
                String[] values = form.get("arrived-" + detailId);
                require(values != null || current != null, "Nhập số khách đã đến cho các phòng chưa có số liệu.");
                int count = current == null ? 0 : current;
                if (values != null) {
                    submitted++;
                    count = OfflineChildStayDAO.guestCount(values);
                    require(current == null || count >= current,
                            "Số khách phòng #" + roomNumber + " đã thay đổi hoặc thấp hơn số đã ghi nhận. Tải lại đơn.");
                    if (!Objects.equals(current, count)) {
                        require(count <= (Integer) room.get("arrivalLimit"),
                                "Số khách phòng #" + roomNumber + " vượt số đã đặt hoặc sức chứa.");
                        changes.put(detailId, count);
                    }
                }
                total += count;
                require(total <= 1000, "Tổng khách thực tế không được vượt 1000.");
            }
            require(submitted > 0 && form.keySet().stream().filter(name -> name.startsWith("arrived-")).count() == submitted,
                    "Thông tin khách chưa khớp với các phòng trong đơn. Vui lòng mở lại đơn.");
            Integer previousTotal = (Integer) booking.get("ActualGuestCount");
            require(previousTotal == null || total >= previousTotal,
                    "Tổng khách thấp hơn số đã ghi nhận của đơn. Kiểm tra lại số khách từng phòng.");
            if (changes.isEmpty()) {
                return null;
            }

            Map<Integer, Object> roomNumbers = new LinkedHashMap<>();
            rooms.forEach((detailId, room) -> roomNumbers.put(detailId, room.get("roomNumber")));
            OfflineChildStayDAO.saveArrivalGuests(c, id, changes);
            RoomOperationsDAO.guestsChanged(c,id,changes.keySet(),staff);
            recordArrivalUpdate(c, id, staff, token, total, changes, roomNumbers, Map.of(), "", BigDecimal.ZERO);
            return null;
        });
    }

    private static void recordArrivalUpdate(Connection c, int id, int staff, String token, int total,
            Map<Integer, Integer> changes, Map<Integer, ?> roomNumbers, Map<Integer, OnlineArrivalParty> parties, String audit, BigDecimal fees)
            throws SQLException {
        require(execute(c, "UPDATE Booking SET ActualGuestCount=? WHERE BookingID=? AND Status='checked_in'",
                total, id) == 1, "Trạng thái đơn vừa thay đổi. Vui lòng mở lại đơn.");
        StringBuilder note = new StringBuilder(audit.isEmpty() ? "" : "Sửa sai · " + audit + ". ").append("Tổng số khách đã đến: ").append(total).append(".");
        for (Map.Entry<Integer, Integer> change : changes.entrySet()) {
            OnlineArrivalParty party = parties.get(change.getKey());
            String roomNote = " Phòng #" + roomNumbers.get(change.getKey())
                    + ": " + (party == null ? change.getValue() + " khách" : party.description()) + ".";
            if (note.length() + roomNote.length() > 496) {
                require(audit.isEmpty(), "Hãy sửa ít phòng hơn mỗi lần.");
                note.append(" …");
                break;
            }
            note.append(roomNote);
        }
        event(c, id, staff, token, "update_arrived_guests", note.toString(), fees);
    }

    private static final int EXTENSION_HOLD_MINUTES = 10;
    private static final String CLEAR_EXTENSION_HOLD = "StayExtensionKey=NULL,StayExtensionFrom=NULL,"
            + "StayExtensionTo=NULL,StayExtensionAmount=NULL,StayExtensionExpiresAt=NULL";

    static final class ExtensionQuote {
        final LocalDate from, to;
        final BigDecimal amount;
        final long nights;
        final java.util.Set<Integer> rooms = new java.util.TreeSet<>();

        ExtensionQuote(LocalDate from, LocalDate to, BigDecimal amount) {
            this.from = from;
            this.to = to;
            this.amount = amount;
            this.nights = ChronoUnit.DAYS.between(from, to);
        }

        Map<String, Object> view(String key, String expiresAt) {
            return Map.of("key", key, "from", from.toString(), "to", to.toString(),
                    "rooms", rooms, "nights", nights, "amount", amount, "expiresAt", expiresAt);
        }
    }

    private static final class ExtensionHold {
        final String key;
        final ExtensionQuote quote;
        final LocalDateTime expiresAt;

        ExtensionHold(String key, ExtensionQuote quote, LocalDateTime expiresAt) {
            this.key = key;
            this.quote = quote;
            this.expiresAt = expiresAt;
        }
    }

    public Map<String, Object> quoteStayExtension(int id, int staff, LocalDate newCheckout) throws SQLException {
        return quoteStayExtension(id, staff, newCheckout, java.util.Set.of());
    }

    public Map<String, Object> quoteStayExtension(int id, int staff, LocalDate newCheckout, java.util.Set<Integer> rooms) throws SQLException {
        return transaction(c -> {
            lockExtension(c, id, staff);
            require(!hasExtensionHold(c, id), "Đơn đang giữ phòng để thanh toán gia hạn.");
            return priceExtension(c, id, newCheckout, rooms).view(UUID.randomUUID().toString(), "");
        });
    }

    public Map<String, Object> activeStayExtension(int id) throws SQLException {
        try (Connection c = getConnection()) {
            ExtensionHold hold = activeStayExtension(c, id);
            if (hold == null) {
                return Map.of();
            }
            String expiresAt = hold.expiresAt.atOffset(ZoneOffset.UTC).atZoneSameInstant(ReportPeriod.HOTEL_ZONE)
                    .format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy"));
            return hold.quote.view(hold.key, expiresAt);
        }
    }

    private static ExtensionHold activeStayExtension(Connection c, int id) throws SQLException {
        String sql = "SELECT StayExtensionKey,StayExtensionFrom,StayExtensionTo,StayExtensionAmount,StayExtensionExpiresAt "
                + "FROM Booking WHERE BookingID=? AND Status='checked_in' AND StayExtensionExpiresAt>SYSUTCDATETIME()";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rows = ps.executeQuery()) {
                if (!rows.next()) {
                    return null;
                }
                ExtensionQuote quote = new ExtensionQuote(rows.getObject(2, LocalDate.class),
                        rows.getObject(3, LocalDate.class), rows.getBigDecimal(4));
                String key = rows.getString(1);
                LocalDateTime expires = rows.getObject(5, LocalDateTime.class);
                for (Map<String,Object> item : rows(c, "SELECT RoomNumber FROM BookingDetail WHERE BookingID=? AND ExtensionToken=?", id, key))
                    quote.rooms.add((Integer)item.get("RoomNumber"));
                require(!quote.rooms.isEmpty(), "Lượt giữ chưa xác định phòng. Kiểm tra lại.");
                return new ExtensionHold(key, quote, expires);
            }
        }
    }

    public void holdStayExtension(int id, int staff, String key, LocalDate quotedFrom, LocalDate newCheckout,
            BigDecimal quotedAmount) throws SQLException {
        holdStayExtension(id, staff, key, quotedFrom, newCheckout, quotedAmount, java.util.Set.of());
    }

    public void holdStayExtension(int id, int staff, String key, LocalDate quotedFrom, LocalDate newCheckout,
            BigDecimal quotedAmount, java.util.Set<Integer> rooms) throws SQLException {
        String token = requestKey(key);
        transaction(c -> {
            lockExtension(c, id, staff);
            ExtensionHold current = activeStayExtension(c, id);
            if (current != null && token.equals(current.key)) {
                return null;
            }
            require(current == null, "Đơn đã có lượt giữ gia hạn. Mở lượt giữ hiện tại để tiếp tục.");
            ExtensionQuote quote = priceExtension(c, id, newCheckout, rooms);
            require(quote.from.equals(quotedFrom) && quote.amount.compareTo(quotedAmount) == 0,
                    "Ngày trả hiện tại hoặc số tiền đã thay đổi. Vui lòng xem lại giá.");
            execute(c, "UPDATE BookingDetail SET ExtensionToken=NULL WHERE BookingID=?", id);
            for (int room : quote.rooms) {
                require(execute(c, "UPDATE BookingDetail SET ExtensionToken=? WHERE BookingID=? AND RoomNumber=? AND StayEndedAt IS NULL AND StayStartedAt IS NOT NULL", token, id, room) == 1, "Phòng vừa thay đổi.");
            }
            execute(c, "UPDATE Booking SET StayExtensionKey=?,StayExtensionFrom=?,StayExtensionTo=?,"
                    + "StayExtensionAmount=?,StayExtensionExpiresAt=DATEADD(MINUTE,?,SYSUTCDATETIME()) WHERE BookingID=?",
                    token, quote.from, quote.to, quote.amount, EXTENSION_HOLD_MINUTES, id);
            return null;
        });
    }

    public void cancelStayExtension(int id, int staff, String key) throws SQLException {
        String token = requestKey(key);
        transaction(c -> {
            requireExtensionStaff(c, staff);
            require(execute(c, "UPDATE Booking SET " + CLEAR_EXTENSION_HOLD
                    + " WHERE BookingID=? AND Status='checked_in' AND COALESCE(ExtensionReview,0)=0 AND StayExtensionKey=?", id, token) == 1,
                    "Lượt giữ gia hạn đã kết thúc. Tải lại trang để kiểm tra.");
            return null;
        });
    }

    public boolean flagExpiredExtension(int id, int staff, String key) throws SQLException {
        String token = requestKey(key);
        return transaction(c -> {
            requireExtensionStaff(c,staff);
            BookingRow row = booking(c,id,true);
            if (!"checked_in".equals(row.status)) return false;
            if (money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND StayExtensionKey=? AND StayExtensionExpiresAt<=SYSUTCDATETIME()",id,token).signum()==0) return false;
            if (!already(c,id,staff,token,"extension_review")) {
                execute(c,"UPDATE Booking SET FolioReason=COALESCE(FolioReason,N'Đối soát tiền gia hạn quá hạn'),"
                        + "ExtensionReview=1 WHERE BookingID=?",id);
                event(c,id,staff,token,"extension_review","Nhân viên báo đã nhận tiền sau hạn giữ, chưa ghi thu.",
                        money(c,"SELECT StayExtensionAmount FROM Booking WHERE BookingID=?",id));
            }
            return true;
        });
    }

    public BigDecimal confirmStayExtension(int id, int staff, String key, String method) throws SQLException {
        String token = requestKey(key);
        require("cash".equals(method) || "bank_transfer".equals(method), "Phương thức không hợp lệ.");
        return transaction(c -> {
            requireExtensionStaff(c, staff);
            // Dùng cùng khóa hạng phòng với luồng đặt trực tuyến.
            OnlineCheckInDAO.lockRoomTypes(c, id);
            if (already(c, id, staff, token, "stay_extension")) {
                return money(c, "SELECT Amount FROM OfflineBookingEvent WHERE RequestKey=?", token);
            }
            requireInHouse(c, id);
            ExtensionHold hold = activeStayExtension(c, id);
            require(hold != null && token.equals(hold.key),
                    "Lượt giữ đã hết hạn hoặc đã hủy. Kiểm tra lại lịch trước khi xác nhận khoản đã nhận.");
            ExtensionQuote quote = priceExtension(c, id, hold.quote.to, hold.quote.rooms);
            require(quote.from.equals(hold.quote.from) && quote.amount.compareTo(hold.quote.amount) == 0,
                    "Thông tin gia hạn đã thay đổi. Hủy lượt giữ và kiểm tra lại trước khi xác nhận.");
            require(execute(c, "UPDATE Booking SET TotalPrice=TotalPrice+?," + CLEAR_EXTENSION_HOLD
                    + " WHERE BookingID=? AND StayExtensionKey=? AND StayExtensionExpiresAt>SYSUTCDATETIME()",
                    quote.amount, id, token) == 1, "Lượt giữ vừa hết hạn. Kiểm tra lại lịch trước khi xác nhận.");
            require(execute(c, "UPDATE BookingDetail SET CheckOutDate=?,ExtensionToken=NULL WHERE BookingID=? AND CheckOutDate=? AND ExtensionToken=?", quote.to, id, quote.from, token) == quote.rooms.size(), "Lượt giữ đã thay đổi.");
            execute(c, "INSERT Payment(BookingID,PaymentDate,Amount,PaymentMethod,PaymentStatus,TransactionCode,DiscountAmount,CollectedByUserID,CounterRequestKey) VALUES(?,SYSDATETIME(),?,?,'paid',?,0,?,?)",
                    id, quote.amount, method, "EXTEND-" + token, staff, token);
            event(c, id, staff, token, "stay_extension", "Gia hạn phòng " + quote.rooms + " đến " + quote.to + " (" + quote.nights
                    + " đêm), thu bằng " + method, quote.amount);
            return quote.amount;
        });
    }

    static void requireExtensionStaff(Connection c, int staff) throws SQLException {
        require(money(c, "SELECT COUNT_BIG(*) FROM [User] WITH(HOLDLOCK) WHERE UserID=? "
                + "AND Role='staff' AND AccountStatus='active'", staff).signum() == 1,
                "Chỉ nhân viên đang hoạt động được gia hạn lưu trú.");
    }

    static void lockExtension(Connection c, int id, int staff) throws SQLException {
        requireExtensionStaff(c, staff);
        OnlineCheckInDAO.lockRoomTypes(c, id);
        requireInHouse(c, id);
        require(money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND ExtensionReview=1",id).signum()==0,
                "Chờ quản trị viên đối soát khoản gia hạn trước.");
    }

    static void requireInHouse(Connection c, int id) throws SQLException {
        require(money(c, "SELECT COUNT_BIG(*) FROM Booking WITH(UPDLOCK,HOLDLOCK) "
                + "WHERE BookingID=? AND Status='checked_in'", id).signum() == 1,
                "Chỉ có thể gia hạn đơn đang lưu trú.");
        requireSettledPayments(c, id);
    }

    private static boolean hasExtensionHold(Connection c, int id) throws SQLException {
        return money(c, "SELECT COUNT_BIG(*) FROM Booking WHERE BookingID=? AND Status='checked_in' "
                + "AND StayExtensionExpiresAt>SYSUTCDATETIME()", id).signum() > 0;
    }

    private static ExtensionQuote priceExtension(Connection c, int id, LocalDate to, java.util.Set<Integer> selected) throws SQLException {
        ExtensionQuote quote = validateExtensionDates(c,id,to,selected);
        require(quote.amount.signum() > 0 && quote.amount.stripTrailingZeros().scale() <= 0
                && quote.amount.compareTo(new BigDecimal("1000000000")) <= 0, "Số tiền gia hạn không hợp lệ.");
        return quote;
    }

    static ExtensionQuote validateExtensionDates(Connection c, int id, LocalDate to, java.util.Set<Integer> selected) throws SQLException {
        require(to != null, "Chọn ngày trả phòng mới.");
        require(!to.isBefore(ReportPeriod.today()), "Ngày trả mới không được nằm trong quá khứ.");
        LocalDate from = null;
        BigDecimal nightly = BigDecimal.ZERO;
        Map<Integer, List<Integer>> roomsByType = new TreeMap<>();
        String sql = "SELECT r.RoomNumber,r.RoomTypeID,r.Status,d.CheckOutDate,d.PricePerNight,d.IsProvisionalRoom "
                + "FROM BookingDetail d LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber WHERE d.BookingID=? AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL AND d.HandedBackAt IS NULL ORDER BY d.RoomNumber";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    Integer room = rows.getObject(1, Integer.class);
                    if (!selected.isEmpty() && !selected.contains(room)) continue;
                    require(room != null && !rows.getBoolean(6), "Đơn còn phòng chưa được bàn giao.");
                    require("available".equals(rows.getString(3)), "Phòng #" + room + " đang ngừng sử dụng.");
                    LocalDate checkout = rows.getObject(4, LocalDate.class);
                    require(checkout != null, "Lịch lưu trú không hợp lệ.");
                    if (from == null) {
                        from = checkout;
                    }
                    require(from.equals(checkout), "Các phòng có ngày trả khác nhau; không thể gia hạn cùng lúc.");
                    roomsByType.computeIfAbsent(rows.getInt(2), type -> new ArrayList<>()).add(room);
                    nightly = nightly.add(rows.getBigDecimal(5));
                }
            }
        }
        require(from != null, "Đơn không có phòng để gia hạn.");
        long nights = ChronoUnit.DAYS.between(from, to);
        require(nights >= 1 && nights <= 365, "Ngày trả mới phải thêm từ 1 đến 365 đêm.");
        requireNoExtensionConflict(c, id, from, to, roomsByType);
        BigDecimal amount = nightly.multiply(BigDecimal.valueOf(nights));
        ExtensionQuote result = new ExtensionQuote(from, to, amount);
        roomsByType.values().forEach(result.rooms::addAll);
        require(selected.isEmpty() || selected.equals(result.rooms), "Phòng chọn không còn đang ở.");
        return result;
    }

    private static void requireNoExtensionConflict(Connection c, int id, LocalDate from, LocalDate to,
            Map<Integer, List<Integer>> roomsByType) throws SQLException {
        String sql = "SELECT d.RoomNumber,d.CheckInDate," + RoomOccupancySql.endDate("b", "d")
                + " FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "WHERE d.RoomNumber IN (SELECT RoomNumber FROM BookingDetail WHERE BookingID=?) "
                + "AND b.BookingID<>? AND " + RoomOccupancySql.overlaps("b", "d")
                + " ORDER BY d.RoomNumber,d.CheckInDate";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, id, id, to, from);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    int busy = rows.getInt(1);
                    if (roomsByType.values().stream().noneMatch(numbers -> numbers.contains(busy))) continue;
                    throw new IllegalArgumentException("Phòng #" + rows.getInt(1) + " đã có lịch từ "
                            + rows.getObject(2, LocalDate.class) + " đến " + rows.getObject(3, LocalDate.class) + ".");
                }
            }
        }
        for (Map.Entry<Integer, List<Integer>> entry : roomsByType.entrySet()) {
            RoomTypeInventory inventory = RoomTypeInventory.load(c, entry.getKey(), from, null);
            require(inventory.canKeepHoldsWithBlockedRooms(entry.getValue(), from, to), "Không thể giữ các phòng "
                    + entry.getValue() + " từ " + from + " đến " + to + " vì hạng phòng đã có đơn chờ phân phòng.");
        }
    }

    public Map<String, Object> lateCheckoutView(int id) throws SQLException {
        try (Connection c = getConnection()) {
            ZonedDateTime now = lateCheckoutNow();
            LateCheckoutSchedule stay = LateCheckoutSchedule.load(c, id);
            if (stay == null || stay.date.isAfter(now.toLocalDate())
                    || (stay.date.isBefore(now.toLocalDate()) && !departureFollowUpInstalled(c))) {
                return Map.of();
            }
            if (!LateCheckoutSchedule.installed(c)) {
                return Map.of("unavailable", true);
            }
            LateCheckoutSchedule.State state = stay.state(c, id);
            Map<String, Object> followUp = departureFollowUp(c, id, stay.date);
            ZonedDateTime due = stay.date.atTime(state.deadline()).atZone(ReportPeriod.HOTEL_ZONE);
            boolean waived = followUp.get("ReviewedAt") != null;
            boolean handedOver = state.handoverUtc != null || waived;
            boolean pastDate = stay.date.isBefore(now.toLocalDate());
            LocalDateTime release = state.handoverUtc != null ? state.handoverLocal()
                    : now.isAfter(due) ? now.toLocalDateTime() : due.toLocalDateTime();
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("dueGroup", stay.date.format(LateCheckoutSchedule.DATE) + " · " + stay.roomsByType.values().stream()
                    .flatMap(java.util.Collection::stream).map(n -> "#" + n).collect(java.util.stream.Collectors.joining(", ")));
            view.put("freeUntil", LateCheckoutPolicy.FREE_UNTIL.toString());
            view.put("minimum", LateCheckoutPolicy.STANDARD.plusMinutes(1).toString());
            view.put("deadline", state.deadline().format(LateCheckoutSchedule.TIME));
            view.put("deadlineMillis", due.toInstant().toEpochMilli());
            view.put("overdue", !handedOver && now.isAfter(due));
            view.put("approved", state.approved != null);
            view.put("handedOver", handedOver);
            view.put("waived", waived);
            view.put("pendingReview", !handedOver && "vacant_unknown".equals(followUp.get("Finding")));
            view.put("pastDate", pastDate);
            view.put("followUpAvailable", departureFollowUpInstalled(c));
            view.put("nightlyTotal", stay.nightlyTotal);
            view.put("cleaningMinutes", LateCheckoutPolicy.cleaningMinutes());
            view.put("warnings", pastDate || waived ? List.of() : stay.conflicts(c, id, release, now.toLocalDateTime()));
            if (state.handoverUtc != null) {
                view.put("handoverTime", state.handoverLocal().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
                view.put("fee", state.fee);
            }
            if (waived) {
                view.put("fee", BigDecimal.ZERO);
            }
            return view;
        }
    }

    public Map<String, Object> quoteLateCheckout(int id, int staff, LocalTime requested) throws SQLException {
        return transaction(c -> {
            LocalDateTime now = lateCheckoutNow().toLocalDateTime();
            LateCheckoutSchedule stay = lateCheckoutStay(c, id, staff, now);
            BigDecimal fee = validateLateCheckoutApproval(c, id, stay, requested, now);
            return Map.of("date", stay.date, "time", requested, "label", requested.format(LateCheckoutSchedule.TIME),
                    "fee", fee);
        });
    }

    public void approveLateCheckout(int id, int staff, String key, LocalDate quotedDate, LocalTime requested,
            BigDecimal quotedFee) throws SQLException {
        String token = requestKey(key);
        transaction(c -> {
            OnlineCheckInDAO.lockRoomTypes(c, id);
            LocalDateTime now = lateCheckoutNow().toLocalDateTime();
            LateCheckoutSchedule stay = lateCheckoutStay(c, id, staff, now);
            if (already(c, id, staff, token, "late_checkout_approval")) {
                return null;
            }
            require(stay.date.equals(quotedDate), "Ngày trả phòng đã thay đổi. Vui lòng xem lại phí dự kiến.");
            BigDecimal fee = validateLateCheckoutApproval(c, id, stay, requested, now);
            require(fee.compareTo(quotedFee) == 0, "Phí dự kiến đã thay đổi. Vui lòng xem lại trước khi duyệt.");
            if (execute(c,"UPDATE BookingLateCheckout SET ApprovedTime=? WHERE BookingID=? AND CheckoutDate=? AND ApprovedTime IS NULL AND HandedOverAt IS NULL",requested,id,stay.date)==0)
                execute(c,"INSERT BookingLateCheckout(BookingID,CheckoutDate,ApprovedTime) VALUES(?,?,?)",id,stay.date,requested);
            event(c, id, staff, token, "late_checkout_approval", "Duyệt trả phòng lúc "
                    + requested.format(LateCheckoutSchedule.TIME) + " ngày " + stay.date.format(LateCheckoutSchedule.DATE)
                    + ". Phí dự kiến.", fee);
            return null;
        });
    }

    public BigDecimal recordLateCheckoutHandover(int id, int staff, String key) throws SQLException {
        return recordLateCheckoutHandover(id, staff, key, null, null);
    }

    public BigDecimal recordLateCheckoutHandover(int id, int staff, String key, String input, String reason) throws SQLException {
        String token = requestKey(key);
        return transaction(c -> {
            ZonedDateTime now = lateCheckoutNow();
            LateCheckoutSchedule stay = lateCheckoutStay(c, id, staff, now.toLocalDateTime());
            LateCheckoutSchedule.State state = stay.state(c, id);
            if (state.handoverUtc != null) {
                return state.fee;
            }
            require(!"vacant_unknown".equals(departureFinding(c, id, stay.date)),
                    "Phòng đã được xác nhận trống. Xử lý tại mục theo dõi bàn giao.");
            LocalDateTime actual = now.toLocalDateTime();
            String audit = "";
            if (input != null && !input.isBlank()) {
                try {
                    actual = LocalDateTime.parse(input);
                } catch (java.time.format.DateTimeParseException ex) {
                    throw new IllegalArgumentException("Giờ bàn giao không hợp lệ.");
                }
                require(!actual.isAfter(now.toLocalDateTime()) && !actual.toLocalDate().isBefore(stay.date),
                        "Giờ bàn giao phải từ ngày trả đến hiện tại.");
                require(reason != null && !reason.isBlank() && reason.length() <= 150, "Ghi lý do xác minh giờ bàn giao.");
                audit = " · " + reason.trim();
            }
            BigDecimal fee = saveDepartureHandover(c, id, staff, token, stay, state, actual);
            event(c, id, staff, token, "late_checkout_handover", "Ghi nhận bàn giao lúc "
                    + actual.format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy")) + audit, fee);
            return fee;
        });
    }

    private static BigDecimal saveDepartureHandover(Connection c, int id, int actor, String token,
            LateCheckoutSchedule stay, LateCheckoutSchedule.State state, LocalDateTime handover) throws SQLException {
        requireSettledPayments(c, id);
        RoomDepartureDAO.guard(c,id,stay.date,null);
        BigDecimal fee = LateCheckoutPolicy.overdue(stay.nightlyTotal,stay.date,handover);
        LocalDateTime utc = handover.atZone(ReportPeriod.HOTEL_ZONE).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        require(money(c, "SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND CheckOutDate=? AND StayEndedAt IS NULL AND StayStartedAt>?", id, stay.date, utc).signum() == 0,
                "Giờ bàn giao trước giờ nhận phòng.");
        if (money(c,"SELECT COUNT(*) FROM BookingLateCheckout WHERE BookingID=? AND CheckoutDate=?",id,stay.date).signum()==0) {
            execute(c, "INSERT BookingLateCheckout(BookingID,CheckoutDate,HandedOverAt,Fee) VALUES(?,?,?,?)",
                    id, stay.date, utc, fee);
        } else {
            execute(c, "UPDATE BookingLateCheckout SET HandedOverAt=?,Fee=? WHERE BookingID=? AND CheckoutDate=?",
                    utc, fee, id, stay.date);
        }
        if (fee.signum() > 0) {
            execute(c, "INSERT OfflineCharge(BookingID,Description,Amount,CreatedByUserID,RequestKey) VALUES(?,?,?,?,?)",
                    id, "Phụ phí trả phòng muộn", fee, actor, token);
            execute(c, "UPDATE Booking SET TotalPrice=TotalPrice+? WHERE BookingID=?", fee, id);
        }
        return fee;
    }

    private static LateCheckoutSchedule lateCheckoutStay(Connection c, int id, int staff, LocalDateTime now)
            throws SQLException {
        require(money(c, "SELECT COUNT_BIG(*) FROM [User] WITH(HOLDLOCK) WHERE UserID=? "
                + "AND Role='staff' AND AccountStatus='active'", staff).signum() == 1,
                "Chỉ nhân viên đang hoạt động được xử lý trả phòng muộn.");
        require("checked_in".equals(booking(c, id, true).status), "Đơn chưa nhận phòng hoặc đã trả phòng.");
        require(!hasExtensionHold(c, id), "Hãy hoàn tất hoặc hủy lượt giữ gia hạn trước khi xử lý trả phòng.");
        require(LateCheckoutSchedule.installed(c), "Cần chạy migration trả phòng muộn trước khi sử dụng.");
        LateCheckoutSchedule stay = LateCheckoutSchedule.load(c, id);
        require(stay != null && stay.date.equals(now.toLocalDate()),
                "Chỉ xử lý trong ngày trả phòng khi tất cả phòng trong đơn đã được xếp và có cùng ngày trả.");
        return stay;
    }

    public Map<String, Object> departureFollowUpQueue(boolean reviewOnly) throws SQLException {
        try (Connection c = getConnection()) {
            if (!departureFollowUpInstalled(c) || !LateCheckoutSchedule.installed(c)) {
                return Map.of("unavailable", true);
            }
            LocalDateTime now = lateCheckoutNow().toLocalDateTime();
            String sql = "WITH Due AS ( "
                    + "SELECT b.BookingID, b.CreatedByUserID, MIN(d.CheckOutDate) AS CheckoutDate, "
                    + "COUNT(*)-COUNT(d.RoomNumber) AS MissingRooms, "
                    + "STRING_AGG(CONVERT(varchar(max), d.RoomNumber), ', ') "
                    + "WITHIN GROUP (ORDER BY d.RoomNumber) AS RoomNumbers "
                    + "FROM Booking b JOIN BookingDetail d ON d.BookingID=b.BookingID "
                    + "WHERE b.Status='checked_in' AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL AND d.HandedBackAt IS NULL AND (b.CreatedByUserID IS NOT NULL OR b.OnlineDepositPolicy=1) "
                    + "AND d.CheckOutDate=(SELECT MIN(z.CheckOutDate) FROM BookingDetail z WHERE z.BookingID=b.BookingID AND z.StayStartedAt IS NOT NULL AND z.StayEndedAt IS NULL AND z.HandedBackAt IS NULL) "
                    + "GROUP BY b.BookingID, b.CreatedByUserID "
                    + "HAVING MAX(d.CheckOutDate)<=? AND MIN(d.CheckOutDate)=MAX(d.CheckOutDate) "
                    + "AND (COUNT(*)=COUNT(d.RoomNumber) OR ?=0) "
                    + ") "
                    + "SELECT d.BookingID, d.CreatedByUserID, d.CheckoutDate, d.RoomNumbers, d.MissingRooms, "
                    + "COALESCE(l.ApprovedTime, CAST(? AS time)) AS Deadline, "
                    + "l.HandedOverAt, f.Finding, f.Note, f.ObservedAt, f.CheckedAt, f.RequestKey, "
                    + "f.ReviewedAt, f.ReviewNote, n.NextArrival "
                    + "FROM Due d "
                    + "LEFT JOIN BookingLateCheckout l ON l.BookingID=d.BookingID AND l.CheckoutDate=d.CheckoutDate "
                    + "LEFT JOIN BookingDepartureFollowUp f ON f.BookingID=d.BookingID AND f.CheckoutDate=d.CheckoutDate AND f.ResolvedByExtension=0 "
                    + "OUTER APPLY ( "
                    + "SELECT MIN(nextDetail.CheckInDate) AS NextArrival "
                    + "FROM BookingDetail currentDetail "
                    + "JOIN Room currentRoom ON currentRoom.RoomNumber=currentDetail.RoomNumber "
                    + "JOIN BookingDetail nextDetail ON nextDetail.BookingID<>d.BookingID "
                    + "JOIN Booking nextBooking ON nextBooking.BookingID=nextDetail.BookingID "
                    + "WHERE currentDetail.BookingID=d.BookingID "
                    + "AND nextBooking.Status IN ('pending','confirmed') "
                    + "AND (nextBooking.Status='confirmed' OR nextBooking.CreatedByUserID IS NOT NULL "
                    + "OR nextBooking.HoldExpiresAt>SYSUTCDATETIME() "
                    + "OR (nextBooking.HoldExpiresAt IS NULL "
                    + "AND nextBooking.BookingDate>DATEADD(MINUTE,-30,SYSDATETIME()))) "
                    + "AND nextDetail.CheckInDate>=d.CheckoutDate "
                    + "AND (nextDetail.RoomNumber=currentRoom.RoomNumber "
                    + "OR ((nextDetail.RoomNumber IS NULL OR nextDetail.IsProvisionalRoom=1) "
                    + "AND nextDetail.RoomTypeID=currentRoom.RoomTypeID)) "
                    + ") n "
                    + "WHERE (d.CheckoutDate<? OR COALESCE(l.ApprovedTime, CAST(? AS time))<CAST(? AS time)) "
                    + "AND (?=0 OR (f.Finding='vacant_unknown' AND f.ReviewedAt IS NULL AND l.HandedOverAt IS NULL)) "
                    + "ORDER BY d.CheckoutDate, Deadline, d.BookingID ";
            List<Map<String, Object>> queue = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                bind(ps, now.toLocalDate(), reviewOnly ? 1 : 0, LateCheckoutPolicy.STANDARD.toString(),
                        now.toLocalDate(), LateCheckoutPolicy.STANDARD.toString(), now.toLocalTime().toString(), reviewOnly ? 1 : 0);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDate date = rs.getObject("CheckoutDate", LocalDate.class);
                        LocalTime deadline = rs.getObject("Deadline", LocalTime.class);
                        LocalDate arrival = rs.getObject("NextArrival", LocalDate.class);
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("id", rs.getInt("BookingID"));
                        row.put("offline", rs.getObject("CreatedByUserID") != null);
                        row.put("rooms", rs.getString("RoomNumbers"));
                        row.put("missingRooms", rs.getInt("MissingRooms"));
                        row.put("deadline", followUpTime(date.atTime(deadline)));
                        row.put("overdueMinutes", ChronoUnit.MINUTES.between(date.atTime(deadline), now));
                        row.put("nextArrival", arrival == null ? "" : followUpTime(arrival.atTime(util.HotelStayHours.CHECK_IN)));
                        row.put("finding", rs.getString("Finding"));
                        row.put("note", rs.getString("Note"));
                        row.put("version", rs.getString("RequestKey"));
                        row.put("requestKey", UUID.randomUUID().toString());
                        row.put("observed", followUpUtc(rs.getObject("ObservedAt", LocalDateTime.class)));
                        row.put("checked", followUpUtc(rs.getObject("CheckedAt", LocalDateTime.class)));
                        row.put("handover", followUpUtc(rs.getObject("HandedOverAt", LocalDateTime.class)));
                        row.put("reviewed", rs.getObject("ReviewedAt") != null);
                        row.put("reviewNote", rs.getString("ReviewNote"));
                        queue.add(row);
                    }
                }
            }
            if(RoomDepartureDAO.installed(c)){
                if(!RoomDepartureDAO.followUpInstalled(c)) return Map.of("unavailable",true,"roomUpgrade",true);
                queue.removeIf(row -> row.get("finding")==null && "".equals(row.get("handover")) && Integer.valueOf(0).equals(row.get("missingRooms")));
                return Map.of("cases",queue,"rooms",RoomDepartureDAO.queue(c,reviewOnly,now),"perRoom",true);
            }
            return Map.of("cases", queue);
        }
    }

    private static String followUpTime(LocalDateTime local) {
        return local.format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy"));
    }

    private static String followUpUtc(LocalDateTime utc) {
        return utc == null ? "" : followUpTime(utc.atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(ReportPeriod.HOTEL_ZONE).toLocalDateTime());
    }

    public void recordRoomDeparture(int id,int detail,int staff,String key,String version,String action,
            String finding,String reason,LocalDateTime observed,LocalDate due,String contact,String room,
            LocalDateTime checked,LocalDateTime nextCheck) throws SQLException {
        transaction(c -> {
            RoomDepartureDAO.record(c,id,detail,staff,requestKey(key),version,action,finding,reason,observed,due,
                    lateCheckoutNow().toLocalDateTime(),contact,room,checked,nextCheck);
            return null;
        });
    }

    public void reviewDepartureFee(int id,int detail,int admin,String key,String version,String action,String reason,
            BigDecimal quotedFee,LocalDate due,LocalDateTime next,String feeBasis,LocalDateTime feeObserved,LocalDate feeDay)throws SQLException {
        transaction(c -> {
            RoomDepartureDAO.reviewFee(c,id,detail,admin,requestKey(key),version,action,reason,quotedFee,due,next,lateCheckoutNow().toLocalDateTime(),feeBasis,feeObserved,feeDay);
            return null;
        });
    }

    public void recordDepartureFollowUp(int id, int staff, String key, String version, String finding,
            String details, LocalDateTime verifiedHandover, LocalDateTime inspectedAt) throws SQLException {
        String token = requestKey(key);
        String message = note(details);
        require(Set.of("unreachable", "still_in", "vacant_unknown", "vacant_verified").contains(finding),
                "Chọn kết quả xác minh.");
        transaction(c -> {
            String action = "departure_follow_up";
            LocalDateTime now = lateCheckoutNow().toLocalDateTime();
            LateCheckoutSchedule stay = followUpStay(c, id, staff, "staff", now);
            if (already(c, id, staff, token, action)) {
                return null;
            }
            LateCheckoutSchedule.State late = stay.state(c, id);
            Map<String, Object> previous = departureFollowUp(c, id, stay.date);
            require(!RoomDepartureDAO.installed(c)||!previous.isEmpty(),"Tải lại để xác minh từng phòng.");
            require(late.handoverUtc == null && previous.get("ReviewedAt") == null,
                    "Ca bàn giao đã được chốt.");
            require(Objects.equals(previous.get("RequestKey"), version),
                    "Ca bàn giao vừa thay đổi. Tải lại để xem ghi nhận mới nhất.");
            require(!"vacant_unknown".equals(previous.get("Finding")) || finding.startsWith("vacant_"),
                    "Phòng đã được xác nhận trống. Hãy bổ sung giờ bàn giao đã xác minh hoặc chờ duyệt.");
            BigDecimal fee = BigDecimal.ZERO;
            LocalDateTime inspectedUtc = null;
            if ("vacant_unknown".equals(finding)) {
                require(inspectedAt != null && !inspectedAt.toLocalDate().isBefore(stay.date)
                        && !inspectedAt.isAfter(now), "Nhập giờ kiểm tra phòng, từ ngày trả đến hiện tại.");
                inspectedUtc = inspectedAt.atZone(ReportPeriod.HOTEL_ZONE)
                        .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
            }
            if ("vacant_verified".equals(finding)) {
                require(verifiedHandover != null && !verifiedHandover.toLocalDate().isBefore(stay.date)
                        && !verifiedHandover.isAfter(now), "Nhập giờ bàn giao đã xác minh, từ ngày trả đến hiện tại.");
                fee = saveDepartureHandover(c, id, staff, token, stay, late, verifiedHandover);
            }
            int updated = execute(c, "UPDATE BookingDepartureFollowUp SET ResolvedByExtension=0,Finding=?,Note=?,ObservedAt=SYSUTCDATETIME(),"
                    + "ObservedBy=?,RequestKey=?,CheckedAt=COALESCE(?,CheckedAt) WHERE BookingID=? AND CheckoutDate=?",
                    finding, message, staff, token, inspectedUtc, id, stay.date);
            if (updated == 0) {
                execute(c, "INSERT BookingDepartureFollowUp(BookingID,CheckoutDate,Finding,Note,ObservedAt,ObservedBy,RequestKey,CheckedAt)"
                        + " VALUES(?,?,?,?,SYSUTCDATETIME(),?,?,?)", id, stay.date, finding, message, staff, token, inspectedUtc);
            }
            event(c, id, staff, token, action, message, fee);
            return null;
        });
    }

    public void reviewUnverifiedDeparture(int id, int reviewer, String key, String version, String reason)
            throws SQLException {
        String token = requestKey(key);
        String message = note(reason);
        transaction(c -> {
            String action = "departure_fee_waived";
            LateCheckoutSchedule stay = followUpStay(c, id, reviewer, "admin", lateCheckoutNow().toLocalDateTime());
            if (already(c, id, reviewer, token, action)) {
                return null;
            }
            require(stay.state(c, id).handoverUtc == null, "Đã xác minh được giờ bàn giao. Kiểm tra phụ phí mới.");
            int updated = execute(c, "UPDATE BookingDepartureFollowUp SET ReviewedAt=SYSUTCDATETIME(),ReviewedBy=?,ReviewNote=?"
                    + " WHERE BookingID=? AND CheckoutDate=? AND RequestKey=? AND Finding='vacant_unknown' AND ReviewedAt IS NULL",
                    reviewer, message, id, stay.date, version);
            require(updated == 1, "Ghi nhận đã thay đổi hoặc ca này đã được duyệt.");
            event(c, id, reviewer, token, action, message, BigDecimal.ZERO);
            return null;
        });
    }

    private static LateCheckoutSchedule followUpStay(Connection c, int id, int userId, String role, LocalDateTime now)
            throws SQLException {
        require(money(c, "SELECT COUNT_BIG(*) FROM [User] WITH(HOLDLOCK) WHERE UserID=? AND Role=?"
                + " AND AccountStatus='active'", userId, role).signum() == 1, "Tài khoản không có quyền xử lý ca này.");
        require("checked_in".equals(booking(c, id, true).status), "Đơn đã rời danh sách lưu trú.");
        require(!hasExtensionHold(c, id), "Hãy xử lý lượt giữ gia hạn trước.");
        require(departureFollowUpInstalled(c) && LateCheckoutSchedule.installed(c),
                "Cần chạy migration theo dõi bàn giao.");
        LateCheckoutSchedule stay = LateCheckoutSchedule.load(c, id);
        require(stay != null && now.isAfter(stay.date.atTime(stay.state(c, id).deadline())),
                "Đơn chưa quá hạn hoặc thông tin phòng chưa đầy đủ.");
        return stay;
    }

    private static boolean departureFollowUpInstalled(Connection c) throws SQLException {
        return money(c, "SELECT CASE WHEN OBJECT_ID(N'dbo.BookingDepartureFollowUp', N'U') IS NULL THEN 0 ELSE 1 END")
                .signum() == 1;
    }

    private static Map<String, Object> departureFollowUp(Connection c, int id, LocalDate checkout) throws SQLException {
        if (!departureFollowUpInstalled(c)) {
            return Map.of();
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT Finding,RequestKey,ReviewedAt,ReviewNote"
                + " FROM BookingDepartureFollowUp WHERE BookingID=? AND CheckoutDate=? AND ResolvedByExtension=0")) {
            bind(ps, id, checkout);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Map.of();
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("Finding", rs.getString(1));
                row.put("RequestKey", rs.getString(2));
                row.put("ReviewedAt", rs.getObject(3));
                row.put("ReviewNote", rs.getString(4));
                return row;
            }
        }
    }

    private static Object departureFinding(Connection c, int id, LocalDate checkout) throws SQLException {
        return departureFollowUp(c, id, checkout).get("Finding");
    }

    private static BigDecimal validateLateCheckoutApproval(Connection c, int id, LateCheckoutSchedule stay,
            LocalTime requested, LocalDateTime now) throws SQLException {
        LateCheckoutSchedule.State state = stay.state(c, id);
        require(state.handoverUtc == null, "Đã ghi nhận bàn giao phòng.");
        require(!"vacant_unknown".equals(departureFinding(c, id, stay.date)), "Phòng đã được xác nhận trống.");
        RoomDepartureDAO.guard(c,id,stay.date,null);
        require(state.approved == null, "Đơn đã có giờ trả muộn được duyệt.");
        require(requested != null && requested.isAfter(LateCheckoutPolicy.STANDARD)
                && requested.getSecond() == 0 && requested.getNano() == 0
                && stay.date.atTime(requested).isAfter(now),
                "Chọn giờ trong ngày trả phòng, sau " + LateCheckoutPolicy.STANDARD + " và sau thời điểm hiện tại.");
        List<String> conflicts = stay.conflicts(c, id, stay.date.atTime(requested), now);
        require(conflicts.isEmpty(), "Không đủ " + LateCheckoutPolicy.cleaningMinutes()
                + " phút để dọn phòng. " + String.join(" ", conflicts));
        return LateCheckoutPolicy.fee(stay.nightlyTotal, requested);
    }

    private ZonedDateTime lateCheckoutNow() {
        return ZonedDateTime.now(lateCheckoutClock).withZoneSameInstant(ReportPeriod.HOTEL_ZONE)
                .truncatedTo(ChronoUnit.SECONDS);
    }

    private void requireLateCheckoutHandover(Connection c, int id, LocalDate today) throws SQLException {
        LateCheckoutSchedule stay = LateCheckoutSchedule.load(c, id);
        if (stay == null || stay.date.isAfter(today)
                || (stay.date.isBefore(today) && !departureFollowUpInstalled(c))) {
            return;
        }
        RoomDepartureDAO.guard(c,id,stay.date,null);
        boolean past = stay.date.isBefore(today);
        boolean late = past || lateCheckoutNow().toLocalTime().isAfter(LateCheckoutPolicy.STANDARD);
        if (!LateCheckoutSchedule.installed(c)) {
            require(!late, "Cần chạy migration trả phòng muộn để ghi nhận bàn giao và quyết toán.");
            return;
        }
        LateCheckoutSchedule.State state = stay.state(c, id);
        Map<String, Object> followUp = departureFollowUp(c, id, stay.date);
        require(state.handoverUtc != null || followUp.get("ReviewedAt") != null || (!late && state.approved == null),
                "Ghi nhận giờ bàn giao ở mục Trả phòng muộn trước khi xác nhận trả phòng.");
    }

    static String rentalReturnPredicate(boolean stayChargesAvailable) {
        return stayChargesAvailable
                ? "EXISTS (SELECT 1 FROM StayCharge s WHERE s.BookingDetailID=d.BookingDetailID"
                        + " AND s.Kind='rental' AND s.StockReleased=0)"
                : "1=0";
    }

    public String returnRooms(int id, int staff, String key, String[] selection, boolean earlyAccepted, boolean equipmentReturned,
            String input, String reason) throws SQLException {
        return returnRooms(id,staff,key,selection,earlyAccepted,equipmentReturned,input,reason,null,false);
    }

    public String releaseVerifiedRoom(int id,int staff,String key,int detail,String version,boolean equipmentReturned) throws SQLException {
        return returnRooms(id,staff,key,new String[]{Integer.toString(detail)},false,equipmentReturned,null,null,requestKey(version),false);
    }

    public String stageVerifiedRoom(int id,int staff,String key,int detail,String version,boolean equipmentReturned) throws SQLException {
        return returnRooms(id,staff,key,new String[]{Integer.toString(detail)},false,equipmentReturned,null,null,requestKey(version),true);
    }

    private String returnRooms(int id,int staff,String key,String[] selection,boolean earlyAccepted,boolean equipmentReturned,
            String input,String reason,String version,boolean stageOnly) throws SQLException {
        require(selection != null && selection.length > 0, "Chọn phòng bàn giao.");
        java.util.Set<Integer> chosen = new java.util.TreeSet<>();
        for (String raw : selection) chosen.add(Integer.valueOf(raw));
        String token = requestKey(key);
        return transaction(c -> {
            actor(c, staff);
            OnlineCheckInDAO.lockRoomTypes(c, id);
            BookingRow booking = booking(c, id, true);
            if (already(c, id, staff, token, "check_out")) return "Đã ghi nhận lượt bàn giao này.";
            requireInHouse(c, id);
            require(!hasExtensionHold(c, id), "Hủy hoặc hoàn tất lượt giữ gia hạn trước.");
            require(version!=null ? RoomDepartureDAO.installed(c)
                    : money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND CreatedByUserID IS NULL AND OnlineDepositPolicy=1",id).signum()>0,
                    "Kiểm tra lại kênh đặt phòng và thao tác bàn giao.");
            boolean followUpV2=RoomDepartureDAO.followUpInstalled(c);
            require(!stageOnly||followUpV2,"Cần cập nhật luồng theo dõi bàn giao.");
            LocalDateTime now = lateCheckoutNow().toLocalDateTime();
            LocalDateTime actual = now;
            String note = "";
            if (input != null && !input.isBlank()) {
                try { actual = LocalDateTime.parse(input); }
                catch (java.time.DateTimeException e) { throw new IllegalArgumentException("Giờ bàn giao không hợp lệ."); }
                require(!actual.isAfter(now) && reason != null && !reason.isBlank() && reason.length() <= 150,
                        "Kiểm tra giờ bàn giao và ghi lý do xác minh.");
                note = " · " + reason.trim();
            }
            LocalDateTime utc = actual.atZone(ReportPeriod.HOTEL_ZONE).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
            int active = money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND StayStartedAt IS NOT NULL AND StayEndedAt IS NULL",id).intValueExact();
            int waiting = money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND StayStartedAt IS NULL AND MissedAt IS NULL",id).intValueExact();
            BigDecimal extra = BigDecimal.ZERO;
            boolean trackedSingle=false;
            java.util.List<Integer> numbers = new java.util.ArrayList<>();
            String rentalReturn = rentalReturnPredicate(StayChargeDAO.installed(c));
            for (int detail : chosen) {
                RoomEquipmentDAO.requireChecked(c, id, detail);
                if(version!=null&&RoomOperationsDAO.installed(c)) {
                    require(money(c,"SELECT COUNT(*) FROM dbo.RoomEquipmentInspection i JOIN dbo.RoomOperationTask t "
                            +"ON t.BookingDetailID=i.BookingDetailID AND t.Kind='checkout' AND t.CheckedAt IS NOT NULL "
                            +"WHERE i.BookingDetailID=? AND i.CheckedAt IS NOT NULL",detail).signum()==1,
                            "Hoàn tất báo cáo kiểm tra bàn giao của phòng trước khi chốt trả phòng.");
                }
                try (PreparedStatement ps = c.prepareStatement("SELECT d.RoomNumber,"+StayExtensionDAO.LAST_RATE+",d.CheckOutDate,d.StayStartedAt,d.HandedBackAt,"
                        + "l.HandedOverAt,CASE WHEN " + rentalReturn + " THEN 1 ELSE 0 END AS HasRental "
                        + "FROM BookingDetail d WITH(UPDLOCK,HOLDLOCK) LEFT JOIN BookingLateCheckout l ON l.BookingID=d.BookingID AND l.CheckoutDate=d.CheckOutDate "
                        + "WHERE d.BookingID=? AND d.BookingDetailID=? AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL")) {
                    bind(ps,id,detail);
                    try (ResultSet rs = ps.executeQuery()) {
                        require(rs.next(), "Phòng chưa nhận hoặc đã trả. Tải lại đơn.");
                        numbers.add(rs.getInt(1));
                        require(!rs.getBoolean("HasRental") || equipmentReturned,
                                "Đối chiếu thiết bị và xác nhận đã nhận lại trước khi trả phòng.");
                        if (rs.getObject(5) != null) {
                            if(version!=null) {
                                var saved=RoomDepartureDAO.current(c,detail,rs.getObject(3,LocalDate.class));
                                require(RoomDepartureDAO.ready((String)saved.get("Finding")) && version.equals(saved.get("RequestKey")),
                                        "Hồ sơ đã thay đổi. Tải lại danh sách.");
                            }
                            continue;
                        }
                        LocalDate due = rs.getObject(3,LocalDate.class);
                        LocalDateTime prior = rs.getObject(6,LocalDateTime.class);
                        Map<String,Object> follow = departureFollowUp(c,id,due);
                        require(!"vacant_unknown".equals(follow.get("Finding")) || follow.get("ReviewedAt") != null,
                                "Chờ duyệt bàn giao chưa xác minh.");
                        var record=RoomDepartureDAO.current(c,detail,due);
                        String state=(String)record.get("Finding");
                        require(!"vacant_unknown".equals(state)&&!"recheck".equals(state),"Cần xác minh hoặc duyệt giờ bàn giao.");
                        boolean confirmed=RoomDepartureDAO.ready(state);
                        require(version==null || (confirmed && version.equals(record.get("RequestKey"))),"Hồ sơ đã thay đổi.");
                        if(confirmed&&followUpV2&&RoomOperationsDAO.installed(c)) {
                            require(money(c,"SELECT COUNT(*) FROM dbo.RoomEquipmentInspection i JOIN dbo.RoomOperationTask t "
                                    +"ON t.BookingDetailID=i.BookingDetailID AND t.Kind='checkout' AND t.CheckedAt IS NOT NULL "
                                    +"WHERE i.BookingDetailID=? AND i.CheckedAt IS NOT NULL",detail).signum()==1,
                                    "Hoàn tất báo cáo kiểm tra bàn giao của phòng trước khi trả phòng.");
                        }
                        if(confirmed&&chosen.size()==1) trackedSingle=true;
                        require(!booking.offline||confirmed,"Cần xác minh từng phòng trước.");
                        if(prior==null && confirmed){
                            LocalDateTime verified=((Timestamp)record.get("ObservedLocal")).toLocalDateTime();
                            prior=verified.atZone(ReportPeriod.HOTEL_ZONE).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
                            if("vacant_verified".equals(state))
                                extra=extra.add(LateCheckoutPolicy.overdue(rs.getBigDecimal(2),due,verified));
                        }
                        if (prior == null && follow.get("ReviewedAt") == null) {
                            require(!utc.isBefore(rs.getObject(4,LocalDateTime.class)), "Bàn giao trước giờ nhận phòng.");
                            require(!actual.toLocalDate().isBefore(due) || earlyAccepted, "Xác nhận chính sách trả sớm.");
                            if (!actual.toLocalDate().isBefore(due))
                                extra = extra.add(LateCheckoutPolicy.overdue(rs.getBigDecimal(2),due,actual));
                        }
                        execute(c,"UPDATE BookingDetail SET HandedBackAt=? WHERE BookingID=? AND BookingDetailID=?",prior == null ? utc : prior,id,detail);
                    }
                }
            }
            if (extra.signum()>0) {
                if(version!=null||trackedSingle) {
                    execute(c,"INSERT StayCharge(BookingID,BookingDetailID,Kind,Status,Title,Quantity,UnitPrice,Amount,CreatedBy,RequestKey) VALUES(?,?,'service','posted',?,1,?,?,?,?)",
                            id,chosen.iterator().next(),"Trả muộn " + numbers,extra,extra,staff,token);
                } else {
                    execute(c,"INSERT StayCharge(BookingID,Kind,Status,Title,Quantity,UnitPrice,Amount,CreatedBy,RequestKey) VALUES(?,'service','posted',?,1,?,?,?,?)",
                            id,"Trả muộn " + numbers,extra,extra,staff,token);
                }
                execute(c,"UPDATE Booking SET TotalPrice=TotalPrice+? WHERE BookingID=?",extra,id);
            }
            if(stageOnly) {
                event(c,id,staff,token,"check_out","Đã chốt bàn giao và phụ phí " + numbers,extra);
                return "Đã chốt bàn giao và phụ phí. Kiểm tra bảng quyết toán rồi xác nhận trả phòng.";
            }
            boolean last = active == chosen.size() && waiting == 0;
            boolean unresolved = money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND MissedAt IS NOT NULL AND MissedReduction IS NULL",id).signum()>0;
            boolean outstanding = RoomDepartureDAO.hasPendingFee(c,id) || unresolved || money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND ExtensionReview=1",id).signum()>0 || booking.total.add(extra).compareTo(paid(c,id)) > 0 || hasPendingDamage(c,id);
            boolean exception = money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND FolioOwner IS NOT NULL AND FolioDue>=?",id,ReportPeriod.today()).signum()>0;
            if (last && outstanding && !exception) {
                event(c,id,staff,token,"check_out","Đã ghi giờ bàn giao " + numbers + note,extra);
                return "Đã ghi nhận bàn giao và các khoản phí phát sinh. Cần xử lý khoản còn mở hoặc Admin nhận theo dõi quyết toán trước khi trả phòng.";
            }
            for (int detail : chosen) {
                execute(c,"UPDATE Room SET NeedsCleaning=1 WHERE RoomNumber=(SELECT RoomNumber FROM BookingDetail WHERE BookingID=? AND BookingDetailID=?)",id,detail);
                execute(c,"UPDATE BookingDetail SET StayEndedAt=HandedBackAt WHERE BookingID=? AND BookingDetailID=?",id,detail);
            }
            if (last) {
                RoomEquipmentDAO.requireChecked(c, id, null);
                boolean balanced = !unresolved && !StayExtensionDAO.pending(c,id) && money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND FolioReason IS NOT NULL",id).signum()==0 && !outstanding && booking.total.add(extra).compareTo(paid(c,id)) == 0 && !exception;
                execute(c,"UPDATE Booking SET Status=?,ActualCheckOutAt=(SELECT MAX(StayEndedAt) FROM BookingDetail WHERE BookingID=?) WHERE BookingID=?",
                        balanced ? "completed" : "checked_out",id,id);
                if (balanced) event(c,id,staff,UUID.randomUUID().toString(),"complete","Đã quyết toán khi trả phòng.",BigDecimal.ZERO);
            }
            else execute(c,"UPDATE Booking SET ActualGuestCount=(SELECT NULLIF(SUM(ActualGuestCount),0) FROM BookingDetail WHERE BookingID=? AND StayEndedAt IS NULL) WHERE BookingID=?",id,id);
            event(c,id,staff,token,"check_out","Trả phòng " + numbers + (equipmentReturned ? " · Đã nhận lại thiết bị" : "") + note,extra);
            return "Đã trả phòng " + numbers + ". Chờ dọn.";
        });
    }

    public void checkOut(int id, int staff, String key) throws SQLException {
        checkOut(id, staff, key, false);
    }

    public void checkOut(int id, int staff, String key, boolean earlyCheckoutAccepted) throws SQLException {
        final String token = requestKey(key);
        transaction(c -> {
            actor(c, staff);
            BookingRow b = booking(c, id, true);
            if (already(c, id, staff, token, "check_out")) {
                return null;
            }
            require("checked_in".equals(b.status), "Đơn chưa nhận phòng.");
            RoomEquipmentDAO.requireChecked(c, id, null);
            require(money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND (StayStartedAt IS NULL OR StayEndedAt IS NOT NULL OR HandedBackAt IS NOT NULL)",id).signum()==0,
                    "Trả các phòng còn lại từ chi tiết đơn.");
            require(!hasExtensionHold(c, id), "Hãy hoàn tất hoặc hủy lượt giữ gia hạn trước khi trả phòng.");
            requireSettledPayments(c, id);
            BigDecimal remaining = b.total.subtract(paid(c, id));
            require(remaining.signum() <= 0, "Còn công nợ " + remaining.stripTrailingZeros().toPlainString()
                    + " VND. Thu đủ tiền trước khi trả phòng.");
            LocalDate today = lateCheckoutNow().toLocalDate();
            boolean early = false;
            int roomCount = 0;
            try (PreparedStatement ps = c.prepareStatement("SELECT d.CheckInDate,d.CheckOutDate FROM BookingDetail d "
                    + "JOIN Room r WITH(UPDLOCK,HOLDLOCK) ON r.RoomNumber=d.RoomNumber WHERE d.BookingID=? ORDER BY r.RoomNumber")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDate from = rs.getObject(1, LocalDate.class);
                        LocalDate to = rs.getObject(2, LocalDate.class);
                        require(from != null && to != null && to.isAfter(from), "Lịch lưu trú không hợp lệ. Kiểm tra booking.");
                        require(!today.isBefore(from), "Chưa đến ngày nhận phòng. Kiểm tra trạng thái booking.");
                        early |= today.isBefore(to);
                        roomCount++;
                    }
                }
            }
            require(roomCount > 0, "Booking không có phòng để trả.");
            require(b.offline || roomCount == 1, "Dùng thao tác trả từng phòng tại chi tiết đơn.");
            require(!early || earlyCheckoutAccepted,
                    "Khách trả sớm. Cần xác nhận đã thông báo chính sách giữ nguyên tiền phòng trước khi trả.");
            if (!early) {
                requireLateCheckoutHandover(c, id, today);
            }
            execute(c, "UPDATE r SET NeedsCleaning=1 FROM Room r JOIN BookingDetail d ON d.RoomNumber=r.RoomNumber WHERE d.BookingID=?", id);
            execute(c, "UPDATE BookingDetail SET StayEndedAt=SYSUTCDATETIME() WHERE BookingID=?", id);
            execute(c, "UPDATE Booking SET Status='checked_out',ActualCheckOutAt=SYSUTCDATETIME() WHERE BookingID=?", id);
            event(c, id, staff, token, "check_out", early
                    ? "Khách trả sớm ngày " + today + "; đã thông báo giữ nguyên tiền phòng. Phòng chờ dọn."
                    : "Đã quyết toán và trả phòng ngày " + today + "; phòng chờ dọn.", BigDecimal.ZERO);
            return null;
        });
    }

    public void complete(int id, int staff, String key) throws SQLException {
        final String token = requestKey(key);
        transaction(c -> {
            actor(c, staff);
            BookingRow b = booking(c, id, true);
            if (already(c, id, staff, token, "complete")) {
                return null;
            }
            require("checked_out".equals(b.status), "Chỉ hoàn tất hồ sơ sau khi khách trả phòng.");
            RoomEquipmentDAO.requireChecked(c, id, null);
            requireSettledPayments(c, id);
            BigDecimal balance = b.total.subtract(paid(c, id));
            require(balance.signum() <= 0, "Còn tiền phải thu. Hãy quyết toán trước khi hoàn tất hồ sơ.");
            require(balance.signum() == 0, "Còn tiền cần hoàn. Hãy quyết toán trước khi hoàn tất hồ sơ.");
            require(!StayExtensionDAO.pending(c,id), "Còn yêu cầu hoàn hoặc giảm phí gia hạn chờ duyệt.");
            require(!hasPendingDamage(c, id), "Còn khoản bồi thường chờ duyệt.");
            require(money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND ExtensionReview=1",id).signum()==0, "Còn tiền gia hạn chờ đối soát.");
            require(money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND MissedAt IS NOT NULL AND MissedReduction IS NULL",id).signum()==0, "Còn phòng vắng chờ đối soát.");
            require(money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND FolioReason IS NOT NULL AND FolioOwner IS NULL",id).signum()==0,
                    "Quản trị viên cần đối soát phòng vắng trước khi hoàn tất.");
            require(!RoomDepartureDAO.hasPendingFee(c,id),"Còn phụ phí trả muộn chưa xử lý tại Theo dõi bàn giao.");
            execute(c, "UPDATE Booking SET Status='completed',FolioOwner=NULL,FolioDue=NULL,FolioReason=NULL WHERE BookingID=?", id);
            event(c, id, staff, token, "complete", "Hoàn tất hồ sơ lưu trú.", BigDecimal.ZERO);
            return null;
        });
    }

    private static boolean hasPendingDamage(Connection c, int id) throws SQLException {
        return StayChargeDAO.installed(c) && money(c, "SELECT COUNT_BIG(*) FROM StayCharge"
                + " WHERE BookingID=? AND Kind='damage' AND Status='pending'", id).signum() > 0;
    }

    public void charge(int id, int staff, String key, String description, BigDecimal amount) throws SQLException {
        final String token = requestKey(key), detail = note(description);
        require(amount != null && amount.signum() > 0 && amount.compareTo(new BigDecimal("1000000000")) <= 0 && amount.stripTrailingZeros().scale() <= 0, "Khoản phát sinh phải từ 1 đến 1 tỷ VND, không có phần lẻ.");
        transaction(c -> {
            actor(c, staff);
            BookingRow b = booking(c, id);
            if (already(c, id, staff, token, "charge")) {
                return null;
            }
            require("confirmed".equals(b.status) || "checked_in".equals(b.status), "Chỉ thêm phát sinh trước khi trả phòng.");
            execute(c, "INSERT OfflineCharge(BookingID,Description,Amount,CreatedByUserID,RequestKey) VALUES(?,?,?,?,?)", id, detail, amount, staff, token);
            execute(c, "UPDATE Booking SET TotalPrice=TotalPrice+? WHERE BookingID=?", amount, id);
            event(c, id, staff, token, "charge", detail, amount);
            return null;
        });
    }

    public void cancel(int id, int staff, String key, String reason) throws SQLException {
        final String token = requestKey(key), detail = note(reason);
        require(detail.length() <= 255, "Lý do hủy tối đa 255 ký tự.");
        transaction(c -> {
            actor(c, staff);
            BookingRow b = booking(c, id);
            if (already(c, id, staff, token, "cancel")) {
                return null;
            }
            require("pending".equals(b.status) || "confirmed".equals(b.status), "Không hủy đơn đã nhận/trả phòng.");
            BigDecimal received = paid(c, id), fee = BigDecimal.ZERO;
            LocalDate arrival;
            try (PreparedStatement ps = c.prepareStatement("SELECT MIN(CheckInDate) FROM BookingDetail WHERE BookingID=?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    arrival = rs.getObject(1, LocalDate.class);
                }
            }
            require(arrival != null, "Thiếu thông tin ngày nhận phòng.");
            if (!ReportPeriod.today().isBefore(arrival)) {
                fee = b.total.multiply(BigDecimal.valueOf(b.percent)).divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING).min(received);
            }
            BigDecimal refund = received.subtract(fee);
            require(money(c, "SELECT COUNT_BIG(*) FROM Payment WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND PaymentStatus='pending'", id).signum() == 0, "Có thanh toán online đang chờ; cần đối soát trước khi hủy.");
            execute(c, "UPDATE Booking SET Status='cancelled',CancellationDate=SYSDATETIME(),CancellationReason=? WHERE BookingID=?", detail, id);
            if (refund.signum() > 0) {
                execute(c, "INSERT OfflineRefund(BookingID,Amount,Fee) VALUES(?,?,?)", id, refund, fee);
            }
            event(c, id, staff, token, "cancel", detail + "; phí giữ lại: " + fee.toPlainString(), refund);
            return null;
        });
    }

    public void refund(int id, int staff, String key, String method, String bankReference) throws SQLException {
        final String token = requestKey(key), ref = reference(method, bankReference);
        transaction(c -> {
            actor(c, staff);
            BookingRow b = booking(c, id);
            if (already(c, id, staff, token, "refund")) {
                return null;
            }
            require("cancelled".equals(b.status), "Chỉ hoàn tiền cho đơn đã hủy.");
            BigDecimal amount;
            try (PreparedStatement ps = c.prepareStatement("SELECT Amount FROM OfflineRefund WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND Status='pending'")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    require(rs.next(), "Không có khoản chờ hoàn hoặc đã hoàn tiền.");
                    amount = rs.getBigDecimal(1);
                }
            }
            allocateCounterRefund(c, id, amount);
            execute(c, "UPDATE OfflineRefund SET Status='completed',Method=?,Reference=?,PaidByUserID=?,CompletedAt=SYSUTCDATETIME() WHERE BookingID=?", method, ref, staff, id);
            event(c, id, staff, token, "refund", method + (ref == null ? "" : " / " + ref), amount);
            return null;
        });
    }

    static void allocateCounterRefund(Connection c, int id, BigDecimal amount) throws SQLException {
        BigDecimal remaining = amount;
        try (PreparedStatement ps = c.prepareStatement("SELECT PaymentID,Amount,COALESCE(RefundedAmount,0) Refunded"
                + " FROM Payment WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND PaymentStatus='paid' ORDER BY PaymentID")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next() && remaining.signum() > 0) {
                    BigDecimal allocation = rs.getBigDecimal(2).subtract(rs.getBigDecimal(3)).min(remaining);
                    execute(c, "UPDATE Payment SET RefundedAmount=COALESCE(RefundedAmount,0)+?,"
                            + "PaymentStatus=CASE WHEN COALESCE(RefundedAmount,0)+?>=Amount THEN 'refunded' ELSE 'paid' END"
                            + " WHERE PaymentID=?", allocation, allocation, rs.getInt(1));
                    remaining = remaining.subtract(allocation);
                }
            }
        }
        require(remaining.signum() == 0, "Số dư giao dịch không đủ để hoàn; cần đối soát.");
    }

    public void clean(int id, int staff, String key, int roomNumber) throws SQLException {
        final String token = requestKey(key);
        transaction(c -> {
            require(!RoomOperationsDAO.installed(c), "Mở báo cáo dọn phòng sau checkout để xác nhận đầy đủ.");
            actor(c, staff);
            BookingRow b = booking(c, id, true);
            if (already(c, id, staff, token, "clean")) {
                return null;
            }
            require("checked_out".equals(b.status) || "completed".equals(b.status)
                    || ("checked_in".equals(b.status) && money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND RoomNumber=? AND StayEndedAt IS NOT NULL",id,roomNumber).signum()>0),
                    "Chỉ xác nhận dọn phòng sau khi khách trả phòng.");
            // The room lock also protects against check-in and duplicate cleaning confirmations.
            require(!rows(c, "SELECT r.RoomNumber FROM Room r WITH(UPDLOCK,HOLDLOCK)"
                    + " WHERE r.RoomNumber=? AND EXISTS(SELECT 1 FROM BookingDetail d"
                    + " WHERE d.BookingID=? AND d.RoomNumber=r.RoomNumber AND d.IsProvisionalRoom=0)", roomNumber, id).isEmpty(),
                    "Phòng không thuộc lượt trả này.");
            Map<String, Object> room = departureRooms(c, id, roomNumber).get(0);
            require(!Boolean.TRUE.equals(room.get("NewerStay")), "Đã có lượt trả phòng mới hơn. Hãy mở đúng đơn để xác nhận.");
            require(!Boolean.TRUE.equals(room.get("Occupied")), "Phòng đang có khách.");
            if (execute(c, "UPDATE Room SET NeedsCleaning=0 WHERE RoomNumber=? AND NeedsCleaning=1", roomNumber) == 1) {
                execute(c, "INSERT RoomServiceEvent(RoomNumber,ActorUserID) VALUES(?,?)", roomNumber, staff);
                event(c, id, staff, token, "clean", "Đã dọn và kiểm tra phòng #" + roomNumber + ".", BigDecimal.ZERO);
            }
            return null;
        });
    }

    private static List<Map<String, Object>> departureRooms(Connection c, int id, Integer roomNumber) throws SQLException {
        String sql = "SELECT r.RoomNumber,r.Status,r.NeedsCleaning,"
                + RoomOperationsDAO.repairFlag(c,"r") + " AS NeedsRepair,"
                + " CAST(CASE WHEN nextStay.CheckoutAt IS NULL THEN 0 ELSE 1 END AS bit) AS NewerStay,"
                + " CAST(CASE WHEN EXISTS(SELECT 1 FROM BookingDetail od JOIN Booking ob ON ob.BookingID=od.BookingID"
                + " WHERE od.RoomNumber=r.RoomNumber AND od.IsProvisionalRoom=0 AND od.StayEndedAt IS NULL AND ob.Status='checked_in')"
                + " THEN 1 ELSE 0 END AS bit) AS Occupied,"
                + " FORMAT(DATEADD(MINUTE,420,cleaned.CreatedAt),'dd/MM/yyyy HH:mm','en-GB') AS CleanedAt"
                + " FROM Booking b JOIN BookingDetail currentStay ON currentStay.BookingID=b.BookingID JOIN Room r ON r.RoomNumber=currentStay.RoomNumber AND currentStay.StayEndedAt IS NOT NULL AND EXISTS(SELECT 1 FROM BookingDetail d"
                + " WHERE d.BookingID=b.BookingID AND d.RoomNumber=r.RoomNumber AND d.IsProvisionalRoom=0)"
                + " OUTER APPLY (SELECT MIN(nd.StayEndedAt) AS CheckoutAt FROM BookingDetail nd"
                + " JOIN Booking nb ON nb.BookingID=nd.BookingID WHERE nd.RoomNumber=r.RoomNumber AND nd.IsProvisionalRoom=0"
                + " AND nd.StayEndedAt>currentStay.StayEndedAt) nextStay"
                + " OUTER APPLY (SELECT TOP(1) e.CreatedAt FROM RoomServiceEvent e WHERE e.RoomNumber=r.RoomNumber"
                + " AND e.CreatedAt>=currentStay.StayEndedAt AND (nextStay.CheckoutAt IS NULL OR e.CreatedAt<nextStay.CheckoutAt)"
                + " ORDER BY e.CreatedAt DESC) cleaned WHERE b.BookingID=?";
        return roomNumber == null ? rows(c, sql + " ORDER BY r.RoomNumber", id)
                : rows(c, sql + " AND r.RoomNumber=?", id, roomNumber);
    }

    private static Map<String, Object> departureSettlement(Connection c, int id, BigDecimal total) throws SQLException {
        Map<String, Object> settlement = rows(c, "SELECT COALESCE(SUM(CASE WHEN PaymentStatus IN ('paid','refunded')"
                + " THEN Amount ELSE 0 END),0) AS Collected,"
                + " COALESCE(SUM(CASE WHEN PaymentStatus='refunded' THEN Amount WHEN PaymentStatus='paid'"
                + " THEN COALESCE(RefundedAmount,0) ELSE 0 END),0) AS Refunded,"
                + " COUNT(CASE WHEN PaymentStatus='pending' THEN 1 END) AS Pending"
                + " FROM Payment WHERE BookingID=?", id).get(0);
        settlement.put("Total", total);
        settlement.put("Balance", total.subtract((BigDecimal) settlement.get("Collected"))
                .add((BigDecimal) settlement.get("Refunded")));
        settlement.put("PendingDamage", hasPendingDamage(c, id));
        List<Map<String, Object>> confirmations = rows(c, "SELECT TOP(1) u.DisplayName AS Actor,"
                + " FORMAT(DATEADD(MINUTE,420,e.CreatedAt),'dd/MM/yyyy HH:mm','en-GB') AS ConfirmedAt"
                + " FROM OfflineBookingEvent e JOIN [User] u ON u.UserID=e.ActorUserID"
                + " WHERE e.BookingID=? AND e.Action='complete' ORDER BY e.EventID DESC", id);
        if (!confirmations.isEmpty()) settlement.putAll(confirmations.get(0));
        return settlement;
    }

    public Map<String, Object> checkInCustomer(int id) throws SQLException {
        String sql = "SELECT NULLIF(TRIM(CONCAT(c.LastName,N' ',c.FirstName)),N'') AS CustomerName,"
                + "NULLIF(TRIM(c.Phone),N'') AS CustomerPhone,NULLIF(TRIM(c.Email),N'') AS CustomerEmail,"
                + "NULLIF(TRIM(b.ContactName),N'') AS ContactName,"
                + "NULLIF(TRIM(b.ContactPhone),N'') AS ContactPhone,"
                + "NULLIF(TRIM(b.ContactEmail),N'') AS ContactEmail "
                + "FROM Booking b JOIN Customer c ON c.CustomerID=b.CustomerID "
                + "WHERE b.BookingID=? AND b.Status IN ('confirmed','checked_in')";
        try (Connection c = getConnection()) {
            List<Map<String, Object>> customers = rows(c, sql, id);
            return customers.isEmpty() ? Collections.emptyMap() : customers.get(0);
        }
    }

    public Map<String, Object> operations(int id) throws SQLException {
        Map<String, Object> data = new LinkedHashMap<>();
        try (Connection c = getConnection()) {
            data.put("customerId", money(c, "SELECT CustomerID FROM Booking WHERE BookingID=?", id).intValueExact());
            data.put("events", rows(c, "SELECT TOP(100) e.Action,e.Note,e.Amount,e.CreatedAt,"
                    + "FORMAT(DATEADD(MINUTE,420,e.CreatedAt),'dd/MM/yyyy HH:mm:ss','en-GB') AS CreatedAtVietnam,"
                    + "u.DisplayName Actor FROM OfflineBookingEvent e JOIN [User] u ON u.UserID=e.ActorUserID "
                    + "WHERE e.BookingID=? ORDER BY e.EventID DESC", id));
            data.put("payments", rows(c, "SELECT PaymentID,Amount,PaymentStatus,PaymentMethod,TransactionCode,CounterReference,PaymentDate,COALESCE(RefundedAmount,0) RefundedAmount FROM Payment WHERE BookingID=? ORDER BY PaymentID", id));
            data.put("rooms", rows(c, "SELECT d.BookingDetailID,CASE WHEN d.IsProvisionalRoom=0 THEN COALESCE(d.AssignedRoomNumber,d.RoomNumber) END AS RoomNumber,"
                    + "d.StayStartedAt,d.HandedBackAt,d.StayEndedAt,d.MissedAt,d.CheckInDate,d.CheckOutDate,d.GuestCount,d.BookedAdults,d.BookedChildren,d.ActualAdults,d.ActualChildren,d.ActualInfants,d.BookedInfants,"
                    + "CASE WHEN d.IsProvisionalRoom=0 THEN r.NeedsCleaning END AS NeedsCleaning,"
                    + "extType.Capacity AS ExtensionMaxAdults,extType.MaxChildren AS ExtensionMaxChildren,extType.MaxInfants AS ExtensionMaxInfants,extType.MaxTotalGuests AS ExtensionMaxTotal,"
                    + "d.BookedRoomTypeName AS RoomTypeName,d.PricePerNight FROM BookingDetail d "
                    + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber "
                    + "LEFT JOIN RoomType extType ON extType.RoomTypeID=r.RoomTypeID "
                    + "WHERE d.BookingID=? ORDER BY d.BookingDetailID", id));
            boolean earlyCheckout = false;
            for (Object value : (List<?>) data.get("rooms")) {
                Object end = ((Map<?, ?>) value).get("CheckOutDate");
                if (end != null && ReportPeriod.today().isBefore(LocalDate.parse(end.toString()))) {
                    earlyCheckout = true;
                }
            }
            data.put("earlyCheckout", earlyCheckout);
            data.put("departureStates",RoomDepartureDAO.checkoutStates(c,id));
            List<Map<String, Object>> stay = rows(c, "SELECT Status, CreatedByUserID, OnlineDepositPolicy, TotalPrice, ActualGuestCount, FolioReason, "
                    + "FORMAT(DATEADD(MINUTE,420,ActualCheckInAt),'dd/MM/yyyy HH:mm') AS CheckInTime "
                    + "FROM Booking WHERE BookingID=?", id);
            if (!stay.isEmpty()) {
                Map<String, Object> booking = stay.get(0);
                if (List.of("checked_out", "completed").contains(booking.get("Status"))
                        && (booking.get("CreatedByUserID") != null || Boolean.TRUE.equals(booking.get("OnlineDepositPolicy")))) {
                    data.put("departureSettlement", departureSettlement(c, id, (BigDecimal) booking.get("TotalPrice")));
                    data.put("departureRooms", departureRooms(c, id, null));
                }
                data.put("folioReason",booking.get("FolioReason"));
                data.put("online", booking.get("CreatedByUserID") == null);
                data.put("actualCheckInTime", booking.get("CheckInTime"));
                if (booking.get("CreatedByUserID") != null) {
                    boolean hasActualCounts = OfflineChildStayDAO.hasActualRoomGuestCount(c);
                    Map<Integer, Map<String, Object>> rooms = OfflineChildStayDAO.roomGuests(c, id, hasActualCounts);
                    int plannedGuests = 0;
                    int arrivedGuests = 0;
                    boolean missingCounts = false;
                    boolean allArrived = !rooms.isEmpty();
                    boolean allAssigned = !rooms.isEmpty();
                    boolean canEditRoom = false;
                    for (Map<String, Object> room : rooms.values()) {
                        int planned = (Integer) room.get("plannedGuests");
                        Integer arrived = (Integer) room.get("actualGuests");
                        int limit = (Integer) room.get("arrivalLimit");
                        boolean editable = limit > 0 && (arrived == null || arrived < limit);
                        room.put("canUpdateArrivals", editable);
                        plannedGuests += planned;
                        if (arrived != null) {
                            arrivedGuests += arrived;
                        }
                        missingCounts |= arrived == null;
                        allArrived &= arrived != null && arrived >= planned;
                        allAssigned &= room.get("roomNumber") != null && (arrived != null || editable);
                        canEditRoom |= editable;
                    }
                    data.put("actualGuestCount", missingCounts || rooms.isEmpty()
                            ? booking.get("ActualGuestCount") : arrivedGuests);
                    data.put("plannedGuestCount", plannedGuests);
                    data.put("missingRoomGuestCounts", missingCounts);
                    data.put("allGuestsArrived", allArrived);
                    data.put("canUpdateArrivals", hasActualCounts && allAssigned && canEditRoom
                            && "checked_in".equals(booking.get("Status")));
                    data.put("offlineRoomGuests", rooms);
                } else if (List.of("checked_in", "checked_out", "completed").contains(booking.get("Status"))) {
                    boolean hasActualCounts = OfflineChildStayDAO.hasActualRoomGuestCount(c);
                    data.put("onlineArrivalCountsUnavailable", !hasActualCounts);
                    if (hasActualCounts) {
                        OnlineStayArrivals arrivals = OnlineStayArrivals.load(c, id, (Integer) booking.get("ActualGuestCount"));
                        data.put("onlineArrivalRooms", arrivals.roomViews());
                        data.put("guestHistory", rows(c,"SELECT COALESCE(d.AssignedRoomNumber,d.RoomNumber) AS RoomNo,"
                                + "g.Adults,g.Children,g.Infants,g.ExpectedDeparture,g.ShortStay,g.Reason,"
                                + "DATEADD(hour,7,g.RecordedAt) AS LocalTime FROM GuestStayChange g"
                                + " JOIN BookingDetail d ON d.BookingDetailID=g.BookingDetailID WHERE d.BookingID=? ORDER BY g.ChangeID DESC",id));
                        data.put("onlineArrivalTotal", arrivals.recordedTotal());
                        data.put("onlineArrivalBookedTotal", arrivals.bookedTotal());
                        data.put("onlineArrivalMissing", arrivals.missingGuests());
                        data.put("onlineArrivalNeedsBaseline", arrivals.needsBaseline());
                        data.put("onlineArrivalCanUpdate", arrivals.canUpdate());
                        data.put("onlineArrivalOverLimit", arrivals.hasRecordedOverLimit());
                    }
                }
                if ("confirmed".equals(booking.get("Status")) || ("checked_in".equals(booking.get("Status"))
                        && Boolean.TRUE.equals(booking.get("OnlineDepositPolicy"))
                        && money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND StayStartedAt IS NULL AND MissedAt IS NULL",id).signum()>0)) {
                    try {
                        data.put("checkIn", OnlineCheckInDAO.preview(c, id));
                    } catch (IllegalArgumentException ex) {
                        data.put("checkInError", ex.getMessage());
                    }
                }
            }
            data.put("standardCheckIn", util.HotelStayHours.checkInLabel());
            data.put("standardCheckOut", util.HotelStayHours.checkOutLabel());
            List<Map<String, Object>> actualStay = rows(c, "SELECT CONVERT(date,DATEADD(MINUTE,420,ActualCheckOutAt)) ActualCheckoutDate FROM Booking WHERE BookingID=?", id);
            data.put("actualCheckoutDate", actualStay.isEmpty() ? null : actualStay.get(0).get("ActualCheckoutDate"));
            data.put("refunds", rows(c, "SELECT Amount,Fee,Status,Method,Reference,CompletedAt FROM OfflineRefund WHERE BookingID=?", id));
            data.put("charges", rows(c, "SELECT Description,Amount,CreatedAt FROM OfflineCharge WHERE BookingID=? ORDER BY ChargeID", id));
            boolean stayChargesAvailable = StayChargeDAO.installed(c);
            data.put("stayChargesAvailable", stayChargesAvailable);
            data.put("hasRentalReturns", money(c, "SELECT COUNT(*) FROM BookingDetail d WHERE d.BookingID=?"
                    + " AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL AND "
                    + rentalReturnPredicate(stayChargesAvailable), id).signum() > 0);
            data.put("hasAccount", money(c, "SELECT CASE WHEN UserID IS NULL THEN 0 ELSE 1 END FROM Customer WHERE CustomerID=(SELECT CustomerID FROM Booking WHERE BookingID=?)", id).signum() > 0);
        }
        return data;
    }

    static List<Map<String, Object>> rows(Connection c, String sql, Object... parameters) throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, parameters);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                        row.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i));
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
    }
}
