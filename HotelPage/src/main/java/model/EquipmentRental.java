package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public final class EquipmentRental {
    private final int equipmentId;
    private final String name;
    private final int quantity;
    private final BigDecimal dailyPrice;
    private final LocalDate start;
    private final LocalDate end;

    public EquipmentRental(int equipmentId, String name, int quantity, BigDecimal dailyPrice,
            LocalDate start, LocalDate end) {
        this.equipmentId = equipmentId;
        this.name = name;
        this.quantity = quantity;
        this.dailyPrice = dailyPrice;
        this.start = start;
        this.end = end;
    }

    public int getEquipmentId() { return equipmentId; }
    public String getName() { return name; }
    public int getQuantity() { return quantity; }
    public BigDecimal getDailyPrice() { return dailyPrice; }
    public LocalDate getStart() { return start; }
    public LocalDate getEnd() { return end; }
    public long getDays() { return ChronoUnit.DAYS.between(start, end); }
    public BigDecimal getTotal() { return dailyPrice.multiply(BigDecimal.valueOf(getDays() * quantity)); }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EquipmentRental)) {
            return false;
        }
        EquipmentRental rental = (EquipmentRental) other;
        return equipmentId == rental.equipmentId && quantity == rental.quantity && name.equals(rental.name)
                && dailyPrice.compareTo(rental.dailyPrice) == 0 && start.equals(rental.start) && end.equals(rental.end);
    }

    @Override
    public int hashCode() {
        return Objects.hash(equipmentId, name, quantity, dailyPrice.stripTrailingZeros(), start, end);
    }
}
