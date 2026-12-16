package dao;

import db.DBContext;
import listener.NotificationEventListener;
import model.WalletTopUp;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.ThreadLocalRandom;

public class WalletTopUpDAO extends DBContext {
    private static final long ORDER_MIN = 800_000_000_000_000L;
    private static final long ORDER_LIMIT = 900_000_000_000_000L;

    public static boolean owns(long code) {
        return code >= ORDER_MIN && code < ORDER_LIMIT;
    }

    private static PreparedStatement sql(Connection c, String query, Object... args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(query);
        try {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        } catch (SQLException ex) {
            ps.close();
            throw ex;
        }
    }

    private static int update(Connection c, String query, Object... args) throws SQLException {
        try (PreparedStatement ps = sql(c, query, args)) { return ps.executeUpdate(); }
    }

    private static WalletTopUp read(Connection c, String query, Object... args) throws SQLException {
        try (PreparedStatement ps = sql(c, query, args); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return null;
            return new WalletTopUp(rs.getInt("TopUpID"), rs.getInt("WalletID"),
                    rs.getLong("OrderCode"), rs.getBigDecimal("Amount").longValueExact(),
                    rs.getString("Status"), rs.getString("CheckoutUrl"),
                    rs.getString("PaymentLinkId"), rs.getString("FailureReason"),
                    rs.getObject("ExpiredAt", LocalDateTime.class).toInstant(ZoneOffset.UTC));
        }
    }

    public WalletTopUp create(int customerId, long amount) throws SQLException {
        long orderCode = ThreadLocalRandom.current().nextLong(ORDER_MIN, ORDER_LIMIT);
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                boolean legacy;
                try (PreparedStatement ps = c.prepareStatement("SELECT CASE WHEN COL_LENGTH('dbo.Wallet','UserID') IS NULL THEN 0 ELSE 1 END");
                        ResultSet rs = ps.executeQuery()) {
                    rs.next(); legacy = rs.getInt(1) == 1;
                }
                String insertWallet = legacy
                        ? "INSERT dbo.Wallet(CustomerID,UserID,Balance) SELECT CustomerID,UserID,0 FROM dbo.Customer WHERE CustomerID=?"
                        : "INSERT dbo.Wallet(CustomerID,Balance) VALUES (?,0)";
                update(c, "IF NOT EXISTS (SELECT 1 FROM dbo.Wallet WITH(UPDLOCK,HOLDLOCK) WHERE CustomerID=?) " + insertWallet,
                        customerId, customerId);
                update(c, "INSERT dbo.WalletTopUp(WalletID,Amount,Status,OrderCode) "
                        + "SELECT WalletID,?,'pending',? FROM dbo.Wallet WHERE CustomerID=?", amount, orderCode, customerId);
                WalletTopUp result = read(c, "SELECT * FROM dbo.WalletTopUp WHERE OrderCode=?", orderCode);
                if (result == null) throw new SQLException("Top-up not created");
                c.commit();
                return result;
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }

    public WalletTopUp findForCustomer(int topUpId, int customerId) throws SQLException {
        try (Connection c = getConnection()) {
            return read(c, "SELECT u.* FROM dbo.WalletTopUp u JOIN dbo.Wallet w ON w.WalletID=u.WalletID "
                    + "WHERE u.TopUpID=? AND w.CustomerID=?", topUpId, customerId);
        }
    }

    public WalletTopUp findByOrder(long orderCode) throws SQLException {
        try (Connection c = getConnection()) {
            return read(c, "SELECT * FROM dbo.WalletTopUp WHERE OrderCode=?", orderCode);
        }
    }

    public void saveLink(long orderCode, String url, String linkId) throws SQLException {
        try (Connection c = getConnection()) {
            update(c, "UPDATE dbo.WalletTopUp SET CheckoutUrl=COALESCE(CheckoutUrl,?), "
                    + "PaymentLinkId=COALESCE(PaymentLinkId,?) WHERE OrderCode=? AND Status='pending' "
                    + "AND (PaymentLinkId IS NULL OR PaymentLinkId=?)", url, linkId, orderCode, linkId);
        }
    }

