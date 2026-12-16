package dao;

import util.RoomOccupancySql;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Booking;
import model.BookingContact;
import model.BookingDetail;
import model.Customer;
import model.EquipmentRental;
import model.OnlineBookingDraft;
import model.RoomType;
import model.User;
import util.OnlineStayPolicy;
import util.ReportPeriod;

public class BookingDAO extends DBContext {

    /*
     * =========================================================
     * 1. GET ALL BOOKINGS
     * Used mainly for Staff/Admin booking management.
     * =========================================================
     */
    public List<Booking> getAll() {

        List<Booking> bookings = new ArrayList<>();

        String sql
                = "SELECT "
                + "b.BookingID, "
                + "b.BookingDate, "
                + "b.Status, "
                + "b.TotalPrice, "
                + "b.SpecialRequest, "
                + "b.CancellationDate, "
                + "b.CancellationReason, "
                + "c.CustomerID, "
                + "c.FirstName, "
                + "c.LastName, "
                + "c.Email, "
                + "c.Phone, "
                + "c.Country, "
                + "c.City, "
                + "c.Street, "
                + "c.Avatar, "
                + "u.UserID, "
                + "u.Username, "
                + "u.Password, "
                + "u.Role, "
                + "u.DisplayName "
                + "FROM Booking b "
                + "JOIN Customer c "
                + "ON b.CustomerID = c.CustomerID "
                + "LEFT JOIN [User] u "
                + "ON c.UserID = u.UserID "
                + "ORDER BY b.BookingDate DESC, b.BookingID DESC";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                User user = new User(
                        rs.getInt("UserID"),
                        rs.getString("Username"),
                        rs.getString("Password"),
                        rs.getString("Role")
                );

                user.setDisplayName(
                        rs.getString("DisplayName")
                );

                Customer customer = new Customer(
                        rs.getInt("CustomerID"),
                        rs.getString("FirstName"),
                        rs.getString("LastName"),
                        rs.getString("Email"),
                        rs.getString("Phone"),
                        rs.getString("Country"),
                        rs.getString("City"),
                        rs.getString("Street"),
                        rs.getString("Avatar"),
                        user
                );

                Booking booking = mapBooking(rs);
                booking.setCustomer(customer);

                /*
                 * Load BookingDetail records belonging
                 * to this Booking.
                 */
                booking.setDetails(
                        getBookingDetails(
                                conn,
                                booking.getId()
                        )
                );

                bookings.add(booking);
            }

        } catch (SQLException ex) {
            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);
        }

        return bookings;
    }

    private static void validateStay(
            LocalDate from,
            LocalDate to,
            int guests,
            LocalDate today
    ) {
        if (from == null
                || to == null
                || from.isBefore(today)
                || !to.isAfter(from)
                || to.isAfter(today.plusDays(730))
                || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 365
                || guests <= 0
                || guests > 1000) {
            throw new IllegalArgumentException(
                    "Ngày nhận từ hôm nay và trong 730 ngày tới; lưu trú 1–365 đêm; số khách từ 1 đến 1000."
            );
        }
    }

    private static BigDecimal lockAvailableRoomType(Connection conn, int typeId, LocalDate from,
            LocalDate to, int quantity, int guests) throws SQLException {
        validateStay(from, to, guests, util.ReportPeriod.today());
        if (quantity < 1 || quantity > guests) {
            throw new IllegalArgumentException("Số lượng phòng không hợp lệ.");
        }

        int guestsPerRoom = (guests + quantity - 1) / quantity;
        BigDecimal nightly;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT PricePerNight FROM RoomType WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE RoomTypeID=? AND IsActive=1 AND Capacity>=?")) {
            ps.setInt(1, typeId);
            ps.setInt(2, guestsPerRoom);
            try (ResultSet rows = ps.executeQuery()) {
                if (!rows.next()) {
                    throw new IllegalArgumentException("Hạng phòng không khả dụng hoặc vượt sức chứa.");
                }
                nightly = rows.getBigDecimal(1);
            }
        }

        if (RoomDAO.countAvailableRoomsByType(conn, from, to, typeId, guestsPerRoom) < quantity) {
            throw new IllegalArgumentException("Không đủ phòng loại đã chọn trong kỳ lưu trú.");
        }
        return nightly;
    }

    // Caller phải khóa và kiểm tra kho của hạng phòng trên cùng connection trước khi ghi.
    private int insertRoomTypeBooking(Connection conn, int customerId, int typeId, LocalDate from,
            LocalDate to, int quantity, int guests, BigDecimal nightly, String specialRequest) throws SQLException {
        long nights = java.time.temporal.ChronoUnit.DAYS.between(from, to);
        BigDecimal total = nightly.multiply(BigDecimal.valueOf(nights * quantity));
        List<Integer> rooms = RoomTypeInventory.load(conn, typeId, from, null).reserve(from, to, quantity);
        if (rooms.size() != quantity) {
            throw new IllegalArgumentException("Không đủ phòng loại đã chọn trong kỳ lưu trú.");
        }
        int bookingId = insertBooking(conn, customerId, total, specialRequest);
        insertBookingDetails(conn, bookingId, typeId, from, to, nightly, rooms, guests, specialRequest);
        return bookingId;
    }

    private int insertBooking(Connection conn, int customerId, BigDecimal total, String specialRequest) throws SQLException {
        String sql = "SET NOCOUNT ON; "
                    + "DECLARE @ids TABLE(ID INT); "
                    + "INSERT Booking("
                    + "CustomerID,TotalPrice,Status,SpecialRequest"
                    + ") OUTPUT INSERTED.BookingID INTO @ids "
                    + "VALUES(?,?,'pending',?); "
                    + "SELECT ID FROM @ids;";

        int id;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setBigDecimal(2, total);
            ps.setNString(3, specialRequest);


            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Missing BookingID");
                }

                id = rs.getInt(1);
            }
        }

        return id;
    }

    private void insertBookingDetails(Connection conn, int id, int typeId, LocalDate checkIn,
            LocalDate checkOut, BigDecimal nightly, List<Integer> rooms, int guests, String specialRequest) throws SQLException {
        String sql = "INSERT BookingDetail(BookingID,RoomTypeID,RoomNumber,CheckInDate,CheckOutDate,"
                + "PricePerNight,GuestCount,SpecialRequest,IsProvisionalRoom,BookedRoomTypeName) "
                + "VALUES(?,?,?,?,?,?,?,?,?,(SELECT Name FROM RoomType WHERE RoomTypeID=?))";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.setInt(2, typeId);
            ps.setObject(4, checkIn);
            ps.setObject(5, checkOut);
            ps.setBigDecimal(6, nightly);
            ps.setNString(8, specialRequest);
            int quantity = rooms.size();
            for (int i = 0; i < quantity; i++) {
                ps.setObject(3, rooms.get(i), java.sql.Types.INTEGER);
                ps.setInt(7, guests / quantity + (i < guests % quantity ? 1 : 0));
                ps.setBoolean(9, rooms.get(i) != null);
                ps.setInt(10, typeId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public int createBooking(int customerId, int typeId, LocalDate checkIn, LocalDate checkOut,
            int quantity, int guests, BigDecimal nightly, String specialRequest) throws SQLException {
        return createOnlineRoomTypeBooking(customerId, typeId, checkIn, checkOut, quantity, guests,
                nightly, specialRequest, null);
    }

    public int createRoomTypeBooking(int customerId, int typeId, LocalDate checkIn, LocalDate checkOut,
            int quantity, int guests, BigDecimal nightly, model.BookingContact contact) throws SQLException {
        return createOnlineRoomTypeBooking(customerId, typeId, checkIn, checkOut, quantity, guests,
                nightly, null, java.util.Objects.requireNonNull(contact));
    }

    private int createOnlineRoomTypeBooking(int customerId, int typeId, LocalDate checkIn, LocalDate checkOut,
            int quantity, int guests, BigDecimal nightly, String specialRequest, model.BookingContact contact)
            throws SQLException {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                lockOnlineCustomer(conn, customerId);
                requireNoPendingOnlineBooking(conn, customerId);
                BigDecimal currentPrice = lockAvailableRoomType(conn, typeId, checkIn, checkOut, quantity, guests);
                if (currentPrice.compareTo(nightly) != 0) {
                    throw new IllegalArgumentException("Giá phòng đã thay đổi. Vui lòng xem lại tóm tắt.");
                }

                int bookingId = insertRoomTypeBooking(conn, customerId, typeId, checkIn, checkOut,
                        quantity, guests, nightly, specialRequest);
                if (contact != null) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE Booking SET OnlineDepositPolicy=1, HoldExpiresAt=DATEADD(MINUTE,?,SYSUTCDATETIME()), ContactName=?, "
                            + "ContactPhone=?, ContactEmail=?, ContactCountry=? WHERE BookingID=?")) {
                        ps.setInt(1, OnlineStayPolicy.HOLD_MINUTES);
                        bindContact(ps, 2, contact);
                        ps.setInt(6, bookingId);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return bookingId;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public static final class SelectionConflict extends Exception {

        private final String reason;
        private final String roomName;
        private final int available;

        private SelectionConflict(String reason, String roomName, int available) {
            this.reason = reason;
            this.roomName = roomName;
            this.available = available;
        }

        public String getReason() {
            return reason;
        }

        public String getRoomName() {
            return roomName;
        }

        public int getAvailable() {
            return available;
        }
    }

    public static final class PendingOnlineBooking extends IllegalStateException {
        private final int bookingId;

        private PendingOnlineBooking(int bookingId) {
            super("Customer already has a pending online booking");
            this.bookingId = bookingId;
        }

        public int getBookingId() {
            return bookingId;
        }
    }

    private static void lockOnlineCustomer(Connection conn, int customerId) throws SQLException {
        // Serialize booking creation across sessions, including requests for different room types.
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT CustomerID FROM Customer WITH (UPDLOCK,HOLDLOCK) WHERE CustomerID=?")) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Customer does not exist");
                }
            }
        }
    }

    private static void requireNoPendingOnlineBooking(Connection conn, int customerId) throws SQLException {
        String sql = "SELECT TOP(1) b.BookingID FROM Booking b WHERE b.CustomerID=? "
                + "AND b.CreatedByUserID IS NULL AND b.Status='pending' AND "
                + RoomOccupancySql.active("b") + " ORDER BY b.BookingID DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw new PendingOnlineBooking(rs.getInt(1));
                }
            }
        }
    }

    public int confirmOnlineSelection(int customerId, OnlineBookingDraft draft, int percent,
            String voucherCode, BigDecimal payable)
            throws SQLException, SelectionConflict {
        List<OnlineBookingDraft.RoomLine> lines = new ArrayList<>(draft.getRooms());
        lines.sort(Comparator.comparingInt(OnlineBookingDraft.RoomLine::getTypeId));
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                lockOnlineCustomer(conn, customerId);
                int previous = findOnlineBooking(conn, customerId, draft.getToken());
                if (previous > 0) {
                    conn.commit();
                    return previous;
                }
                requireNoPendingOnlineBooking(conn, customerId);
                for (OnlineBookingDraft.RoomLine line : lines) {
                    lockRoomType(conn, line.getTypeId());
                }
                Map<Integer, List<Integer>> rooms = validateOnlineSelection(conn, draft, lines, percent, payable);
                int bookingId = insertOnlineSelection(conn, customerId, draft, percent);
                String sql = "INSERT BookingDetail(BookingID,RoomTypeID,RoomNumber,CheckInDate,CheckOutDate,"
                        + "PricePerNight,GuestCount,BookedAdults,BookedChildren,BookedInfants,ChargedChildren,"
                        + "ChildSurchargePerNight,BookedIncludedAdults,AdultFee,IsProvisionalRoom,BookedRoomTypeName) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,1,(SELECT Name FROM RoomType WHERE RoomTypeID=?))";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (OnlineBookingDraft.RoomLine line : lines) {
                        ps.setInt(1, bookingId);
                        ps.setInt(2, line.getTypeId());
                        ps.setObject(4, draft.getCheckIn());
                        ps.setObject(5, draft.getCheckOut());
                        List<Integer> assigned = rooms.get(line.getTypeId());
                        for (int room = 0; room < line.getQuantity(); room++) {
                            OnlineBookingDraft.RoomParty party = line.getParties().get(room);
                            ps.setInt(3, assigned.get(room));
                            ps.setBigDecimal(6, line.nightly(party));
                            ps.setInt(7, party.getGuestCount());
                            ps.setInt(8, party.getAdults());
                            ps.setInt(9, party.getChildren());
                            ps.setInt(10, party.getInfants());
                            ps.setInt(11, line.extraChildren(party));
                            BigDecimal adults = util.OnlineStayPolicy.laterAdultRate(line.nightly(party).subtract(line.surcharge(party)))
                                    .multiply(BigDecimal.valueOf(Math.max(0, party.getAdults()-line.getIncludedAdults())));
                            ps.setBigDecimal(12, line.surcharge(party).subtract(adults));
                            ps.setInt(13, line.getIncludedAdults());
                            ps.setBigDecimal(14, adults);
                            ps.setInt(15, line.getTypeId());
                            if (ps.executeUpdate() != 1) {
                                throw new SQLException("Unable to insert booking detail");
                            }
                        }
                    }
                }
                try {
                    PaymentDAO.createPendingOnlinePayment(conn, bookingId, customerId,
                            "e_wallet", voucherCode, percent, payable);
                } catch (PaymentDAO.VoucherUnavailableException ex) {
                    throw new SelectionConflict("voucher", null, 0);
                }
                conn.commit();
                return bookingId;
            } catch (SQLException | RuntimeException | SelectionConflict ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private Map<Integer, List<Integer>> validateOnlineSelection(Connection conn, OnlineBookingDraft draft,
            List<OnlineBookingDraft.RoomLine> lines, int percent, BigDecimal payable) throws SQLException, SelectionConflict {
        if (!util.OnlineStayDates.isValid(draft.getCheckIn(), draft.getCheckOut(), util.ReportPeriod.today())
                || draft.getAdults() < 1 || draft.getChildren() < 0 || lines.isEmpty() || draft.getContact() == null
                || payable.signum() <= 0 || payable.stripTrailingZeros().scale() > 0 || payable.compareTo(draft.getTotal()) > 0
                || (percent != OnlineStayPolicy.FULL_PERCENT
                && (percent != OnlineStayPolicy.DEPOSIT_PERCENT || !OnlineStayPolicy.canDeposit(payable)))) {
            throw new SelectionConflict("criteria", null, 0);
        }
        Map<Integer, List<Integer>> rooms = new java.util.HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT rt.* FROM RoomType rt WHERE rt.RoomTypeID=? AND " + RoomTypeDAO.OPEN_FOR_SALE)) {
            for (OnlineBookingDraft.RoomLine line : lines) {
                if (line.getQuantity() < 1 || rooms.containsKey(line.getTypeId())) {
                    throw new SelectionConflict("criteria", null, 0);
                }
                ps.setInt(1, line.getTypeId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SelectionConflict("stock", line.getName(), 0);
                    }
                    RoomType current = RoomTypeDAO.mapRoomType(rs);
                    for (OnlineBookingDraft.RoomParty party : line.getParties()) {
                        if (!party.fits(current)) {
                            throw new SelectionConflict("capacity", line.getName(), 0);
                        }
                        int charged = util.GuestPricingPolicy.children(party.getAdults(), party.getChildren(), current.getIncludedAdults());
                        BigDecimal surcharge = party.nightly(current).subtract(current.getPricePerNight());
                        if (line.getIncludedAdults()!=current.getIncludedAdults() || line.nightly(party).compareTo(party.nightly(current)) != 0
                                || line.extraChildren(party) != charged
                                || line.surcharge(party).compareTo(surcharge) != 0) {
                            throw new SelectionConflict("price", line.getName(), 0);
                        }
                    }
                }
                RoomTypeInventory inventory = RoomTypeInventory.load(conn, line.getTypeId(), draft.getCheckIn(), null);
                List<Integer> assigned = inventory.reserve(draft.getCheckIn(), draft.getCheckOut(), line.getQuantity());
                if (assigned.size() < line.getQuantity()) {
                    int available = inventory.available(draft.getCheckIn(), draft.getCheckOut());
                    throw new SelectionConflict("stock", line.getName(), available);
                }
                rooms.put(line.getTypeId(), assigned);
            }
        }
        return rooms;
    }

    private int insertOnlineSelection(Connection conn, int customerId, OnlineBookingDraft draft, int percent)
            throws SQLException {
        String sql = "SET NOCOUNT ON; DECLARE @ids TABLE(ID INT); "
                + "INSERT Booking(CustomerID,TotalPrice,Status,OnlineDepositPolicy,HoldExpiresAt,OnlineRequestKey,Adults,Children,OnlinePaymentPercent,"
                + "ContactName,ContactPhone,ContactEmail,ContactCountry,Infants,BookingConsentAt) OUTPUT INSERTED.BookingID INTO @ids "
                + "VALUES(?,?,'pending',1,DATEADD(MINUTE,?,SYSUTCDATETIME()),?,?,?,?,?,?,?,?,?,SYSUTCDATETIME()); SELECT ID FROM @ids;";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setBigDecimal(2, draft.getTotal());
            ps.setInt(3, OnlineStayPolicy.HOLD_MINUTES);
            ps.setString(4, draft.getToken());
            ps.setInt(5, draft.getAdults());
            ps.setInt(6, draft.getChildren());
            ps.setInt(7, percent);
            bindContact(ps, 8, draft.getContact());
            ps.setInt(12, draft.getInfants());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Missing BookingID");
                }
                return rs.getInt(1);
            }
        }
    }

    private static void bindContact(PreparedStatement ps, int from, BookingContact contact) throws SQLException {
        ps.setNString(from, contact.getName());
        ps.setNString(from + 1, contact.getPhone());
        ps.setNString(from + 2, contact.getEmail());
        ps.setNString(from + 3, contact.getCountry());
    }

    public int findOnlineBooking(int customerId, String requestKey) throws SQLException {
        try (Connection conn = getConnection()) {
            return findOnlineBooking(conn, customerId, requestKey);
        }
    }

    private int findOnlineBooking(Connection conn, int customerId, String requestKey) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT BookingID FROM Booking WHERE OnlineRequestKey=? AND CustomerID=?")) {
            ps.setString(1, requestKey);
            ps.setInt(2, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    static void lockRoomType(Connection conn, int typeId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT RoomTypeID FROM RoomType WITH(UPDLOCK,HOLDLOCK) WHERE RoomTypeID=?")) {
            ps.setInt(1, typeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
            }
        }
    }

    /*
     * =========================================================
     * 3. CHECK ROOM CONFLICT
     * =========================================================
     */
    public boolean isRoomBookedInRange(
            int roomNumber,
            LocalDate checkIn,
            LocalDate checkOut) {

        try (Connection conn = getConnection()) {

            return isRoomBookedInRange(
                    conn,
                    roomNumber,
                    checkIn,
                    checkOut
            );

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);

            /*
             * Safer behaviour:
             * when DB check fails, don't assume room is free.
             */
            return true;
        }
    }

    /*
     * Internal version used inside createBooking transaction.
     */
    private boolean isRoomBookedInRange(
            Connection conn,
            int roomNumber,
            LocalDate checkIn,
            LocalDate checkOut)
            throws SQLException {

        String sql
                = "SELECT 1 "
                + "FROM BookingDetail bd "
                + "JOIN Booking b "
                + "ON b.BookingID = bd.BookingID "
                + "WHERE bd.RoomNumber = ? "
                + "AND " + RoomOccupancySql.overlaps("b", "bd");

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, roomNumber);
            ps.setObject(2, checkOut);
            ps.setObject(3, checkIn);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /*
     * =========================================================
     * 4. GET BOOKING DETAILS
     * =========================================================
     */
    public List<BookingDetail> getBookingDetails(
            int bookingId) {

        try (Connection conn = getConnection()) {

            return getBookingDetails(
                    conn,
                    bookingId
            );

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);

            return new ArrayList<>();
        }
    }

    /*
     * Internal method to reuse an existing connection.
     */
    List<BookingDetail> getBookingDetails(
            Connection conn,
            int bookingId)
            throws SQLException {

        List<BookingDetail> details
                = new ArrayList<>();

        String sql = "SELECT d.BookingDetailID,d.BookingID,CASE WHEN d.IsProvisionalRoom=0 THEN COALESCE(d.AssignedRoomNumber,d.RoomNumber) END AS RoomNumber,"
                + "d.OriginalCheckOutDate,COALESCE((SELECT SUM(x.Amount) FROM StayCharge x WHERE x.BookingDetailID=d.BookingDetailID AND (x.Kind='extension' OR EXISTS(SELECT 1 FROM StayCharge a WHERE a.ChargeID=x.OriginalChargeID AND a.Kind='extension'))),0) AS ExtensionTotal,"
                + "d.CheckInDate,d.CheckOutDate,d.PricePerNight,d.GuestCount,d.BookedAdults,d.BookedChildren,d.BookedInfants,"
                + "d.SpecialRequest,d.BookedRoomTypeName AS RoomTypeName,d.StayStartedAt,d.StayEndedAt,d.HandedBackAt,d.MissedAt "
                + "FROM BookingDetail d "
                + "WHERE d.BookingID=? ORDER BY d.BookingDetailID";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, bookingId);

            try (ResultSet rs
                    = ps.executeQuery()) {

                while (rs.next()) {

                    BookingDetail detail
                            = new BookingDetail();
                    detail.setId(
                            rs.getInt(
                                    "BookingDetailID"
                            )
                    );

                    detail.setOriginalCheckOutDate(rs.getObject("OriginalCheckOutDate", LocalDate.class));
                    detail.setExtensionTotal(rs.getBigDecimal("ExtensionTotal"));
                    detail.setStayLabel(rs.getObject("MissedAt") != null ? "Khách không đến"
                            : rs.getObject("StayEndedAt") != null ? "Đã trả"
                            : rs.getObject("HandedBackAt") != null ? "Đã bàn giao"
                            : rs.getObject("StayStartedAt") != null ? "Đang ở" : "Chờ nhận");
                    detail.setBookingId(
                            rs.getInt(
                                    "BookingID"
                            )
                    );

                    detail.setRoomNumber(rs.getObject("RoomNumber", Integer.class));
                    detail.setRoomTypeName(rs.getString("RoomTypeName"));
                    detail.setBookedAdults(rs.getObject("BookedAdults", Integer.class));
                    detail.setBookedChildren(rs.getObject("BookedChildren", Integer.class));
                    detail.setBookedInfants(rs.getObject("BookedInfants", Integer.class));

                    detail.setCheckInDate(
                            rs.getObject(
                                    "CheckInDate",
                                    LocalDate.class
                            )
                    );

                    detail.setCheckOutDate(
                            rs.getObject(
                                    "CheckOutDate",
                                    LocalDate.class
                            )
                    );

                    detail.setPricePerNight(
                            rs.getBigDecimal(
                                    "PricePerNight"
                            )
                    );

                    detail.setGuestCount(
                            rs.getInt(
                                    "GuestCount"
                            )
                    );

                    detail.setSpecialRequest(
                            rs.getString(
                                    "SpecialRequest"
                            )
                    );

                    details.add(detail);
                }
            }
        }

        if (!details.isEmpty()) {
            Map<Integer, List<EquipmentRental>> rentals = EquipmentDAO.bookingRentals(conn, bookingId);
            details.forEach(detail -> detail.setEquipmentRentals(rentals.getOrDefault(detail.getId(), List.of())));
        }
        return details;
    }

    /*
     * =========================================================
     * 5. GET BOOKING BY ID
     * =========================================================
     */
    public Booking getBookingById(
            int bookingId) {

        String sql
                = "SELECT "
                + "b.BookingID, "
                + "b.BookingDate, "
                + "b.Status, "
                + "b.TotalPrice, "
                + "b.SpecialRequest, "
                + "b.CancellationDate, "
                + "b.CancellationReason, "
                + "b.ContactName, b.ContactPhone, b.ContactEmail, b.ContactCountry, b.OnlineDepositPolicy, "
                + "b.OnlineRequestKey,b.OnlinePaymentPercent,b.HoldExpiresAt, "
                + "c.CustomerID, "
                + "c.FirstName, "
                + "c.LastName, "
                + "c.Email, "
                + "c.Phone, "
                + "c.Country, "
                + "c.City, "
                + "c.Street, "
                + "c.Avatar, "
                + "u.UserID, "
                + "u.Username, "
                + "u.Password, "
                + "u.Role, "
                + "u.DisplayName "
                + "FROM Booking b "
                + "JOIN Customer c "
                + "ON b.CustomerID = c.CustomerID "
                + "LEFT JOIN [User] u "
                + "ON c.UserID = u.UserID "
                + "WHERE b.BookingID = ?";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, bookingId);

            try (ResultSet rs
                    = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                User user = new User(
                        rs.getInt("UserID"),
                        rs.getString("Username"),
                        rs.getString("Password"),
                        rs.getString("Role")
                );

                user.setDisplayName(
                        rs.getString("DisplayName")
                );

                Customer customer = new Customer(
                        rs.getInt("CustomerID"),
                        rs.getString("FirstName"),
                        rs.getString("LastName"),
                        rs.getString("Email"),
                        rs.getString("Phone"),
                        rs.getString("Country"),
                        rs.getString("City"),
                        rs.getString("Street"),
                        rs.getString("Avatar"),
                        user
                );

                Booking booking = mapBooking(rs);

                booking.setCustomer(customer);
                booking.setOnlineDepositPolicy(rs.getBoolean("OnlineDepositPolicy"));
                booking.setOnlineRequestKey(rs.getString("OnlineRequestKey"));
                readOnlinePaymentTerms(rs, booking);
                if (rs.getString("ContactName") != null) {
                    booking.setContact(new model.BookingContact(rs.getString("ContactName"), rs.getString("ContactPhone"),
                            rs.getString("ContactEmail"), rs.getString("ContactCountry")));
                }

                booking.setDetails(
                        getBookingDetails(
                                conn,
                                bookingId
                        )
                );

                return booking;
            }

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);
        }

        return null;
    }

    /*
     * =========================================================
     * 6. GET BOOKINGS OF ONE CUSTOMER
     * =========================================================
     */
    public List<Booking> getBookingsByCustomerID(
            int customerId) {

        List<Booking> bookings
                = new ArrayList<>();

        String sql
                = "SELECT "
                + "BookingID, "
                + "BookingDate, "
                + "Status, "
                + "TotalPrice, "
                + "SpecialRequest, "
                + "CancellationDate, "
                + "CancellationReason, OnlineDepositPolicy "
                + "FROM Booking "
                + "WHERE CustomerID = ? "
                + "ORDER BY BookingDate DESC, "
                + "BookingID DESC";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            try (ResultSet rs
                    = ps.executeQuery()) {

                while (rs.next()) {

                    Booking booking
                            = mapBooking(rs);
                    booking.setOnlineDepositPolicy(rs.getBoolean("OnlineDepositPolicy"));
                    booking.setDetails(
                            getBookingDetails(
                                    conn,
                                    booking.getId()
                            )
                    );

                    bookings.add(booking);
                }
            }

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);
        }

        return bookings;
    }

    /*
     * =========================================================
     * 7. PAGINATED CUSTOMER BOOKING HISTORY
     * =========================================================
     */
    public int findCustomerBookingPage(int customerId, int bookingId, int pageSize) {
        String sql = "SELECT Position FROM (SELECT BookingID, ROW_NUMBER() OVER "
                + "(ORDER BY BookingDate DESC, BookingID DESC) AS Position "
                + "FROM Booking WHERE CustomerID = ?) AS Bookings WHERE BookingID = ?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setInt(2, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? (rs.getInt("Position") - 1) / pageSize + 1 : 1;
            }
        } catch (SQLException ex) {
            Logger.getLogger(BookingDAO.class.getName()).log(Level.WARNING, "Could not locate booking in history", ex);
            return 1;
        }
    }

    public List<Booking> getBookingsByCustomerID(
            int customerId,
            int page,
            int pageSize) {
        return getBookingsByCustomerID(customerId, null, page, pageSize);
    }

    public List<Booking> getBookingsByCustomerID(
            int customerId,
            List<String> statuses,
            int page,
            int pageSize) {

        List<Booking> bookings = new ArrayList<>();

        if (page < 1) {
            page = 1;
        }

        if (pageSize <= 0) {
            pageSize = 5;
        }

        List<String> validStatuses = new ArrayList<>();
        if (statuses != null) {
            for (String status : statuses) {
                if (isValidBookingStatus(status)) {
                    validStatuses.add(status);
                }
            }
        }

        StringBuilder sql = new StringBuilder();
        sql.append("SELECT ")
                .append("BookingID, ")
                .append("BookingDate, ")
                .append("Status, ")
                .append("TotalPrice, ")
                .append("SpecialRequest, ")
                .append("CancellationDate, ")
                .append("CancellationReason, OnlineDepositPolicy, Adults, Children, OnlinePaymentPercent, HoldExpiresAt, ")
                .append("ContactName, ContactPhone, ContactEmail, ContactCountry ")
                .append("FROM Booking ")
                .append("WHERE CustomerID = ? ");

        if (!validStatuses.isEmpty()) {
            sql.append("AND Status IN (");
            for (int i = 0; i < validStatuses.size(); i++) {
                if (i > 0) {
                    sql.append(", ");
                }
                sql.append("?");
            }
            sql.append(") ");
        }

        sql.append("ORDER BY BookingDate DESC, BookingID DESC ")
                .append("OFFSET ? ROWS ")
                .append("FETCH NEXT ? ROWS ONLY");

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int index = 1;
            ps.setInt(index++, customerId);
            for (String status : validStatuses) {
                ps.setString(index++, status);
            }
            ps.setInt(index++, (page - 1) * pageSize);
            ps.setInt(index, pageSize);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Booking booking = mapBooking(rs);
                    booking.setOnlineDepositPolicy(rs.getBoolean("OnlineDepositPolicy"));
                    booking.setAdults(rs.getObject("Adults", Integer.class));
                    booking.setChildren(rs.getObject("Children", Integer.class));
                    readOnlinePaymentTerms(rs, booking);
                    if (rs.getString("ContactName") != null) {
                        try {
                            booking.setContact(new model.BookingContact(
                                    rs.getString("ContactName"),
                                    rs.getString("ContactPhone"),
                                    rs.getString("ContactEmail"),
                                    rs.getString("ContactCountry")
                            ));
                        } catch (IllegalArgumentException incompleteHistoricalContact) {
                            // Older walk-in bookings can lack the contact fields required for online booking.
                        }
                    }

                    booking.setDetails(getBookingDetails(conn, booking.getId()));
                    bookings.add(booking);
                }
            }

        } catch (SQLException ex) {
            Logger.getLogger(BookingDAO.class.getName())
                    .log(Level.SEVERE, "Operation failed", ex);
        }

        return bookings;
    }

    /*
     * =========================================================
     * 8. COUNT CUSTOMER BOOKINGS
     * =========================================================
     */
    public int countBookingsByCustomerID(int customerId) {
        return countBookingsByCustomerID(customerId, null);
    }

    public int countBookingsByCustomerID(int customerId, List<String> statuses) {
        List<String> validStatuses = new ArrayList<>();
        if (statuses != null) {
            for (String status : statuses) {
                if (isValidBookingStatus(status)) {
                    validStatuses.add(status);
                }
            }
        }

        StringBuilder sql = new StringBuilder("SELECT COUNT(*) AS Total FROM Booking WHERE CustomerID = ? ");
        if (!validStatuses.isEmpty()) {
            sql.append("AND Status IN (");
            for (int i = 0; i < validStatuses.size(); i++) {
                if (i > 0) {
                    sql.append(", ");
                }
                sql.append("?");
            }
            sql.append(")");
        }

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int index = 1;
            ps.setInt(index++, customerId);
            for (String status : validStatuses) {
                ps.setString(index++, status);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("Total");
                }
            }

        } catch (SQLException ex) {
            Logger.getLogger(BookingDAO.class.getName())
                    .log(Level.SEVERE, "Operation failed", ex);
        }

        return 0;
    }

    public Map<String, Integer> countCustomerBookingsByStatusTab(int customerId) {
        Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        counts.put("all", 0);
        counts.put("pending", 0);
        counts.put("active", 0);
        counts.put("completed", 0);
        counts.put("cancelled", 0);

        String sql = "SELECT Status, COUNT(*) AS Total FROM Booking WHERE CustomerID = ? GROUP BY Status";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String status = rs.getString("Status");
                    int total = rs.getInt("Total");
                    counts.put("all", counts.get("all") + total);

                    if ("pending".equals(status)) {
                        counts.put("pending", counts.get("pending") + total);
                    } else if ("confirmed".equals(status) || "checked_in".equals(status)) {
                        counts.put("active", counts.get("active") + total);
                    } else if ("checked_out".equals(status) || "completed".equals(status)) {
                        counts.put("completed", counts.get("completed") + total);
                    } else if ("cancelled".equals(status)) {
                        counts.put("cancelled", counts.get("cancelled") + total);
                    }
                }
            }
        } catch (SQLException ex) {
            Logger.getLogger(BookingDAO.class.getName())
                    .log(Level.SEVERE, "Operation failed", ex);
        }

        return counts;
    }

    /*
     * =========================================================
     * 9. CANCEL BOOKING
     *
     * Important:
     * DO NOT DELETE booking.
     * RDS requires retaining booking history.
     * =========================================================
     */
    public boolean cancelBooking(int bookingId, int customerId, String reason) {
        return cancelBookingInternal(bookingId, customerId, reason);
    }

    private boolean cancelBookingInternal(int bookingId, Integer customerId, String reason) {
        return cancelBookingInternal(bookingId, customerId, reason, false);
    }

    private boolean cancelBookingInternal(int bookingId, Integer customerId, String reason, boolean noShow) {
        return cancelBookingInternal(bookingId, customerId, reason, noShow, null, null, null);
    }

    public boolean cancelOnlineBookingAsStaff(int bookingId, int staffId, String reason,
            BigDecimal expectedPaid, BigDecimal expectedRefund) {
        if (reason == null || reason.isBlank() || reason.length() > 255
                || expectedPaid == null || expectedRefund == null) return false;
        return cancelBookingInternal(bookingId, null, reason, false, staffId, expectedPaid, expectedRefund);
    }

    private boolean cancelBookingInternal(int bookingId, Integer customerId, String reason, boolean noShow,
            Integer staffId, BigDecimal expectedPaid, BigDecimal expectedRefund) {
        if (!noShow && (Booking.NO_SHOW_REASON.equals(reason) || Booking.HOLD_EXPIRED_REASON.equals(reason))) {
            return false;
        }
        String lockSql = "SELECT Status, OnlineDepositPolicy, TotalPrice, CustomerID FROM Booking b WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE BookingID = ? AND CreatedByUserID IS NULL AND " + RoomOccupancySql.active("b")
                + (customerId == null ? "" : " AND CustomerID = ?");
        String checkSql = "SELECT MIN(CheckInDate) AS FirstCheckIn FROM BookingDetail WHERE BookingID = ?";
        String updateSql = "UPDATE Booking SET Status = 'cancelled', "
                + "CancellationDate = SYSDATETIME(), CancellationReason = ? "
                + "WHERE BookingID = ? AND Status IN ('pending', 'confirmed')";
        String refundSql = "UPDATE Payment SET PaymentStatus = 'refunded' "
                + "WHERE BookingID = ? AND PaymentStatus = 'paid'";
        Connection conn = null;
        try {
            conn = getConnection();
            conn.setAutoCommit(false);
            boolean onlinePolicy;
            BigDecimal total;
            int ownerId;
            try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
                ps.setInt(1, bookingId);
                if (customerId != null) {
                    ps.setInt(2, customerId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        return false;
                    }
                    String status = rs.getString(1);
                    onlinePolicy = rs.getBoolean(2);
                    total = rs.getBigDecimal(3);
                    ownerId = rs.getInt(4);
                    if (noShow ? !onlinePolicy || !"confirmed".equals(status)
                            : !"pending".equals(status) && !"confirmed".equals(status)) {
                        conn.rollback();
                        return false;
                    }
                }
            }
            java.sql.Date firstCheckIn;
            try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                ps.setInt(1, bookingId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || (firstCheckIn = rs.getDate(1)) == null) {
                        conn.rollback();
                        return false;
                    }
                }
            }
            LocalDateTime now = LocalDateTime.now(ReportPeriod.HOTEL_ZONE);
            LocalDate today = now.toLocalDate();
            LocalDate checkIn = firstCheckIn.toLocalDate();
            boolean noShowDeadlineReached = !checkIn.isAfter(OnlineStayPolicy.lastNoShowCheckInDate(now));
            if (noShow && OfflineOperationsDAO.money(conn,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND ArrivalUntil>SYSUTCDATETIME()",bookingId).signum()>0) {
                conn.rollback();
                return false;
            }
            if (noShow ? !noShowDeadlineReached : onlinePolicy ? noShowDeadlineReached : !today.isBefore(checkIn)) {
                conn.rollback();
                return false;
            }
            BigDecimal paid = paidForCancellation(conn, bookingId);
            BigDecimal refund = onlinePolicy ? util.OnlineStayPolicy.refund(total, paid, checkIn, today) : paid;
            if (staffId != null) {
                boolean activeCounterQr = OfflineOperationsDAO.money(conn, "SELECT COUNT_BIG(*) FROM CounterQrCheckout"
                        + " WITH (UPDLOCK,HOLDLOCK) WHERE BookingID=? AND (Active=1 OR State='review')", bookingId).signum() > 0;
                if (!onlinePolicy || activeCounterQr || paid.compareTo(expectedPaid) != 0
                        || refund.compareTo(expectedRefund) != 0) {
                    conn.rollback();
                    return false;
                }
                OfflineOperationsDAO.event(conn, bookingId, staffId, java.util.UUID.randomUUID().toString(),
                        "online_cancel", reason + " | Giữ lại " + paid.subtract(refund).toPlainString(), refund);
            }
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setString(1, reason);
                ps.setInt(2, bookingId);
                if (ps.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
            }
            if (refund.signum() > 0) {
                creditRefund(conn, bookingId, ownerId, refund);
                if (refund.compareTo(paid) == 0) {
                    try (PreparedStatement ps = conn.prepareStatement(refundSql)) {
                        ps.setInt(1, bookingId);
                        ps.executeUpdate();
                    }
                } else {
                    recordPartialRefund(conn, bookingId, refund);
                }
            }
            conn.commit();
            return true;
        } catch (SQLException ex) {
            if (conn != null) try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
            Logger.getLogger(BookingDAO.class.getName()).log(Level.SEVERE, "Cancellation failed", ex);
            return false;
        } finally {
            if (conn != null) try {
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }

    private static BigDecimal paidForCancellation(Connection conn, int bookingId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(Amount),0) FROM Payment WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE BookingID=? AND PaymentStatus='paid'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    private static void recordPartialRefund(Connection conn, int bookingId, BigDecimal refund) throws SQLException {
        String sql = "WITH Allocated AS (SELECT PaymentID, Amount, SUM(Amount) OVER (ORDER BY PaymentID "
                + "ROWS UNBOUNDED PRECEDING)-Amount AS PreviousAmount FROM Payment "
                + "WHERE BookingID=? AND PaymentStatus='paid') "
                + "UPDATE p SET RefundedAmount=CASE WHEN a.Amount<?-a.PreviousAmount THEN a.Amount "
                + "ELSE ?-a.PreviousAmount END FROM Payment p JOIN Allocated a ON a.PaymentID=p.PaymentID "
                + "WHERE a.PreviousAmount<?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setBigDecimal(2, refund);
            ps.setBigDecimal(3, refund);
            ps.setBigDecimal(4, refund);
            ps.executeUpdate();
        }
    }

    static void creditRefund(Connection conn, int bookingId, int customerId, BigDecimal amount) throws SQLException {
        int walletId = refundWalletId(conn, customerId);
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE WalletTransaction SET Amount=Amount+? "
                + "WHERE WalletID=? AND BookingID=? AND TransactionType='refund' "
                + "AND (Description IS NULL OR Description<>N'Hoàn phụ phí lưu trú'); "
                + "IF @@ROWCOUNT=0 INSERT INTO WalletTransaction(WalletID,BookingID,Amount,TransactionType,Description) "
                + "VALUES (?,?,?,'refund',N'Booking cancellation refund')")) {
            ps.setBigDecimal(1, amount);
            ps.setInt(2, walletId);
            ps.setInt(3, bookingId);
            ps.setInt(4, walletId);
            ps.setInt(5, bookingId);
            ps.setBigDecimal(6, amount);
            ps.executeUpdate();
        }
        increaseRefundWallet(conn, walletId, amount);
    }

    static void creditStayChargeRefund(Connection conn, int bookingId, int customerId, BigDecimal amount)
            throws SQLException {
        int walletId = refundWalletId(conn, customerId);
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO WalletTransaction(WalletID,BookingID,Amount,TransactionType,Description) "
                + "VALUES (?,?,?,'refund',N'Hoàn phụ phí lưu trú')")) {
            ps.setInt(1, walletId);
            ps.setInt(2, bookingId);
            ps.setBigDecimal(3, amount);
            ps.executeUpdate();
        }
        increaseRefundWallet(conn, walletId, amount);
    }

    private static int refundWalletId(Connection conn, int customerId) throws SQLException {
        // Legacy installations still require Wallet.UserID (NOT NULL).
        // CustomerID and UserID are different keys: resolve UserID from Customer.
        boolean legacyUserIdColumn;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT CASE WHEN COL_LENGTH('dbo.Wallet','UserID') IS NULL THEN 0 ELSE 1 END")) {
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                legacyUserIdColumn = rs.getInt(1) == 1;
            }
        }
        if (legacyUserIdColumn) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "IF NOT EXISTS (SELECT 1 FROM Wallet WITH (UPDLOCK, HOLDLOCK) WHERE CustomerID = ?) "
                    + "INSERT INTO Wallet(CustomerID, UserID, Balance) "
                    + "SELECT c.CustomerID, c.UserID, 0 FROM Customer c WHERE c.CustomerID = ?")) {
                ps.setInt(1, customerId);
                ps.setInt(2, customerId);
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = conn.prepareStatement(
                    "IF NOT EXISTS (SELECT 1 FROM Wallet WITH (UPDLOCK, HOLDLOCK) WHERE CustomerID = ?) "
                    + "INSERT INTO Wallet(CustomerID, Balance) VALUES (?, 0)")) {
                ps.setInt(1, customerId);
                ps.setInt(2, customerId);
                ps.executeUpdate();
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT WalletID FROM Wallet WITH (UPDLOCK, HOLDLOCK) WHERE CustomerID = ?")) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Refund wallet not found");
                }
                return rs.getInt(1);
            }
        }
    }

    private static void increaseRefundWallet(Connection conn, int walletId, BigDecimal amount) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE Wallet SET Balance = Balance + ? WHERE WalletID = ?")) {
            ps.setBigDecimal(1, amount);
            ps.setInt(2, walletId);
            ps.executeUpdate();
        }
    }

    public void expireOnlineNoShows() throws SQLException {
        expireMissingRooms();
        String sql = "SELECT b.BookingID FROM Booking b JOIN BookingDetail d ON d.BookingID=b.BookingID "
                + "WHERE b.CreatedByUserID IS NULL AND b.OnlineDepositPolicy=1 AND b.Status='confirmed' "
                + "GROUP BY b.BookingID HAVING MIN(d.CheckInDate)<=?";
        List<Integer> ids = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, OnlineStayPolicy.lastNoShowCheckInDate(LocalDateTime.now(ReportPeriod.HOTEL_ZONE)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        }
        for (int id : ids) {
            cancelBookingInternal(id, null, Booking.NO_SHOW_REASON, true);
        }
    }

    // Đơn đã nhận một phần không đi qua hàm hoàn tiền toàn đơn.
    private void expireMissingRooms() throws SQLException {
        LocalDate cutoff = OnlineStayPolicy.lastNoShowCheckInDate(LocalDateTime.now(ReportPeriod.HOTEL_ZONE));
        String due = "d.StayStartedAt IS NULL AND d.MissedAt IS NULL AND d.CheckInDate<=? "
                + "AND (d.ArrivalUntil IS NULL OR d.ArrivalUntil<=SYSUTCDATETIME())";
        try (Connection c = getConnection()) {
            List<Map<String,Object>> affected = OfflineOperationsDAO.rows(c,
                    "SELECT DISTINCT b.BookingID FROM Booking b JOIN BookingDetail d ON b.BookingID=d.BookingID "
                    + "WHERE b.CreatedByUserID IS NULL AND b.OnlineDepositPolicy=1 AND (b.Status='checked_in' OR (b.Status='confirmed' AND EXISTS "
                    + "(SELECT 1 FROM BookingDetail held WHERE held.BookingID=b.BookingID AND held.ArrivalUntil>SYSUTCDATETIME()))) AND " + due,cutoff);
            for (Map<String,Object> record : affected) {
                int id = (Integer)record.get("BookingID");
                new OfflineOperationsDAO().transaction(tx -> {
                    OnlineCheckInDAO.lockRoomTypes(tx,id);
                    if (OfflineOperationsDAO.money(tx,"SELECT COUNT(*) FROM Booking WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND (Status='checked_in' OR (Status='confirmed' AND EXISTS(SELECT 1 FROM BookingDetail WHERE BookingID=? AND ArrivalUntil>SYSUTCDATETIME())))",id,id).signum()==0) return null;
                    if (OfflineOperationsDAO.money(tx,"SELECT COUNT(*) FROM CounterQrCheckout WITH(HOLDLOCK) WHERE BookingID=? AND (Active=1 OR State='review')",id).signum()>0) return null;
                    if (OfflineOperationsDAO.execute(tx,"UPDATE d SET MissedAt=SYSUTCDATETIME() FROM BookingDetail d WHERE BookingID=? AND "+due,id,cutoff)>0) {
                        OfflineOperationsDAO.execute(tx,"UPDATE Booking SET FolioReason=COALESCE(FolioReason,N'Đối soát phòng khách không đến'),"
                                + "Status=CASE WHEN NOT EXISTS(SELECT 1 FROM BookingDetail WHERE BookingID=? AND StayEndedAt IS NULL AND MissedAt IS NULL) THEN 'checked_out' ELSE Status END,"
                                + "ActualCheckOutAt=CASE WHEN NOT EXISTS(SELECT 1 FROM BookingDetail WHERE BookingID=? AND StayEndedAt IS NULL AND MissedAt IS NULL) THEN (SELECT MAX(StayEndedAt) FROM BookingDetail WHERE BookingID=?) ELSE ActualCheckOutAt END WHERE BookingID=?",id,id,id,id);
                    }
                    return null;
                });
            }
        }
    }

    public void refundLateOnlinePayments() throws SQLException {
        String sql = "SELECT DISTINCT b.BookingID FROM Booking b JOIN Payment p ON p.BookingID=b.BookingID "
                + "WHERE b.OnlineDepositPolicy=1 AND b.Status='cancelled' AND p.PaymentStatus='paid' "
                + "AND p.PaymentMethod='bank_transfer' AND p.PaymentDate>b.CancellationDate";
        List<Integer> ids = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getInt(1));
            }
        }
        for (int bookingId : ids) {
            refundLateOnlinePayment(bookingId);
        }
    }

    private void refundLateOnlinePayment(int bookingId) throws SQLException {
        String lock = "SELECT CustomerID, CancellationDate FROM Booking WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE BookingID=? AND OnlineDepositPolicy=1 AND Status='cancelled'";
        String refund = "SET NOCOUNT ON; DECLARE @refunds TABLE (Amount DECIMAL(18,2)); "
                + "UPDATE Payment SET PaymentStatus='refunded' "
                + "OUTPUT INSERTED.Amount-INSERTED.RefundedAmount INTO @refunds "
                + "WHERE BookingID=? AND PaymentStatus='paid' AND PaymentMethod='bank_transfer' AND PaymentDate>?; "
                + "SELECT COALESCE(SUM(Amount),0) FROM @refunds;";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                int customerId;
                java.sql.Timestamp cancelledAt;
                try (PreparedStatement ps = conn.prepareStatement(lock)) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return;
                        }
                        customerId = rs.getInt(1);
                        cancelledAt = rs.getTimestamp(2);
                    }
                }
                BigDecimal total;
                try (PreparedStatement ps = conn.prepareStatement(refund)) {
                    ps.setInt(1, bookingId);
                    ps.setTimestamp(2, cancelledAt);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        total = rs.getBigDecimal(1);
                    }
                }
                if (total.signum() > 0) {
                    creditRefund(conn, bookingId, customerId, total);
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /**
     * True when the booking produced a wallet refund, including partial
     * refunds.
     */
    public boolean hasRefundedPayment(int bookingId, int customerId) {
        String sql = "SELECT 1 FROM WalletTransaction t JOIN Booking b ON b.BookingID=t.BookingID "
                + "WHERE t.BookingID=? AND b.CustomerID=? AND t.TransactionType='refund'";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            Logger.getLogger(BookingDAO.class.getName()).log(Level.SEVERE, "Refund status query failed", ex);
            return false;
        }
    }

    public boolean canCustomerCancelBooking(int bookingId, int customerId) {
        String sql = "SELECT 1 FROM Booking b CROSS APPLY (SELECT MIN(bd.CheckInDate) AS FirstCheckIn "
                + "FROM BookingDetail bd WHERE bd.BookingID=b.BookingID) stay "
                + "WHERE b.BookingID=? AND b.CustomerID=? AND b.CreatedByUserID IS NULL AND b.Status IN ('pending', 'confirmed') AND "
                + RoomOccupancySql.active("b") + " "
                + "AND (stay.FirstCheckIn>? OR (b.OnlineDepositPolicy=1 AND stay.FirstCheckIn>?))";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, customerId);
            LocalDateTime now = LocalDateTime.now(ReportPeriod.HOTEL_ZONE);
            ps.setObject(3, now.toLocalDate());
            ps.setObject(4, OnlineStayPolicy.lastNoShowCheckInDate(now));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            Logger.getLogger(BookingDAO.class.getName()).log(Level.SEVERE, "Operation failed", ex);
            return false;
        }
    }

    public BigDecimal getCancellationRefund(Booking booking) {
        LocalDate checkIn = booking.getDetails().stream().map(BookingDetail::getCheckInDate)
                .min(LocalDate::compareTo).orElse(null);
        if (checkIn == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal paid = new PaymentDAO().getTotalPaidAmount(booking.getId());
        return booking.isOnlineDepositPolicy()
                ? util.OnlineStayPolicy.refund(booking.getTotalPrice(), paid, checkIn, util.ReportPeriod.today()) : paid;
    }

    /*
     * =========================================================
     * 10. STAFF / ADMIN BOOKING STATUS UPDATE
     * UC22
     * =========================================================
     */
    public boolean updateBookingStatus(
            int bookingId,
            String newStatus) {

        if ("checked_in".equals(newStatus)) {
            // Nhận phòng cần phòng đã chọn, người đối chiếu và số khách thực tế.
            return false;
        }

        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement("SELECT CreatedByUserID FROM Booking WHERE BookingID=?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getObject(1) != null) {
                    return false;
                }
            }
        } catch (SQLException ex) {
            return false;
        }

        /*
         * These are the statuses defined by HotelDB.
         */
        if (!isValidBookingStatus(newStatus)) {
            return false;
        }

        /*
         * Prevent arbitrary transitions.
         */
        Booking booking
                = getBookingById(bookingId);

        if (booking == null) {
            return false;
        }

        // Deposit-policy stays must settle through the counter checkout transaction.
        if (booking.isOnlineDepositPolicy()
                && ("checked_out".equals(newStatus) || "completed".equals(newStatus))) {
            return false;
        }

        if (!isValidStatusTransition(
                booking.getStatus(),
                newStatus)) {

            return false;
        }

        if ("cancelled".equals(newStatus)) {
            return cancelBookingInternal(bookingId, null, "Cancelled by Staff/Admin");
        }

        String sql
                = "UPDATE Booking "
                + "SET Status = ?, "
                + "CancellationDate = "
                + "CASE "
                + "WHEN ? = 'cancelled' "
                + "THEN SYSDATETIME() "
                + "ELSE NULL "
                + "END, "
                + "CancellationReason = "
                + "CASE "
                + "WHEN ? = 'cancelled' "
                + "THEN COALESCE("
                + "CancellationReason, "
                + "'Cancelled by Staff/Admin') "
                + "ELSE NULL "
                + "END "
                + "WHERE BookingID = ? AND Status=? "
                + "AND (Status<>'checked_in' OR StayExtensionExpiresAt IS NULL OR StayExtensionExpiresAt<=SYSUTCDATETIME()) "
                + "AND (? <> 'completed' OR ("
                + "NOT EXISTS (SELECT 1 FROM Payment p WITH(UPDLOCK,HOLDLOCK) "
                + "WHERE p.BookingID=Booking.BookingID AND p.PaymentStatus='pending') "
                + "AND COALESCE((SELECT SUM(p.Amount-COALESCE(p.RefundedAmount,0)) "
                + "FROM Payment p WITH(UPDLOCK,HOLDLOCK) WHERE p.BookingID=Booking.BookingID "
                + "AND p.PaymentStatus='paid'),0) >= TotalPrice))";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setString(1, newStatus);
            ps.setString(2, newStatus);
            ps.setString(3, newStatus);
            ps.setInt(4, bookingId);
            ps.setString(5, booking.getStatus());
            ps.setString(6, newStatus);

            return ps.executeUpdate() > 0;

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);

            return false;
        }
    }

    /*
     * =========================================================
     * 11. CONFIRM BOOKING AFTER SUCCESSFUL PAYMENT
     * UC10
     * =========================================================
     */
    public boolean confirmBooking(
            int bookingId) {

        String sql
                = "UPDATE Booking "
                + "SET Status = 'confirmed' "
                + "WHERE BookingID = ? "
                + "AND Status = 'pending' AND CreatedByUserID IS NULL";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, bookingId);

            return ps.executeUpdate() > 0;

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);

            return false;
        }
    }

    /*
     * =========================================================
     * 12. EXPIRE UNPAID PENDING BOOKINGS
     *
     * DO NOT DELETE THEM.
     *
     * Current example timeout = 30 minutes.
     * RDS/SDS should use the same value.
     * =========================================================
     */
    public int expirePendingBookings() {

        String sql
                = "UPDATE Booking "
                + "SET Status = 'cancelled', "
                + "CancellationDate = SYSDATETIME(), "
                + "CancellationReason = "
                + "'" + Booking.HOLD_EXPIRED_REASON + "' "
                + "WHERE Status = 'pending' "
                + "AND CreatedByUserID IS NULL "
                + "AND ((HoldExpiresAt IS NOT NULL AND HoldExpiresAt<SYSUTCDATETIME()) "
                + "OR (HoldExpiresAt IS NULL AND BookingDate<=DATEADD(MINUTE,-30,SYSDATETIME())))";

        String releaseVouchers = "DECLARE @released TABLE(DiscountID INT NOT NULL); "
                + "UPDATE p SET PaymentStatus='failed' OUTPUT deleted.DiscountID INTO @released "
                + "FROM Payment p JOIN Booking b ON b.BookingID=p.BookingID WHERE b.Status='cancelled' "
                + "AND b.OnlineRequestKey IS NOT NULL AND p.PaymentStatus='pending' AND p.DiscountID IS NOT NULL; "
                + "UPDATE d SET Quantity=d.Quantity+returned.Released FROM Discount d JOIN "
                + "(SELECT DiscountID,COUNT(*) Released FROM @released GROUP BY DiscountID) returned "
                + "ON returned.DiscountID=d.DiscountID;";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement expire = conn.prepareStatement(sql); PreparedStatement release = conn.prepareStatement(releaseVouchers)) {
                int expired = expire.executeUpdate();
                release.executeUpdate();
                conn.commit();
                return expired;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);

            return 0;
        }
    }

    /*
     * =========================================================
     * 13. GET LATEST COMPLETED BOOKING FOR REVIEW
     * =========================================================
     */
    public Integer getLatestCompletedBookingId(
            int customerId,
            int roomNumber) {

        String sql
                = "SELECT TOP 1 "
                + "b.BookingID "
                + "FROM Booking b "
                + "JOIN BookingDetail bd "
                + "ON bd.BookingID = b.BookingID "
                + "WHERE b.CustomerID = ? "
                + "AND bd.RoomNumber = ? "
                + "AND b.Status = 'completed' "
                + "AND NOT EXISTS ( "
                + "    SELECT 1 "
                + "    FROM Review r "
                + "    WHERE r.BookingID = b.BookingID "
                + ") "
                + "ORDER BY bd.CheckOutDate DESC";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);
            ps.setInt(2, roomNumber);

            try (ResultSet rs
                    = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt(
                            "BookingID"
                    );
                }
            }

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);
        }

        return null;
    }

    /*
     * =========================================================
     * 14. CHECK IF BOOKING BELONGS TO CUSTOMER
     * Useful for authorization.
     * =========================================================
     */
    public boolean isBookingOwnedByCustomer(
            int bookingId,
            int customerId) {

        String sql
                = "SELECT 1 "
                + "FROM Booking "
                + "WHERE BookingID = ? "
                + "AND CustomerID = ?";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, bookingId);
            ps.setInt(2, customerId);

            try (ResultSet rs
                    = ps.executeQuery()) {

                return rs.next();
            }

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(Level.SEVERE, "Operation failed", ex);

            return false;
        }
    }

    /*
 * =========================================================
 * SEARCH BOOKINGS FOR STAFF / ADMIN
 *
 * Search:
 * - Booking ID
 * - Customer ID
 * - Customer name
 * - Email
 * - Username
 *
 * Filter:
 * - Booking status
     * - Stay date range and room number
 * =========================================================
     */
    private static void appendBookingFilters(StringBuilder sql, LocalDate fromDate, LocalDate toDate,
            Integer roomNumber, String source) {
        if ("online".equals(source)) {
            sql.append("AND b.CreatedByUserID IS NULL ");
        } else if ("offline".equals(source)) {
            sql.append("AND b.CreatedByUserID IS NOT NULL ");
        }
        if (fromDate == null && toDate == null && roomNumber == null) {
            return;
        }
        sql.append("AND EXISTS (SELECT 1 FROM BookingDetail stay WHERE stay.BookingID=b.BookingID ");
        if (fromDate != null) {
            sql.append("AND stay.CheckOutDate>? ");
        }
        if (toDate != null) {
            sql.append("AND stay.CheckInDate<=? ");
        }
        if (roomNumber != null) {
            sql.append("AND stay.IsProvisionalRoom=0 AND COALESCE(stay.AssignedRoomNumber,stay.RoomNumber)=? ");
        }
        sql.append(") ");
    }

    // Mỗi điều kiện nhận một tham số, dùng chung cho đếm đơn và lấy từng trang.
    private static final List<String> BOOKING_SEARCH_TERMS = List.of(
            "CAST(b.BookingID AS varchar(20)) LIKE ?", "CAST(c.CustomerID AS varchar(20)) LIKE ?",
            "c.FirstName LIKE ?", "c.LastName LIKE ?", "CONCAT(c.FirstName,' ',c.LastName) LIKE ?",
            "CONCAT(c.LastName,' ',c.FirstName) LIKE ?", "c.Email LIKE ?", "u.Username LIKE ?", "c.Phone LIKE ?",
            "b.ContactName LIKE ?", "b.ContactPhone LIKE ?", "b.ContactEmail LIKE ?",
            "EXISTS (SELECT 1 FROM BookingDetail k WHERE k.BookingID=b.BookingID "
                    + "AND k.IsProvisionalRoom=0 AND CAST(COALESCE(k.AssignedRoomNumber,k.RoomNumber) AS varchar(20)) LIKE ?)");
    private static final String BOOKING_SEARCH = "AND (" + String.join(" OR ", BOOKING_SEARCH_TERMS) + ") ";

    private static int bindBookingSearch(PreparedStatement ps, int index, String keyword) throws SQLException {
        String pattern = "%" + keyword.trim() + "%";
        for (int i = 0; i < BOOKING_SEARCH_TERMS.size(); i++) {
            ps.setString(index++, pattern);
        }
        return index;
    }

    private static int bindStayFilter(PreparedStatement ps, int index, LocalDate fromDate, LocalDate toDate,
            Integer roomNumber) throws SQLException {
        if (fromDate != null) {
            ps.setObject(index++, fromDate);
        }
        if (toDate != null) {
            ps.setObject(index++, toDate);
        }
        if (roomNumber != null) {
            ps.setInt(index++, roomNumber);
        }
        return index;
    }

    public List<Booking> searchBookings(
            String keyword,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            Integer roomNumber,
            String source,
            int page,
            int pageSize) {
        return searchBookings(keyword, status, fromDate, toDate, roomNumber, source, page, pageSize, null);
    }

    public List<Booking> searchBookings(String keyword, String status, LocalDate fromDate, LocalDate toDate, Integer roomNumber, String source, int page, int pageSize, String sort) {
        return searchBookings(keyword,status,fromDate,toDate,roomNumber,source,page,pageSize,sort,null);
    }

    public List<Booking> searchBookings(String keyword, String status, LocalDate fromDate, LocalDate toDate,
            Integer roomNumber, String source, int page, int pageSize, String sort, BookingDesk desk) {

        List<Booking> bookings
                = new ArrayList<>();

        if (page < 1) {
            page = 1;
        }

        if (pageSize <= 0) {
            pageSize = 10;
        }

        StringBuilder sql
                = new StringBuilder();

        sql.append(
                "SELECT "
                + (desk == null ? "" : desk.columns())
                + "b.BookingID, "
                + "b.CreatedByUserID, "
                + "b.BookingDate, "
                + "b.Status, "
                + "b.TotalPrice, "
                + "b.SpecialRequest, "
                + "b.CancellationDate, "
                + "b.CancellationReason, "
                + "c.CustomerID, "
                + "c.FirstName, "
                + "c.LastName, "
                + "c.Email, "
                + "c.Phone, "
                + "c.Country, "
                + "c.City, "
                + "c.Street, "
                + "c.Avatar, "
                + "u.UserID, "
                + "u.Username, "
                + "u.[Password], "
                + "u.[Role], "
                + "u.DisplayName, "
                + "u.AccountStatus, "
                + "u.CreatedAt "
                + "FROM Booking b "
                + "JOIN Customer c "
                + "ON c.CustomerID = b.CustomerID "
                + "LEFT JOIN [User] u "
                + "ON u.UserID = c.UserID "
                + "WHERE 1 = 1 "
        );

        boolean hasKeyword
                = keyword != null
                && !keyword.trim().isEmpty();

        boolean hasStatus
                = status != null
                && !status.trim().isEmpty()
                && isValidBookingStatus(status);

        if (hasKeyword) sql.append(BOOKING_SEARCH);

        if (hasStatus) {

            sql.append(
                    "AND b.Status = ? "
            );
        }

        appendBookingFilters(sql, fromDate, toDate, roomNumber, source);
        if (desk != null) sql.append(desk.filter());

        sql.append(
                "ORDER BY "
                + ("asc".equals(sort) ? "b.TotalPrice ASC, " : "desc".equals(sort) ? "b.TotalPrice DESC, " : "")
                + "b.BookingDate DESC, "
                + "b.BookingID DESC "
                + "OFFSET ? ROWS "
                + "FETCH NEXT ? ROWS ONLY"
        );

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(
                        sql.toString()
                )) {

            int index = 1;

            if (hasKeyword) index = bindBookingSearch(ps, index, keyword);

            if (hasStatus) {

                ps.setString(
                        index++,
                        status
                );
            }

            index = bindStayFilter(ps, index, fromDate, toDate, roomNumber);

            ps.setInt(
                    index++,
                    (page - 1) * pageSize
            );

            ps.setInt(
                    index,
                    pageSize
            );

            try (ResultSet rs
                    = ps.executeQuery()) {

                while (rs.next()) {

                    User user
                            = new User(
                                    rs.getInt(
                                            "UserID"
                                    ),
                                    rs.getString(
                                            "Username"
                                    ),
                                    rs.getString(
                                            "Password"
                                    ),
                                    rs.getString(
                                            "Role"
                                    )
                            );

                    user.setDisplayName(
                            rs.getString(
                                    "DisplayName"
                            )
                    );

                    user.setAccountStatus(
                            rs.getString(
                                    "AccountStatus"
                            )
                    );

                    if (rs.getTimestamp(
                            "CreatedAt") != null) {

                        user.setCreatedAt(
                                rs.getTimestamp(
                                        "CreatedAt"
                                ).toLocalDateTime()
                        );
                    }

                    Customer customer
                            = new Customer(
                                    rs.getInt(
                                            "CustomerID"
                                    ),
                                    rs.getString(
                                            "FirstName"
                                    ),
                                    rs.getString(
                                            "LastName"
                                    ),
                                    rs.getString(
                                            "Email"
                                    ),
                                    rs.getString(
                                            "Phone"
                                    ),
                                    rs.getString(
                                            "Country"
                                    ),
                                    rs.getString(
                                            "City"
                                    ),
                                    rs.getString(
                                            "Street"
                                    ),
                                    rs.getString(
                                            "Avatar"
                                    ),
                                    user
                            );

                    Booking booking
                            = mapBooking(rs);

                    if (desk != null) {
                        desk.paid.put(booking.getId(),rs.getBigDecimal("DeskPaid"));
                        desk.late.put(booking.getId(),rs.getBoolean("DeskLate"));
                    }
                    booking.setOffline(rs.getObject("CreatedByUserID") != null);
                    booking.setCustomer(
                            customer
                    );

                    booking.setDetails(
                            getBookingDetails(
                                    conn,
                                    booking.getId()
                            )
                    );

                    bookings.add(
                            booking
                    );
                }
            }

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(
                    Level.SEVERE,
                    "Operation failed",
                    ex
            );
        }

        return bookings;
    }

    /*
 * =========================================================
 * COUNT SEARCHED BOOKINGS
 * =========================================================
     */
    public Map<String,Integer> deskCounts(BookingDesk desk) {
        try (Connection c=getConnection(); PreparedStatement ps=c.prepareStatement(desk.totalsSql());
                ResultSet rs=ps.executeQuery()) {
            if (rs.next()) return Map.of("arrivals",rs.getInt("arrivals"),"staying",rs.getInt("staying"),
                    "departures",rs.getInt("departures"),"overdue",rs.getInt("overdue"));
        } catch(SQLException ex) {
            Logger.getLogger(BookingDAO.class.getName()).log(Level.WARNING,"Booking dashboard unavailable",ex);
        }
        return Map.of();
    }

    public int countBookings(
            String keyword,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            Integer roomNumber,
            String source) {
        return countBookings(keyword,status,fromDate,toDate,roomNumber,source,null);
    }

    public int countBookings(String keyword,String status,LocalDate fromDate,LocalDate toDate,
            Integer roomNumber,String source,BookingDesk desk) {

        StringBuilder sql
                = new StringBuilder();

        sql.append(
                "SELECT COUNT(*) AS Total "
                + "FROM Booking b "
                + "JOIN Customer c "
                + "ON c.CustomerID = b.CustomerID "
                + "LEFT JOIN [User] u "
                + "ON u.UserID = c.UserID "
                + "WHERE 1 = 1 "
        );

        boolean hasKeyword
                = keyword != null
                && !keyword.trim().isEmpty();

        boolean hasStatus
                = status != null
                && !status.trim().isEmpty()
                && isValidBookingStatus(status);

        if (hasKeyword) sql.append(BOOKING_SEARCH);

        if (hasStatus) {

            sql.append(
                    "AND b.Status = ? "
            );
        }

        appendBookingFilters(sql, fromDate, toDate, roomNumber, source);
        if (desk != null) sql.append(desk.filter());

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(
                        sql.toString()
                )) {

            int index = 1;

            if (hasKeyword) index = bindBookingSearch(ps, index, keyword);

            if (hasStatus) {

                ps.setString(
                        index++,
                        status
                );
            }

            bindStayFilter(ps, index, fromDate, toDate, roomNumber);

            try (ResultSet rs
                    = ps.executeQuery()) {

                if (rs.next()) {

                    return rs.getInt(
                            "Total"
                    );
                }
            }

        } catch (SQLException ex) {

            Logger.getLogger(
                    BookingDAO.class.getName()
            ).log(
                    Level.SEVERE,
                    "Operation failed",
                    ex
            );
        }

        return 0;
    }

    /*
     * =========================================================
     * 15. MAP COMMON BOOKING FIELDS
     * =========================================================
     */
    private static void readOnlinePaymentTerms(ResultSet rs, Booking booking) throws SQLException {
        Number percent = (Number) rs.getObject("OnlinePaymentPercent");
        booking.setOnlinePaymentPercent(percent == null ? null : percent.intValue());
        LocalDateTime expiry = rs.getObject("HoldExpiresAt", LocalDateTime.class);
        booking.setHoldExpiresAt(expiry == null ? null : expiry.toInstant(ZoneOffset.UTC));
    }

    private Booking mapBooking(
            ResultSet rs)
            throws SQLException {

        Booking booking
                = new Booking();

        booking.setId(
                rs.getInt("BookingID")
        );

        if (rs.getTimestamp(
                "BookingDate") != null) {

            booking.setBookingDate(
                    rs.getTimestamp(
                            "BookingDate"
                    ).toLocalDateTime()
            );
        }

        booking.setStatus(
                rs.getString("Status")
        );

        booking.setTotalPrice(
                rs.getBigDecimal(
                        "TotalPrice"
                )
        );

        booking.setSpecialRequest(
                rs.getString(
                        "SpecialRequest"
                )
        );

        if (rs.getTimestamp(
                "CancellationDate") != null) {

            booking.setCancellationDate(
                    rs.getTimestamp(
                            "CancellationDate"
                    ).toLocalDateTime()
            );
        }

        booking.setCancellationReason(
                rs.getString(
                        "CancellationReason"
                )
        );

        return booking;
    }

    /*
     * =========================================================
     * 16. VALID BOOKING STATUS
     * Matches HotelDB CHECK constraint.
     * =========================================================
     */
    private boolean isValidBookingStatus(
            String status) {

        if (status == null) {
            return false;
        }

        return status.equals("pending")
                || status.equals("confirmed")
                || status.equals("cancelled")
                || status.equals("checked_in")
                || status.equals("checked_out")
                || status.equals("completed");
    }

    /*
     * =========================================================
     * 17. BOOKING STATUS TRANSITIONS
     *
     * RDS BR-45:
     * Invalid status transitions must be rejected.
     * =========================================================
     */
    private boolean isValidStatusTransition(
            String currentStatus,
            String newStatus) {

        if (currentStatus == null
                || newStatus == null) {

            return false;
        }

        if (currentStatus.equals(newStatus)) {
            return true;
        }

        switch (currentStatus) {

            case "pending":
                return newStatus.equals("confirmed")
                        || newStatus.equals("cancelled");

            case "confirmed":
                return newStatus.equals("checked_in")
                        || newStatus.equals("cancelled");

            case "checked_in":
                return newStatus.equals("checked_out");

            case "checked_out":
                return newStatus.equals("completed");

            /*
             * Final states.
             */
            case "completed":
            case "cancelled":
                return false;

            default:
                return false;
        }
    }
}
