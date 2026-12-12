package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Wallet debits are serialized by booking, then payment, then wallet locks. */
public class WalletBookingPaymentDAO extends DBContext {
    public static final long MINIMUM_TOP_UP = 2000;

    static PreparedStatement query(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        try {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        } catch (SQLException ex) { ps.close(); throw ex; }
    }

    static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = query(c, sql, args)) { return ps.executeUpdate(); }
    }

    public static final class Checkout {
        public int bookingId, customerId, paymentId;
        public Integer topUpId;
        public BigDecimal amount, balance, paid, total;
        public String status, bookingStatus;
        public Instant expiresAt;
        public int getBookingId() { return bookingId; }
        public BigDecimal getBalance() { return balance; }
        public BigDecimal getPaid() { return paid; }
        public boolean isPaid() { return "paid".equals(status); }
        public boolean isOpen() {
            return "pending".equals(status) && expiresAt != null && !expiresAt.isBefore(Instant.now())
                    && ("pending".equals(bookingStatus) || "confirmed".equals(bookingStatus));
        }
    }

    public Checkout find(int bookingId, int customerId, Integer paymentId) throws SQLException {
        try (Connection c = getConnection()) { return read(c, bookingId, customerId, paymentId); }
    }

    private static Checkout read(Connection c, int bookingId, int customerId, Integer paymentId) throws SQLException {
        String sql = "SELECT b.BookingID,b.CustomerID,b.Status BookingStatus,b.TotalPrice,p.PaymentID,p.Amount,"
                + "p.PaymentStatus,p.WalletExpiresAt,(SELECT COALESCE(SUM(Amount),0) FROM Payment "
                + "WHERE BookingID=b.BookingID AND PaymentStatus='paid') Paid,"
                + "COALESCE(w.Balance,0) Balance,(SELECT TOP(1) TopUpID FROM WalletTopUp "
                + "WHERE PaymentID=p.PaymentID ORDER BY TopUpID DESC) TopUpID "
                + "FROM Booking b LEFT JOIN Wallet w ON w.CustomerID=b.CustomerID OUTER APPLY "
                + "(SELECT TOP(1) * FROM Payment WHERE BookingID=b.BookingID AND PaymentMethod='e_wallet' "
                + "AND TransactionCode LIKE 'WALLET-%' AND (? IS NULL OR PaymentID=?) ORDER BY PaymentID DESC) p "
                + "WHERE b.BookingID=? AND b.CustomerID=? AND b.CreatedByUserID IS NULL";
        try (PreparedStatement ps = query(c, sql, paymentId, paymentId, bookingId, customerId);
                ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return null;
            Checkout row = new Checkout();
            row.bookingId = bookingId; row.customerId = customerId;
            row.paymentId = rs.getInt("PaymentID"); row.amount = rs.getBigDecimal("Amount");
            row.balance = rs.getBigDecimal("Balance"); row.total = rs.getBigDecimal("TotalPrice");
            row.paid = rs.getBigDecimal("Paid"); row.status = rs.getString("PaymentStatus");
            row.bookingStatus = rs.getString("BookingStatus");
            row.topUpId = (Integer) rs.getObject("TopUpID");
            LocalDateTime expiry = rs.getObject("WalletExpiresAt", LocalDateTime.class);
            row.expiresAt = expiry == null ? null : expiry.toInstant(ZoneOffset.UTC);
            return row;
        }
    }

    private static void lockBooking(Connection c, int bookingId, int customerId) throws SQLException {
        try (PreparedStatement ps = query(c, "SELECT BookingID FROM Booking WITH(UPDLOCK,HOLDLOCK) "
                + "WHERE BookingID=? AND CustomerID=? AND CreatedByUserID IS NULL", bookingId, customerId);
                ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new SQLException("Invalid booking owner");
        }
    }

    public Checkout start(int bookingId, int customerId, Integer percent, String voucher, BigDecimal quotedPaid)
            throws SQLException {
        try {
            return startTransaction(bookingId, customerId, percent, voucher, quotedPaid);
        } catch (SQLException ex) {
            if (ex.getErrorCode() != 1205) {
                throw ex;
            }
            return startTransaction(bookingId, customerId, percent, voucher, quotedPaid);
        }
    }

    private Checkout startTransaction(int bookingId, int customerId, Integer percent, String voucher,
            BigDecimal quotedPaid) throws SQLException {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            try {
                lockBooking(c, bookingId, customerId);
                Checkout row = read(c, bookingId, customerId, null);
                if (quotedPaid != null && quotedPaid.compareTo(row.paid) != 0) {
                    c.commit(); return row; // A repeated submission must not pay the next instalment.
                }
                if ("pending".equals(row.status) && !row.isOpen() && "confirmed".equals(row.bookingStatus)) {
                    close(c, row.paymentId);
                    row.status = "failed";
                }
                if (row.paymentId == 0 || !"pending".equals(row.status)) {
                    long id = PaymentDAO.createPendingOnlinePayment(c, bookingId, customerId, "e_wallet",
                            voucher, percent == null ? 100 : percent, null);
                    row = read(c, bookingId, customerId, Math.toIntExact(id));
                }
                settle(c, row.paymentId);
                row = read(c, bookingId, customerId, row.paymentId);
                boolean needsTopUp = row.topUpId == null;
                if (!needsTopUp) {
                    try (PreparedStatement ps = query(c, "SELECT Status FROM WalletTopUp WHERE TopUpID=?", row.topUpId);
                            ResultSet rs = ps.executeQuery()) {
                        needsTopUp = rs.next() && !"pending".equals(rs.getString(1));
                    }
                }
                if (row.isOpen() && !row.isPaid() && needsTopUp) {
                    long missing = topUpAmount(row.amount, row.balance);
                    long code = java.util.concurrent.ThreadLocalRandom.current().nextLong(800_000_000_000_000L, 900_000_000_000_000L);
                    update(c, "INSERT WalletTopUp(WalletID,Amount,Status,OrderCode,PaymentID,ExpiredAt) "
                            + "SELECT WalletID,?,'pending',?,?,? FROM Wallet WHERE CustomerID=?",
                            missing, code, row.paymentId, LocalDateTime.ofInstant(row.expiresAt, ZoneOffset.UTC), customerId);
                    row = read(c, bookingId, customerId, row.paymentId);
                }
                c.commit(); return row;
            } catch (SQLException | RuntimeException ex) {
                try {
                    c.rollback();
                } catch (SQLException rollbackError) {
                    ex.addSuppressed(rollbackError);
                }
                throw ex;
            }
        }
    }

    public static long topUpAmount(BigDecimal due, BigDecimal balance) {
        return due.subtract(balance).max(BigDecimal.valueOf(MINIMUM_TOP_UP)).longValueExact();
    }

    /** Called inside the same transaction as the verified top-up credit. */
    static void settle(Connection c, int paymentId) throws SQLException {
        int bookingId, customerId;
        try (PreparedStatement ps = query(c, "SELECT b.BookingID,b.CustomerID FROM Payment p JOIN Booking b "
                + "ON b.BookingID=p.BookingID WHERE p.PaymentID=? AND p.PaymentMethod='e_wallet' "
                + "AND p.TransactionCode LIKE 'WALLET-%'", paymentId); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new SQLException("Invalid wallet payment");
            bookingId = rs.getInt(1); customerId = rs.getInt(2);
        }
        lockBooking(c, bookingId, customerId);
        BigDecimal amount, discount;
        boolean valid;
        try (PreparedStatement ps = query(c, "SELECT p.Amount,COALESCE(p.DiscountAmount,0),CASE WHEN "
                + "p.WalletExpiresAt>=SYSUTCDATETIME() AND b.Status IN ('pending','confirmed') "
                + "AND (b.Status<>'pending' OR b.HoldExpiresAt IS NULL OR b.HoldExpiresAt>=SYSUTCDATETIME()) "
                + "THEN 1 ELSE 0 END Valid FROM Payment p WITH(UPDLOCK,HOLDLOCK) JOIN Booking b ON b.BookingID=p.BookingID "
                + "WHERE p.PaymentID=? AND p.PaymentStatus='pending'", paymentId); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return;
            amount = rs.getBigDecimal(1); discount = rs.getBigDecimal(2); valid = rs.getBoolean(3);
        }
        if (!valid) { close(c, paymentId); return; }
        BigDecimal remaining;
        try (PreparedStatement ps = query(c, "SELECT b.TotalPrice-?-(SELECT COALESCE(SUM(Amount),0) FROM Payment "
                + "WHERE BookingID=b.BookingID AND PaymentStatus='paid') FROM Booking b WHERE BookingID=?", discount, bookingId);
                ResultSet rs = ps.executeQuery()) { rs.next(); remaining = rs.getBigDecimal(1); }
        if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 0 || amount.compareTo(remaining) > 0) {
            close(c, paymentId); return;
        }
        ensureWallet(c, customerId);
        if (update(c, "UPDATE Wallet WITH(UPDLOCK) SET Balance=Balance-? WHERE CustomerID=? AND Balance>=?",
                amount, customerId, amount) != 1) return;
        update(c, "UPDATE Booking SET TotalPrice=TotalPrice-?,Status=CASE WHEN Status='pending' THEN 'confirmed' "
                + "ELSE Status END WHERE BookingID=?", discount, bookingId);
        update(c, "UPDATE Payment SET PaymentStatus='paid',PaymentDate=SYSDATETIME() WHERE PaymentID=?", paymentId);
        update(c, "INSERT WalletTransaction(WalletID,BookingID,Amount,TransactionType,Description,CreatedAt) "
                + "SELECT WalletID,?,?,'payment',N'Thanh toán đặt phòng bằng ví',SYSDATETIME() FROM Wallet WHERE CustomerID=?",
                bookingId, amount, customerId);
    }

    private static void close(Connection c, int id) throws SQLException {
        update(c, "UPDATE d SET Quantity=Quantity+1 FROM Discount d JOIN Payment p ON p.DiscountID=d.DiscountID "
                + "WHERE p.PaymentID=? AND p.PaymentStatus='pending'", id);
        update(c, "UPDATE Payment SET PaymentStatus='failed' WHERE PaymentID=? AND PaymentStatus='pending'", id);
    }

    private static void ensureWallet(Connection c, int customerId) throws SQLException {
        boolean legacy;
        try (PreparedStatement ps = c.prepareStatement("SELECT COL_LENGTH('dbo.Wallet','UserID')"); ResultSet rs = ps.executeQuery()) {
            rs.next(); legacy = rs.getObject(1) != null;
        }
        String insert = legacy ? "INSERT Wallet(CustomerID,UserID,Balance) SELECT CustomerID,UserID,0 FROM Customer WHERE CustomerID=?"
                : "INSERT Wallet(CustomerID,Balance) VALUES(?,0)";
        update(c, "IF NOT EXISTS(SELECT 1 FROM Wallet WITH(UPDLOCK,HOLDLOCK) WHERE CustomerID=?) " + insert, customerId, customerId);
    }
}
