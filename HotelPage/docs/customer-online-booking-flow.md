# Luồng nghiệp vụ đặt phòng online của khách hàng

**Phạm vi:** Từ tìm phòng đến tra cứu đơn trong lịch sử đặt phòng. Luồng được ghi theo mã nguồn HotelPage hiện tại.

```mermaid
flowchart TD
    A["Tìm phòng theo ngày và nhóm khách"] --> B["Xem kết quả theo hạng phòng"]
    B --> C["Xem chi tiết hạng phòng"]
    B --> D["Thêm phòng vào giỏ"]
    C --> D
    D --> E["Kiểm tra giỏ và đăng nhập nếu cần"]
    E --> F["Xác nhận liên hệ, giá và mức thanh toán"]
    F --> G["Tạo đơn chờ xử lý và giữ phòng 15 phút"]
    G --> H{"Số dư ví đủ số tiền cần thu?"}
    H -->|Có| I["Trừ tiền ví và xác nhận đơn"]
    H -->|Thiếu| J["Tạo QR payOS để nạp phần thiếu"]
    J -->|Đối soát thành công trong thời hạn| I
    J -->|Đơn hết hạn| K["Hủy đơn và giải phóng phòng"]
    I --> L["Xem lịch sử đặt phòng"]
    K --> L
```

## 1. Tìm phòng

- Khách chọn ngày nhận và trả phòng, số khách từ 12 tuổi, trẻ em 2–11 tuổi và bé dưới 2 tuổi. Số khách nhập ở bước này dùng để tìm hạng phù hợp cho **một phòng**.
- Ngày nhận phòng từ hôm nay trở đi, ngày trả sau ngày nhận và trong vòng 365 ngày tính từ hôm nay. Mỗi phòng cần ít nhất một khách từ 12 tuổi. Hệ thống xét sức chứa cho khách từ 2 tuổi và giới hạn riêng cho bé dưới 2 tuổi theo hạng phòng.
- Hệ thống lưu tiêu chí vào phiên, kiểm tra tồn phòng trong khoảng lưu trú và hiển thị số phòng còn trống, sức chứa, giá theo đêm và phụ thu trẻ em nếu có. Khách có thể sắp xếp theo giá. Nếu hết phòng phù hợp, khách sửa ngày hoặc số khách và tìm lại.
- Xử lý tại `POST /room?action=search`, sau đó hiển thị kết quả tại `GET /room`. [RoomServlet.java](../src/main/java/controller/RoomServlet.java) · [OnlineStayDates.java](../src/main/java/util/OnlineStayDates.java)

## 2. Xem chi tiết hạng phòng

- Khách bấm tên, ảnh hoặc **Xem chi tiết phòng**. Hộp thoại hiển thị thông tin hạng phòng, hình ảnh, sức chứa, trang thiết bị và đánh giá đã duyệt. Khách có thể chọn thiết bị thuê nếu cần, sau đó đóng hộp thoại và bấm **Thêm vào giỏ** trên thẻ hạng phòng trong danh sách kết quả.
- Hệ thống tải hạng đang hoạt động qua `GET /details?action=preview&roomTypeId=…`. Nếu hạng không còn khả dụng để xem, yêu cầu trả về 404. [DetailsServlet.java](../src/main/java/controller/DetailsServlet.java) · [room.jsp](../src/main/webapp/WEB-INF/room/room.jsp)

## 3. Thêm phòng vào giỏ

- Mỗi lần bấm **Thêm vào giỏ**, hệ thống thêm một phòng của hạng đã chọn cùng nhóm khách hiện tại. Khách có thể tìm lại với nhóm khách khác để thêm phòng cho nhóm đó, miễn là dùng cùng ngày lưu trú. Giỏ hỗ trợ nhiều phòng cùng hạng, nhiều hạng, xóa từng phòng và xóa cả giỏ.
- Hệ thống kiểm tra phiên bản giỏ, tiêu chí đang dùng, sức chứa và số phòng còn trống của toàn bộ giỏ khi thêm phòng hoặc khi tiếp tục xác nhận. Nếu giỏ đã đổi ở tab khác, tồn phòng giảm hoặc giá/tồn thiết bị đã thay đổi, hệ thống yêu cầu khách kiểm tra lại lựa chọn. Khi khách tìm với ngày khác và giỏ đang có phòng, hệ thống hỏi xác nhận. Nếu đồng ý, giỏ được xóa và kết quả cho ngày mới được tải ngay.
- Giỏ được lưu trong phiên dưới dạng `OnlineBookingDraft`. Việc giữ phòng bắt đầu sau khi tạo đơn ở bước 4. Khách có thể tìm, xem và lập giỏ trước khi đăng nhập. Khi vào trang xác nhận, hệ thống yêu cầu tài khoản khách hàng và mở lại bản nháp sau khi đăng nhập.
- Các thao tác dùng `POST /room?action=cart` với `operation=add`, `remove`, `clear` hoặc `checkout`. [RoomServlet.java](../src/main/java/controller/RoomServlet.java) · [OnlineBookingDraft.java](../src/main/java/model/OnlineBookingDraft.java) · [AuthenticationFilter.java](../src/main/java/filter/AuthenticationFilter.java)

## 4. Xác nhận thông tin và tạo đơn

