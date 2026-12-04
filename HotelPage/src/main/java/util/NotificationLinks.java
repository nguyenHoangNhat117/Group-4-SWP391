package util;

/** Notification content may link only to customer pages inside this application. */
public final class NotificationLinks {
    private NotificationLinks() { }

    public static String safePath(String path) {
        if (path == null || path.length() > 300) return null;
        if (path.equals("/profile") || path.equals("/wallet") || path.equals("/my-withdrawals")) return path;
        if (path.matches("/history\\?view=(bookings|payments)(?:&bookingId=[1-9][0-9]*)?")) return path;
        return null;
    }
}
