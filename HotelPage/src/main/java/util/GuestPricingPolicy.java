package util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class GuestPricingPolicy {
    private GuestPricingPolicy() {}
    public static BigDecimal childFee(BigDecimal base, int kids) {
        return base.movePointLeft(1).setScale(0, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(kids));
    }

    public static BigDecimal fee(BigDecimal base, int registeredAdults, int adults, int kids) {
        int additionalAdults = Math.max(0, adults - registeredAdults);
        return OnlineStayPolicy.laterAdultRate(base).multiply(BigDecimal.valueOf(additionalAdults))
                .add(childFee(base, kids));
    }

    public static LocalDate night(LocalDateTime time, LocalDate arrival) {
        LocalDate date = time.toLocalDate();
        if (time.toLocalTime().isBefore(HotelStayHours.GUEST_CUTOFF)) date = date.minusDays(1);
        return date.isBefore(arrival) ? arrival : date;
    }
}
