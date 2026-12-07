package dao;

import db.DBContext;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.time.LocalDate;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import model.Discount;
import model.VoucherCampaign;
import util.ReportPeriod;
import util.VoucherPolicy;

public class DiscountDAO extends DBContext {
    public Map<String, BigDecimal> getOnlineVoucherTotals(List<BigDecimal> roomAmounts, BigDecimal total) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Discount voucher : getActivePromotions()) {
            BigDecimal discount = VoucherPolicy.discount(roomAmounts, total, voucher.getSaleOff(),
                    voucher.getMinimumAmount(), voucher.getMaximumDiscount());
            BigDecimal payable = total.subtract(discount);
            if (discount.signum() > 0 && payable.stripTrailingZeros().scale() <= 0) {
                totals.put(voucher.getCode(), payable.setScale(0));
            }
        }
        return totals;
    }

    static DiscountQuote quoteForBooking(Connection conn, int bookingId, String code, BigDecimal total)
            throws SQLException {
        List<BigDecimal> roomAmounts = new ArrayList<>();
        String rooms = "SELECT SUM(PricePerNight * DATEDIFF(DAY, CheckInDate, CheckOutDate)) "
                + "FROM BookingDetail WITH (HOLDLOCK) WHERE BookingID=? GROUP BY RoomTypeID";
        try (PreparedStatement ps = conn.prepareStatement(rooms)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roomAmounts.add(rs.getBigDecimal(1));
                }
            }
        }
        String sql = "SELECT DiscountID,SaleOff,MinimumAmount,MaximumDiscount "
                + "FROM Discount WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE Code=? AND IsActive=1 AND Quantity>0 AND "
                + "(StartDate IS NULL OR StartDate<=?) AND (EndDate IS NULL OR EndDate>=?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            Date today = Date.valueOf(ReportPeriod.today());
            ps.setNString(1, code.trim());
            ps.setDate(2, today);
            ps.setDate(3, today);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal amount = VoucherPolicy.discount(roomAmounts, total, rs.getBigDecimal(2),
                            rs.getBigDecimal(3), rs.getBigDecimal(4));
                    if (amount.signum() > 0) {
                        return new DiscountQuote(rs.getInt(1), amount);
                    }
                }
            }
        }
        return null;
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
    public List<Discount> getAll() {

        List<Discount> discounts =
                new ArrayList<>();

        String sql =
                "SELECT "
                + "DiscountID, "
                + "Code, "
                + "Quantity, "
                + "SaleOff, "
                + "StartDate, "
                + "EndDate, "
                + "MinimumAmount, "
                + "MaximumDiscount, "
                + "IsActive, Campaign "
                + "FROM Discount "
                + "ORDER BY DiscountID DESC";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql);
             ResultSet rs =
                     ps.executeQuery()) {

            while (rs.next()) {

                discounts.add(
                        mapDiscount(rs)
                );
            }

        } catch (SQLException e) {
            e.printStackTrace();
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
            boolean active,
            VoucherCampaign campaign) throws SQLException {

        String sql =
                "INSERT INTO Discount "
                + "(Code, Quantity, SaleOff, "
                + "StartDate, EndDate, "
                + "MinimumAmount, MaximumDiscount, "
                + "IsActive, Campaign) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql)) {

            ps.setString(1, code);
            ps.setInt(2, quantity);
            ps.setBigDecimal(3, saleOff);
            ps.setDate(4, Date.valueOf(startDate));
            ps.setDate(5, Date.valueOf(endDate));
            ps.setBigDecimal(6, minimumAmount);
            ps.setBigDecimal(7, maximumDiscount);
            ps.setBoolean(8, active);
            ps.setString(9, campaign.name());
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Expected one voucher row to be inserted");
            }
        }
    }

    /*
     * =========================================================
     * UPDATE
     *
     * Old method preserved.
     * =========================================================
     */
    public void updateDiscount(
            int id,
            String code,
            int quantity,
            BigDecimal saleOff) {

        Discount old =
                getDiscountById(id);

        if (old == null) {
            return;
        }

        updateDiscount(
                id,
                code,
                quantity,
                saleOff,
                old.getStartDate(),
                old.getEndDate(),
                old.getMinimumAmount(),
                old.getMaximumDiscount(),
                old.isActive()
        );
    }

    public boolean updateDiscount(
            int id,
            String code,
            int quantity,
            BigDecimal saleOff,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal minimumAmount,
            BigDecimal maximumDiscount,
            boolean active) {
        Discount current = getDiscountById(id);
        return current != null && updateDiscount(id, current.getQuantity(), code, quantity,
                saleOff, startDate, endDate, minimumAmount, maximumDiscount, active);
    }

    /**
     * Applies an edit against the quantity the admin saw when opening the form.
     * Successful checkouts decrement Quantity concurrently; preserve those
     * decrements when a stale promotion form is submitted.
     */
    public boolean updateDiscount(
            int id, int quantityWhenLoaded, String code, int requestedQuantity,
            BigDecimal saleOff, LocalDate startDate, LocalDate endDate,
            BigDecimal minimumAmount, BigDecimal maximumDiscount, boolean active) {
        if (quantityWhenLoaded < 0 || requestedQuantity < 0) return false;
        String sql = "UPDATE Discount SET Code=?, Quantity=?, SaleOff=?, StartDate=?, EndDate=?, "
                + "MinimumAmount=?, MaximumDiscount=?, IsActive=? WHERE DiscountID=?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                int currentQuantity;
                try (PreparedStatement lock = conn.prepareStatement(
                        "SELECT Quantity FROM Discount WITH(UPDLOCK,HOLDLOCK) WHERE DiscountID=?")) {
                    lock.setInt(1, id);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) { conn.rollback(); return false; }
                        currentQuantity = rs.getInt(1);
                    }
                }
                int concurrentUses = Math.max(0, quantityWhenLoaded - currentQuantity);
                int safeQuantity = Math.max(0, requestedQuantity - concurrentUses);
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, code);
                    ps.setInt(2, safeQuantity);
                    ps.setBigDecimal(3, saleOff);
                    ps.setObject(4, startDate);
                    ps.setObject(5, endDate);
                    ps.setBigDecimal(6, minimumAmount);
                    ps.setBigDecimal(7, maximumDiscount);
                    ps.setBoolean(8, active);
                    ps.setInt(9, id);
                    boolean updated = ps.executeUpdate() > 0;
                    conn.commit();
                    return updated;
                }
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /*
     * =========================================================
     * DELETE
     *
     * Không DELETE vật lý nữa.
     *
     * Payment có FK tới Discount nên promotion đã được sử dụng
     * phải được giữ để bảo toàn lịch sử.
     * =========================================================
     */
    public void deleteDiscount(int id) {

        deactivateDiscount(id);
    }

    public boolean deactivateDiscount(int id) {

        String sql =
                "UPDATE Discount "
                + "SET IsActive = 0 "
                + "WHERE DiscountID = ?";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {

            e.printStackTrace();
            return false;
        }
    }

    /*
     * =========================================================
     * GET BY ID
     * =========================================================
     */
    public Discount getDiscountById(int id) {

        String sql =
                "SELECT "
                + "DiscountID, "
                + "Code, "
                + "Quantity, "
                + "SaleOff, "
                + "StartDate, "
                + "EndDate, "
                + "MinimumAmount, "
                + "MaximumDiscount, "
                + "IsActive, Campaign "
                + "FROM Discount "
                + "WHERE DiscountID = ?";

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql)) {

            ps.setInt(1, id);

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
                "SELECT DiscountID "
                + "FROM Discount "
                + "WHERE Code = ?";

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
                "SELECT "
                + "DiscountID, "
                + "Code, "
                + "Quantity, "
                + "SaleOff, "
                + "StartDate, "
                + "EndDate, "
                + "MinimumAmount, "
                + "MaximumDiscount, "
                + "IsActive, Campaign "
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

        List<Discount> list =
                new ArrayList<>();

        String sql =
                "SELECT "
                + "DiscountID, "
                + "Code, "
                + "Quantity, "
                + "SaleOff, "
                + "StartDate, "
                + "EndDate, "
                + "MinimumAmount, "
                + "MaximumDiscount, "
                + "IsActive, Campaign "
                + "FROM Discount "
                + "WHERE IsActive = 1 "
                + "AND Quantity > 0 "
                + "AND SaleOff > 0 "
                + "AND (MaximumDiscount IS NULL OR MaximumDiscount >= 1) "
                + "AND (StartDate IS NULL OR StartDate <= ?) "
                + "AND (EndDate IS NULL OR EndDate >= ?) "
                + "ORDER BY CASE WHEN SaleOff > ? THEN ? ELSE SaleOff END DESC, DiscountID DESC";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            Date today = Date.valueOf(ReportPeriod.today());
            ps.setDate(1, today);
            ps.setDate(2, today);
            ps.setBigDecimal(3, VoucherPolicy.MAX_RATE);
            ps.setBigDecimal(4, VoucherPolicy.MAX_RATE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapDiscount(rs));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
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
    private Discount mapDiscount(
            ResultSet rs)
            throws SQLException {

        Discount d =
                new Discount();
        d.setCampaign(VoucherCampaign.valueOf(rs.getString("Campaign")));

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
