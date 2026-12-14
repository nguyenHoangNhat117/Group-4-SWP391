package dao;

import db.DBContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import java.time.LocalDate;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.TreeSet;
import java.util.UUID;

import model.Discount;
import model.OnlineBookingDraft;
import model.RoomType;
import model.VoucherCampaign;
import util.ReportPeriod;
import util.VoucherPolicy;

public class DiscountDAO extends DBContext {
    private static final String VOUCHER_COLUMNS = "DiscountID, Code, Quantity, SaleOff, StartDate, EndDate, "
            + "MinimumAmount, MaximumDiscount, IsActive, IsArchived, ProgramName, PerCustomerLimit, Campaign";
    private static final String USED_QUANTITY = "(SELECT COUNT_BIG(*) FROM Payment p "
            + "WHERE p.DiscountID=Discount.DiscountID AND p.PaymentStatus IN ('pending','paid','refunded'))";
    private static final String RESERVED_QUANTITY = "(SELECT COUNT_BIG(*) FROM Payment p "
            + "WHERE p.DiscountID=Discount.DiscountID AND p.PaymentStatus='pending')";

    public Map<String, BigDecimal> getOnlineVoucherTotals(List<BigDecimal> roomAmounts, BigDecimal total) {
        return getOnlineVoucherTotals(roomAmounts, roomAmounts, total, Set.of(), 0);
    }

    public Map<String, BigDecimal> getOnlineVoucherTotals(OnlineBookingDraft draft, int customerId) {
        Set<Integer> roomTypes = draft.getRooms().stream().map(OnlineBookingDraft.RoomLine::getTypeId)
                .collect(java.util.stream.Collectors.toSet());
        return getOnlineVoucherTotals(draft.roomAmounts(), draft.baseRoomAmounts(), draft.getTotal(),
                roomTypes, customerId);
    }

    public Map<String, BigDecimal> getOnlineVoucherTotals(BigDecimal roomTotal, int roomType, int customerId) {
        List<BigDecimal> amounts = List.of(roomTotal);
        return getOnlineVoucherTotals(amounts, amounts, roomTotal, Set.of(roomType), customerId);
    }

