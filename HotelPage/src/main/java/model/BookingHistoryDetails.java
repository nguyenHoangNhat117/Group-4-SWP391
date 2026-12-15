package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import util.OnlineStayPolicy;
import util.ReportPeriod;

public final class BookingHistoryDetails {
    private static final DateTimeFormatter HOLD_TIME = DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy")
            .withZone(ReportPeriod.HOTEL_ZONE);
    private final List<RoomLine> rooms;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final boolean mixedDates;
    private final boolean unassigned;
    private final long guestCount;
    private final long infants;
    private final boolean infantCountsRecorded;
    private final BigDecimal roomTotal;
    private final BigDecimal equipmentTotal;
    private final BigDecimal orderTotal;
    private final BigDecimal paid;
    private final BigDecimal refunded;
    private final BigDecimal cancellationRetained;
    private final BigDecimal discountAmount;
    private final String discountCode;
    private final BigDecimal requiredNowAmount;
    private final BigDecimal remainingAtCheckInAmount;
    private final Instant holdExpiresAt;
    private final String paymentState;

    public BookingHistoryDetails(Booking booking, List<Payment> payments) {
        Map<List<?>, RoomLine> grouped = new LinkedHashMap<>();
        LocalDate first = null;
        LocalDate last = null;
        int guests = 0;
        int infantCount = 0;
        boolean infantCountsRecorded = false;
        boolean missingRoom = false;
        for (BookingDetail detail : booking.getDetails()) {
            List<?> key = Arrays.asList(detail.getRoomTypeName(), detail.getCheckInDate(),
                    detail.getCheckOutDate(), detail.getPricePerNight(), detail.getSpecialRequest(), detail.getOriginalCheckOutDate());
            RoomLine line = grouped.computeIfAbsent(key, ignored -> new RoomLine(detail));
            line.details.add(detail);
            Integer roomNumber = detail.getRoomNumber();
            if (roomNumber != null && roomNumber > 0) {
                line.roomNumbers.add(roomNumber);
            } else {
                missingRoom = true;
            }
            guests += detail.getGuestCount();
            if (detail.getBookedInfants() != null) {
                infantCount += detail.getBookedInfants();
                infantCountsRecorded = true;
            }
            if (first == null || detail.getCheckInDate().isBefore(first)) {
                first = detail.getCheckInDate();
            }
            if (last == null || detail.getCheckOutDate().isAfter(last)) {
                last = detail.getCheckOutDate();
            }
        }
        rooms = List.copyOf(grouped.values());
        checkIn = first;
        checkOut = last;
        mixedDates = rooms.stream().anyMatch(line -> !line.getCheckIn().equals(checkIn) || !line.getCheckOut().equals(checkOut));
        unassigned = missingRoom;
        guestCount = guests;
        infants = infantCount;
        this.infantCountsRecorded = infantCountsRecorded;
        roomTotal = rooms.stream().map(RoomLine::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        equipmentTotal = booking.getDetails().stream().flatMap(detail -> detail.getEquipmentRentals().stream())
                .map(EquipmentRental::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal paidTotal = BigDecimal.ZERO;
        BigDecimal refunds = BigDecimal.ZERO;
        BigDecimal retained = BigDecimal.ZERO;
        BigDecimal savedDiscount = BigDecimal.ZERO;
        BigDecimal pendingDiscount = BigDecimal.ZERO;
        BigDecimal pendingAmount = null;
        String code = null;
        for (Payment payment : payments) {
            boolean received = "paid".equals(payment.getPaymentStatus()) || "refunded".equals(payment.getPaymentStatus());
            boolean reserved = "pending".equals(booking.getStatus()) && booking.isOnlineDepositPolicy()
                    && "pending".equals(payment.getPaymentStatus());
            if (reserved) {
                pendingAmount = payment.getAmount();
            }
            if (received) {
                paidTotal = paidTotal.add(payment.getAmount());
                refunds = refunds.add(payment.getRefundedAmount());
            }
            boolean paidAfterCancellation = booking.getCancellationDate() != null && payment.getPaymentDate() != null
                    && payment.getPaymentDate().isAfter(booking.getCancellationDate());
            if (received && !paidAfterCancellation && "cancelled".equals(booking.getStatus())) {
                retained = retained.add(payment.getAmount().subtract(payment.getRefundedAmount()).max(BigDecimal.ZERO));
            }
            if ((received && !paidAfterCancellation) || reserved) {
                BigDecimal amount = payment.getDiscountAmount();
                if (payment.getDiscount() != null && code == null) {
                    code = payment.getDiscount().getCode();
                }
                if (amount != null && amount.signum() > 0) {
                    savedDiscount = savedDiscount.add(amount);
                    if (reserved) {
                        pendingDiscount = pendingDiscount.add(amount);
                    }
                }
            }
        }
        paid = paidTotal;
        refunded = refunds;
        cancellationRetained = retained;
        discountAmount = savedDiscount;
        discountCode = code;
        // The reserved discount is only deducted from Booking.TotalPrice after payment is verified.
        orderTotal = booking.getTotalPrice().subtract(pendingDiscount).max(BigDecimal.ZERO);
        holdExpiresAt = booking.getHoldExpiresAt();
        if ("pending".equals(booking.getStatus()) && booking.isOnlineDepositPolicy()) {
            Integer percent = booking.getOnlinePaymentPercent();
            requiredNowAmount = percent != null ? OnlineStayPolicy.paymentAmount(orderTotal, percent)
                    : pendingAmount != null ? pendingAmount : OnlineStayPolicy.deposit(orderTotal);
            remainingAtCheckInAmount = orderTotal.subtract(requiredNowAmount).max(BigDecimal.ZERO);
        } else {
            requiredNowAmount = BigDecimal.ZERO;
            remainingAtCheckInAmount = BigDecimal.ZERO;
        }
        paymentState = paymentState(booking);
    }

    private String paymentState(Booking booking) {
        if ("cancelled".equals(booking.getStatus())) {
            if (refunded.signum() > 0) {
                return cancellationRetained.signum() > 0 ? "partially_refunded" : "refunded";
            }
            if (booking.isHoldExpired() && paid.signum() == 0) {
                return "expired";
            }
            return booking.isOnlineDepositPolicy() && cancellationRetained.signum() > 0
                    ? "deposit_retained" : paid.signum() > 0 ? "paid_without_refund" : "unpaid";
        }
        if (getNetPaid().signum() <= 0) {
            return "unpaid";
        }
        if (getRemaining().signum() == 0) {
            return "paid";
        }
        return booking.isOnlineDepositPolicy() && getNetPaid().compareTo(OnlineStayPolicy.deposit(orderTotal)) == 0
                ? "deposit" : "partial";
    }

    public BigDecimal getRequiredNowAmount() { return requiredNowAmount; }
    public BigDecimal getRemainingAtCheckInAmount() { return remainingAtCheckInAmount; }
    public Instant getHoldExpiresAt() { return holdExpiresAt; }
    public String getHoldExpiresLabel() { return holdExpiresAt == null ? null : HOLD_TIME.format(holdExpiresAt); }
    public String getPaymentState() { return paymentState; }

    public List<RoomLine> getRooms() { return rooms; }
    public LocalDate getCheckIn() { return checkIn; }
    public LocalDate getCheckOut() { return checkOut; }
    public long getNights() { return checkIn == null ? 0 : ChronoUnit.DAYS.between(checkIn, checkOut); }
    public boolean isMixedDates() { return mixedDates; }
    public boolean isUnassigned() { return unassigned; }
    public long getGuestCount() { return guestCount; }
    public long getInfants() { return infants; }
    public boolean isInfantCountsRecorded() { return infantCountsRecorded; }
    public BigDecimal getRoomTotal() { return roomTotal; }
    public BigDecimal getEquipmentTotal() { return equipmentTotal; }
    public BigDecimal getOrderTotal() { return orderTotal; }
    public BigDecimal getPaid() { return paid; }
    public BigDecimal getRefunded() { return refunded; }
    public BigDecimal getCancellationRetained() { return cancellationRetained; }
    public BigDecimal getNetPaid() { return paid.subtract(refunded); }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public String getDiscountCode() { return discountCode; }
    public BigDecimal getAdjustment() { return orderTotal.subtract(roomTotal).subtract(equipmentTotal).add(discountAmount); }
    public BigDecimal getRemaining() { return orderTotal.subtract(getNetPaid()).max(BigDecimal.ZERO); }

    public static final class RoomLine {
        private final BookingDetail detail;
        private final List<Integer> roomNumbers = new ArrayList<>();
        private final List<BookingDetail> details = new ArrayList<>();

        private RoomLine(BookingDetail detail) {
            this.detail = detail;
        }

        public String getName() { return detail.getRoomTypeName(); }
        public LocalDate getCheckIn() { return detail.getCheckInDate(); }
        public LocalDate getCheckOut() { return detail.getCheckOutDate(); }
        public String getRequest() { return detail.getSpecialRequest(); }
        public BigDecimal getNightly() { return detail.getPricePerNight(); }
        public long getNights() { return ChronoUnit.DAYS.between(getCheckIn(), getCheckOut()); }
        public int getQuantity() { return details.size(); }
        public List<BookingDetail> getDetails() { return details; }
        public List<Integer> getRoomNumbers() { return roomNumbers; }
        public long getBaseNights() {
            return detail.getOriginalCheckOutDate()==null ? getNights() :
                    ChronoUnit.DAYS.between(getCheckIn(),detail.getOriginalCheckOutDate());
        }
        public BigDecimal getExtensionTotal() {
            return details.stream().map(BookingDetail::getExtensionTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        public BigDecimal getSubtotal() {
            return getNightly().multiply(BigDecimal.valueOf(getBaseNights())).multiply(BigDecimal.valueOf(getQuantity())).add(getExtensionTotal());
        }
    }
}
