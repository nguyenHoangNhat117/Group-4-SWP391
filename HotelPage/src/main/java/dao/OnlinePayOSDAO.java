package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import model.Booking;

/**
 * The booking lock serializes confirmation, cancellation and wallet refunds.
 */
public class OnlinePayOSDAO extends DBContext {

    private static final String CODE_PREFIX = "PAYOS-";
    private static final String CLOSED_BOOKING_REASON = "Online payOS payment closed";

    public enum State {
        UNKNOWN, CHECKING, PAID, CLOSED, REFUNDED
    }

    public static final class Order {

        public final long orderCode;
        public final int paymentId;
        public final int bookingId;
        public final int customerId;
        public final long amount;
        public final String status;

        private Order(long orderCode, ResultSet row) throws SQLException {
            this.orderCode = orderCode;
            paymentId = row.getInt("PaymentID");
            bookingId = row.getInt("BookingID");
            customerId = row.getInt("CustomerID");
            amount = row.getBigDecimal("ExpectedAmount").longValueExact();
            status = row.getString("PaymentStatus");
        }
    }

    public Order find(long orderCode) throws SQLException {
        boolean legacy = orderCode > 0 && orderCode <= Integer.MAX_VALUE;
        String sql = "SELECT p.PaymentID,p.BookingID,b.CustomerID,p.PaymentStatus,"
                + "COALESCE(p.PayOSExpectedAmount,p.Amount) ExpectedAmount "
                + "FROM Payment p JOIN Booking b ON b.BookingID=p.BookingID "
                + "WHERE b.CreatedByUserID IS NULL AND p.PaymentMethod='bank_transfer' AND "
                + (legacy ? "p.PaymentID=? AND p.TransactionCode LIKE 'HP-%'" : "p.TransactionCode=?");
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, legacy ? Integer.valueOf((int) orderCode) : CODE_PREFIX + orderCode);
            try (ResultSet row = ps.executeQuery()) {
                return row.next() ? new Order(orderCode, row) : null;
            }
        }
    }

    public boolean claimLinkCreation(long paymentId) throws SQLException {
        try (Connection c = getConnection()) {
            return update(c, "UPDATE Payment SET PayOSCreateLeaseUntil=DATEADD(SECOND,45,SYSUTCDATETIME()) "
                    + "WHERE PaymentID=? AND PaymentStatus='pending' AND "
                    + "(PayOSCreateLeaseUntil IS NULL OR PayOSCreateLeaseUntil<=SYSUTCDATETIME())", paymentId) == 1;
        }
    }

    public boolean hasGatewayRefund(int bookingId) throws SQLException {
        String sql = "SELECT 1 FROM Payment WHERE BookingID=? AND PayOSExpectedAmount IS NOT NULL";
        try (Connection c = getConnection(); PreparedStatement ps = query(c, sql, bookingId); ResultSet row = ps.executeQuery()) {
            return row.next();
        }
    }

    public List<Long> claimDueOrders() throws SQLException {
        String sql = "SET NOCOUNT ON; DECLARE @claimed TABLE (OrderCode BIGINT); "
                + ";WITH Due AS (SELECT TOP (12) p.* FROM Payment p WITH(UPDLOCK, READPAST, READCOMMITTEDLOCK) "
                + "JOIN Booking b ON b.BookingID=p.BookingID "
                + "WHERE p.PaymentStatus IN ('pending','failed') AND p.PaymentMethod='bank_transfer' "
                + "AND p.TransactionCode LIKE 'PAYOS-%' AND b.CreatedByUserID IS NULL "
                + "AND (p.PayOSNextCheckAt IS NULL OR p.PayOSNextCheckAt<=SYSUTCDATETIME()) "
                + "AND (b.BookingDate>=DATEADD(DAY,-2,SYSDATETIME()) OR p.PayOSReceivedAmount>0 "
                + "OR p.PayOSNextCheckAt IS NULL) "
                + "ORDER BY CASE WHEN b.BookingDate>=DATEADD(DAY,-2,SYSDATETIME()) OR p.PayOSReceivedAmount>0 "
                + "THEN 0 ELSE 1 END,p.PayOSNextCheckAt,p.PaymentID) "
                + "UPDATE Due SET PayOSNextCheckAt=DATEADD(MINUTE,2,SYSUTCDATETIME()) "
                + "OUTPUT TRY_CONVERT(BIGINT,SUBSTRING(INSERTED.TransactionCode,7,100)) INTO @claimed; "
                + "SELECT OrderCode FROM @claimed WHERE OrderCode IS NOT NULL;";
        List<Long> orders = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet row = ps.executeQuery()) {
            while (row.next()) {
                long code = row.getLong(1);
                if (code > 0) {
                    orders.add(code);
                }
            }
        }
        return orders;
    }

    public State apply(Order order, String providerStatus, long received, long remaining) throws SQLException {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                State result = applyLocked(c, order, providerStatus, BigDecimal.valueOf(received), remaining);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                try {
                    c.rollback();
                } catch (SQLException rollbackFailure) {
                    ex.addSuppressed(rollbackFailure);
                }
                throw ex;
            }
        }
    }

    private State applyLocked(Connection c, Order order, String providerStatus, BigDecimal received, long remaining)
            throws SQLException {
        int customerId;
        String bookingStatus;
        boolean usesHold;
        boolean holdExpired;
        BigDecimal total;
        Integer paymentPercent;
        String bookingSql = "SELECT CustomerID,Status,OnlineDepositPolicy,TotalPrice,OnlinePaymentPercent,CASE "
                + "WHEN HoldExpiresAt IS NOT NULL AND HoldExpiresAt<SYSUTCDATETIME() THEN 1 "
                + "WHEN HoldExpiresAt IS NULL AND OnlineDepositPolicy=1 AND "
                + "DATEADD(MINUTE,30,BookingDate)<=SYSDATETIME() THEN 1 ELSE 0 END HoldExpired "
                + "FROM Booking WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND CreatedByUserID IS NULL";
        try (PreparedStatement ps = query(c, bookingSql, order.bookingId); ResultSet row = ps.executeQuery()) {
            if (!row.next()) {
                return State.UNKNOWN;
            }
            customerId = row.getInt("CustomerID");
            bookingStatus = row.getString("Status");
            usesHold = row.getBoolean("OnlineDepositPolicy");
            holdExpired = row.getBoolean("HoldExpired");
            total = row.getBigDecimal("TotalPrice");
            int storedPercent = row.getInt("OnlinePaymentPercent");
            paymentPercent = row.wasNull() ? null : storedPercent;
        }

        String status;
        BigDecimal observed;
        BigDecimal discount;
        BigDecimal previousGatewayRefund;
        try (PreparedStatement ps = query(c, "SELECT PaymentStatus,PayOSReceivedAmount,DiscountAmount,PayOSExpectedAmount,"
                + "RefundedAmount FROM Payment WITH(UPDLOCK,HOLDLOCK) WHERE PaymentID=? AND BookingID=?",
                order.paymentId, order.bookingId); ResultSet row = ps.executeQuery()) {
            if (!row.next()) {
                return State.UNKNOWN;
            }
            status = row.getString("PaymentStatus");
            observed = row.getBigDecimal("PayOSReceivedAmount");
            discount = row.getBigDecimal("DiscountAmount");
            if (discount == null) {
                discount = BigDecimal.ZERO;
            }
            previousGatewayRefund = row.getBigDecimal("PayOSExpectedAmount") == null
                    ? null : row.getBigDecimal("RefundedAmount");
        }
        if ("paid".equals(status) || ("refunded".equals(status) && previousGatewayRefund == null)) {
            BigDecimal accounted = observed == null ? BigDecimal.valueOf(order.amount) : observed;
            if ("PAID".equals(providerStatus) && received.compareTo(accounted) > 0) {
                BookingDAO.creditRefund(c, order.bookingId, customerId, received.subtract(accounted));
                update(c, "UPDATE Payment SET PayOSReceivedAmount=? WHERE PaymentID=?", received, order.paymentId);
            }
            return "paid".equals(status) ? State.PAID : State.REFUNDED;
        }
        if (observed != null && observed.compareTo(received) > 0) {
            return previousGatewayRefund == null ? State.CHECKING : State.REFUNDED;
        }

        boolean pending = "pending".equals(status);
        boolean providerPaid = "PAID".equals(providerStatus);
        boolean closed = "CANCELLED".equals(providerStatus) || "EXPIRED".equals(providerStatus);
        BigDecimal payable = total.subtract(discount);
        boolean quoteMatches = payable.signum() > 0 && (paymentPercent == null
                || util.OnlineStayPolicy.paymentAmount(payable, paymentPercent).compareTo(received) == 0);
        if (pending && providerPaid && remaining == 0 && received.compareTo(BigDecimal.valueOf(order.amount)) == 0
                && !"cancelled".equals(bookingStatus)
                && (!usesHold || ("pending".equals(bookingStatus) && !holdExpired && quoteMatches))) {
            confirm(c, order, received, discount);
            return State.PAID;
        }
        if ((closed || providerPaid) && received.signum() > 0) {
            BigDecimal delta = previousGatewayRefund == null ? received : received.subtract(previousGatewayRefund);
            if (delta.signum() > 0) {
                BookingDAO.creditRefund(c, order.bookingId, customerId, delta);
                update(c, "UPDATE Payment SET PayOSExpectedAmount=?,PayOSReceivedAmount=?,Amount=?,RefundedAmount=?,"
                        + "PaymentStatus='refunded',PaymentDate=COALESCE(PaymentDate,SYSDATETIME()) WHERE PaymentID=?",
                        BigDecimal.valueOf(order.amount), received, received, received, order.paymentId);
            }
            if (pending) {
                releaseVoucher(c, order.paymentId);
                closeBooking(c, order.bookingId, usesHold, holdExpired || "EXPIRED".equals(providerStatus));
            }
            return State.REFUNDED;
        }
        if (previousGatewayRefund != null) {
            return State.REFUNDED;
        }
        if (closed) {
            if (pending) {
                releaseVoucher(c, order.paymentId);
                update(c, "UPDATE Payment SET PaymentStatus='failed' WHERE PaymentID=?", order.paymentId);
                closeBooking(c, order.bookingId, usesHold, holdExpired || "EXPIRED".equals(providerStatus));
            }
            update(c, "UPDATE Payment SET PayOSNextCheckAt=DATEADD(MINUTE,15,SYSUTCDATETIME()) WHERE PaymentID=?",
                    order.paymentId);
            return State.CLOSED;
        }
        if (received.signum() > 0) {
            update(c, "UPDATE Payment SET PayOSReceivedAmount=? WHERE PaymentID=?", received, order.paymentId);
        }
        return State.CHECKING;
    }

    private static void confirm(Connection c, Order order, BigDecimal received, BigDecimal discount) throws SQLException {
        if (update(c, "UPDATE Booking SET TotalPrice=TotalPrice-?,"
                + "Status=CASE WHEN Status='pending' THEN 'confirmed' ELSE Status END WHERE BookingID=? AND TotalPrice>=?",
                discount, order.bookingId, discount) != 1) {
            throw new SQLException("Booking total changed before payOS confirmation");
        }
        update(c, "UPDATE Payment SET PaymentStatus='paid',PaymentDate=SYSDATETIME(),PayOSReceivedAmount=? "
                + "WHERE PaymentID=?", received, order.paymentId);
    }

    private static void closeBooking(Connection c, int bookingId, boolean usesHold, boolean expired) throws SQLException {
        if (usesHold) {
            update(c, "UPDATE Booking SET Status='cancelled',CancellationDate=SYSDATETIME(),CancellationReason=? "
                    + "WHERE BookingID=? AND Status='pending'",
                    expired ? Booking.HOLD_EXPIRED_REASON : CLOSED_BOOKING_REASON, bookingId);
        }
    }

    private static void releaseVoucher(Connection c, int paymentId) throws SQLException {
        update(c, "UPDATE d SET Quantity=Quantity+1 FROM Discount d JOIN Payment p ON p.DiscountID=d.DiscountID "
                + "WHERE p.PaymentID=?", paymentId);
    }

    private static PreparedStatement query(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
        return ps;
    }

    private static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = query(c, sql, args)) {
            return ps.executeUpdate();
        }
    }
}
