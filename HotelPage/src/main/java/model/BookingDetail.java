package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class BookingDetail {

    private int id;
    private int bookingId;
    private Integer roomNumber;
    private String stayLabel;

    public String getStayLabel() { return stayLabel; }
    public void setStayLabel(String value) { stayLabel = value; }
    private String roomTypeName;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private java.time.LocalDate originalCheckOutDate;
    private BigDecimal extensionTotal = BigDecimal.ZERO;
    public java.time.LocalDate getOriginalCheckOutDate() { return originalCheckOutDate; }
    public void setOriginalCheckOutDate(java.time.LocalDate date) { originalCheckOutDate = date; }
    public BigDecimal getExtensionTotal() { return extensionTotal; }
    public void setExtensionTotal(BigDecimal amount) { extensionTotal = amount; }
    private BigDecimal pricePerNight;
    private int guestCount;
    private Integer bookedAdults;
    private Integer bookedChildren;
    private Integer bookedInfants;
    private String specialRequest;
    private List<EquipmentRental> equipmentRentals = List.of();

    public BookingDetail() {
    }

    public BookingDetail(int id, int bookingId, int roomNumber,
            LocalDate checkInDate, LocalDate checkOutDate,
            BigDecimal pricePerNight, int guestCount,
            String specialRequest) {

        this.id = id;
        this.bookingId = bookingId;
        this.roomNumber = roomNumber;
        this.checkInDate = checkInDate;
        this.checkOutDate = checkOutDate;
        this.pricePerNight = pricePerNight;
        this.guestCount = guestCount;
        this.specialRequest = specialRequest;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getBookingId() {
        return bookingId;
    }

    public void setBookingId(int bookingId) {
        this.bookingId = bookingId;
    }

    public Integer getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(Integer roomNumber) {
        this.roomNumber = roomNumber;
    }

    public String getRoomTypeName() {
        return roomTypeName;
    }

    public void setRoomTypeName(String roomTypeName) {
        this.roomTypeName = roomTypeName;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(LocalDate checkInDate) {
        this.checkInDate = checkInDate;
    }

    public LocalDate getCheckOutDate() {
        return checkOutDate;
    }

    public void setCheckOutDate(LocalDate checkOutDate) {
        this.checkOutDate = checkOutDate;
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public void setPricePerNight(BigDecimal pricePerNight) {
        this.pricePerNight = pricePerNight;
    }

    public int getGuestCount() {
        return guestCount;
    }

    public void setGuestCount(int guestCount) {
        this.guestCount = guestCount;
    }

    public Integer getBookedAdults() { return bookedAdults; }
    public void setBookedAdults(Integer value) { bookedAdults = value; }
    public Integer getBookedChildren() { return bookedChildren; }
    public void setBookedChildren(Integer value) { bookedChildren = value; }
    public Integer getBookedInfants() { return bookedInfants; }
    public void setBookedInfants(Integer value) { bookedInfants = value; }

    public String getSpecialRequest() {
        return specialRequest;
    }

    public void setSpecialRequest(String specialRequest) {
        this.specialRequest = specialRequest;
    }

    public List<EquipmentRental> getEquipmentRentals() { return equipmentRentals; }

    public void setEquipmentRentals(List<EquipmentRental> rentals) {
        equipmentRentals = List.copyOf(rentals);
    }
}
