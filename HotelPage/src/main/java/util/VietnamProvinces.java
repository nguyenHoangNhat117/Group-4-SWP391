package util;

import java.util.List;

public final class VietnamProvinces {
    private VietnamProvinces() {}

    // Vietnam's provincial-level administrative units (Decision 19/2025/QĐ-TTg).
    public static final List<String> NAMES = List.of(
            "An Giang", "Bắc Ninh", "Cà Mau", "Cần Thơ", "Cao Bằng", "Đà Nẵng",
            "Đắk Lắk", "Điện Biên", "Đồng Nai", "Đồng Tháp", "Gia Lai", "Hà Nội",
            "Hà Tĩnh", "Hải Phòng", "Hồ Chí Minh", "Huế", "Hưng Yên", "Khánh Hòa",
            "Lai Châu", "Lạng Sơn", "Lào Cai", "Lâm Đồng", "Nghệ An", "Ninh Bình",
            "Phú Thọ", "Quảng Ngãi", "Quảng Ninh", "Quảng Trị", "Sơn La", "Tây Ninh",
            "Thái Nguyên", "Thanh Hóa", "Tuyên Quang", "Vĩnh Long");

    public static boolean isValid(String city) {
        return city != null && (city.isEmpty() || NAMES.contains(city));
    }
}
