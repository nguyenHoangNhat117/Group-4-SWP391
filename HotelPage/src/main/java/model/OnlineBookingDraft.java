package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import util.OnlineStayPolicy;

public final class OnlineBookingDraft {
    public static final String SESSION_ATTRIBUTE = "onlineBookingDraft";
    public static final String PATH = "/booking-confirmation";

    private final String token = UUID.randomUUID().toString();
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final int adults;
    private final int children;
    private final List<RoomLine> rooms;
    private int customerId;
    private Map<String, String> contactFields = Map.of();
    private BookingContact contact;
    private int blockingBookingId;
    private Integer paymentPercent;
    private String voucherCode;
    private String quoteId;
    private Map<String, BigDecimal> quotedTotals = Map.of();

    // A draft has immutable room prices. Only its voucher options can change between renders.
    public synchronized String quote(Map<String, BigDecimal> totals) {
        if (quoteId == null || !quotedTotals.equals(totals)) {
            quotedTotals = Map.copyOf(totals);
            quoteId = UUID.randomUUID().toString();
        }
        return quoteId;
    }

    public synchronized BigDecimal quotedTotal(String id, String code) {
        if (quoteId == null || !quoteId.equals(id)) return null;
        return code == null ? getTotal() : quotedTotals.get(code);
    }

    public void rememberConflict(int bookingId, Integer percent, String voucher) {
        blockingBookingId = bookingId;
        savePaymentChoice(percent, voucher);
    }

    public void savePaymentChoice(Integer percent, String voucher) {
        paymentPercent = percent;
        voucherCode = voucher;
    }

    public boolean matchesConflict(int owner, int bookingId, String draftToken) {
        return customerId == owner && blockingBookingId == bookingId && token.equals(draftToken);
    }

    public Integer getPaymentPercent() { return paymentPercent; }
    public String getVoucherCode() { return voucherCode; }

    public OnlineBookingDraft(LocalDate checkIn, LocalDate checkOut, List<RoomLine> rooms) {
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.rooms = List.copyOf(rooms);
        this.adults = this.rooms.stream().mapToInt(RoomLine::getAdults).sum();
        this.children = this.rooms.stream().mapToInt(RoomLine::getChildren).sum();
    }

    public String getToken() { return token; }
    public LocalDate getCheckIn() { return checkIn; }
    public LocalDate getCheckOut() { return checkOut; }
    public int getAdults() { return adults; }
    public int getChildren() { return children; }
    public int getInfants() { return rooms.stream().mapToInt(RoomLine::getInfants).sum(); }
    public boolean hasDates(LocalDate from, LocalDate to) { return checkIn.equals(from) && checkOut.equals(to); }
    public List<RoomLine> getRooms() { return rooms; }
    public int getRoomCount() { return rooms.stream().mapToInt(RoomLine::getQuantity).sum(); }
    public long getNights() { return ChronoUnit.DAYS.between(checkIn, checkOut); }
    public String getPath() { return PATH + "?draft=" + token; }
    public Map<String, String> getContactFields() { return contactFields; }
    public BookingContact getContact() { return contact; }

    public void saveContact(Map<String, String> fields, BookingContact validated) {
        contactFields = Map.copyOf(fields);
        contact = validated;
    }

    public void copyContactFrom(OnlineBookingDraft previous) {
        customerId = previous.customerId;
        saveContact(previous.contactFields, previous.contact);
    }

    /** Room numbers start at one within each type. Null means an empty cart. */
    public OnlineBookingDraft withoutRoom(int typeId, int roomNumber) {
        var remaining = new java.util.ArrayList<>(rooms);
        for (int i = 0; i < rooms.size(); i++) {
            RoomLine line = rooms.get(i);
            if (line.typeId != typeId) continue;
            if (roomNumber < 1 || roomNumber > line.getQuantity()) break;
            if (line.getQuantity() == 1) {
                remaining.remove(i);
            } else {
                remaining.set(i, line.withoutRoom(roomNumber - 1));
            }
            if (remaining.isEmpty()) return null;
            OnlineBookingDraft updated = new OnlineBookingDraft(checkIn, checkOut, remaining);
            updated.copyContactFrom(this);
            return updated;
        }
        throw new IllegalArgumentException("Invalid cart room");
    }

