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
}