    private Map<String, BigDecimal> getOnlineVoucherTotals(List<BigDecimal> roomAmounts,
            List<BigDecimal> baseRoomAmounts, BigDecimal total, Set<Integer> roomTypeIds, int customerId) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        try (Connection conn = getConnection()) {
            for (Discount voucher : getActivePromotions(conn)) {
                if (!eligible(conn, voucher, roomTypeIds, customerId, 0)) {
                    continue;
                }
                BigDecimal discount = calculate(voucher, roomAmounts, baseRoomAmounts, total);
                BigDecimal payable = total.subtract(discount);
                if (discount.signum() > 0 && payable.signum() > 0 && payable.stripTrailingZeros().scale() <= 0) {
                    totals.put(voucher.getCode(), payable.setScale(0));
                }
            }
        } catch (SQLException ex) {
            java.util.logging.Logger.getLogger(DiscountDAO.class.getName())
                    .log(java.util.logging.Level.WARNING, "Unable to quote online vouchers", ex);
            totals.clear();
        }
        return totals;
    }

    static DiscountQuote quoteForBooking(Connection conn, int bookingId, String code, BigDecimal total)
            throws SQLException {
        String sql = "SELECT " + VOUCHER_COLUMNS + " FROM Discount WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE Code=? AND IsActive=1 AND Quantity>0 AND "
                + "(StartDate IS NULL OR StartDate<=?) AND (EndDate IS NULL OR EndDate>=?)";
        Discount voucher;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            Date today = Date.valueOf(ReportPeriod.today());
            ps.setNString(1, code.trim());
            ps.setDate(2, today);
            ps.setDate(3, today);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                voucher = mapDiscount(rs);
            }
        }

        List<BigDecimal> roomAmounts = new ArrayList<>();
        List<BigDecimal> baseAmounts = new ArrayList<>();
        Set<Integer> roomTypeIds = new HashSet<>();
        int customerId = 0;
        String netPrice = voucher.getProgramName() == null ? "d.PricePerNight"
                : "(d.PricePerNight - COALESCE(d.ChildSurchargePerNight,0))";
        String rooms = "SELECT d.RoomTypeID,b.CustomerID,"
                + "SUM(d.PricePerNight * DATEDIFF(DAY,d.CheckInDate,d.CheckOutDate)),"
                + "SUM(" + netPrice + " * DATEDIFF(DAY,d.CheckInDate,d.CheckOutDate)) "
                + "FROM BookingDetail d WITH (HOLDLOCK) JOIN Booking b ON b.BookingID=d.BookingID "
                + "WHERE d.BookingID=? GROUP BY d.RoomTypeID,b.CustomerID";
        try (PreparedStatement ps = conn.prepareStatement(rooms)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roomTypeIds.add(rs.getInt(1));
                    customerId = rs.getInt(2);
                    roomAmounts.add(rs.getBigDecimal(3));
                    baseAmounts.add(rs.getBigDecimal(4));
                }
            }
        }
        if (!eligible(conn, voucher, roomTypeIds, customerId, bookingId)) {
            return null;
        }
        BigDecimal amount = calculate(voucher, roomAmounts, baseAmounts, total);
        return amount.signum() > 0 ? new DiscountQuote(voucher.getId(), amount) : null;
    }

    private static BigDecimal calculate(Discount voucher, List<BigDecimal> roomAmounts,
            List<BigDecimal> baseAmounts, BigDecimal total) {
        return VoucherPolicy.discountAtRate(voucher.getProgramName() == null ? roomAmounts : baseAmounts,
                total, voucher.getApplicableSaleOff(), voucher.getMinimumAmount(), voucher.getMaximumDiscount());
    }

    private static boolean eligible(Connection conn, Discount voucher, Set<Integer> roomTypes,
            int customerId, int bookingId) throws SQLException {
        if (voucher.getProgramName() == null) {
            return true;
        }
        if (customerId <= 0 || roomTypes.isEmpty()) {
            return false;
        }
        Set<Integer> allowed = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT RoomTypeID FROM DiscountRoomType WHERE DiscountID=?")) {
            ps.setInt(1, voucher.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    allowed.add(rs.getInt(1));
                }
            }
        }
        if (!allowed.containsAll(roomTypes)) {
            return false;
        }
        String sql = "SELECT COUNT(DISTINCT p.BookingID) FROM Payment p JOIN Booking b ON b.BookingID=p.BookingID "
                + "WHERE p.DiscountID=? AND b.CustomerID=? AND p.BookingID<>? "
                + "AND p.PaymentStatus IN ('pending','paid','refunded')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, voucher.getId());
            ps.setInt(2, customerId);
            ps.setInt(3, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) < voucher.getPerCustomerLimit();
            }
        }
    }

    static final class DiscountQuote {
        final int id;
        final BigDecimal amount;

        DiscountQuote(int id, BigDecimal amount) {
            this.id = id;
            this.amount = amount;
        }
    }

    /*
     * =========================================================
     * GET ALL PROMOTIONS
     * =========================================================
     */
    public List<Discount> getAll() throws SQLException {

        List<Discount> discounts =
                new ArrayList<>();

        String sql =
                "SELECT " + VOUCHER_COLUMNS + ", " + USED_QUANTITY + " AS UsedQuantity, "
                + RESERVED_QUANTITY + " AS ReservedQuantity "
                + "FROM Discount WHERE IsArchived = 0 "
                + "ORDER BY DiscountID DESC";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql);
             ResultSet rs =
                     ps.executeQuery()) {

            while (rs.next()) {

                Discount voucher = mapDiscount(rs);
                voucher.setUsedQuantity(rs.getLong("UsedQuantity"));
                voucher.setReservedQuantity(rs.getLong("ReservedQuantity"));
                discounts.add(voucher);
            }

        }

        return discounts;
    }

    public void createDiscount(
            String code,
            int quantity,
            BigDecimal saleOff,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal minimumAmount,
            BigDecimal maximumDiscount,
            boolean active) throws SQLException {
        Discount voucher = new Discount(0, code, quantity, saleOff, startDate, endDate,
                minimumAmount, maximumDiscount, active);
        createDiscount(voucher, Set.of());
    }

    public List<RoomType> getVoucherRoomTypes() throws SQLException {
        List<RoomType> roomTypes = new ArrayList<>();
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(
                        "SELECT RoomTypeID,Name FROM RoomType WHERE IsActive=1 ORDER BY Name,RoomTypeID");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                RoomType roomType = new RoomType();
                roomType.setId(rs.getInt(1));
                roomType.setName(rs.getString(2));
                roomTypes.add(roomType);
            }
        }
        return roomTypes;
    }

    public void createDiscount(Discount voucher, Set<Integer> roomTypes) throws SQLException {
        String sql = "INSERT INTO Discount (Code,Quantity,SaleOff,StartDate,EndDate,MinimumAmount,MaximumDiscount,"
                + "IsActive,ProgramName,PerCustomerLimit,Campaign) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                int id;
                try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setNString(1, voucher.getCode());
                    ps.setInt(2, voucher.getQuantity());
                    ps.setBigDecimal(3, voucher.getSaleOff());
                    ps.setObject(4, voucher.getStartDate(), java.sql.Types.DATE);
                    ps.setObject(5, voucher.getEndDate(), java.sql.Types.DATE);
                    ps.setBigDecimal(6, voucher.getMinimumAmount());
                    ps.setBigDecimal(7, voucher.getMaximumDiscount());
                    ps.setBoolean(8, voucher.isActive());
                    ps.setNString(9, voucher.getProgramName());
                    ps.setObject(10, voucher.getPerCustomerLimit(), java.sql.Types.INTEGER);
                    ps.setString(11, voucher.getCampaign().name());
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Expected one voucher row to be inserted");
                    }
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Missing generated voucher ID");
                        }
                        id = keys.getInt(1);
                    }
                }
                if (voucher.getProgramName() != null || !roomTypes.isEmpty()) {
                    linkRoomTypes(conn, id, roomTypes);
                }
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                rollback(conn, ex);
                throw ex;
            }
        }
    }

    private void linkRoomTypes(Connection conn, int voucherId, Set<Integer> roomTypes)
            throws SQLException {
        if (roomTypes.isEmpty()) {
            throw new InvalidRoomTypesException();
        }
        try (PreparedStatement link = conn.prepareStatement(
                "INSERT INTO DiscountRoomType(DiscountID,RoomTypeID) "
                + "SELECT ?,RoomTypeID FROM RoomType WITH (HOLDLOCK) WHERE RoomTypeID=? AND IsActive=1")) {
            for (int roomType : new TreeSet<>(roomTypes)) {
                link.setInt(1, voucherId);
                link.setInt(2, roomType);
                if (link.executeUpdate() != 1) {
                    throw new InvalidRoomTypesException();
                }
            }
        }
    }

    public static final class InvalidRoomTypesException extends SQLException {
        public InvalidRoomTypesException() {
            super("No active room type matched a voucher selection");
        }
    }

    public static final class EditState {
        private final Discount voucher;
        private final Set<Integer> roomTypeIds;
        private final String version;

        private EditState(Discount voucher, Set<Integer> roomTypeIds) {
            this.voucher = voucher;
            this.roomTypeIds = Set.copyOf(roomTypeIds);
            this.version = versionOf(voucher, roomTypeIds);
        }

        public Discount getVoucher() { return voucher; }
        public Set<Integer> getRoomTypeIds() { return roomTypeIds; }

        public String getVersion() { return version; }

        public String getDeactivationVersion() {
            return version + ":" + (voucher.getReservedQuantity() > 0);
        }

        private static String versionOf(Discount voucher, Set<Integer> roomTypeIds) {
            // The configured total stays constant when checkout moves one use into or out of a hold.
            String values = String.join("\n", String.valueOf(voucher.getId()),
                    String.valueOf(voucher.getTotalQuantity()), String.valueOf(voucher.getSaleOff()),
                    String.valueOf(voucher.getStartDate()), String.valueOf(voucher.getEndDate()),
                    String.valueOf(voucher.getMinimumAmount()), String.valueOf(voucher.getMaximumDiscount()),
                    String.valueOf(voucher.isActive()), String.valueOf(voucher.getPerCustomerLimit()),
                    new TreeSet<>(roomTypeIds).toString(), String.valueOf(voucher.getProgramName()));
            return UUID.nameUUIDFromBytes(values.getBytes(StandardCharsets.UTF_8)).toString();
        }
    }

    public EditState getEditState(int id) throws SQLException {
        try (Connection conn = getConnection()) {
            return readEditState(conn, id);
        }
    }

    private EditState readEditState(Connection conn, int id) throws SQLException {
        Discount voucher = readVoucher(conn, id);
        if (voucher == null) {
            return null;
        }
        Set<Integer> roomTypes = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT RoomTypeID FROM DiscountRoomType WHERE DiscountID=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roomTypes.add(rs.getInt(1));
                }
            }
        }
        return new EditState(voucher, roomTypes);
    }

    public boolean updateDiscount(Discount revision, Set<Integer> roomTypes, String version,
            boolean confirmHighRate, boolean confirmRoomRemoval, boolean confirmDeactivation) throws SQLException {
        String sql = "UPDATE Discount SET Quantity=?, SaleOff=?, StartDate=?, EndDate=?, MinimumAmount=?, "
                + "MaximumDiscount=?, IsActive=?, ProgramName=?, PerCustomerLimit=? WHERE DiscountID=?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (!lockVoucher(conn, revision.getId())) {
                    conn.rollback();
                    return false;
                }
                EditState state = readEditState(conn, revision.getId());
                Discount current = state.getVoucher();
                if (current.isArchived()) {
                    conn.rollback();
                    return false;
                }
                if (!state.getVersion().equals(version)) {
                    throw new UpdateConflictException("stale-update");
                }
                long used = current.getUsedQuantity();
                if (revision.getQuantity() < used) {
                    throw new UpdateConflictException("invalid-total", used);
                }

                LocalDate today = ReportPeriod.today();
                LocalDate start = revision.getStartDate();
                LocalDate end = revision.getEndDate();
                if (current.getStartDate() != null && !current.getStartDate().isAfter(today)) {
                    if (start != null && !start.equals(current.getStartDate())) {
                        throw new UpdateConflictException("start-locked");
                    }
                    start = current.getStartDate();
                } else if (start == null || start.isBefore(today)) {
                    throw new UpdateConflictException("invalid-date-range");
                }
                if (end == null || end.isBefore(start) || end.isBefore(today)) {
                    throw new UpdateConflictException("invalid-date-range");
                }
                if (revision.getSaleOff().compareTo(BigDecimal.valueOf(30)) > 0
                        && revision.getSaleOff().compareTo(current.getApplicableSaleOff()) != 0 && !confirmHighRate) {
                    throw new UpdateConflictException("confirm-high-rate");
                }
                if (used > 0 && !roomTypes.containsAll(state.getRoomTypeIds()) && !confirmRoomRemoval) {
                    throw new UpdateConflictException("confirm-room-removal");
                }
                requireDeactivationConfirmation(current, revision.isActive(), confirmDeactivation);

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, Math.toIntExact(revision.getQuantity() - used));
                    ps.setBigDecimal(2, revision.getSaleOff());
                    ps.setObject(3, start, java.sql.Types.DATE);
                    ps.setObject(4, end, java.sql.Types.DATE);
                    ps.setBigDecimal(5, revision.getMinimumAmount());
                    ps.setBigDecimal(6, revision.getMaximumDiscount());
                    ps.setBoolean(7, revision.isActive());
                    ps.setNString(8, revision.getProgramName());
                    ps.setInt(9, revision.getPerCustomerLimit());
                    ps.setInt(10, revision.getId());
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Expected one voucher row to be updated");
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM DiscountRoomType WHERE DiscountID=?")) {
                    ps.setInt(1, revision.getId());
                    ps.executeUpdate();
                }
                linkRoomTypes(conn, revision.getId(), roomTypes);
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                rollback(conn, ex);
                throw ex;
            }
        }
    }

    public static final class UpdateConflictException extends SQLException {
        private final String reason;
        private final long usedQuantity;

        private UpdateConflictException(String reason) {
            this(reason, 0);
        }

        private UpdateConflictException(String reason, long usedQuantity) {
            super(reason);
            this.reason = reason;
            this.usedQuantity = usedQuantity;
        }

        public String getReason() { return reason; }
        public long getUsedQuantity() { return usedQuantity; }
    }

    private static void requireDeactivationConfirmation(Discount current, boolean active, boolean confirmed)
            throws UpdateConflictException {
        if (current.isActive() && !active && current.getReservedQuantity() > 0 && !confirmed) {
            throw new UpdateConflictException("confirm-deactivation");
        }
    }

    private static void rollback(Connection conn, Exception error) {
        try {
            conn.rollback();
        } catch (SQLException rollbackError) {
            error.addSuppressed(rollbackError);
        }
    }

    private static boolean lockVoucher(Connection conn, int id) throws SQLException {
        // Checkout takes the same voucher lock before recording a use.
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT DiscountID FROM Discount WITH (UPDLOCK,HOLDLOCK) WHERE DiscountID=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
    public boolean deleteDiscount(int id, String version) throws SQLException {
        if (version == null || version.isBlank()) {
            throw new UpdateConflictException("confirm-deactivation");
        }
        // Keep the voucher row for payments that reference it.
        return changeStatus(id, false, true, version);
    }

    public boolean setActive(int id, boolean active) throws SQLException {
        return setActive(id, active, false);
    }

    public boolean setActive(int id, boolean active, boolean confirmed) throws SQLException {
        return changeStatus(id, active, confirmed, null);
    }

    private boolean changeStatus(int id, boolean active, boolean confirmed, String deactivationVersion)
            throws SQLException {
        boolean archiving = deactivationVersion != null;
        String sql = archiving
                ? "UPDATE Discount SET IsActive=0, IsArchived=1 WHERE DiscountID=?"
                : "UPDATE Discount SET IsActive=? WHERE DiscountID=? AND IsArchived=0";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (!lockVoucher(conn, id)) {
                    conn.rollback();
                    return false;
                }
                if (archiving) {
                    EditState state = readEditState(conn, id);
                    if (state.getVoucher().isArchived()) {
                        conn.commit();
                        return true;
                    }
                    if (!state.getDeactivationVersion().equals(deactivationVersion)) {
                        throw new UpdateConflictException("stale-deactivation");
                    }
                } else if (!active && !confirmed) {
                    requireDeactivationConfirmation(readVoucher(conn, id), false, false);
                }
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    if (archiving) {
                        ps.setInt(1, id);
                    } else {
                        ps.setBoolean(1, active);
                        ps.setInt(2, id);
                    }
                    int updated = ps.executeUpdate();
                    if (!archiving && updated == 0) {
                        conn.rollback();
                        return false;
                    }
                    if (updated != 1) {
                        throw new SQLException("Expected one voucher status to be updated");
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                rollback(conn, ex);
                throw ex;
            }
        }
    }

    /*
     * =========================================================
     * GET BY ID
     * =========================================================
     */
    public Discount getDiscountById(int id) throws SQLException {
        try (Connection conn = getConnection()) {
            return readVoucher(conn, id);
        }
    }

    private Discount readVoucher(Connection conn, int id) throws SQLException {
        String sql =
                "SELECT " + VOUCHER_COLUMNS + ", " + USED_QUANTITY + " AS UsedQuantity, "
                + RESERVED_QUANTITY + " AS ReservedQuantity "
                + "FROM Discount "
                + "WHERE DiscountID = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs =
                    ps.executeQuery()) {

                if (rs.next()) {
                    Discount voucher = mapDiscount(rs);
                    voucher.setUsedQuantity(rs.getLong("UsedQuantity"));
                    voucher.setReservedQuantity(rs.getLong("ReservedQuantity"));
                    return voucher;
                }
            }

        }

        return null;
    }

    /*
     * =========================================================
     * GET ID BY CODE
     * Kept for compatibility.
     * =========================================================
     */
    public Integer getDiscountIDByCode(
            String code) {

        if (code == null
                || code.trim().isEmpty()) {

            return null;
        }

        String sql =
                "SELECT TOP (1) DiscountID "
                + "FROM Discount "
                + "WHERE Code = ? AND IsArchived = 0 ORDER BY IsActive DESC, DiscountID DESC";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql)) {

            ps.setString(
                    1,
                    code.trim()
            );

            try (ResultSet rs =
                    ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt(
                            "DiscountID"
                    );
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    /*
     * =========================================================
     * VALIDATE PROMOTION
     *
     * RDS:
     * - active
     * - correct date range
     * - quantity > 0
     * - minimum amount satisfied
     * =========================================================
     */
    public Discount getValidDiscount(
            String code,
            BigDecimal bookingAmount) {

        if (code == null
                || code.trim().isEmpty()
                || bookingAmount == null) {

            return null;
        }

        String sql =
                "SELECT " + VOUCHER_COLUMNS + " "
                + "FROM Discount "
                + "WHERE Code = ? "
                + "AND IsActive = 1 "
                + "AND Quantity > 0 "
                + "AND (StartDate IS NULL "
                + "     OR StartDate <= ?) "
                + "AND (EndDate IS NULL "
                + "     OR EndDate >= ?) "
                + "AND (MinimumAmount IS NULL "
                + "     OR ? >= MinimumAmount)";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql)) {

            ps.setString(
                    1,
                    code.trim()
            );

            Date today = Date.valueOf(ReportPeriod.today());
            ps.setDate(2, today);
            ps.setDate(3, today);
            ps.setBigDecimal(4, bookingAmount);

            try (ResultSet rs =
                    ps.executeQuery()) {

                if (rs.next()) {
                    return mapDiscount(rs);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    /*
     * =========================================================
     * PUBLIC ACTIVE PROMOTIONS
     * UC23
     * =========================================================
     */
    public List<Discount> getActivePromotions() {
        try (Connection conn = getConnection()) {
            return getActivePromotions(conn);
        } catch (SQLException ex) {
            java.util.logging.Logger.getLogger(DiscountDAO.class.getName())
                    .log(java.util.logging.Level.WARNING, "Unable to load active vouchers", ex);
            return List.of();
        }
    }

    public List<Discount> getPublicPromotions() throws SQLException {
        try (Connection conn = getConnection()) {
            return loadPromotions(conn, true);
        }
    }

    private List<Discount> getActivePromotions(Connection conn) throws SQLException {
        return loadPromotions(conn, false);
    }

    private List<Discount> loadPromotions(Connection conn, boolean publicCards) throws SQLException {
        List<Discount> list =
                new ArrayList<>();

        String details = publicCards
                ? ", " + USED_QUANTITY + " AS UsedQuantity, " + RESERVED_QUANTITY + " AS ReservedQuantity, "
                + "(SELECT STRING_AGG(NULLIF(TRIM(CONVERT(nvarchar(max), r.Name)), N''), N', ') "
                + "WITHIN GROUP (ORDER BY r.Name) FROM DiscountRoomType dr "
                + "JOIN RoomType r ON dr.RoomTypeID=r.RoomTypeID "
                + "WHERE dr.DiscountID=Discount.DiscountID AND r.IsActive=1) AS RoomNames"
                : "";
        String sql =
                "SELECT " + VOUCHER_COLUMNS + details + " "
                + "FROM Discount "
                + "WHERE IsActive = 1 AND IsArchived = 0 "
                + "AND NULLIF(TRIM(Code), '') IS NOT NULL "
                + "AND (MinimumAmount IS NULL OR MinimumAmount >= 0) "
                + "AND (ProgramName IS NULL OR (NULLIF(TRIM(ProgramName), N'') IS NOT NULL "
                + "AND PerCustomerLimit > 0 AND SaleOff <= 100)) "
                + "AND Quantity > 0 "
                + "AND SaleOff > 0 "
                + "AND (MaximumDiscount IS NULL OR MaximumDiscount >= 1) "
                + "AND (StartDate IS NULL OR StartDate <= ?) "
                + "AND (EndDate IS NULL OR EndDate >= ?) "
                + "ORDER BY CASE WHEN ProgramName IS NULL AND SaleOff > ? THEN ? ELSE SaleOff END DESC, DiscountID DESC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            Date today = Date.valueOf(ReportPeriod.today());
            ps.setDate(1, today);
            ps.setDate(2, today);
            ps.setBigDecimal(3, VoucherPolicy.MAX_RATE);
            ps.setBigDecimal(4, VoucherPolicy.MAX_RATE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Discount offer = mapDiscount(rs);
                    if (publicCards) {
                        offer.setUsedQuantity(rs.getLong("UsedQuantity"));
                        offer.setReservedQuantity(rs.getLong("ReservedQuantity"));
                        if (offer.getProgramName() != null) {
                            String names = rs.getNString("RoomNames");
                            if (names == null || names.isBlank()) continue;
                            offer.setApplicableRoomNames(names);
                        }
                    }
                    list.add(offer);
                }
            }

        }

        return list;
    }

    /*
     * =========================================================
     * DECREASE QUANTITY
     *
     * PaymentDAO sẽ thực hiện việc này trong cùng transaction.
     *
     * Method này vẫn giữ cho compatibility.
     * =========================================================
     */
    public boolean decreaseDiscountQuantity(
            int discountID) {

        String sql =
                "UPDATE Discount "
                + "SET Quantity = Quantity - 1 "
                + "WHERE DiscountID = ? "
                + "AND Quantity > 0";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql)) {

            ps.setInt(
                    1,
                    discountID
            );

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {

            e.printStackTrace();
            return false;
        }
    }

    /*
     * =========================================================
     * RESULTSET -> DISCOUNT
     * =========================================================
     */
    private static Discount mapDiscount(
            ResultSet rs)
            throws SQLException {

        Discount d =
                new Discount();
        d.setProgramName(rs.getNString("ProgramName"));
        d.setPerCustomerLimit(rs.getObject("PerCustomerLimit", Integer.class));
        String campaign = rs.getString("Campaign");
        try {
            d.setCampaign(VoucherCampaign.valueOf(campaign == null ? "" : campaign));
        } catch (IllegalArgumentException ex) {
            throw new SQLException("Invalid voucher campaign", ex);
        }
        d.setArchived(rs.getBoolean("IsArchived"));

        d.setId(
                rs.getInt("DiscountID")
        );

        d.setCode(
                rs.getString("Code")
        );

        d.setQuantity(
                rs.getInt("Quantity")
        );

        d.setSaleOff(
                rs.getBigDecimal("SaleOff")
        );

        Date startDate = rs.getDate("StartDate");
        Date endDate = rs.getDate("EndDate");
        d.setStartDate(startDate == null ? null : startDate.toLocalDate());
        d.setEndDate(endDate == null ? null : endDate.toLocalDate());

        d.setMinimumAmount(
                rs.getBigDecimal(
                        "MinimumAmount"
                )
        );

        d.setMaximumDiscount(
                rs.getBigDecimal(
                        "MaximumDiscount"
                )
        );

        d.setActive(
                rs.getBoolean(
                        "IsActive"
                )
        );

        return d;
    }

}
