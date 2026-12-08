package model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Staff management metadata reuses the existing notification content model. */
public final class StaffNotification {
    private final Notification notification;
    private final String status;
    private final long recipientCount;
    private final long readCount;
    private final List<NotificationCustomer> recipients;

    public StaffNotification(Notification notification, String status, long recipientCount,
            long readCount, List<NotificationCustomer> recipients) {
        this.notification = notification;
        this.status = status;
        this.recipientCount = recipientCount;
        this.readCount = readCount;
        this.recipients = Collections.unmodifiableList(new ArrayList<>(recipients));
    }
    public long getId() { return notification.getId(); }
    public String getTitle() { return notification.getTitle(); }
    public String getBody() { return notification.getBody(); }
    public String getCategory() { return notification.getCategory(); }
    public String getTimeLabel() { return notification.getTimeLabel(); }
    public String getStatus() { return status; }
    public boolean isDraft() { return "draft".equals(status); }
    public boolean isPublished() { return "published".equals(status); }
    public long getRecipientCount() { return recipientCount; }
    public long getReadCount() { return readCount; }
    public List<NotificationCustomer> getRecipients() { return recipients; }
    public Set<Integer> getRecipientIds() {
        Set<Integer> ids = new TreeSet<>();
        for (NotificationCustomer recipient : recipients) ids.add(recipient.getUserId());
        return Collections.unmodifiableSet(ids);
    }
    public String getStatusLabel() {
        if (isDraft()) return "Bản nháp";
        return isPublished() ? "Đã gửi" : "Đã thu hồi";
    }
    /** Receipt changes never invalidate an editor; content/audience changes do. */
    public String getVersion() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String value : new String[]{Long.toString(getId()), status, getCategory(), getTitle(), getBody(),
                    notification.getPublishedAt() == null ? "" : notification.getPublishedAt().toInstant().toString(),
                    getRecipientIds().toString()}) {
                byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
                digest.update(Integer.toString(bytes.length).getBytes(StandardCharsets.US_ASCII));
                digest.update((byte) ':');
                digest.update(bytes);
            }
            StringBuilder hex = new StringBuilder();
            for (byte value : digest.digest()) hex.append(String.format("%02x", value & 255));
            return hex.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