    public static final class PendingOrder {
        public final int topUpId;
        public final long orderCode;
        PendingOrder(int topUpId, long orderCode) {
            this.topUpId = topUpId;
            this.orderCode = orderCode;
        }
    }

    public List<PendingOrder> findPendingBatch(int afterId, int limit) throws SQLException {
        List<PendingOrder> rows = new ArrayList<>();
        try (Connection c = getConnection();
                PreparedStatement ps = sql(c, "SELECT TOP (?) TopUpID, OrderCode FROM dbo.WalletTopUp "
                        + "WHERE Status='pending' AND TopUpID > ? ORDER BY TopUpID", limit, afterId);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) rows.add(new PendingOrder(rs.getInt(1), rs.getLong(2)));
        }
        return rows;
    }

    public void markFailed(long orderCode, String reason) throws SQLException {
        try (Connection c = getConnection()) {
            int changed = update(c, "UPDATE dbo.WalletTopUp SET Status='failed',FailureReason=? "
                    + "WHERE OrderCode=? AND Status='pending'", reason, orderCode);
            if (changed > 0) NotificationEventListener.reconcileSoon();
        }
    }

    public boolean creditVerified(long orderCode, long amount, String linkId) throws SQLException {
        try (Connection c = getConnection()) {
            // These immutable references are read before opening the transaction.
            // Never join Payment while waiting for the booking update lock: that
            // could hold a shared payment lock against a concurrent settlement.
            Integer paymentId = null;
            Integer bookingId = null;
            try (PreparedStatement ps = sql(c, "SELECT PaymentID FROM WalletTopUp WHERE OrderCode=?", orderCode);
                    ResultSet rs = ps.executeQuery()) {
                if (rs.next()) paymentId = (Integer) rs.getObject(1);
            }
            if (paymentId != null) {
                try (PreparedStatement ps = sql(c, "SELECT BookingID FROM Payment WHERE PaymentID=?", paymentId);
                        ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Missing top-up payment");
                    bookingId = rs.getInt(1);
                }
            }
            c.setAutoCommit(false);
            try {
                // Match checkout/cancellation lock order before locking this top-up.
                if (bookingId != null) {
                    try (PreparedStatement ps = sql(c, "SELECT BookingID FROM Booking WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=?", bookingId);
                            ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new SQLException("Missing top-up booking");
                    }
                }
                WalletTopUp row = read(c, "SELECT * FROM dbo.WalletTopUp WITH(UPDLOCK,HOLDLOCK) WHERE OrderCode=?", orderCode);
                if (row == null || row.getAmount() != amount || (row.getPaymentLinkId() != null
                        && !row.getPaymentLinkId().equals(linkId))) {
                    c.rollback(); return false;
                }
                if ("paid".equals(row.getStatus())) { c.commit(); return true; }
                if (update(c, "UPDATE dbo.Wallet SET Balance=Balance+? WHERE WalletID=?", amount, row.getWalletId()) != 1)
                    throw new SQLException("Wallet not found");
                update(c, "INSERT dbo.WalletTransaction(WalletID,BookingID,TopUpID,Amount,TransactionType,Description,CreatedAt) "
                        + "VALUES (?,NULL,?,?,'topup',N'PayOS wallet top-up',SYSDATETIME())", row.getWalletId(), row.getTopUpId(), amount);
                update(c, "UPDATE dbo.WalletTopUp SET Status='paid',PaidAt=SYSUTCDATETIME(),FailureReason=NULL, "
                        + "PaymentLinkId=COALESCE(PaymentLinkId,?) WHERE TopUpID=?", linkId, row.getTopUpId());
                if (paymentId != null) WalletBookingPaymentDAO.settle(c, paymentId);
                c.commit();
                NotificationEventListener.reconcileSoon();
                return true;
            } catch (SQLException | RuntimeException ex) { c.rollback(); throw ex; }
        }
    }
}
