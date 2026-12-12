package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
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
    private Map<String, List<EquipmentRental>> equipmentByRoom = Map.of();
    private int blockingBookingId;
    private Integer paymentPercent;
    private String voucherCode;

    public void rememberConflict(int bookingId, Integer percent, String voucher) {
        blockingBookingId = bookingId;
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

    public Map<String, List<EquipmentRental>> getEquipmentByRoom() { return equipmentByRoom; }

    public void setEquipmentByRoom(Map<String, List<EquipmentRental>> value) {
        equipmentByRoom = Map.copyOf(value);
    }

    public void copyEquipmentAfterRemoval(OnlineBookingDraft previous, int typeId, int removedIndex) {
        Map<String, List<EquipmentRental>> retained = new HashMap<>();
        for (RoomLine line : rooms) {
            for (int index = 0; index < line.getQuantity(); index++) {
                int oldIndex = line.getTypeId() == typeId && index >= removedIndex ? index + 1 : index;
                List<EquipmentRental> rental = previous.equipmentByRoom.get(roomKey(line.getTypeId(), oldIndex));
                if (rental != null) {
                    retained.put(roomKey(line.getTypeId(), index), rental);
                }
            }
        }
        setEquipmentByRoom(retained);
    }

    public static String roomKey(int typeId, int roomIndex) {
        return typeId + "-" + roomIndex;
    }

    public int equipmentQuantity(String roomKey, int equipmentId) {
        return equipmentByRoom.getOrDefault(roomKey, List.of()).stream()
                .filter(rental -> rental.getEquipmentId() == equipmentId)
                .mapToInt(EquipmentRental::getQuantity).sum();
    }

    public BigDecimal getEquipmentTotal() {
        return equipmentByRoom.values().stream().flatMap(List::stream).map(EquipmentRental::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getTotal() { return getRoomTotal().add(getEquipmentTotal()); }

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

        public int extraChildren(int includedGuests) {
            return OnlineStayPolicy.extraChildren(adults, children, includedGuests);
        }

        public BigDecimal nightly(RoomType type) {
            return type.getPricePerNight().add(type.getChildSurchargePerNight()
                    .multiply(BigDecimal.valueOf(extraChildren(type.getCapacity()))));
        }
    }

    public static final class RoomLine {
        private final int typeId;
        private final String name;
        private final BigDecimal baseNightly;
        private final BigDecimal childSurcharge;
        private final int includedGuests;
        private final List<RoomParty> parties;

        public RoomLine(RoomType type, List<RoomParty> parties) {
            this.typeId = type.getId();
            this.name = type.getName();
            this.baseNightly = type.getPricePerNight();
            this.childSurcharge = type.getChildSurchargePerNight();
            this.includedGuests = type.getCapacity();
            this.parties = List.copyOf(parties);
        }

        private RoomLine(RoomLine source, List<RoomParty> parties) {
            this.typeId = source.typeId;
            this.name = source.name;
            this.baseNightly = source.baseNightly;
            this.childSurcharge = source.childSurcharge;
            this.includedGuests = source.includedGuests;
            this.parties = List.copyOf(parties);
        }

        public RoomLine withoutRoom(int index) {
            List<RoomParty> remaining = new java.util.ArrayList<>(parties);
            remaining.remove(index);
            return new RoomLine(this, remaining);
        }

        public int getTypeId() { return typeId; }
        public String getName() { return name; }
        public int getQuantity() { return parties.size(); }
        public List<RoomParty> getParties() { return parties; }
        public int getAdults() { return parties.stream().mapToInt(party -> party.adults).sum(); }
        public int getChildren() { return parties.stream().mapToInt(party -> party.children).sum(); }
        public int getInfants() { return parties.stream().mapToInt(RoomParty::getInfants).sum(); }
        public int extraChildren(RoomParty party) { return party.extraChildren(includedGuests); }
        public BigDecimal surcharge(RoomParty party) {
            return childSurcharge.multiply(BigDecimal.valueOf(extraChildren(party)));
        }
        public BigDecimal nightly(RoomParty party) { return baseNightly.add(surcharge(party)); }
        public BigDecimal getNightlyTotal() {
            return parties.stream().map(this::nightly).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }
}