- Khách kiểm tra ngày ở, hạng phòng và nhóm khách từng phòng. Họ tên, số điện thoại và email được điền sẵn theo hồ sơ và có thể sửa cho đơn này. Khách có thể điều chỉnh thiết bị thuê, chọn voucher đủ điều kiện và đồng ý chính sách đặt phòng.
- Tổng phải trả gồm tiền phòng theo số đêm, phụ thu suất trẻ em và phí thuê thiết bị, sau khi trừ số tiền giảm từ voucher. Khách chọn **cọc 50%** hoặc **thanh toán 100%**. Tiền cọc tính trên tổng sau giảm và làm tròn đến đồng.
- Khi khách bấm xác nhận, hệ thống kiểm tra lại giá, sức chứa, tồn phòng, thiết bị và voucher. Nếu dữ liệu thay đổi, hệ thống báo mục cần sửa để khách xác nhận lại. Nếu hợp lệ, hệ thống lưu đơn `pending`, chi tiết từng phòng và khoản thanh toán chờ xử lý trong cùng một giao dịch. Khóa bản nháp giúp gửi lại yêu cầu mà không tạo thêm đơn.
- Mỗi tài khoản được giữ tối đa **một đơn chờ thanh toán còn hiệu lực**. Nếu đã có đơn chờ, màn hình hiển thị mã đơn và liên kết để tiếp tục thanh toán hoặc hủy đơn đó. Hệ thống giữ số phòng tạm trong **15 phút**, xóa giỏ sau khi tạo đơn và chuyển sang thanh toán qua ví. Truy cập qua `GET/POST /booking-confirmation`. [BookingConfirmationServlet.java](../src/main/java/controller/BookingConfirmationServlet.java) · [BookingDAO.java](../src/main/java/dao/BookingDAO.java) · [OnlineStayPolicy.java](../src/main/java/util/OnlineStayPolicy.java)

## 5. Thanh toán bằng QR payOS

1. Hệ thống tính số tiền cần thu theo lựa chọn cọc hoặc trả đủ và đối chiếu số dư ví. Nếu ví đủ tiền, hệ thống trừ trực tiếp và xác nhận đơn.
2. Nếu ví thiếu, hệ thống tạo yêu cầu nạp qua VietQR/payOS với số tiền bằng phần thiếu, tối thiểu **2.000 đồng**. QR của lần thanh toán đầu hết hạn cùng lượt giữ phòng. Khách quét QR bằng ứng dụng ngân hàng hoặc mở trang thanh toán payOS.
3. Máy chủ đối soát kết quả với payOS qua webhook hoặc khi màn hình kiểm tra trạng thái. Sau khi xác minh tiền nạp, hệ thống cộng vào ví và tự trừ khoản phải thu nếu đơn vẫn đủ điều kiện thanh toán. Giao dịch chuyển sang `paid`, đơn chuyển sang `confirmed`. Hạn giữ phòng được tính theo thời điểm tạo đơn nên giao dịch có thể xác nhận sau 00:00 nếu vẫn trong hạn. Với đơn cọc, chi tiết đơn tiếp tục hiển thị số tiền còn lại.
4. Khi hết thời gian giữ mà đơn vẫn chờ thanh toán, hệ thống giải phóng phòng và ghi nhận đơn đã hủy trong lịch sử. Nếu khoản nạp được xác minh sau khi đơn hết hạn hoặc bị hủy, tiền được ghi vào ví của khách và đơn giữ nguyên trạng thái. Khi QR chưa tạo được và phiên thanh toán còn hiệu lực, màn hình có nút kiểm tra hoặc thử tạo lại.

Màn hình thanh toán dùng `/wallet/booking-payment`. [WalletBookingPaymentServlet.java](../src/main/java/controller/WalletBookingPaymentServlet.java) · [WalletBookingPaymentDAO.java](../src/main/java/dao/WalletBookingPaymentDAO.java) · [PayOSWebhookServlet.java](../src/main/java/controller/PayOSWebhookServlet.java)

## 6. Xem lịch sử đặt phòng

- Khách bấm **Xem lịch sử đặt phòng** trên màn hình kết quả hoặc mở lịch sử từ menu tài khoản. Hệ thống lấy mã khách hàng từ phiên đăng nhập để chỉ hiển thị đơn của tài khoản đó. Liên kết sau thanh toán mở trang có đơn vừa trả.
- Khách xem mã đơn, ngày ở, hạng và số lượng phòng, nhóm khách, thiết bị thuê, trạng thái đơn, tổng tiền, số đã thanh toán và số còn lại. Nếu phòng mới được gán tạm, lịch sử hiển thị phòng sẽ được xếp khi nhận phòng.
- Đơn chờ thanh toán hiển thị số tiền cần trả ngay, phần trả tại quầy nếu có và hạn giữ phòng theo giờ Việt Nam. Đơn hết hạn vẫn có trong lịch sử với trạng thái **Đã hủy** và nhãn thanh toán **Hết hạn thanh toán**.
- Hủy ít nhất 7 ngày trước ngày nhận phòng được hoàn toàn bộ số đã trả vào ví. Hủy muộn hoặc không nhận phòng trước 12:00 trưa hôm sau, hệ thống giữ mức cọc và hoàn phần đã trả vượt cọc vào ví. Khi hủy đơn nhiều phòng, màn hình xác nhận nêu rõ toàn bộ phòng trong đơn sẽ bị hủy và hiển thị số tiền dự kiến hoàn. Giao dịch tra cứu tại `/history?view=payments` và lịch sử đơn tại `/history?view=bookings`. [HistoryServlet.java](../src/main/java/controller/HistoryServlet.java) · [customer-booking-details.jspf](../src/main/webapp/WEB-INF/history/customer-booking-details.jspf)
