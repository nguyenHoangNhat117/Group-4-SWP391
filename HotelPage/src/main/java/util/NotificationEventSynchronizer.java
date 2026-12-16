package util;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Projects committed business states into the new inbox without changing legacy
 * transactions. Initial observations form a baseline, so importing old data does
 * not send historical success/failure messages. This is eventual reconciliation,
 * not an audit of intermediate transitions between two observations.
 */
public final class NotificationEventSynchronizer {
    private final DBContext database;

    public NotificationEventSynchronizer() {
        this(new DBContext());
    }

    public NotificationEventSynchronizer(DBContext database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    public int synchronize() throws SQLException {
        return synchronize(users -> { });
    }

    public int synchronize(Consumer<Set<Integer>> afterCommit) throws SQLException {
        Set<Integer> recipients = new HashSet<>();
        int delivered = 0;
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (!lock(connection)) {
                    connection.rollback();
                    return 0;
                }
                Map<String, String> observed = observations(connection);
                boolean baseline = !observed.containsKey("bootstrap:0");
                for (Event event : currentStates(connection)) {
                    String previous = observed.get(event.key());
                    if (event.state.equals(previous)) continue;
                    if (!baseline && event.title != null) {
                        delivered += deliver(connection, event);
                        recipients.add(event.userId);
                    }
                    remember(connection, event.type, event.id, event.state);
                }
                if (baseline) remember(connection, "bootstrap", 0, "ready");
                connection.commit();
            } catch (SQLException | RuntimeException ex) {
                try { connection.rollback(); }
                catch (SQLException rollback) { ex.addSuppressed(rollback); }
                throw ex;
            }
        }
        if (!recipients.isEmpty()) afterCommit.accept(recipients);
        return delivered;
    }

    private static boolean lock(Connection connection) throws SQLException {
        // The SQL Server JDBC driver uses implicit transactions here. A real
        // table read starts exactly one transaction; explicit BEGIN would nest
        // it and leave an uncommitted level after Connection.commit().
        try (PreparedStatement prime = connection.prepareStatement(
                "SELECT COUNT_BIG(*) FROM dbo.NotificationEventState")) {
            prime.setQueryTimeout(15);
            try (ResultSet rows = prime.executeQuery()) { rows.next(); }
        }
        String sql = "DECLARE @result int; EXEC @result=sys.sp_getapplock "
                + "@Resource='hotel-notification-reconciliation',@LockMode='Exclusive',"
                + "@LockOwner='Transaction',@LockTimeout=0; SELECT @result";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && rows.getInt(1) >= 0;
            }
        }
    }

    private static Map<String, String> observations(Connection connection) throws SQLException {
        Map<String, String> result = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT EntityType,EntityID,LastState FROM dbo.NotificationEventState")) {
            statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) result.put(rows.getString(1) + ":" + rows.getLong(2), rows.getString(3));
            }
        }
        return result;
    }

    private static List<Event> currentStates(Connection connection) throws SQLException {
        List<Event> events = new ArrayList<>();
        query(connection, "SELECT UserID FROM dbo.[User] WHERE Role='customer' AND AccountStatus='active'",
                rows -> events.add(new Event("account", rows.getLong(1), "registered", rows.getInt(1),
                        "account", "Chào mừng bạn đến với Luxe Escape",
                        "Tài khoản của bạn đã sẵn sàng. Bạn có thể đặt phòng và theo dõi các thông báo tại đây.", "/profile")));

        String owner = " JOIN dbo.Customer c ON c.CustomerID=b.CustomerID"
                + " JOIN dbo.[User] u ON u.UserID=c.UserID"
                + " WHERE u.Role='customer' AND u.AccountStatus='active'";
        query(connection, "SELECT b.BookingID,u.UserID,b.Status,b.CancellationReason FROM dbo.Booking b" + owner,
                rows -> {
                    long id = rows.getLong(1);
                    String state = rows.getString(3);
                    String title = null;
                    String body = null;
                    switch (state) {
                        case "pending":
                            title = "Đơn #" + id + " đang chờ thanh toán";
                            body = "Yêu cầu đặt phòng đã được tạo. Vui lòng hoàn tất thanh toán trước thời hạn giữ phòng trong chi tiết đơn.";
                            break;
                        case "confirmed":
                            title = "Đã xác nhận đặt phòng #" + id;
                            body = "Đơn đặt phòng đã được xác nhận. Bạn có thể xem lịch lưu trú và số tiền còn lại trong lịch sử đặt phòng.";
                            break;
                        case "cancelled":
                            title = "Đơn đặt phòng #" + id + " đã hủy";
                            body = "Đơn đặt phòng không còn hiệu lực. Vui lòng xem lý do và tình trạng hoàn tiền trong lịch sử; việc hủy đơn chưa đồng nghĩa đã hoàn tiền.";
                            break;
                        case "checked_in":
                            title = "Đã nhận phòng cho đơn #" + id;
                            body = "Khách sạn đã ghi nhận nhận phòng. Chúc bạn có kỳ nghỉ thoải mái tại Luxe Escape.";
                            break;
                        case "checked_out":
                        case "completed":
                            title = "Đã trả phòng cho đơn #" + id;
                            body = "Khách sạn đã ghi nhận trả phòng. Bạn có thể xem lại đơn và các giao dịch trong lịch sử.";
                            break;
                        default: break;
                    }
                    events.add(new Event("booking", id, state, rows.getInt(2), "booking", title, body, "/history?view=bookings"));
                });

        query(connection, "SELECT s.ChargeID,u.UserID,s.Title,s.Amount,b.BookingID FROM dbo.StayCharge s"
                + " JOIN dbo.Booking b ON b.BookingID=s.BookingID" + owner
                + " AND (s.Kind='extension' OR EXISTS(SELECT 1 FROM dbo.StayCharge x WHERE x.ChargeID=s.OriginalChargeID AND x.Kind='extension'))",
                rows -> events.add(new Event("stay_extension",rows.getLong(1),"posted",rows.getInt(2),
                    "booking","Cập nhật lưu trú đơn #"+rows.getInt(5),
                    rows.getString(3)+" · "+rows.getBigDecimal(4).toPlainString()+" đ", "/history?view=bookings")));
        query(connection, "SELECT p.PaymentID,u.UserID,p.PaymentStatus,p.Amount,b.BookingID,b.Status"
                + " FROM dbo.Payment p JOIN dbo.Booking b ON b.BookingID=p.BookingID" + owner,
                rows -> {
                    long id = rows.getLong(1);
                    String state = rows.getString(3);
                    String title = null;
                    String body = null;
                    if ("paid".equals(state)) {
                        title = "Đã nhận thanh toán cho đơn #" + rows.getLong(5);
                        body = "Đã ghi nhận " + amount(rows.getBigDecimal(4))
                                + ". Khoản này có thể là tiền cọc hoặc thanh toán phần còn lại; xem chi tiết để kiểm tra công nợ.";
                    } else if ("failed".equals(state) && !"cancelled".equals(rows.getString(6))) {
                        title = "Thanh toán đơn #" + rows.getLong(5) + " chưa thành công";
                        body = "Giao dịch đã được ghi nhận không thành công. Vui lòng xem tình trạng đơn trước khi thử thanh toán lại.";
                    }
                    events.add(new Event("payment", id, state, rows.getInt(2), "payment", title, body, "/history?view=payments"));
                });

        query(connection, "SELECT r.RefundID,u.UserID,r.Status,r.Amount,b.BookingID"
                + " FROM dbo.OfflineRefund r JOIN dbo.Booking b ON b.BookingID=r.BookingID" + owner,
                rows -> {
                    String state = rows.getString(3);
                    boolean paid = "completed".equals(state) || "paid".equals(state);
                    events.add(new Event("refund", rows.getLong(1), state, rows.getInt(2), "refund",
                            paid ? "Đã hoàn tiền cho đơn #" + rows.getLong(5) : null,
                            paid ? "Khách sạn đã ghi nhận hoàn " + amount(rows.getBigDecimal(4))
                                    + ". Vui lòng kiểm tra chi tiết giao dịch và phương thức nhận tiền." : null,
                            "/history?view=payments"));
                });

        query(connection, "SELECT t.TopUpID,u.UserID,t.Status,t.Amount FROM dbo.WalletTopUp t"
                + " JOIN dbo.Wallet w ON w.WalletID=t.WalletID"
                + " JOIN dbo.Customer c ON c.CustomerID=w.CustomerID"
                + " JOIN dbo.[User] u ON u.UserID=c.UserID"
                + " WHERE u.Role='customer' AND u.AccountStatus='active'",
                rows -> {
                    String state = rows.getString(3);
                    String title = null;
                    String body = null;
                    if ("paid".equals(state)) {
                        title = "Nạp ví thành công";
                        body = "Ví của bạn đã được cộng " + amount(rows.getBigDecimal(4)) + ".";
                    } else if ("failed".equals(state) || "expired".equals(state)) {
                        title = "expired".equals(state) ? "Yêu cầu nạp ví đã hết hạn" : "Nạp ví chưa thành công";
                        body = "Vui lòng kiểm tra lịch sử ví trước khi tạo một yêu cầu nạp mới.";
                    }
                    events.add(new Event("topup", rows.getLong(1), state, rows.getInt(2), "wallet", title, body, "/wallet"));
                });

        // Online cancellation credits an existing refund row cumulatively when a
        // late payment is reconciled. Observe its amount, not only its row ID.
        query(connection, "SELECT t.WalletTransactionID,u.UserID,t.Amount,t.BookingID FROM dbo.WalletTransaction t"
                + " JOIN dbo.Wallet w ON w.WalletID=t.WalletID"
                + " JOIN dbo.Customer c ON c.CustomerID=w.CustomerID"
                + " JOIN dbo.[User] u ON u.UserID=c.UserID"
                + " WHERE t.TransactionType='refund' AND t.Amount>0 AND u.Role='customer' AND u.AccountStatus='active'",
                rows -> {
                    BigDecimal credited = rows.getBigDecimal(3);
                    events.add(new Event("wallet_refund", rows.getLong(1),
                            "credited:" + credited.stripTrailingZeros().toPlainString(), rows.getInt(2), "refund",
                            "Đã hoàn tiền về ví cho đơn #" + rows.getLong(4),
                            "Tổng số tiền đã hoàn về ví cho đơn này là " + amount(credited)
                                    + ". Bạn có thể xem chi tiết trong lịch sử ví.", "/wallet"));
                });
        return events;
    }

    private static int deliver(Connection connection, Event event) throws SQLException {
        String deliveryState = "booking".equals(event.type)
                && ("checked_out".equals(event.state) || "completed".equals(event.state))
                ? "checked_out" : event.state;
        String eventKey = event.key() + ":" + deliveryState;
        long notificationId;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT NotificationID FROM dbo.Notification WHERE EventKey=?")) {
            statement.setString(1, eventKey);
            try (ResultSet rows = statement.executeQuery()) {
                notificationId = rows.next() ? rows.getLong(1) : 0;
            }
        }
        boolean created = notificationId == 0;
        if (created) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT dbo.Notification(Source,Category,Title,Body,ActionPath,EventKey)"
                    + " OUTPUT INSERTED.NotificationID VALUES('automatic',?,?,?,?,?)")) {
                statement.setString(1, event.category);
                statement.setString(2, event.title);
                statement.setString(3, event.body);
                statement.setString(4, event.path);
                statement.setString(5, eventKey);
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) throw new SQLException("Notification was not created");
                    notificationId = rows.getLong(1);
                }
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT dbo.NotificationRecipient(NotificationID,UserID)"
                + " SELECT ?,? WHERE NOT EXISTS(SELECT 1 FROM dbo.NotificationRecipient WHERE NotificationID=? AND UserID=?)")) {
            statement.setLong(1, notificationId);
            statement.setInt(2, event.userId);
            statement.setLong(3, notificationId);
            statement.setInt(4, event.userId);
            statement.executeUpdate();
        }
        return created ? 1 : 0;
    }

    private static void remember(Connection connection, String type, long id, String state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE dbo.NotificationEventState SET LastState=?,ObservedAt=SYSUTCDATETIME() WHERE EntityType=? AND EntityID=?;"
                + " IF @@ROWCOUNT=0 INSERT dbo.NotificationEventState(EntityType,EntityID,LastState) VALUES(?,?,?)")) {
            statement.setString(1, state);
            statement.setString(2, type);
            statement.setLong(3, id);
            statement.setString(4, type);
            statement.setLong(5, id);
            statement.setString(6, state);
            statement.executeUpdate();
        }
    }

    private static void query(Connection connection, String sql, RowConsumer consumer) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(20);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) consumer.accept(rows);
            }
        }
    }

    private static String amount(BigDecimal value) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(2);
        return format.format(value) + " VND";
    }

    private interface RowConsumer {
        void accept(ResultSet rows) throws SQLException;
    }

    private static final class Event {
        final String type, state, category, title, body, path;
        final long id;
        final int userId;
        Event(String type, long id, String state, int userId, String category, String title, String body, String path) {
            this.type = type;
            this.id = id;
            this.state = state;
            this.userId = userId;
            this.category = category;
            this.title = title;
            this.body = body;
            this.path = path;
        }
        String key() { return type + ":" + id; }
    }
}
