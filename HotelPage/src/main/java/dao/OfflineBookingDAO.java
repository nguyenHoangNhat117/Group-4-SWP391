package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import util.AuthSupport;
import util.ReportPeriod;

public class OfflineBookingDAO extends DBContext {

    public void expireHolds() throws SQLException {
        try (Connection c = getConnection(); CallableStatement ps = c.prepareCall(
                "{call dbo.ExpireOfflineBookingHolds}"
        )) {
            ps.execute();
        }
    }

    public String creator(int bookingId) throws SQLException {
        String sql
                = "SELECT u.DisplayName "
                + "FROM Booking b "
                + "JOIN [User] u ON u.UserID=b.CreatedByUserID "
                + "WHERE b.BookingID=?";

        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, bookingId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private void requireActor(Connection c, int actor)
            throws SQLException {

        String sql
                = "SELECT UserID FROM [User] WITH(HOLDLOCK) "
                + "WHERE UserID=? "
                + "AND Role IN ('staff','admin') "
                + "AND AccountStatus='active'";

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, actor);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException(
                            "Nhân viên không còn quyền tạo đặt phòng. "
                            + "Vui lòng đăng nhập lại."
                    );
                }
            }
        }
    }

    private static final String ELIGIBLE_PROMOTION
            = "IsActive=1 AND Quantity>0 AND SaleOff BETWEEN 0 AND 100 "
            + "AND (StartDate IS NULL OR StartDate<=?) "
            + "AND (EndDate IS NULL OR EndDate>=?) "
            + "AND (StartDate IS NULL OR EndDate IS NULL OR StartDate<=EndDate) "
            + "AND (MinimumAmount IS NULL OR MinimumAmount>=0) "
            + "AND (MaximumDiscount IS NULL OR MaximumDiscount>=0)";

    static BigDecimal discounted(
            Connection c,
            String code,
            BigDecimal gross
    ) throws SQLException {

        if (code == null || code.isEmpty()) {
            return gross;
        }

        String sql
                = "SELECT SaleOff,MaximumDiscount "
                + "FROM Discount WITH(HOLDLOCK) "
                + "WHERE Code=? AND " + ELIGIBLE_PROMOTION
                + " AND (MinimumAmount IS NULL OR MinimumAmount<=?)";

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setNString(1, code);
            ps.setObject(2, ReportPeriod.today());
            ps.setObject(3, ReportPeriod.today());
            ps.setBigDecimal(4, gross);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException(
                            "Mã khuyến mãi không hợp lệ, hết hạn, "
                            + "hết lượt hoặc chưa đủ giá trị tối thiểu."
                    );
                }

                BigDecimal amount = gross
                        .multiply(rs.getBigDecimal(1))
                        .divide(
                                BigDecimal.valueOf(100),
                                2,
                                RoundingMode.HALF_UP
                        );

                BigDecimal cap = rs.getBigDecimal(2);

                if (cap != null) {
                    amount = amount.min(cap);
                }

                return gross.subtract(amount).max(BigDecimal.ZERO);
            }
        }
    }

    public Map<String, Object> counterSummary(int bookingId)
            throws SQLException {

        expireHolds();

        try (Connection c = getConnection()) {
            c.setAutoCommit(false);

            try {
                Map<String, Object> data = new LinkedHashMap<>();

                String sql
                        = "SELECT b.TotalPrice,b.Status,"
                        + "b.OfflinePromotionCode,"
                        + "u.DisplayName Creator,"
                        + "cu.FirstName,cu.LastName,"
                        + "b.HoldExpiresAt,b.OfflineDepositPercent,b.CreatedByUserID,b.OnlineDepositPolicy,b.BookingDate "
                        + "FROM Booking b WITH(HOLDLOCK) "
                        + "LEFT JOIN [User] u "
                        + "ON u.UserID=b.CreatedByUserID "
                        + "JOIN Customer cu "
                        + "ON cu.CustomerID=b.CustomerID "
                        + "WHERE b.BookingID=?";

                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setInt(1, bookingId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException(
                                    "Không tìm thấy đơn đặt phòng."
                            );
                        }

                        data.put("bookingId", bookingId);
                        data.put("total", rs.getBigDecimal(1));
                        data.put("status", rs.getString(2));
                        data.put(
                                "promotionCode",
                                AuthSupport.text(rs.getString(3))
                        );
                        data.put("creator", rs.getString(4));
                        data.put("offline", rs.getObject("CreatedByUserID") != null);
                        data.put("legacyOnline", rs.getObject("CreatedByUserID") == null
                                && !rs.getBoolean("OnlineDepositPolicy"));
                        data.put(
                                "customerName",
                                AuthSupport.text(rs.getString(6))
                                + " "
                                + AuthSupport.text(rs.getString(5))
                        );

                        java.time.LocalDateTime expiresAt = rs.getObject(7, java.time.LocalDateTime.class);
                        String deadline = expiresAt == null ? null
                                : expiresAt.atOffset(java.time.ZoneOffset.UTC)
                                        .atZoneSameInstant(
                                                java.time.ZoneId.of(
                                                        "Asia/Ho_Chi_Minh"
                                                )
                                        )
                                        .format(
                                                java.time.format.DateTimeFormatter
                                                        .ofPattern(
                                                                "dd/MM/yyyy HH:mm:ss"
                                                        )
                                        );

                        data.put("holdExpiresAt", deadline);
                        data.put("bookingDate", rs.getObject("BookingDate", java.time.LocalDateTime.class));
                        data.put("depositPercent", rs.getInt(8));
                    }
                }

                BigDecimal paid;

                String paidSql
                        = "SELECT COALESCE(SUM(Amount-COALESCE(RefundedAmount,0)),0) "
                        + "FROM Payment WITH(HOLDLOCK) "
                        + "WHERE BookingID=? "
                        + "AND PaymentStatus='paid'";

                try (PreparedStatement ps
                        = c.prepareStatement(paidSql)) {
                    ps.setInt(1, bookingId);

                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        paid = rs.getBigDecimal(1);
                    }
                }

                BigDecimal total = (BigDecimal) data.get("total");
                BigDecimal payable = total;

                boolean pending
                        = "pending".equals(data.get("status"));
                boolean offline = Boolean.TRUE.equals(data.get("offline"));

                if (offline && paid.signum() == 0 && pending) {
                    try {
                        payable = discounted(
                                c,
                                (String) data.get("promotionCode"),
                                total
                        );
                    } catch (IllegalArgumentException e) {
                        data.put("promotionError", e.getMessage());
                    }
                }

                data.put("paid", paid);
                data.put("payable", payable);
                data.put(
                        "remaining",
                        "cancelled".equals(data.get("status")) ? BigDecimal.ZERO
                        : payable.subtract(paid).max(BigDecimal.ZERO)
                );
                data.put("firstPayment", offline && paid.signum() == 0);
                data.put("depositAmount", payable.multiply(BigDecimal.valueOf((Integer) data.get("depositPercent")))
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING));
                data.put(
                        "canChange",
                        offline && pending && paid.signum() == 0
                );

                boolean payableStatus = Arrays.asList(
                        "pending", "confirmed", "checked_in"
                ).contains(data.get("status"));

                data.put(
                        "canPay",
                        !Boolean.TRUE.equals(data.get("legacyOnline"))
                        && !data.containsKey("promotionError")
                        && payableStatus
                        && (offline || !pending)
                        && (payable.compareTo(paid) > 0
                        || (paid.signum() == 0 && pending))
                );

                c.commit();
                return data;

            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public void changePending(
            int actor,
            int bookingId,
            String code,
            boolean cancel
    ) throws SQLException {

        expireHolds();
        code = AuthSupport.text(code);

        if (code.length() > 50) {
            throw new IllegalArgumentException(
                    "Mã khuyến mãi tối đa 50 ký tự."
            );
        }

        try (Connection c = getConnection()) {
            c.setAutoCommit(false);

            try {
                requireActor(c, actor);

                BigDecimal total;

                String sql
                        = "SELECT TotalPrice "
                        + "FROM Booking WITH(UPDLOCK,HOLDLOCK) "
                        + "WHERE BookingID=? "
                        + "AND CreatedByUserID IS NOT NULL "
                        + "AND Status='pending' "
                        + "AND HoldExpiresAt>SYSUTCDATETIME()";

                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setInt(1, bookingId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException(
                                    "Đơn đã hết hạn hoặc không còn "
                                    + "pending. Tải lại trang."
                            );
                        }

                        total = rs.getBigDecimal(1);
                    }
                }

                String paidSql
                        = "SELECT 1 FROM Payment WITH(HOLDLOCK) "
                        + "WHERE BookingID=? "
                        + "AND PaymentStatus='paid'";

                try (PreparedStatement ps
                        = c.prepareStatement(paidSql)) {
                    ps.setInt(1, bookingId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            throw new IllegalArgumentException(
                                    "Đơn đã có thanh toán. "
                                    + "Không thể sửa hoặc hủy qua UC09."
                            );
                        }
                    }
                }

                if (!cancel) {
                    discounted(c, code, total);
                }

                String updateSql = cancel
                        ? "UPDATE Booking SET Status='cancelled',"
                        + "CancellationDate=SYSDATETIME(),"
                        + "CancellationReason="
                        + "N'Khách hủy trước thanh toán' "
                        + "WHERE BookingID=?"
                        : "UPDATE Booking "
                        + "SET OfflinePromotionCode=? "
                        + "WHERE BookingID=?";

                try (PreparedStatement ps
                        = c.prepareStatement(updateSql)) {
                    if (cancel) {
                        ps.setInt(1, bookingId);
                    } else {
                        ps.setNString(
                                1, code.isEmpty() ? null : code
                        );
                        ps.setInt(2, bookingId);
                    }

                    ps.executeUpdate();
                }

                c.commit();

            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }
}
