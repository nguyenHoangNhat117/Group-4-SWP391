package util;

import java.util.Locale;

/** Vietnamese labels for business codes displayed in views and emails. */
public final class DisplayLabels {
    private DisplayLabels() {
    }

    public static String text(Object value) {
        if (value == null) {
            return "";
        }
        String original = value.toString();
        String code = original.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        switch (code) {
            case "customer":
                return "Khách hàng";
            case "staff":
                return "Nhân viên khách sạn";
            case "manager":
                return "Quản lý khách sạn";
            case "admin":
                return "Quản trị viên";
            case "active":
                return "Đang hoạt động";
            case "locked":
                return "Đã khóa";
            case "inactive":
                return "Ngừng hoạt động";
            case "pending":
                return "Chờ xử lý";
            case "processing":
                return "Đang xử lý";
            case "paid":
                return "Đã thanh toán";
            case "unpaid":
                return "Chưa thanh toán";
            case "completed":
                return "Đã hoàn tất";
            case "cancelled":
            case "canceled":
                return "Đã hủy";
            case "confirmed":
                return "Đã xác nhận";
            case "checked_in":
            case "checked in":
                return "Đang lưu trú";
            case "checked_out":
            case "checked out":
                return "Đã trả phòng";
            case "partially_paid":
            case "partially paid":
            case "partial":
                return "Đã thanh toán một phần";
            case "partially_refunded":
                return "Đã hoàn tiền một phần";
            case "partially refunded":
                return "Hoàn tiền một phần";
            case "refunded":
                return "Đã hoàn tiền";
            case "refund":
                return "Hoàn tiền";
            case "withdrawal":
                return "Rút tiền";
            case "rejected":
                return "Đã từ chối";
            case "failed":
                return "Thất bại";
            case "occupied":
                return "Đang có khách";
            case "booked":
                return "Đã đặt";
            case "cleaning":
                return "Đang dọn phòng";
            case "dirty":
                return "Chờ dọn phòng";
            case "no_show":
            case "no show":
                return "Khách không đến";
            case "success":
            case "successful":
                return "Thành công";
            case "credit_card":
            case "credit card":
                return "Thẻ tín dụng";
            case "bank_transfer":
            case "bank transfer":
                return "Chuyển khoản";
            case "online":
                return "Trực tuyến";
            case "offline":
                return "Tại quầy";
            case "cash":
                return "Tiền mặt";
            case "approved":
                return "Đã duyệt";
            case "available":
                return "Sẵn sàng";
            case "maintenance":
                return "Bảo trì";
            case "out_of_service":
            case "out of service":
                return "Ngừng phục vụ";
            case "deposit":
                return "Tiền cọc";
            case "topup":
                return "Nạp tiền";
            case "payment":
                return "Thanh toán";
            case "e_wallet":
                return "Ví điện tử";
            case "charge":
                return "Phát sinh";
            default:
                return original;
        }
    }
}
