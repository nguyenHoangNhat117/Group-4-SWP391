package util;

import java.math.BigDecimal;
import java.util.Map;
import model.RoomType;

public final class RoomTypeValidator {

    private static final int MAX_VND = 100_000_000;

    private RoomTypeValidator() {
    }

    public static RoomType validate(int id, Map<String, String> values) {
        String name = values.get("name").replaceAll("(?U)\\s+", " ").strip();
        String description = values.get("description").replaceAll("(?U)^\\s+|\\s+$", "");
        if (name.isEmpty() || name.length() > 50) {
            throw new IllegalArgumentException("Nhập tên hạng phòng từ 1 đến 50 ký tự.");
        }
        if (description.isEmpty() || description.length() > 250) {
            throw new IllegalArgumentException("Nhập mô tả từ 1 đến 250 ký tự.");
        }

        int price = integer(values, "pricePerNight", "Giá mỗi đêm (VND)", 1_000, MAX_VND);
        int beds = integer(values, "beds", "Số giường", 1, 10);
        int standard = integer(values, "capacity", "Số khách tiêu chuẩn", 1, 10);
        int additionalChildren = integer(values, "maxChildren", "Số trẻ em bổ sung (2–11 tuổi)", 0, 5);
        int infants = integer(values, "maxInfants", "Số bé dưới 2 tuổi tối đa", 0, 4);
        int surcharge = integer(values, "childSurchargePerNight", "Phụ thu trẻ em bổ sung (VND)", 0, MAX_VND);
        if (additionalChildren == 0 && surcharge != 0) {
            throw new IllegalArgumentException("Phụ thu trẻ em bổ sung phải bằng 0 khi số suất bổ sung bằng 0.");
        }

        RoomType type = new RoomType(id, name, description, BigDecimal.valueOf(price), beds, standard);
        type.setMaxChildren(additionalChildren);
        type.setMaxInfants(infants);
        type.setMaxTotalGuests(standard + additionalChildren);
        type.setChildSurchargePerNight(BigDecimal.valueOf(surcharge));
        return type;
    }

    private static int integer(Map<String, String> values, String field, String label, int min, int max) {
        String input = values.getOrDefault(field, "").strip();
        if (min == 0 && input.isEmpty()) {
            return 0;
        }
        try {
            int value = new BigDecimal(input).intValueExact();
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException | ArithmeticException ignored) {
            // Report the same field-specific range for malformed and out-of-range values.
        }
        throw new IllegalArgumentException(label + " phải là số nguyên từ " + min + " đến " + max + ".");
    }
}
