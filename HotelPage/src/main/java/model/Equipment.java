package model;

import java.math.BigDecimal;

public final class Equipment {
    private final int id;
    private final int categoryId;
    private final int brandId;
    private final String category;
    private final String brand;
    private final String name;
    private final String description;
    private final int stock;
    private final BigDecimal dailyPrice;
    private final boolean active;
    private final int photoSlot;
    private final boolean uploadedPhoto;

    public Equipment(int id, int categoryId, int brandId, String category, String brand,
            String name, String description, int stock, BigDecimal dailyPrice, boolean active) {
        this(id, categoryId, brandId, category, brand, name, description, stock, dailyPrice, active, -1, false);
    }

    public Equipment(int id, int categoryId, int brandId, String category, String brand,
            String name, String description, int stock, BigDecimal dailyPrice, boolean active,
            int photoSlot, boolean uploadedPhoto) {
        this.id = id;
        this.categoryId = categoryId;
        this.brandId = brandId;
        this.category = category;
        this.brand = brand;
        this.name = name;
        this.description = description;
        this.stock = stock;
        this.dailyPrice = dailyPrice;
        this.active = active;
        this.photoSlot = photoSlot;
        this.uploadedPhoto = uploadedPhoto;
    }

    public int getId() { return id; }
    public int getCategoryId() { return categoryId; }
    public int getBrandId() { return brandId; }
    public String getCategory() { return category; }
    public String getBrand() { return brand; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getStock() { return stock; }
    public BigDecimal getDailyPrice() { return dailyPrice; }
    public boolean isActive() { return active; }
    public int getPhotoSlot() { return photoSlot; }
    public boolean isUploadedPhoto() { return uploadedPhoto; }
}
