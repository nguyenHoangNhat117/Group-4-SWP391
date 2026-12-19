package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import util.OnlineStayPolicy;

/** Run with -ea. Prices are in whole VND. */
public class BookingQuoteTest {
    public static void main(String[] args) {
        LocalDate day = LocalDate.of(2026, 12, 19);
        RoomType type = new RoomType(1, "Deluxe", "", BigDecimal.valueOf(500000), 1, 2);
        var room = new OnlineBookingDraft.RoomLine(type, List.of(new OnlineBookingDraft.RoomParty(2, 0, 0)));
        var draft = new OnlineBookingDraft(day, day.plusDays(2), List.of(room));
        draft.saveContact(Map.of("name", "Test"), null);
        var totals = new HashMap<String, BigDecimal>();
        totals.put("SALE", BigDecimal.valueOf(800000));
        assert draft.quotedTotal(null, null) == null;
        String first = draft.quote(totals);
        assert first.equals(draft.quote(totals));
        assert draft.quotedTotal(first, null).intValueExact() == 1000000;
        assert draft.quotedTotal(first, "UNKNOWN") == null;

        // A live voucher change cannot rewrite the expected total of the displayed page.
        totals.put("SALE", BigDecimal.valueOf(900000));
        BigDecimal oldPrice = draft.quotedTotal(first, "SALE");
        assert oldPrice.intValueExact() == 800000;
        assert OnlineStayPolicy.paymentAmount(oldPrice, 50).intValueExact() == 400000;
        String second = draft.quote(totals);
        assert draft.quotedTotal(first, "SALE") == null;
        assert OnlineStayPolicy.paymentAmount(draft.quotedTotal(second, "SALE"), 50).intValueExact() == 450000;
        assert OnlineStayPolicy.paymentAmount(draft.quotedTotal(second, "SALE"), 100).intValueExact() == 900000;
        String expired = draft.quote(Map.of());
        assert draft.quotedTotal(second, "SALE") == null;
        assert draft.quotedTotal(expired, "SALE") == null;
        assert OnlineStayPolicy.deposit(BigDecimal.valueOf(900001)).intValueExact() == 450001;

        var standard = new RoomType(2, "Standard", "", BigDecimal.valueOf(300000), 1, 2);
        var single = new OnlineBookingDraft.RoomParty(1, 0, 0);
        var pair = new OnlineBookingDraft.RoomParty(2, 0, 0);
        var mixed = new OnlineBookingDraft(day, day.plusDays(2), List.of(room,
                new OnlineBookingDraft.RoomLine(standard, List.of(single, pair))));
        mixed.copyContactFrom(draft);
        var two = mixed.withoutRoom(2, 1);
        assert two.getRoomCount() == 2 && two.getAdults() == 4;
        var deluxe = two.withoutRoom(2, 1);
        assert deluxe.getRooms().equals(List.of(room));
        assert deluxe.getTotal().equals(draft.getTotal());
        assert deluxe.getContactFields().equals(draft.getContactFields());
        assert !deluxe.getToken().equals(two.getToken());
        assert deluxe.withoutRoom(1, 1) == null;

        type.setPricePerNight(BigDecimal.valueOf(550000));
        var refreshed = draft.withCurrentPrices(Map.of(1, type));
        assert refreshed.getTotal().intValueExact() == 1100000;
        assert refreshed.quotedTotal(expired, null) == null;
        assert refreshed.getContactFields().equals(draft.getContactFields());
        assert !refreshed.getToken().equals(draft.getToken());
    }
}
