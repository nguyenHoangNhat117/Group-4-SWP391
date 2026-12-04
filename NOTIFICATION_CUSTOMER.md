# Thông báo cho Customer

UC-20 cho phép Customer xem các thông báo được gửi tới tài khoản của mình. Nội dung tự động và nội dung do Manager gửi sau này dùng chung hộp thông báo; trạng thái đọc được lưu riêng cho từng người nhận.

## Cài đặt database

Sau khi import `HotelDB_4.12.sql`, mở file `HotelPage/src/main/resources/db/notification.sql` trong SSMS và chạy trên SQL Server đang chứa HotelDB. Script chọn database HotelDB và chỉ bổ sung ba bảng cùng constraint, index của các bảng mới. Script không tạo lại database, không thay đổi bảng hoặc dữ liệu nghiệp vụ hiện có và không thêm dữ liệu mẫu.

Có thể chạy lại script khi schema đã đúng. Nếu một bảng notification có cấu trúc cột không tương thích, script báo lỗi và rollback thay vì ghi đè dữ liệu. Việc tạo file SQL không tự chạy migration trên database đang sử dụng.

| Bảng | Mục đích |
| --- | --- |
| `Notification` | Tiêu đề, nội dung đã chốt, nguồn tự động hoặc thủ công, đường dẫn nghiệp vụ, trạng thái phát hành và khóa sự kiện chống trùng |
| `NotificationRecipient` | Người nhận theo UserID, thời điểm đọc và thời điểm ẩn của từng người |
| `NotificationEventState` | Mốc quan sát phục vụ đồng bộ thông báo tự động trong module mới, tách khỏi các bảng nghiệp vụ |

Source nhận `automatic` hoặc `manual`; Status nhận `draft`, `published` hoặc `withdrawn`. Hộp thông báo chỉ hiển thị bản published đã tới PublishedAt và chưa bị ẩn đối với tài khoản hiện tại. Tất cả thời điểm trong ba bảng được lưu theo UTC; giao diện hiển thị UTC+7.

## Model và DAO

`model.Notification` chứa nội dung được giao cho một người nhận cùng ReadAt. `dao.NotificationDAO` cung cấp danh sách phân trang, lọc tất cả/chưa đọc/đã đọc, đếm chưa đọc, xem chi tiết, đánh dấu một thông báo và đánh dấu tất cả đã đọc.

Mọi truy vấn và cập nhật đều giới hạn theo UserID lấy từ session đã xác thực. Trạng thái đọc của người khác không bị thay đổi khi một Customer đánh dấu đã đọc. Nội dung draft, đã thu hồi, hẹn phát hành trong tương lai hoặc không gửi tới tài khoản đó không xuất hiện trong hộp thông báo.

DAO có constructor mặc định và constructor nhận DBContext để kiểm tra với database tách biệt; không cần chỉnh DBContext dùng chung. Mở chi tiết tự đánh dấu thông báo đã đọc sau khi xác nhận quyền sở hữu. Thao tác đánh dấu tất cả vẫn dùng POST và cần CSRF ở controller.

## Giao diện và controller

Customer truy cập `/notifications` hoặc chuông cạnh menu tài khoản. Danh sách có 10 thông báo mỗi trang, bộ lọc tất cả, chưa đọc và đã đọc; chuông hiển thị 5 thông báo gần nhất cùng số chưa đọc. Mở một thông báo trong danh sách hoặc chuông sẽ tự đánh dấu đã đọc khi trang chi tiết được tải thành công; số chưa đọc trên chuông được cập nhật ngay trong HTML trả về. Không còn nút đánh dấu từng thông báo. Nút đánh dấu tất cả vẫn gửi POST kèm CSRF; trạng thái đọc chỉ thuộc tài khoản đang đăng nhập.

`NotificationServlet` cung cấp GET danh sách, GET `?id=...` cho chi tiết và GET `?view=summary` cho chuông. Chỉ GET chi tiết của thông báo thuộc tài khoản hiện tại mới tự lưu ReadAt; GET danh sách và summary không đánh dấu đã đọc. Thao tác đánh dấu tất cả dùng POST action `read-all` kèm CSRF. UserID luôn lấy từ session, không nhận UserID do trình duyệt gửi. Đường dẫn liên quan trong nội dung được kiểm tra qua `NotificationLinks`; không chuyển tới URL bên ngoài hoặc trang quản trị.

Hai file dùng chung được bổ sung tối thiểu: `AuthenticationFilter.java` bảo vệ đường `/notifications` bằng cơ chế kiểm tra lại tài khoản đang có; `header.jsp` include thành phần chuông khi role là customer. Các controller, DAO và bảng nghiệp vụ cũ giữ nguyên.

## Thông báo tự động

