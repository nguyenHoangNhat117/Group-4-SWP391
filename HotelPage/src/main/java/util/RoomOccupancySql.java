package util;

/** Quy tắc chiếm phòng dùng chung cho tìm kiếm, lịch và xác nhận booking. */
public final class RoomOccupancySql {
    private RoomOccupancySql() { }

    private static String alias(String value) {
        if (value == null || !value.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid internal SQL alias");
        }
        return value;
    }

    /** A retired type may have only a snapshot. Never assign that history to the current type. */
    public static String historicalType(String detailAlias, String roomAlias) {
        String d = alias(detailAlias);
        return "COALESCE(" + d + ".RoomTypeID, CASE WHEN " + d + ".BookedRoomTypeName IS NULL THEN "
                + alias(roomAlias) + ".RoomTypeID END)";
    }

    public static String endDate(String bookingAlias, String detailAlias) {
        String b = alias(bookingAlias);
        String d = alias(detailAlias);
        // ActualCheckOutAt được lưu bằng SYSUTCDATETIME(); ngày lưu trú theo Việt Nam.
        String actualDate = "CONVERT(date,DATEADD(MINUTE,420," + b + ".ActualCheckOutAt))";
        return "(CASE WHEN " + d + ".MissedAt IS NOT NULL THEN " + d + ".CheckInDate"
                + " WHEN " + d + ".StayEndedAt IS NOT NULL THEN CONVERT(date,DATEADD(MINUTE,420," + d + ".StayEndedAt))"
                + " WHEN " + b + ".Status IN ('checked_out','completed')"
                + " AND " + b + ".ActualCheckOutAt IS NOT NULL"
                + " AND " + actualDate + ">=" + d + ".CheckInDate"
                + " THEN " + actualDate
                + " WHEN " + b + ".Status='checked_in' AND " + b + ".StayExtensionExpiresAt>SYSUTCDATETIME()"
                + " AND " + d + ".ExtensionToken=" + b + ".StayExtensionKey"
                + " AND " + b + ".StayExtensionFrom=" + d + ".CheckOutDate"
                + " THEN " + b + ".StayExtensionTo ELSE " + d + ".CheckOutDate END)";
    }

    public static String overlaps(String bookingAlias, String detailAlias) {
        String b = alias(bookingAlias);
        String d = alias(detailAlias);
        String end = endDate(b, d);
        // Hai dấu ? giữ đúng thứ tự cũ: ngày khách mới trả, rồi ngày khách mới nhận.
        // Lượt nhận/trả trong cùng ngày không chiếm thêm đêm sau khi trả và dọn xong.
        return active(b) + " AND " + end + ">" + d + ".CheckInDate"
                + " AND " + d + ".CheckInDate<? AND " + end + ">?";
    }

    public static String active(String bookingAlias) {
        String b = alias(bookingAlias);
        return b + ".Status<>'cancelled' AND (" + b + ".Status<>'pending' OR "
                + b + ".CreatedByUserID IS NOT NULL OR (" + b + ".HoldExpiresAt IS NULL AND "
                + b + ".BookingDate>DATEADD(MINUTE,-30,SYSDATETIME())) OR "
                + b + ".HoldExpiresAt>=SYSUTCDATETIME())";
    }
}
