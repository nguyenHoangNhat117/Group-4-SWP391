package model;

public enum VoucherCampaign {
    GENERAL("Thông thường"),
    SPRING("Mùa xuân"),
    SUMMER("Mùa hè"),
    AUTUMN("Mùa thu"),
    WINTER("Mùa đông"),
    IMPORTANT_DATE("Ngày quan trọng"),
    HOLIDAY("Dịp lễ");

    private final String label;

    VoucherCampaign(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
