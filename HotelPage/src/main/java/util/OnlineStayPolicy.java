package util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public final class OnlineStayPolicy {
    public static final int DEPOSIT_PERCENT = 50;
    public static final int FULL_PERCENT = 100;
    public static final int HOLD_MINUTES = 15;

    private OnlineStayPolicy() {
    }

    public static final int MAX_GUESTS = 1000;
    public static final LocalTime NO_SHOW_TIME = LocalTime.NOON;

    public static LocalDate lastNoShowCheckInDate(LocalDateTime now) {
        return now.toLocalDate().minusDays(now.toLocalTime().isBefore(NO_SHOW_TIME) ? 2 : 1);
    }

    public static BigDecimal laterAdultRate(BigDecimal bookedBasePrice) {
        return bookedBasePrice.divide(BigDecimal.valueOf(5), 0, RoundingMode.HALF_UP);
    }

    public static int extraChildren(int adults, int children, int includedGuests) {
        return Math.max(0, adults + children - includedGuests);
    }

    public static boolean fitsParty(int adults, int children, int infants, int includedGuests,
            int extraChildSlots, int maxInfants, int maxTotalGuests) {
        return adults >= 1 && adults <= includedGuests && children >= 0 && infants >= 0
                && (long) adults + children <= maxTotalGuests
                && infants <= maxInfants && extraChildren(adults, children, includedGuests) <= extraChildSlots;
    }

    public static Integer percentage(String plan) {
        if ("deposit".equals(plan)) {
            return DEPOSIT_PERCENT;
        }
        return "transfer".equals(plan) ? FULL_PERCENT : null;
    }

    public static BigDecimal deposit(BigDecimal total) {
        return total.divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP);
    }

    public static boolean canDeposit(BigDecimal total) {
        return total.compareTo(BigDecimal.ONE) > 0 && total.stripTrailingZeros().scale() <= 0;
    }

    public static BigDecimal paymentAmount(BigDecimal total, int percentage) {
        return percentage == DEPOSIT_PERCENT ? deposit(total)
                : total.multiply(BigDecimal.valueOf(percentage)).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    public static LocalDate freeCancellationThrough(LocalDate checkIn) {
        return checkIn.minusDays(7);
    }

    public static boolean freeCancellation(LocalDate checkIn, LocalDate today) {
        return !today.isAfter(freeCancellationThrough(checkIn));
    }

    public static BigDecimal refund(BigDecimal total, BigDecimal paid, LocalDate checkIn, LocalDate today) {
        return freeCancellation(checkIn, today) ? paid : paid.subtract(deposit(total)).max(BigDecimal.ZERO);
    }
}