`NotificationEventListener` chạy bộ đối soát `NotificationEventSynchronizer` mỗi 30 giây. Bộ này chỉ đọc các bảng tài khoản, booking, payment, hoàn tiền và ví hiện có; chỉ ghi vào ba bảng notification mới. Chuông tải lại mỗi 30 giây khi tab đang hiển thị, vì vậy thông báo mới có thể cần khoảng một phút để xuất hiện trên trang đang mở.

Lần đồng bộ thành công đầu tiên tạo mốc quan sát cho dữ liệu đang tồn tại, không gửi lại thông báo từ các đơn và tài khoản cũ. Những lần sau ghi thông báo khi quan sát tài khoản customer mới, booking mới hoặc chuyển trạng thái, payment đã paid/failed, hoàn tiền đã completed, hoàn tiền về ví và kết quả nạp ví. Payment pending hoặc provider chưa xác minh không được diễn giải thành thanh toán thất bại. Tiền cọc không được diễn giải thành thanh toán đủ; hủy đơn không được diễn giải thành đã hoàn tiền.

Khóa sự kiện duy nhất và transaction trên các bảng mới chống ghi lặp khi khởi động lại hoặc có nhiều lần đối soát. Hai bước checked_out và completed dùng chung một sự kiện trả phòng. Khoản hoàn online được quan sát từ WalletTransaction loại refund, bao gồm việc tăng tổng tiền trên bản ghi cũ khi đối soát thanh toán muộn.

Đây là cách đối soát trạng thái để giữ nguyên code nghiệp vụ cũ, không phải nhật ký mọi lần chuyển trạng thái. Nếu một đơn đi qua nhiều trạng thái giữa hai lần quét thì chỉ trạng thái được quan sát mới có thông báo; dữ liệu phát sinh trước lần tạo mốc đầu tiên không được gửi lại. Lỗi nhập biểu mẫu hoặc đăng ký chưa tạo được tài khoản vẫn dùng phản hồi ngay trên màn hình hiện có.

## Cách kiểm tra sau khi cài

1. Chạy riêng `notification.sql` trong HotelDB đã import bản 4.12, sau đó build và triển khai lại WAR theo cách đang dùng của dự án.
2. Đợi lần tạo mốc đầu tiên, rồi đăng ký một Customer mới và đăng nhập để kiểm tra thông báo chào mừng.
3. Tạo yêu cầu đặt phòng, kiểm tra thông báo chờ thanh toán; hoàn tất đối soát tiền cọc để kiểm tra thông báo xác nhận và khoản đã nhận.
4. Mở một thông báo chưa đọc từ danh sách hoặc chuông; kiểm tra chi tiết hiện Đã đọc và badge giảm ngay. Mở lại để kiểm tra không trừ lần nữa; lọc chưa đọc rồi thử đánh dấu tất cả. Đăng nhập Customer khác để kiểm tra trạng thái đọc được tách biệt.
5. Kiểm tra trường hợp hộp thư rỗng, đơn hết hạn/hủy và hoàn tiền. Nếu chưa cài SQL hoặc mất kết nối, khu vực thông báo báo tạm thời không tải được; các trang cũ vẫn dùng bình thường.

Không có thao tác tự chạy migration hoặc tự triển khai vào Tomcat đang sử dụng. Bản thay đổi này được để local để chủ dự án kiểm tra và tự commit/push.

## Kiểm chứng bản thay đổi

Build WAR bằng Maven và Java release 11 đã thành công. Kiểm thử trên database SQL Server tạm riêng đã đạt 72 kiểm tra SQL/JDBC, bao gồm chạy migration hai lần, quyền sở hữu, trạng thái đọc, chống trùng, rollback và các nguồn thông báo tự động. Fragment chuông khai báo pageEncoding UTF-8 để các nhãn tiếng Việt hiển thị đúng.

Hành vi mở chi tiết tự đánh dấu đã đọc đã đạt 52 kiểm tra HTTP/JSP trên database tạm riêng. Các kiểm tra xác nhận ReadAt và badge cập nhật ngay khi mở, mở lại không giảm số lần nữa, danh sách và chuông không tự đánh dấu, quyền sở hữu và CSRF của thao tác hàng loạt được giữ nguyên. Giao diện không còn nút đánh dấu từng thông báo; badge được ẩn khi số chưa đọc bằng 0. Môi trường kiểm thử đã dọn sau khi hoàn tất, không ghi dữ liệu thử vào HotelDB đang dùng.

## Phạm vi

Đợt này triển khai phía Customer. Schema đã có trường phục vụ nguồn thủ công, tác giả và trạng thái bản nháp để mở rộng UC-44 đến UC-48 cho Hotel Manager sau; chưa có màn tạo, sửa, gửi hoặc thu hồi dành cho Manager trong phần này.
