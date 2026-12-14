# Luxe Escape · Nâng cấp quản lý đặt phòng

## Cài trên bản sao SQL Server

1. Sao lưu database và mã đang chạy. Dừng ứng dụng cùng tác vụ nền. Kiểm tra các migration hiện hành về đặt online, thiết bị, phụ phí, gia hạn, trả muộn và đối soát đã được cài.
2. Trên bản sao, chạy src/main/resources/db/room_stays.sql trước khi đưa mã mới lên. Script thêm cột vào BookingDetail, Booking và StayCharge. Không chạy file rollback trong đợt nâng cấp.
3. Kiểm tra đơn cũ đang ở có đủ phòng, giờ nhận và lượt gia hạn còn hiệu lực. Khi thiếu ActualCheckInAt, migration sử dụng giờ nhận quy ước 14 giờ Việt Nam để đánh dấu đã nhận. Giá trị này không xác minh được giờ nhận lịch sử. Kiểm tra đơn đã trả thiếu ActualCheckOutAt trước khi xác nhận dọn phòng.
4. Clean and Build trong NetBeans để xóa class servlet cũ. Triển khai lại WAR đồng bộ với database đã nâng cấp. Không dùng WAR cũ trong target.
5. Nếu cần trở lại, dừng ứng dụng. room_stays_rollback.sql từ chối bỏ cột khi phát hiện một số dữ liệu mới. Script không hoàn tác nghiệp vụ, tiền hay sự kiện. Sau khi đã có giao dịch mới phải đối chiếu dữ liệu trước khi phục hồi.

## Ca cần nghiệm thu

| Thao tác | Kết quả cần kiểm tra |
|---|---|
| Booking online ba phòng, một phòng chưa sạch | Bỏ chọn phòng chưa sạch, hai phòng nhận độc lập. Kiểm tra thông tin khách khi nhận tiếp. |
| Hai Staff gán cùng phòng | Chỉ một người thành công. Kiểm tra lại tồn phòng online. |
| Có QR đang mở hoặc đang đối soát | Không nhận phòng. Kiểm tra QR trên luồng cũ. |
| Admin mở bảng kê bằng mã đơn và duyệt đến muộn | Chỉ giữ dòng được duyệt trong kỳ ở. Chạy tác vụ no-show hai lần để kiểm tra chống lặp. |
| Một phòng vắng trong đoàn | Không hủy cả đoàn. Admin chọn mức giảm theo chính sách và ghi căn cứ. Kiểm tra tiền phải thu hoặc cần hoàn. |
| Gia hạn một phòng | Kiểm tra giá và số đêm, giữ 10 phút, hủy, xác nhận. Phòng khác giữ nguyên ngày trả. Không kéo dài kỳ thuê thiết bị. |
| Xác nhận tiền sau hạn giữ | Đối soát trên bảng kê. Admin xác minh bên ngoài, lưu kết quả và chứng từ. Không tự thu hoặc hoàn tiền qua cổng. |
| Một phòng trả sớm | Giữ tiền phòng, kiểm tra thiết bị, đánh dấu chờ dọn. Dọn xong thử nhận khách mới khi đoàn cũ còn ở. |
| Trả đúng 12 giờ 15, sau đó một giây, đúng 18 giờ và sau đó một giây | Miễn, 50%, 50%, 100%. Ghi lại giờ có lý do. Gửi lại không tăng tiền. |
| Tranh chấp | Admin duyệt ngoại lệ, tự nhận theo dõi và nhập hạn. Kiểm tra đơn đã trả còn mở cho đến khi giải quyết xong. |
| Hồ sơ hoàn tất phát sinh bồi thường | Admin mở tài chính từ bảng kê, Staff gửi duyệt, Admin quyết định, Staff thu hoặc hoàn, hoàn tất lại. Kiểm tra ngày rời và vệ sinh không bị đổi. |
| Danh sách và chi tiết | Thử desktop, tablet và điện thoại, kiểm tra bộ lọc, lịch, trạng thái hủy và liên kết quay lại. |
| Khách đặt online, hủy và xem lịch sử | Đối chiếu đơn giá, giảm giá, tổng tiền, ví và phòng còn trống với bản cũ. |

## Giới hạn

- Một lượt giữ gia hạn mỗi đơn. Chọn các phòng có cùng ngày trả cho một lần gia hạn. Với các ngày khác nhau, xử lý từng nhóm.
- Chức năng duyệt trả muộn trước vẫn theo nhóm phòng có cùng ngày trả. Dùng phần Bàn giao phòng để trả riêng. Miễn giảm khoản phát sinh đã ghi thuộc Admin.
- Thiết bị được xác nhận theo nhóm phòng lúc bàn giao. Không có quy trình trả từng món giữa kỳ.
- Khi mở lại tài chính, Booking chuyển từ completed sang checked_out. Kiểm tra tác động tới báo cáo, đánh giá và lịch sử trước khi triển khai thật.
- Đơn tại quầy cũ vẫn tra cứu được. Những lớp dùng chung cho lịch sử, QR và lễ tân được giữ lại.
