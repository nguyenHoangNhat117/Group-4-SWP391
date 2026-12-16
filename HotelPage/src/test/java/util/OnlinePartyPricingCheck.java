package util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import model.OnlineBookingDraft;
import model.OnlineBookingDraft.RoomLine;
import model.OnlineBookingDraft.RoomParty;
import model.RoomType;

public final class OnlinePartyPricingCheck {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        RoomType vip = RoomTypeValidator.validate(2, Map.of(
                "name", "VIP", "description", "ABC", "pricePerNight", "1000000",
                "beds", "2", "capacity", "2", "maxChildren", "1", "maxInfants", "1"));
        check(new RoomParty(2,0,0).nightly(vip).intValueExact() == 1000000, "Base price");
        check(new RoomParty(2,0,1).nightly(vip).intValueExact() == 1000000, "Infant free");
        check(!new RoomParty(1,2,0).fits(vip), "Children cannot use vacant adult places");
        RoomParty family = new RoomParty(2, 1, 1);
        check(vip.getMaxGuestsIncludingInfants() == 4 && family.fits(vip), "VIP family of four");
        check(!new RoomParty(2, 1, 2).fits(vip), "VIP infant limit");
        check(family.nightly(vip).compareTo(new RoomParty(2, 1, 0).nightly(vip)) == 0, "Free infant");
        check(family.nightly(vip).intValueExact() == 1100000, "Only extra child charged at booking");
        check(!new RoomParty(3, 0, 1).fits(vip), "Adult cannot use a child slot");
        check(vip.getLaterAdultRate().intValueExact() == 200000, "Later adult rate");
        RoomType type = RoomTypeValidator.validate(1, Map.of(
                "name", "Family", "description", "Test", "pricePerNight", "1000000",
                "beds", "1", "capacity", "2", "maxChildren", "2", "maxInfants", "1"));
        check(type.getMaxGuestsIncludingInfants() == 5, "Total includes infants");
        RoomParty included = new RoomParty(1, 1, 1);
        RoomParty children = new RoomParty(2, 2, 1);
        check(included.fits(type) && included.nightly(type).intValueExact() == 1100000, "Child charged and infant free");
        check(children.fits(type) && children.nightly(type).intValueExact() == 1200000, "Two extra children");
        check(!new RoomParty(0, 1, 0).fits(type), "Adult required");
        check(!new RoomParty(1, 0, 2).fits(type), "Infant limit");
        check(!new RoomParty(2, 3, 0).fits(type), "Infant slot cannot be used by older guests");
        RoomLine line = new RoomLine(type, List.of(included, children));
        LocalDate start = LocalDate.of(2027, 1, 1);
        OnlineBookingDraft draft = new OnlineBookingDraft(start, start.plusDays(2), List.of(line));
        check(draft.getTotal().intValueExact() == 4600000, "Two rooms for two nights");
        check(draft.baseRoomAmounts().get(0).intValueExact() == 4000000, "Base for promotions");
        type.setPricePerNight(BigDecimal.valueOf(1000005));
        check(type.getChildSurchargePerNight().intValueExact() == 100001, "Half-up rounding");
        check(line.withoutRoom(0).getNightlyTotal().intValueExact() == 1200000, "Cart preserves quoted rates");
    }
}
