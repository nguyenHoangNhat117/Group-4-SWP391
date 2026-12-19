package model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class RoomType {
    private int Id;                 // Unique identifier for the room type
    private String name;            // Category name (e.g., "Deluxe", "Executive Suite")
    private String description;     // Detailed description of room features
    private BigDecimal pricePerNight; // Base nightly rate for this room type
    private int beds;               // Number of beds in the room
    private int includedAdults;
    public int getIncludedAdults() { return includedAdults > 0 ? includedAdults : capacity; }
    public void setIncludedAdults(int n) { includedAdults = n; }
    private int capacity;           // Maximum guest capacity
    private int maxChildren;
    private int maxInfants;
    private int maxTotalGuests;
    private boolean active = true;
    private int roomCount;
    private int bookingCount;
    private int activeBookingCount;
    private boolean equipmentConfigured;
    private String linkedDiscounts;
    private String picture;         // URL or path to room type image (optional)
    /**
     * Default constructor creates an empty RoomType object.
     */
    public RoomType() {
    }

    /**
     * Creates a RoomType without picture reference.
     *
     * @param Id Unique identifier for the room type
     * @param name Category name (e.g., "Standard", "Family Suite")
     * @param description Detailed features
     * @param pricePerNight Base nightly rate
     * @param beds Number of beds in room
     * @param capacity Maximum number of guests allowed
     */
    public RoomType(int Id, String name, String description,
            BigDecimal pricePerNight, int beds, int capacity) {
        this.Id = Id;
        this.name = name;
        this.description = description;
        this.pricePerNight = pricePerNight;
        this.beds = beds;
        this.capacity = capacity;
    }

    /**
     * Creates a RoomType with all properties including picture reference.
     *
     * @param Id Unique identifier for the room type
     * @param name Category name
     * @param description Detailed features
     * @param pricePerNight Base nightly rate
     * @param beds Number of beds in room
     * @param capacity Maximum number of guests allowed
     * @param picture URL/path to room image
     */
    public RoomType(int Id, String name, String description,
            BigDecimal pricePerNight, int beds, int capacity,
            String picture) {
        this(Id, name, description, pricePerNight, beds, capacity);
        this.picture = picture;
    }

    /**
     * Gets the room type's unique identifier.
     *
     * @return int ID value
     */
    public int getId() {
        return Id;
    }

    /**
     * Gets the category name of the room type.
     *
     * @return String name (e.g., "Premium King")
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the detailed description of the room.
     *
     * @return String containing room features
     */
    public String getDescription() {
        return description;
    }

    /**
     * Gets the base nightly rate for this room type.
     *
     * @return BigDecimal representing price per night
     */
    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    /**
     * Gets the number of beds in the room.
     *
     * @return int bed count
     */
    public int getBeds() {
        return beds;
    }

    /**
     * Gets the maximum guest capacity.
     *
     * @return int maximum occupancy
     */
    public int getCapacity() {
        return capacity;
    }

    public int getMaxChildren() { return maxChildren; }
    public void setMaxChildren(int maxChildren) { this.maxChildren = maxChildren; }
    public int getMaxInfants() { return maxInfants; }
    public void setMaxInfants(int maxInfants) { this.maxInfants = maxInfants; }
    // MaxTotalGuests in SQL limits guests aged 2 and up.
    public int getMaxGuestsIncludingInfants() { return maxTotalGuests + maxInfants; }
    public int getMaxTotalGuests() { return maxTotalGuests; }
    public void setMaxTotalGuests(int maxTotalGuests) { this.maxTotalGuests = maxTotalGuests; }
    public BigDecimal getLaterAdultRate() { return util.OnlineStayPolicy.laterAdultRate(pricePerNight); }
    public BigDecimal getChildSurchargePerNight() {
        return maxChildren == 0 ? BigDecimal.ZERO : util.GuestPricingPolicy.childFee(pricePerNight, 1);
    }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getRoomCount() { return roomCount; }
    public int getBookingCount() { return bookingCount; }
    public boolean isEquipmentConfigured() { return equipmentConfigured; }
    public void setEquipmentConfigured(boolean configured) { this.equipmentConfigured = configured; }
    public int getActiveBookingCount() { return activeBookingCount; }
    public String getLinkedDiscounts() { return linkedDiscounts; }
    public void setLinkedDiscounts(String linkedDiscounts) { this.linkedDiscounts = linkedDiscounts; }

    public void setUsage(int roomCount, int bookingCount, int activeBookingCount) {
        this.roomCount = roomCount;
        this.bookingCount = bookingCount;
        this.activeBookingCount = activeBookingCount;
    }

    /**
     * Gets the room type image reference.
     *
     * @return String URL or path to image, or null if not set
     */
    public String getPicture() {
        return picture;
    }

    public String getDisplayPicture() {
        return displayPicture(name, picture);
    }

    public static String displayPicture(String name, String picture) {
        if ("Standard".equalsIgnoreCase(name)
                && (picture == null || picture.isBlank() || "avatar.jpg".equalsIgnoreCase(picture))) {
            return "roomType/standard-room.jpeg";
        }
        return picture;
    }

    /**
     * Sets the room type's unique identifier.
     *
     * @param Id The ID number to assign
     */
    public void setId(int Id) {
        this.Id = Id;
    }

    /**
     * Sets the category name of the room type.
     *
     * @param name The name to assign 
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Sets the detailed room description.
     *
     * @param description The feature description to set
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * Sets the base nightly rate.
     *
     * @param pricePerNight The price to set
     */
    public void setPricePerNight(BigDecimal pricePerNight) {
        this.pricePerNight = pricePerNight;
    }

    /**
     * Sets the number of beds in the room.
     *
     * @param beds The bed count to set
     */
    public void setBeds(int beds) {
        this.beds = beds;
    }

    /**
     * Sets the maximum guest capacity.
     *
     * @param capacity The occupancy limit to set
     */
    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    /**
     * Sets the room type image reference.
     *
     * @param picture URL or path to image
     */
    public void setPicture(String picture) {
        this.picture = picture;
    }
    
}
