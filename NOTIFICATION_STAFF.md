# Thông báo thủ công cho staff

Mã nguồn được cập nhật tại `D:\QuanLyKhachSan\Group-4-SWP391`, đối chiếu với `D:\QuanLyKhachSan.zip` ngày 08/12/2026. Schema tham chiếu là `C:\Users\ADMIN\Downloads\HotelDB_8.12 (1).sql`. Bản SQL này đã có Notification, NotificationRecipient và NotificationEventState; phần staff không cần tạo thêm bảng hoặc chạy migration.

## Cách sử dụng

Đăng nhập bằng tài khoản có role `staff`, chọn **Thông báo** trên thanh điều hướng hoặc mở `/hotel/staff/notifications` theo context hiện tại của ứng dụng.

1. Chọn **Soạn thông báo**. Chọn mẫu bảo trì, gián đoạn điện/nước, thay đổi dịch vụ, thời tiết hoặc ưu đãi và bấm **Dùng mẫu**. Có thể sửa toàn bộ tiêu đề và nội dung, hoặc chọn **Tự soạn nội dung**.
2. Chọn một hoặc nhiều Customer, hoặc tất cả Customer có tài khoản đang hoạt động. Danh sách người nhận được chốt khi lưu bản nháp và hiển thị ở màn xem trước; tài khoản tạo sau đó không tự nhận thông báo cũ.
3. **Lưu bản nháp và xem trước** chưa gửi tới khách. Có thể chỉnh sửa hoặc xóa bản nháp. Xem lại nội dung, người nhận rồi bấm **Gửi thông báo**.
4. Customer nhận thông báo trong hộp thư và chuông đang có. Mở thông báo tự đánh dấu đã đọc. Staff xem số đã đọc và danh sách người nhận tại trang chi tiết.
5. Thông báo đã gửi giữ nguyên nội dung. **Thu hồi** ẩn khỏi hộp thư Customer và giữ lại thông báo, danh sách người nhận và lịch sử đọc.

Gửi, xóa bản nháp và thu hồi đều mở popup xác nhận giữa màn hình. Chọn **Hủy** hoặc nhấn **Esc** để đóng; thao tác chỉ được thực hiện sau khi xác nhận trong popup.

Tiêu đề tối đa 200 ký tự, nội dung tối đa 2.000 ký tự. Nội dung là văn bản thuần; HTML và script không được thực thi. Nếu người nhận không còn là Customer đang hoạt động trước lúc gửi, hệ thống từ chối phát hành để staff sửa lại danh sách.

## Phân quyền và phạm vi

Chỉ staff đang hoạt động được vào chức năng này. Mỗi staff chỉ xem và quản lý thông báo thủ công do chính mình tạo. Customer, admin và các vai trò khác không được dùng màn staff; thông báo tự động không được đưa vào danh sách hoặc chỉnh sửa qua chức năng này.

Mọi thao tác ghi đều dùng POST và CSRF. Gửi lại biểu mẫu tạo không nhân đôi thông báo; chỉnh sửa từ trang đã cũ bị từ chối. Việc lưu nội dung/người nhận và phát hành được kiểm tra trong transaction. Trạng thái đọc của từng Customer vẫn tách biệt.

## Các file liên quan

- `controller/StaffNotificationServlet.java`: controller riêng cho `/staff/notifications`.
- `dao/NotificationDAO.java`: bổ sung các phương thức staff ở dưới phần truy vấn Customer đang có, không tạo DAO trùng.
- `model/StaffNotification.java` và `NotificationCustomer.java`: trạng thái quản lý, người nhận và báo cáo đọc; nội dung dùng lại model Notification.
- `util/StaffNotificationTemplates.java`: nội dung các mẫu nhanh có thể chỉnh sửa trong biểu mẫu.
- `WEB-INF/staff-notification`: danh sách, form và chi tiết riêng.
- `assets/css/staff-notification.css`, `assets/js/staff-notification.js`: giao diện và thao tác chọn mẫu/người nhận.
- `assets/css/management.css`, `assets/js/management.js`: dùng lại popup xác nhận chung; màu popup được chỉnh riêng trong CSS staff.
- `AuthenticationFilter.java` và `header.jsp`: thêm quyền staff và lối vào chức năng.

Các đường dẫn Java tính từ `HotelPage/src/main/java`, giao diện tính từ `HotelPage/src/main/webapp`. Không sửa DBContext, các luồng tự động hoặc các thay đổi ví đang có trên máy.

## Kiểm thử

Build: `mvn -f HotelPage/pom.xml package` hoặc Build trong NetBeans.

Kiểm tra tích hợp SQL Server độc lập:

```text
cd HotelPage
mvn test-compile
java -cp "target/test-classes;target/classes;target/HotelPage-1.0-SNAPSHOT/WEB-INF/lib/*" dao.StaffNotificationIntegrationCheck
```

Class kiểm tra tự tạo database tên StaffNotificationTest kèm UUID, xác minh kết nối tách biệt trước khi tạo fixture và xóa đúng database do mình tạo khi hoàn tất. Tài khoản SQL dùng để kiểm thử cần quyền tạo database. Không chạy fixture trên HotelDB.

Bản triển khai đã đạt 48 kiểm tra SQL/JDBC và 46 kiểm tra HTTP/JSP trên database tạm riêng: quyền staff/người tạo, lưu nháp, cập nhật cũ, gửi trùng, rollback, chọn Customer, phát hành, thu hồi và giữ hành vi Customer tự đánh dấu đã đọc. Kiểm tra trình duyệt ẩn đã xác minh chọn mẫu, sửa nội dung, tìm/chọn khách, tùy chọn tất cả và lưu xem trước trên khung nhìn hiện tại. Không gửi dữ liệu kiểm thử vào HotelDB đang dùng.

Chỉ build và kiểm thử tại môi trường riêng; không tự import bản SQL 8.12, triển khai vào Tomcat đang dùng, commit hoặc push. Sau khi kiểm tra source, build và triển khai lại ứng dụng theo quy trình của nhóm.
