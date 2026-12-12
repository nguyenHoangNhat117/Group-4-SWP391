package model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Booking {

    private int id;
    private Customer customer;
    private BookingContact contact;
    private boolean onlineDepositPolicy;
    private String onlineRequestKey;
    private Integer onlinePaymentPercent;
    private Instant holdExpiresAt;
    private Integer adults;
    private Integer children;

    public Integer getAdults() { return adults; }
    public void setAdults(Integer adults) { this.adults = adults; }
    public Integer getChildren() { return children; }
    public void setChildren(Integer children) { this.children = children; }

    public String getOnlineRequestKey() { return onlineRequestKey; }
    public void setOnlineRequestKey(String value) { onlineRequestKey = value; }
    public Integer getOnlinePaymentPercent() { return onlinePaymentPercent; }
    public void setOnlinePaymentPercent(Integer value) { onlinePaymentPercent = value; }
    public Instant getHoldExpiresAt() { return holdExpiresAt; }
    public void setHoldExpiresAt(Instant value) { holdExpiresAt = value; }
    private boolean offline;

    public boolean isOffline() {
        return offline;
    }

    public void setOffline(boolean offline) {
        this.offline = offline;
    }

    public boolean isOnlineDepositPolicy() {
        return onlineDepositPolicy;
    }

    public void setOnlineDepositPolicy(boolean onlineDepositPolicy) {
        this.onlineDepositPolicy = onlineDepositPolicy;
    }
    private LocalDateTime bookingDate;
    private String status;
    private BigDecimal totalPrice;
    private String specialRequest;
    private LocalDateTime cancellationDate;
    private String cancellationReason;

    // Một Booking có thể chứa một hoặc nhiều BookingDetail
    private List<BookingDetail> details = new ArrayList<>();

    public Booking() {
    }

    public Booking(int id, Customer customer, LocalDateTime bookingDate,
            String status, BigDecimal totalPrice,
            String specialRequest,
            LocalDateTime cancellationDate,
            String cancellationReason) {

        this.id = id;
        this.customer = customer;
        this.bookingDate = bookingDate;
        this.status = status;
        this.totalPrice = totalPrice;
        this.specialRequest = specialRequest;
        this.cancellationDate = cancellationDate;
        this.cancellationReason = cancellationReason;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public BookingContact getContact() {
        return contact;
    }

    public void setContact(BookingContact contact) {
        this.contact = contact;
    }

    public LocalDateTime getBookingDate() {
        return bookingDate;
    }

    public void setBookingDate(LocalDateTime bookingDate) {
        this.bookingDate = bookingDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public String getSpecialRequest() {
        return specialRequest;
    }

    public void setSpecialRequest(String specialRequest) {
        this.specialRequest = specialRequest;
    }

    public LocalDateTime getCancellationDate() {
        return cancellationDate;
    }

    public void setCancellationDate(LocalDateTime cancellationDate) {
        this.cancellationDate = cancellationDate;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public static final String NO_SHOW_REASON = "No-show after check-in day";
    public static final String HOLD_EXPIRED_REASON = "Expired pending booking";

    public boolean isHoldExpired() {
        return "cancelled".equals(status) && HOLD_EXPIRED_REASON.equals(cancellationReason);
    }

    public boolean isNoShow() {
        return onlineDepositPolicy && "cancelled".equals(status) && NO_SHOW_REASON.equals(cancellationReason);
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public List<BookingDetail> getDetails() {
        return details;
    }

    public void setDetails(List<BookingDetail> details) {
        this.details = details;
    }
}
