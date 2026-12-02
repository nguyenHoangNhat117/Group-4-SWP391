package dao;

import model.WalletHistoryDTO;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class WalletDAO {
    private static final DateTimeFormatter SQL_DATE =
            DateTimeFormatter.ISO_LOCAL_DATE;

    private static final String HISTORY_SQL =
            " FROM ("
            + " SELECT CAST(NULL AS int) AS TransactionID, u.TopUpID,"
            + " u.Amount, N'topup' AS TransactionType, u.Status,"
            + " DATEADD(HOUR, 7, u.CreatedAt) AS CreatedAt,"
            + " CAST(CASE WHEN u.Status = 'pending'"
            + " AND u.ExpiredAt > SYSUTCDATETIME()"
            + " AND (u.FailureReason IS NULL OR u.FailureReason NOT IN ('LINK_CANCELLED', 'LINK_EXPIRED'))"
            + " THEN 1 ELSE 0 END AS bit) AS CanContinue,"
            + " DATEDIFF_BIG(MILLISECOND, CONVERT(datetime2, '1970-01-01'), u.ExpiredAt) AS ExpiresEpochMs,"
            + " CAST(CASE WHEN u.FailureReason IN ('LINK_CANCELLED', 'LINK_EXPIRED') THEN 1 ELSE 0 END AS bit) AS LinkUnavailable"
            + " FROM dbo.WalletTopUp u"
            + " JOIN dbo.Wallet w ON w.WalletID = u.WalletID"
            + " WHERE w.CustomerID = ?"
            + " UNION ALL"
            + " SELECT t.WalletTransactionID, CAST(NULL AS int),"
            + " t.Amount, t.TransactionType, 'paid',"
            + " CASE WHEN t.TransactionType = 'withdrawal'"
            + " THEN DATEADD(HOUR, 7, t.CreatedAt) ELSE t.CreatedAt END,"
            + " CAST(0 AS bit), CAST(NULL AS bigint), CAST(0 AS bit)"
            + " FROM dbo.WalletTransaction t"
            + " JOIN dbo.Wallet w ON w.WalletID = t.WalletID"
            + " WHERE w.CustomerID = ? AND t.TopUpID IS NULL"
            + " ) h WHERE 1 = 1";

    public Integer findCustomerId(Connection conn, int userId)
            throws SQLException {
        String sql = "SELECT CustomerID FROM dbo.Customer WHERE UserID = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("CustomerID") : null;
            }
        }
    }

    public BigDecimal getBalance(Connection conn, int customerId)
            throws SQLException {
        String sql = "SELECT Balance FROM dbo.Wallet WHERE CustomerID = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal("Balance") : BigDecimal.ZERO;
            }
        }
    }

    public int countHistory(Connection conn, int customerId, String status,
            LocalDate fromDate, LocalDate toDate) throws SQLException {
        String sql = "SELECT COUNT(*)" + HISTORY_SQL
                + filters(status, fromDate, toDate);
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindFilters(ps, customerId, status, fromDate, toDate);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public List<WalletHistoryDTO> getHistory(Connection conn, int customerId,
            String status, LocalDate fromDate, LocalDate toDate,
            int offset, int pageSize) throws SQLException {
        String sql = "SELECT h.TransactionID, h.TopUpID, h.Amount,"
                + " h.TransactionType, h.Status,"
                + " CONVERT(varchar(19), h.CreatedAt, 120) AS CreatedAt,"
                + " h.CanContinue, h.ExpiresEpochMs, h.LinkUnavailable" + HISTORY_SQL
                + filters(status, fromDate, toDate)
                + " ORDER BY h.CreatedAt DESC, h.TopUpID DESC, h.TransactionID DESC"
                + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        List<WalletHistoryDTO> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int index = bindFilters(ps, customerId, status, fromDate, toDate);
            ps.setInt(index++, offset);
            ps.setInt(index, pageSize);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new WalletHistoryDTO(
                            rs.getObject("TransactionID", Integer.class),
                            rs.getObject("TopUpID", Integer.class),
                            rs.getBigDecimal("Amount"),
                            rs.getString("TransactionType"),
                            rs.getString("Status"),
                            rs.getString("CreatedAt"),
                            rs.getBoolean("CanContinue"),
                            rs.getObject("ExpiresEpochMs", Long.class),
                            rs.getBoolean("LinkUnavailable")));
                }
            }
        }
        return result;
    }

    private String filters(String status, LocalDate fromDate, LocalDate toDate) {
        StringBuilder sql = new StringBuilder();
        if (!status.isEmpty()) {
            sql.append(" AND h.Status = ?");
        }
        if (fromDate != null) {
            sql.append(" AND h.CreatedAt >= CONVERT(date, ?, 23)");
        }
        if (toDate != null) {
            sql.append(" AND h.CreatedAt < CONVERT(date, ?, 23)");
        }
        return sql.toString();
    }

    private int bindFilters(PreparedStatement ps, int customerId, String status,
            LocalDate fromDate, LocalDate toDate) throws SQLException {
        int index = 1;
        ps.setInt(index++, customerId);
        ps.setInt(index++, customerId);
        if (!status.isEmpty()) {
            ps.setString(index++, status);
        }
        if (fromDate != null) {
            ps.setString(index++, fromDate.format(SQL_DATE));
        }
        if (toDate != null) {
            ps.setString(index++, toDate.plusDays(1).format(SQL_DATE));
        }
        return index;
    }
}
