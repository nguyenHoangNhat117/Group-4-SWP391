package dao;

import java.time.LocalDate;
import java.time.LocalTime;
import util.HotelStayHours;

/** Run with default hotel hours and 45 minutes of cleaning time. */
public class RoomTypeInventoryTest {
    public static void main(String[] args) {
        LocalDate day = LocalDate.of(2026, 12, 19);
        var due = day.atTime(HotelStayHours.CHECK_OUT);
        assert RoomTypeInventory.blockedUntil(day, null, due.minusMinutes(1)).equals(day);
        assert RoomTypeInventory.blockedUntil(day, null, due).equals(day);
        assert RoomTypeInventory.blockedUntil(day, null, due.plusSeconds(1)).equals(day.plusDays(1));
        assert RoomTypeInventory.blockedUntil(day.minusDays(2), null, due).equals(day.plusDays(1));
        assert RoomTypeInventory.blockedUntil(day, LocalTime.of(13, 15), due.plusMinutes(5)).equals(day);
        assert RoomTypeInventory.blockedUntil(day, LocalTime.of(13, 16), due).equals(day.plusDays(1));
        assert RoomTypeInventory.blockedUntil(day, LocalTime.of(13, 0), due.plusMinutes(61)).equals(day.plusDays(1));
    }
}
