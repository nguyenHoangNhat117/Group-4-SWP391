package util;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Ready-to-edit manual messages; automatic business events are managed elsewhere. */
public final class StaffNotificationTemplates {
    private StaffNotificationTemplates() { }
    private static final List<Preset> PRESETS = Collections.unmodifiableList(Arrays.asList(
            new Preset("general", "Tự soạn nội dung", "", ""),
            new Preset("maintenance", "Bảo trì khu vực / thiết bị", "Thông báo bảo trì tại khách sạn",
                    "Khách sạn đang bảo trì một số khu vực và thiết bị để nâng cao chất lượng phục vụ. Một số tiện ích có thể tạm gián đoạn. Vui lòng liên hệ lễ tân nếu bạn cần hỗ trợ. Chúng tôi xin lỗi vì sự bất tiện này."),
            new Preset("utility", "Gián đoạn điện / nước", "Thông báo gián đoạn điện hoặc nước",
                    "Do sự cố ngoài dự kiến, dịch vụ điện hoặc nước tại một số khu vực có thể bị gián đoạn. Khách sạn đang phối hợp xử lý và sẽ cập nhật khi có thông tin mới. Vui lòng liên hệ lễ tân để được hỗ trợ."),
            new Preset("service", "Thay đổi giờ phục vụ / tiện ích", "Cập nhật dịch vụ tại khách sạn",
                    "Khách sạn có điều chỉnh về thời gian hoặc phạm vi phục vụ của một số tiện ích. Vui lòng xem thông tin cập nhật hoặc liên hệ lễ tân trước khi sử dụng dịch vụ. Cảm ơn bạn đã thông cảm."),
            new Preset("weather", "Thời tiết / tình huống bất khả kháng", "Lưu ý về thời tiết và lịch trình",
                    "Do điều kiện thời tiết hoặc tình huống ngoài dự kiến, một số hoạt động và dịch vụ có thể thay đổi. Bạn vui lòng theo dõi hướng dẫn của khách sạn và liên hệ lễ tân nếu cần điều chỉnh lịch trình."),
            new Preset("promotion", "Ưu đãi / thông báo chung", "Ưu đãi dành cho khách hàng Luxe Escape",
                    "Luxe Escape gửi đến bạn thông tin ưu đãi và dịch vụ mới tại khách sạn. Vui lòng liên hệ lễ tân để biết chi tiết chương trình, thời gian áp dụng và điều kiện sử dụng.")));

    public static List<Preset> all() { return PRESETS; }
    public static boolean validCategory(String category) {
        return PRESETS.stream().anyMatch(preset -> preset.id.equals(category));
    }
    public static final class Preset {
        private final String id, label, title, body;
        private Preset(String id, String label, String title, String body) {
            this.id = id; this.label = label; this.title = title; this.body = body;
        }
        public String getId() { return id; }
        public String getLabel() { return label; }
        public String getTitle() { return title; }
        public String getBody() { return body; }
    }
}
