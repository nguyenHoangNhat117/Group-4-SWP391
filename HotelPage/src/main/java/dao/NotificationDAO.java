package dao;

import db.DBContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Objects;
import java.util.TimeZone;
import model.Notification;
import model.NotificationCustomer;
import model.StaffNotification;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import util.StaffNotificationTemplates;
import util.NotificationStream;

/** Customer inbox queries. Ownership and publication rules apply to every operation. */
public class NotificationDAO extends DBContext {
    private static final String JOIN_AND_SCOPE =
            " FROM dbo.NotificationRecipient r"
            + " JOIN dbo.Notification n ON n.NotificationID=r.NotificationID"
            + " WHERE r.UserID=? AND r.HiddenAt IS NULL"
            + " AND n.Status='published' AND n.PublishedAt<=SYSUTCDATETIME()";

    private final DBContext database;

    public NotificationDAO() {
        this.database = null;
    }

    /** Allows isolated database tests without changing the shared DBContext. */
    public NotificationDAO(DBContext database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    public List<Notification> list(int userId, String filter, int page, int pageSize)
            throws SQLException {
        requireUser(userId);
        String condition = filterCondition(filter);
        if (page < 1 || pageSize < 1 || pageSize > 100) {
            throw new IllegalArgumentException("Invalid notification page");
        }
        String sql = "SELECT n.NotificationID,n.Source,n.Category,n.Title,n.Body,"
                + "n.ActionPath,n.CreatedAt,n.PublishedAt,r.ReadAt"
                + JOIN_AND_SCOPE + condition
                + " ORDER BY n.PublishedAt DESC,n.NotificationID DESC"
                + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        List<Notification> notifications = new ArrayList<>();
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setLong(2, ((long) page - 1) * pageSize);
            statement.setInt(3, pageSize);
            statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    notifications.add(map(rows));
                }
            }
        }
        return notifications;
    }

    public long count(int userId, String filter) throws SQLException {
        requireUser(userId);
        String sql = "SELECT COUNT_BIG(*)" + JOIN_AND_SCOPE + filterCondition(filter);
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? rows.getLong(1) : 0L;
            }
        }
    }

    public long countUnread(int userId) throws SQLException {
        return count(userId, "unread");
    }

    public Notification find(int userId, long id) throws SQLException {
        requireUser(userId);
        if (id < 1) {
            return null;
        }
        String sql = "SELECT n.NotificationID,n.Source,n.Category,n.Title,n.Body,"
                + "n.ActionPath,n.CreatedAt,n.PublishedAt,r.ReadAt"
                + JOIN_AND_SCOPE + " AND n.NotificationID=?";
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setLong(2, id);
            statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? map(rows) : null;
            }
        }
    }

    /** Idempotent: a repeated request keeps the original ReadAt and succeeds for an owned row. */
    public boolean markRead(int userId, long id) throws SQLException {
        requireUser(userId);
        if (id < 1) {
            return false;
        }
        String sql = "UPDATE r SET ReadAt=COALESCE(r.ReadAt,SYSUTCDATETIME())"
                + " FROM dbo.NotificationRecipient r"
                + " JOIN dbo.Notification n ON n.NotificationID=r.NotificationID"
                + " WHERE r.UserID=? AND r.NotificationID=? AND r.HiddenAt IS NULL"
                + " AND n.Status='published' AND n.PublishedAt<=SYSUTCDATETIME()";
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setLong(2, id);
            statement.setQueryTimeout(15);
            return statement.executeUpdate() == 1;
        }
    }

    public int markAllRead(int userId) throws SQLException {
        requireUser(userId);
        String sql = "UPDATE r SET ReadAt=SYSUTCDATETIME()"
                + " FROM dbo.NotificationRecipient r"
                + " JOIN dbo.Notification n ON n.NotificationID=r.NotificationID"
                + " WHERE r.UserID=? AND r.HiddenAt IS NULL AND r.ReadAt IS NULL"
                + " AND n.Status='published' AND n.PublishedAt<=SYSUTCDATETIME()";
        try (Connection connection = openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setQueryTimeout(15);
            return statement.executeUpdate();
        }
    }

    private Connection openConnection() throws SQLException {
        return database == null ? getConnection() : database.getConnection();
    }

    private static String filterCondition(String filter) {
        if (filter == null || "all".equals(filter)) {
            return "";
        }
        if ("unread".equals(filter)) {
            return " AND r.ReadAt IS NULL";
        }
        if ("read".equals(filter)) {
            return " AND r.ReadAt IS NOT NULL";
        }
        throw new IllegalArgumentException("Invalid notification filter");
    }

    private static void requireUser(int userId) {
        if (userId < 1) {
            throw new IllegalArgumentException("Invalid notification account");
        }
    }

    private static Notification map(ResultSet rows) throws SQLException {
        return new Notification(rows.getLong("NotificationID"), rows.getString("Source"),
                rows.getString("Category"), rows.getString("Title"), rows.getString("Body"),
                rows.getString("ActionPath"), utcTimestamp(rows, "CreatedAt"),
                utcTimestamp(rows, "PublishedAt"), utcTimestamp(rows, "ReadAt"));
    }

    private static Timestamp utcTimestamp(ResultSet rows, String column) throws SQLException {
        return rows.getTimestamp(column, Calendar.getInstance(TimeZone.getTimeZone("UTC")));
    }

    // Staff manual-notification management. Customer inbox methods above stay shared.
    private static final String MANUAL_SCOPE = " FROM dbo.Notification n WHERE n.Source='manual' AND n.CreatedByUserID=?"
            + " AND EXISTS(SELECT 1 FROM dbo.[User] s WHERE s.UserID=n.CreatedByUserID AND s.Role='staff' AND s.AccountStatus='active')";
    private static final String MANUAL_COLUMNS = "n.NotificationID,n.Source,n.Category,n.Title,n.Body,n.ActionPath,n.CreatedAt,n.PublishedAt,"
            + "CAST(NULL AS datetime2) AS ReadAt,n.Status,"
            + "(SELECT COUNT_BIG(*) FROM dbo.NotificationRecipient r WHERE r.NotificationID=n.NotificationID) AS RecipientCount,"
            + "(SELECT COUNT_BIG(*) FROM dbo.NotificationRecipient r WHERE r.NotificationID=n.NotificationID AND r.ReadAt IS NOT NULL) AS ReadCount";

    public long countManual(int staffId, String status, String search) throws SQLException {
        requireUser(staffId);
        try (Connection connection = openConnection(); PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT_BIG(*)" + MANUAL_SCOPE + manualFilter(status, search))) {
            bindManualFilter(statement, staffId, status, search);
            statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? rows.getLong(1) : 0; }
        }
    }

    public List<StaffNotification> listManual(int staffId, String status, String search, int page, int size) throws SQLException {
        requireUser(staffId);
        if (page < 1 || size < 1 || size > 100) throw new IllegalArgumentException("Invalid page");
        try (Connection connection = openConnection(); PreparedStatement statement = connection.prepareStatement(
                "SELECT " + MANUAL_COLUMNS + MANUAL_SCOPE + manualFilter(status, search)
                + " ORDER BY n.CreatedAt DESC,n.NotificationID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY")) {
            int next = bindManualFilter(statement, staffId, status, search);
            statement.setLong(next++, ((long) page - 1) * size);
            statement.setInt(next, size);
            statement.setQueryTimeout(15);
            List<StaffNotification> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) result.add(manualRow(rows, Collections.emptyList()));
            }
            return result;
        }
    }

    public StaffNotification findManual(int staffId, long id) throws SQLException {
        requireUser(staffId);
        try (Connection connection = openConnection()) { return findManual(connection, staffId, id); }
    }

    public List<NotificationCustomer> activeNotificationCustomers() throws SQLException {
        try (Connection connection = openConnection(); PreparedStatement statement = connection.prepareStatement(
                "SELECT u.UserID,u.Username,u.DisplayName FROM dbo.[User] u WHERE u.Role='customer' AND u.AccountStatus='active'"
                + " AND EXISTS(SELECT 1 FROM dbo.Customer c WHERE c.UserID=u.UserID) ORDER BY u.DisplayName,u.UserID")) {
            statement.setQueryTimeout(15);
            List<NotificationCustomer> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) result.add(new NotificationCustomer(rows.getInt(1), rows.getString(2), rows.getString(3), true, null));
            }
            return result;
        }
    }

    public long createManualDraft(int staffId, String requestKey, String category, String title, String body,
            boolean allCustomers, Collection<Integer> selected) throws SQLException, ManualWriteException {
        validateManualContent(category, title, body);
        if (requestKey == null || !requestKey.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
            throw new ManualWriteException(400, "Yêu cầu tạo thông báo không hợp lệ.");
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                lockStaff(connection, staffId);
                String key = "manual:" + staffId + ":" + requestKey.toLowerCase(java.util.Locale.ROOT);
                try (PreparedStatement existing = connection.prepareStatement("SELECT NotificationID FROM dbo.Notification WHERE EventKey=? AND Source='manual' AND CreatedByUserID=?")) {
                    existing.setString(1, key); existing.setInt(2, staffId);
                    try (ResultSet rows = existing.executeQuery()) {
                        if (rows.next()) { long id = rows.getLong(1); connection.commit(); return id; }
                    }
                }
                Set<Integer> recipients = validateRecipients(connection, allCustomers, selected);
                long id;
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT dbo.Notification(Source,Category,Title,Body,CreatedByUserID,Status,PublishedAt,EventKey)"
                        + " OUTPUT INSERTED.NotificationID VALUES('manual',?,?,?,?,'draft',NULL,?)")) {
                    statement.setString(1, category); statement.setString(2, title); statement.setString(3, body);
                    statement.setInt(4, staffId); statement.setString(5, key);
                    try (ResultSet rows = statement.executeQuery()) {
                        if (!rows.next()) throw new SQLException("Notification insert returned no ID");
                        id = rows.getLong(1);
                    }
                }
                replaceRecipients(connection, id, recipients);
                connection.commit();
                return id;
            } catch (SQLException | ManualWriteException | RuntimeException ex) { rollbackManual(connection, ex); throw ex; }
        }
    }

    public void updateManualDraft(int staffId, long id, String version, String category, String title, String body,
            boolean allCustomers, Collection<Integer> selected) throws SQLException, ManualWriteException {
        validateManualContent(category, title, body);
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                StaffNotification current = lockManual(connection, staffId, id, version);
                if (!current.isDraft()) throw new ManualWriteException(409, "Chỉ chỉnh sửa được bản nháp. Thông báo đã gửi giữ nguyên nội dung.");
                Set<Integer> recipients = validateRecipients(connection, allCustomers, selected);
                try (PreparedStatement statement = connection.prepareStatement("UPDATE dbo.Notification SET Category=?,Title=?,Body=? WHERE NotificationID=? AND Status='draft'")) {
                    statement.setString(1, category); statement.setString(2, title); statement.setString(3, body); statement.setLong(4, id);
                    statement.executeUpdate();
                }
                replaceRecipients(connection, id, recipients);
                connection.commit();
            } catch (SQLException | ManualWriteException | RuntimeException ex) { rollbackManual(connection, ex); throw ex; }
        }
    }

    public void publishManual(int staffId, long id, String version) throws SQLException, ManualWriteException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                StaffNotification current = lockManual(connection, staffId, id, version);
                if (!current.isDraft()) throw new ManualWriteException(409, "Thông báo không còn ở trạng thái bản nháp. Hãy tải lại trang.");
                validateRecipients(connection, false, current.getRecipientIds());
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE dbo.Notification SET Status='published',PublishedAt=SYSUTCDATETIME() WHERE NotificationID=? AND Status='draft'")) {
                    statement.setLong(1, id); statement.executeUpdate();
                }
                connection.commit();
                NotificationStream.changed(current.getRecipientIds());
            } catch (SQLException | ManualWriteException | RuntimeException ex) { rollbackManual(connection, ex); throw ex; }
        }
    }

    public void deleteManualDraft(int staffId, long id, String version) throws SQLException, ManualWriteException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                StaffNotification current = lockManual(connection, staffId, id, version);
                if (!current.isDraft()) throw new ManualWriteException(409, "Chỉ xóa được bản nháp. Với thông báo đã gửi, hãy dùng Thu hồi.");
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM dbo.NotificationRecipient WHERE NotificationID=?")) {
                    statement.setLong(1, id); statement.executeUpdate();
                }
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM dbo.Notification WHERE NotificationID=? AND Status='draft'")) {
                    statement.setLong(1, id); statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException | ManualWriteException | RuntimeException ex) { rollbackManual(connection, ex); throw ex; }
        }
    }

    public void withdrawManual(int staffId, long id, String version) throws SQLException, ManualWriteException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                StaffNotification current = lockManual(connection, staffId, id, version);
                if (!current.isPublished()) throw new ManualWriteException(409, "Chỉ thu hồi được thông báo đang phát hành.");
                try (PreparedStatement statement = connection.prepareStatement("UPDATE dbo.Notification SET Status='withdrawn' WHERE NotificationID=? AND Status='published'")) {
                    statement.setLong(1, id); statement.executeUpdate();
                }
                connection.commit();
                NotificationStream.changed(current.getRecipientIds());
            } catch (SQLException | ManualWriteException | RuntimeException ex) { rollbackManual(connection, ex); throw ex; }
        }
    }

    private static String manualFilter(String status, String search) {
        if (!java.util.Arrays.asList("all", "draft", "published", "withdrawn").contains(status)) throw new IllegalArgumentException("Invalid status");
        if (search == null || search.length() > 100) throw new IllegalArgumentException("Invalid search");
        return ("all".equals(status) ? "" : " AND n.Status=?") + (search.isEmpty() ? "" : " AND n.Title LIKE ? ESCAPE '~'");
    }

    private static int bindManualFilter(PreparedStatement statement, int staffId, String status, String search) throws SQLException {
        int index = 1; statement.setInt(index++, staffId);
        if (!"all".equals(status)) statement.setString(index++, status);
        if (!search.isEmpty()) statement.setString(index++, "%" + search.replace("~", "~~").replace("%", "~%")
                .replace("_", "~_").replace("[", "~[") + "%");
        return index;
    }

    private static StaffNotification findManual(Connection connection, int staffId, long id) throws SQLException {
        Notification content;
        String status;
        long recipients, read;
        try (PreparedStatement statement = connection.prepareStatement("SELECT " + MANUAL_COLUMNS + MANUAL_SCOPE + " AND n.NotificationID=?")) {
            statement.setInt(1, staffId); statement.setLong(2, id); statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) return null;
                content = map(rows); status = rows.getString("Status"); recipients = rows.getLong("RecipientCount"); read = rows.getLong("ReadCount");
            }
        }
        List<NotificationCustomer> audience = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT u.UserID,u.Username,u.DisplayName,u.AccountStatus,u.Role,r.ReadAt FROM dbo.NotificationRecipient r"
                + " JOIN dbo.[User] u ON u.UserID=r.UserID WHERE r.NotificationID=? ORDER BY u.UserID")) {
            statement.setLong(1, id); statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) audience.add(new NotificationCustomer(rows.getInt(1), rows.getString(2), rows.getString(3),
                        "active".equals(rows.getString(4)) && "customer".equals(rows.getString(5)), utcTimestamp(rows, "ReadAt")));
            }
        }
        return new StaffNotification(content, status, recipients, read, audience);
    }

    private static StaffNotification manualRow(ResultSet rows, List<NotificationCustomer> recipients) throws SQLException {
        return new StaffNotification(map(rows), rows.getString("Status"), rows.getLong("RecipientCount"), rows.getLong("ReadCount"), recipients);
    }

    private static void lockStaff(Connection connection, int staffId) throws SQLException, ManualWriteException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT UserID FROM dbo.[User] WITH(UPDLOCK,HOLDLOCK) WHERE UserID=? AND Role='staff' AND AccountStatus='active'")) {
            statement.setInt(1, staffId); statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new ManualWriteException(403, "Tài khoản staff không còn quyền gửi thông báo.");
            }
        }
    }

    private static StaffNotification lockManual(Connection connection, int staffId, long id, String version)
            throws SQLException, ManualWriteException {
        lockStaff(connection, staffId);
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT NotificationID FROM dbo.Notification WITH(UPDLOCK,HOLDLOCK) WHERE NotificationID=? AND Source='manual' AND CreatedByUserID=?")) {
            statement.setLong(1, id); statement.setInt(2, staffId); statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new ManualWriteException(404, "Không tìm thấy thông báo thủ công của bạn.");
            }
        }
        StaffNotification current = findManual(connection, staffId, id);
        if (current == null) throw new ManualWriteException(404, "Không tìm thấy thông báo.");
        if (!current.getVersion().equals(version)) throw new ManualWriteException(409, "Thông báo đã thay đổi ở trang khác. Hãy tải lại trước khi tiếp tục.");
        return current;
    }

    private static Set<Integer> validateRecipients(Connection connection, boolean all, Collection<Integer> selected)
            throws SQLException, ManualWriteException {
        Set<Integer> requested = new TreeSet<>();
        if (selected != null) for (Integer userId : selected) {
            if (userId == null || userId < 1) throw new ManualWriteException(400, "Người nhận không hợp lệ.");
            requested.add(userId);
        }
        Set<Integer> valid = new TreeSet<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT u.UserID FROM dbo.[User] u WITH(HOLDLOCK) WHERE u.Role='customer' AND u.AccountStatus='active'"
                + " AND EXISTS(SELECT 1 FROM dbo.Customer c WHERE c.UserID=u.UserID)")) {
            statement.setQueryTimeout(15);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) if (all || requested.contains(rows.getInt(1))) valid.add(rows.getInt(1));
            }
        }
        if (!all && valid.size() != requested.size()) throw new ManualWriteException(409,
                "Một số người nhận không còn là Customer đang hoạt động. Hãy chỉnh sửa lại danh sách người nhận.");
        if (valid.isEmpty()) throw new ManualWriteException(400, "Hãy chọn ít nhất một Customer có tài khoản đang hoạt động.");
        return valid;
    }

    private static void replaceRecipients(Connection connection, long id, Set<Integer> recipients) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM dbo.NotificationRecipient WHERE NotificationID=?")) {
            statement.setLong(1, id); statement.executeUpdate();
        }
        try (PreparedStatement statement = connection.prepareStatement("INSERT dbo.NotificationRecipient(NotificationID,UserID) VALUES(?,?)")) {
            for (int userId : recipients) { statement.setLong(1, id); statement.setInt(2, userId); statement.addBatch(); }
            statement.executeBatch();
        }
    }

    private static void validateManualContent(String category, String title, String body) throws ManualWriteException {
        if (!StaffNotificationTemplates.validCategory(category) || title == null || title.isBlank() || title.length() > 200
                || body == null || body.isBlank() || body.length() > 2000
                || title.chars().anyMatch(Character::isISOControl)
                || body.chars().anyMatch(value -> Character.isISOControl(value) && value != '\n' && value != '\r' && value != '\t'))
            throw new ManualWriteException(400, "Tiêu đề cần 1–200 ký tự, nội dung cần 1–2.000 ký tự và mẫu thông báo phải hợp lệ.");
    }

    private static void rollbackManual(Connection connection, Exception original) {
        try { connection.rollback(); } catch (SQLException rollback) { original.addSuppressed(rollback); }
    }

    public static final class ManualWriteException extends Exception {
        private final int status;
        public ManualWriteException(int status, String message) { super(message); this.status = status; }
        public int getStatus() { return status; }
    }
}
