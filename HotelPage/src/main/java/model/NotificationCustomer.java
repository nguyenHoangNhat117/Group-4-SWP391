package model;

import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** An account eligible for delivery, or a recipient in a staff delivery report. */
public final class NotificationCustomer {
    private final int userId;
    private final String username;
    private final String displayName;
    private final boolean active;
    private final Timestamp readAt;

    public NotificationCustomer(int userId, String username, String displayName, boolean active, Timestamp readAt) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.active = active;
        this.readAt = readAt == null ? null : Timestamp.from(readAt.toInstant());
    }
    public int getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName == null || displayName.isBlank() ? username : displayName; }
    public boolean isActive() { return active; }
    public boolean isRead() { return readAt != null; }
    public String getReadTimeLabel() {
        return readAt == null ? "Chưa đọc" : DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                .format(readAt.toInstant().atOffset(ZoneOffset.ofHours(7)));
    }
}
