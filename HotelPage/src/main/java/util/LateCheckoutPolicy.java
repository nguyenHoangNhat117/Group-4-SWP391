package util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;

public final class LateCheckoutPolicy {
    public static final LocalTime STANDARD = HotelStayHours.CHECK_OUT;
    public static final LocalTime FREE_UNTIL = STANDARD.plusMinutes(15);
    private static final LocalTime FULL_RATE_AFTER = LocalTime.of(18, 0);
    private static final BigDecimal HALF = new BigDecimal("0.5");

    private LateCheckoutPolicy() {
    }

    public static int cleaningMinutes() {
        return Math.max(1, Integer.getInteger("hotel.lateCheckout.cleaningMinutes", 45));
    }

    public static BigDecimal overdue(BigDecimal nightly, java.time.LocalDate due, java.time.LocalDateTime actual) {
        long nights = java.time.temporal.ChronoUnit.DAYS.between(due, actual.toLocalDate());
        if (nights < 0) return BigDecimal.ZERO;
        return nightly.multiply(BigDecimal.valueOf(nights)).add(fee(nightly, actual.toLocalTime()));
    }

    public static BigDecimal fee(BigDecimal nightlyTotal, LocalTime handover) {
        if (!handover.isAfter(FREE_UNTIL)) {
            return BigDecimal.ZERO;
        }
        BigDecimal rate = handover.isAfter(FULL_RATE_AFTER) ? BigDecimal.ONE : HALF;
        return nightlyTotal.multiply(rate).setScale(0, RoundingMode.CEILING);
    }
}
