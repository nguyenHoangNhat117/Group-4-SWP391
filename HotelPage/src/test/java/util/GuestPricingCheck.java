package util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import model.OnlineBookingDraft;
import model.OnlineBookingDraft.RoomLine;
import model.OnlineBookingDraft.RoomParty;
import model.RoomType;

public final class GuestPricingCheck {
    private static void check(boolean valid, String test) {
        if (!valid) throw new AssertionError(test);
    }

    public static void main(String[] args) {
        RoomType room = RoomTypeValidator.validate(1, Map.of("name","Family","description","Test",
            "pricePerNight","1000000","beds","2","capacity","5","includedAdults","4","maxChildren","1","maxInfants","1"));
        RoomParty two = new RoomParty(2,0,0);
        RoomParty five = new RoomParty(5,0,0);
        check(new RoomParty(3,0,0).nightly(room).equals(two.nightly(room)), "Arrival within included capacity");
        check(five.fits(room) && five.nightly(room).intValueExact()==1000000, "Registered adults pay base price");
        check(!new RoomParty(6,0,0).fits(room), "Adult maximum");
        check(new RoomParty(5,1,1).fits(room) && !new RoomParty(5,1,2).fits(room), "Infant limit");
        check(new RoomParty(5,1,1).nightly(room).intValueExact()==1100000, "Only child surcharge");
        check(new RoomParty(3,1,1).nightly(room).intValueExact()==1100000, "Children always pay");
        LocalDate day=LocalDate.of(2027,1,2);
        check(GuestPricingPolicy.night(day.atTime(5,59),day.minusDays(2)).equals(day.minusDays(1)), "Night cutoff");
        check(GuestPricingPolicy.night(day.atTime(6,0),day.minusDays(2)).equals(day), "At cutoff");
        check(GuestPricingPolicy.night(day.atTime(4,0),day).equals(day), "Arrival bounds");
        OnlineBookingDraft group=new OnlineBookingDraft(day,day.plusDays(1),List.of(new RoomLine(room,List.of(two,two))));
        check(group.getRoomCount()==2 && group.getAdults()==4,"Two rooms, four adults");
        RoomLine line=new RoomLine(room,List.of(two,five));
        OnlineBookingDraft draft=new OnlineBookingDraft(day,day.plusDays(2),List.of(line));
        check(draft.getTotal().intValueExact()==4000000 && draft.baseRoomAmounts().get(0).intValueExact()==4000000,"Voucher base");
        room.setPricePerNight(java.math.BigDecimal.valueOf(1500000));
        check(five.nightly(room).intValueExact()==1500000,"35 new price");
        check(line.nightly(five).intValueExact()==1000000 && draft.getTotal().intValueExact()==4000000,"35 frozen price");
        System.out.println("PASS 35 price change");
        room.setIncludedAdults(1);
        check(line.surcharge(five).intValueExact()==0,"Price snapshot");
    }
}
