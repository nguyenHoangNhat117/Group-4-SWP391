package dao;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import util.HotelStayHours;
import util.LateCheckoutPolicy;

/** Chạy độc lập với SQL Server. Thử cả cấu hình giờ trả phòng khác mặc định. */
public final class RoomStayPolicyCheck {
    private static void fee(LocalTime time, int expected) {
        int actual = LateCheckoutPolicy.fee(BigDecimal.valueOf(1200000), time).intValueExact();
        if (actual != expected) throw new AssertionError(time + " " + actual);
    }

    private static void reject(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Phải từ chối thao tác");
        } catch (IllegalArgumentException expected) {
            // Đúng điều kiện từ chối.
        }
    }

    public static void main(String[] args) {
        LocalTime free = HotelStayHours.CHECK_OUT.plusMinutes(15);
        fee(HotelStayHours.CHECK_OUT.minusSeconds(1), 0);
        fee(free, 0);
        fee(free.plusSeconds(1), 600000);
        fee(LocalTime.of(18,0), 600000);
        fee(LocalTime.of(18,0,1), 1200000);

        OnlineStayArrivals arrivals = new OnlineStayArrivals(List.of(
                new OnlineStayArrivals.Room(1, 301, 3, 3, 3, null, null, 3, 0, 0, 3)), 3);
        reject(() -> arrivals.changes(Map.of("arrived-1",new String[]{"2"})));
        reject(() -> arrivals.changes(Map.of("arrived-1",new String[]{"4"},"correctionReason",new String[]{"Sai số"})));
        OnlineStayArrivals.Update change = arrivals.changes(Map.of("arrived-1",new String[]{"2"},
                "correctionReason",new String[]{"Nhập nhầm"}));
        if (arrivals.totalAfter(change.counts)!=2 || !change.audit.contains("301") || !change.audit.contains("Nhập nhầm"))
            throw new AssertionError("Thiếu thông tin đối chiếu");
        System.out.println("PASS " + HotelStayHours.CHECK_OUT + " · 5 mốc phí, 3 ca sửa số khách");
    }
}