    public OnlineBookingDraft withCurrentPrices(Map<Integer, RoomType> currentTypes) {
        List<RoomLine> updated = new java.util.ArrayList<>(rooms);
        boolean changed = false;
        for (int i = 0; i < rooms.size(); i++) {
            RoomLine line = rooms.get(i);
            RoomType type = currentTypes.get(line.typeId);
            if (type != null && line.baseNightly.compareTo(type.getPricePerNight()) != 0) {
                updated.set(i, new RoomLine(type, line.parties));
                changed = true;
            }
        }
        if (!changed) {
            return this;
        }
        OnlineBookingDraft draft = new OnlineBookingDraft(checkIn, checkOut, updated);
        draft.copyContactFrom(this);
        return draft;
    }

    public BigDecimal getRoomTotal() {
        return roomAmounts().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<BigDecimal> roomAmounts() {
        return rooms.stream().map(room -> room.getNightlyTotal().multiply(BigDecimal.valueOf(getNights())))
                .collect(java.util.stream.Collectors.toList());
    }

    public List<BigDecimal> baseRoomAmounts() {
        return rooms.stream().map(room -> room.baseNightly.multiply(BigDecimal.valueOf(getNights() * room.getQuantity())))
                .collect(java.util.stream.Collectors.toList());
    }

    public BigDecimal getTotal() { return getRoomTotal(); }

    public boolean claim(int id) {
        if (customerId == 0) {
            customerId = id;
        }
        return customerId == id;
    }

    public static final class RoomParty {
        private final int adults;
        private final int children;

        private final int infants;

        public RoomParty(int adults, int children, int infants) {
            this.adults = adults;
            this.children = children;
            this.infants = infants;
        }

        public int getAdults() { return adults; }
        public int getChildren() { return children; }
        public int getInfants() { return infants; }
        public int getGuestCount() { return adults + children + infants; }

        public boolean fits(RoomType type) {
            return OnlineStayPolicy.fitsParty(adults, children, infants, type.getCapacity(),
                    type.getMaxChildren(), type.getMaxInfants(), type.getMaxTotalGuests());
        }

        public BigDecimal nightly(RoomType type) {
            return type.getPricePerNight().add(util.GuestPricingPolicy.childFee(type.getPricePerNight(), children));
        }
    }

    public static final class CartGroup {
        private RoomParty party;
        private int quantity;
        private int roomNumber;

        private CartGroup() {}

        public RoomParty getParty() { return party; }
        public int getQuantity() { return quantity; }
        public int getRoomNumber() { return roomNumber; }
    }

    public static final class RoomLine {
        private final int typeId;
        private final String name;
        private final String displayPicture;
        private final BigDecimal baseNightly;
        private final List<RoomParty> parties;

        public RoomLine(RoomType type, List<RoomParty> parties) {
            this.typeId = type.getId();
            this.name = type.getName();
            this.displayPicture = type.getDisplayPicture();
            this.baseNightly = type.getPricePerNight();
            this.parties = List.copyOf(parties);
        }

        private RoomLine(RoomLine source, List<RoomParty> parties) {
            this.typeId = source.typeId;
            this.name = source.name;
            this.displayPicture = source.displayPicture;
            this.baseNightly = source.baseNightly;
            this.parties = List.copyOf(parties);
        }

        public RoomLine withoutRoom(int index) {
            List<RoomParty> remaining = new java.util.ArrayList<>(parties);
            remaining.remove(index);
            return new RoomLine(this, remaining);
        }

        public int getTypeId() { return typeId; }
        public String getName() { return name; }
        public String getDisplayPicture() { return displayPicture; }
        public int getQuantity() { return parties.size(); }
        public List<RoomParty> getParties() { return parties; }

        public List<CartGroup> getCartGroups() {
            Map<List<Integer>, CartGroup> groups = new LinkedHashMap<>();
            for (int i = 0; i < parties.size(); i++) {
                RoomParty party = parties.get(i);
                List<Integer> key = List.of(party.adults, party.children, party.infants);
                CartGroup group = groups.computeIfAbsent(key, ignored -> new CartGroup());
                // Use the latest room for highlighting and the one-based remove action.
                group.party = party;
                group.roomNumber = i + 1;
                group.quantity++;
            }
            return List.copyOf(groups.values());
        }

        public int getAdults() { return parties.stream().mapToInt(party -> party.adults).sum(); }
        public int getChildren() { return parties.stream().mapToInt(party -> party.children).sum(); }
        public int getInfants() { return parties.stream().mapToInt(RoomParty::getInfants).sum(); }
        public BigDecimal surcharge(RoomParty party) {
            return util.GuestPricingPolicy.childFee(baseNightly, party.children);
        }
        public BigDecimal nightly(RoomParty party) { return baseNightly.add(surcharge(party)); }
        public BigDecimal getNightlyTotal() {
            return parties.stream().map(this::nightly).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }
}
