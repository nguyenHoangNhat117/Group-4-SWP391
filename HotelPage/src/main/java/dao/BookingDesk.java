package dao;

import java.time.LocalDateTime;
import java.util.*;
import util.HotelStayHours;
import util.ReportPeriod;

/** One clock snapshot for dashboard totals, page count and rows. */
public final class BookingDesk {
    private static final String ACTIVE = "b.Status='checked_in' AND d.StayStartedAt IS NOT NULL"
            + " AND d.StayEndedAt IS NULL AND d.HandedBackAt IS NULL AND l.HandedOverAt IS NULL";
    private static final String PAID = "(SELECT COALESCE(SUM(p.Amount-COALESCE(p.RefundedAmount,0)),0)"
            + " FROM Payment p WHERE p.BookingID=b.BookingID AND p.PaymentStatus='paid')";
    private final Map<String,String> rules = new LinkedHashMap<>();
    public final Map<Integer,java.math.BigDecimal> paid = new HashMap<>();
    public final Map<Integer,Boolean> late = new HashMap<>();
    public final String task, payment;

    public BookingDesk(String task, String payment) {
        this(task,payment,LocalDateTime.now(ReportPeriod.HOTEL_ZONE));
    }

    BookingDesk(String task, String payment, LocalDateTime now) {
        String today = "CONVERT(date,'" + now.toLocalDate() + "',23)";
        String clock = "CAST('" + now.toLocalTime().withNano(0) + "' AS time)";
        String deadline = "COALESCE(l.ApprovedTime,CAST('" + HotelStayHours.CHECK_OUT + "' AS time))";
        rules.put("arrivals","b.Status IN ('confirmed','checked_in') AND d.CheckInDate="+today
                +" AND d.StayStartedAt IS NULL AND d.MissedAt IS NULL AND d.StayEndedAt IS NULL");
        rules.put("staying",ACTIVE);
        rules.put("departures",ACTIVE+" AND d.CheckOutDate="+today);
        rules.put("overdue",ACTIVE+" AND (d.CheckOutDate<"+today+" OR (d.CheckOutDate="+today+" AND "+clock+">"+deadline+"))");
        this.task = rules.containsKey(task) ? task : "";
        this.payment = "paid".equals(payment) || "due".equals(payment) ? payment : "";
    }

    private static final String ROOMS = " FROM BookingDetail d LEFT JOIN BookingLateCheckout l"
            + " ON l.BookingID=d.BookingID AND l.CheckoutDate=d.CheckOutDate WHERE d.BookingID=b.BookingID AND ";
    private String matches(String key) {
        return "EXISTS (SELECT 1"+ROOMS+rules.get(key)+")";
    }
    String columns() {
        return PAID+" AS DeskPaid, CASE WHEN "+matches("overdue")+" THEN 1 ELSE 0 END AS DeskLate, ";
    }
    String filter() {
        String where=task.isEmpty() ? "" : "AND "+matches(task)+" ";
        if (!payment.isEmpty()) where+="AND b.Status NOT IN ('cancelled','no_show') AND b.TotalPrice "
                +("paid".equals(payment) ? "<=" : ">")+PAID+" ";
        return where;
    }
    String totalsSql() {
        StringJoiner fields=new StringJoiner(", "), totals=new StringJoiner(", ");
        for(String key:rules.keySet()){
            fields.add("CASE WHEN "+matches(key)+" THEN 1 ELSE 0 END AS "+key);
            totals.add("COALESCE(SUM("+key+"),0) AS "+key);
        }
        return "SELECT "+totals+" FROM (SELECT "+fields+" FROM Booking b JOIN Customer c ON c.CustomerID=b.CustomerID"
                +" WHERE b.Status IN ('confirmed','checked_in')) desk";
    }
}
