package model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Discount {
    public BigDecimal getApplicableSaleOff() {
        return saleOff == null ? BigDecimal.ZERO
                : programName == null ? saleOff.min(util.VoucherPolicy.MAX_RATE) : saleOff;
    }

    private String programName;
    private String applicableRoomNames;
    public String getApplicableRoomNames() { return applicableRoomNames; }
    public void setApplicableRoomNames(String names) { applicableRoomNames = names; }
    private Integer perCustomerLimit;
    private VoucherCampaign campaign = VoucherCampaign.GENERAL;
    private long usedQuantity;
    private long reservedQuantity;

    public String getProgramName() { return programName; }
    public void setProgramName(String programName) { this.programName = programName; }
    public Integer getPerCustomerLimit() { return perCustomerLimit; }
    public void setPerCustomerLimit(Integer perCustomerLimit) { this.perCustomerLimit = perCustomerLimit; }
    public VoucherCampaign getCampaign() { return campaign; }
    public void setCampaign(VoucherCampaign campaign) { this.campaign = campaign; }
    public long getUsedQuantity() { return usedQuantity; }
    public void setUsedQuantity(long usedQuantity) { this.usedQuantity = usedQuantity; }
    public long getReservedQuantity() { return reservedQuantity; }
    public void setReservedQuantity(long reservedQuantity) { this.reservedQuantity = reservedQuantity; }
    public long getTotalQuantity() { return quantity + usedQuantity; }

    private int id;
    private String code;
    private int quantity;
    private BigDecimal saleOff;

    private LocalDate startDate;
    private LocalDate endDate;

    private BigDecimal minimumAmount;
    private BigDecimal maximumDiscount;

    private boolean active;
    private boolean archived;

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public Discount() {
    }

    /*
     * Giữ constructor cũ để những file cũ chưa sửa
     * vẫn có thể compile.
     */
    public Discount(
            int id,
            String code,
            int quantity,
            BigDecimal saleOff) {

        this.id = id;
        this.code = code;
        this.quantity = quantity;
        this.saleOff = saleOff;
    }

    public Discount(
            int id,
            String code,
            int quantity,
            BigDecimal saleOff,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal minimumAmount,
            BigDecimal maximumDiscount,
            boolean active) {

        this.id = id;
        this.code = code;
        this.quantity = quantity;
        this.saleOff = saleOff;
        this.startDate = startDate;
        this.endDate = endDate;
        this.minimumAmount = minimumAmount;
        this.maximumDiscount = maximumDiscount;
        this.active = active;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getSaleOff() {
        return saleOff;
    }

    public void setSaleOff(BigDecimal saleOff) {
        this.saleOff = saleOff;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public BigDecimal getMinimumAmount() {
        return minimumAmount;
    }

    public void setMinimumAmount(BigDecimal minimumAmount) {
        this.minimumAmount = minimumAmount;
    }

    public BigDecimal getMaximumDiscount() {
        return maximumDiscount;
    }

    public void setMaximumDiscount(
            BigDecimal maximumDiscount) {

        this.maximumDiscount = maximumDiscount;
    }

    public boolean isActive() {
        return active;
    }

    public boolean getActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
