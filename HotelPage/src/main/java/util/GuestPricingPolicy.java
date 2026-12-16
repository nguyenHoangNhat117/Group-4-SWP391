package util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class GuestPricingPolicy {
    private GuestPricingPolicy() {}
    public static int children(int adults, int kids, int included) {
        return Math.max(0, kids - Math.max(0, included - adults));
    }
    public static BigDecimal fee(BigDecimal base, int included, int adults, int kids) {
        BigDecimal adult = OnlineStayPolicy.laterAdultRate(base);
        BigDecimal child = base.movePointLeft(1).setScale(0, RoundingMode.HALF_UP);
        return adult.multiply(BigDecimal.valueOf(Math.max(0, adults - included)))
                .add(child.multiply(BigDecimal.valueOf(children(adults, kids, included))));
    }
    public static LocalDate night(LocalDateTime time, LocalDate arrival) {
        LocalDate date = time.toLocalDate();
        if (time.toLocalTime().isBefore(HotelStayHours.GUEST_CUTOFF)) date = date.minusDays(1);
        return date.isBefore(arrival) ? arrival : date;
    }
}
