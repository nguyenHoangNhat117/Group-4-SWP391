package model;

import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** A notification as delivered to one account, including that account's read state. */
public final class Notification {
    private static final DateTimeFormatter DISPLAY_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final long id;
    private final String source;
    private final String category;
    private final String title;
    private final String body;
    private final String actionPath;
    private final Timestamp createdAt;
    private final Timestamp publishedAt;
    private final Timestamp readAt;

    public Notification(long id, String source, String category, String title,
            String body, String actionPath, Timestamp createdAt,
            Timestamp publishedAt, Timestamp readAt) {
        this.id = id;
        this.source = source;
        this.category = category;
        this.title = title;
        this.body = body;
        this.actionPath = actionPath;
        this.createdAt = copy(createdAt);
        this.publishedAt = copy(publishedAt);
        this.readAt = copy(readAt);
    }

    public long getId() { return id; }
    public String getSource() { return source; }
    public String getCategory() { return category; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getActionPath() { return actionPath; }
    public Timestamp getCreatedAt() { return copy(createdAt); }
    public Timestamp getPublishedAt() { return copy(publishedAt); }
    public Timestamp getReadAt() { return copy(readAt); }
    public boolean isRead() { return readAt != null; }

    /** SQL notification timestamps are UTC; the hotel displays UTC+7. */
    public String getTimeLabel() {
        Timestamp value = publishedAt == null ? createdAt : publishedAt;
        return value == null ? "" : DISPLAY_TIME.format(
                value.toInstant().atOffset(ZoneOffset.ofHours(7)));
    }

    private static Timestamp copy(Timestamp value) {
        return value == null ? null : Timestamp.from(value.toInstant());
    }
}
