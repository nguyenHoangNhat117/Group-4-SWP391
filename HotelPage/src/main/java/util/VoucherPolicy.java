package util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class VoucherPolicy {
    public static final BigDecimal MIN_RATE = new BigDecimal("0.01");
    public static final BigDecimal MAX_RATE = new BigDecimal("20");

    private VoucherPolicy() { }

    public static BigDecimal discount(List<BigDecimal> roomAmounts, BigDecimal orderTotal,
            BigDecimal rate, BigDecimal minimumRoomAmount, BigDecimal maximumDiscount) {
        return discountAtRate(roomAmounts, orderTotal, rate == null ? null : rate.min(MAX_RATE),
                minimumRoomAmount, maximumDiscount);
    }

    public static BigDecimal discountAtRate(List<BigDecimal> roomAmounts, BigDecimal orderTotal,
            BigDecimal rate, BigDecimal minimumRoomAmount, BigDecimal maximumDiscount) {
        if (rate == null || rate.signum() <= 0 || orderTotal.signum() <= 0
                || (maximumDiscount != null && maximumDiscount.signum() <= 0)) {
            return BigDecimal.ZERO;
        }
        BigDecimal roomTotal = BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;
        for (BigDecimal amount : roomAmounts) {
            if (amount.signum() <= 0) {
                return BigDecimal.ZERO;
            }
            roomTotal = roomTotal.add(amount);
            // Round down per room type before applying the voucher's order cap.
            discount = discount.add(amount.multiply(rate).movePointLeft(2)
                    .setScale(0, RoundingMode.DOWN));
        }
        if (roomTotal.compareTo(orderTotal) > 0 || (minimumRoomAmount != null
                && roomTotal.compareTo(minimumRoomAmount) < 0)) {
            return BigDecimal.ZERO;
        }
        return maximumDiscount == null ? discount : discount.min(maximumDiscount.setScale(0, RoundingMode.DOWN));
    }
}
