package dao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import util.LateCheckoutPolicy;
import static dao.OfflineOperationsDAO.require;

/** Evidence selection for an exceptional departure; amounts always come from the existing policy. */
final class DepartureFeePolicy {
    private DepartureFeePolicy() {}

    static BigDecimal calculate(BigDecimal rate, LocalDate due, LocalDateTime start, LocalDateTime recovered,
            LocalDateTime now, String basis, LocalDateTime handover, LocalDate policyDay) {
        require(rate!=null&&rate.signum()>=0,"Không tìm thấy giá phòng để tính phụ phí.");
        require(recovered!=null&&RoomDepartureDAO.validTime(recovered,start,now),"Kiểm tra thời điểm thu hồi phòng.");
        require("known".equals(basis),"Chỉ tính phụ phí theo giờ bàn giao đã xác minh. Tải lại trang nếu đang dùng form cũ.");
        require(RoomDepartureDAO.validHandover(handover,recovered,start,now),
                "Giờ bàn giao phải từ lúc nhận phòng đến lúc xác nhận thu hồi phòng.");
        return LateCheckoutPolicy.overdue(rate,due,handover);
    }

    static void checkQuote(BigDecimal calculated,BigDecimal quoted) {
        require(quoted!=null&&quoted.compareTo(calculated)==0,
                "Phụ phí đã thay đổi hoặc chưa được tính. Tải lại và kiểm tra trước khi xác nhận.");
    }
}
