# Kiểm thử quá hạn bàn giao

## Chuẩn bị

- Chạy `src/main/resources/db/room_departure_fee_review.sql` bản mới trên đúng database của ứng dụng, sau migration v2 hiện có. Nếu đã chạy bản cũ, chạy lại file này để bổ sung `vacant_no_basis`. Script chỉ mở rộng CHECK của trạng thái, giữ nguyên dữ liệu, số dư và lịch sử.
- Build/redeploy ứng dụng, tải lại trang. Dùng tài khoản Staff và Admin ở hai cửa sổ riêng.
- Dùng một đơn/phòng riêng cho mỗi nhánh quyết định cuối. Ghi lại số dư ban đầu. Ví dụ giá 220.000đ/đêm.
- Các bước dưới đây là kịch bản kiểm thử thủ công; chưa được chạy với database và trình duyệt trong lần chỉnh này.

## 1. Chưa xác minh được

Staff chọn “Chưa xác minh được”, ghi tình trạng liên hệ, hạn kiểm tra tiếp trong 24 giờ và căn cứ. Lưu.

Mong đợi: chưa được trả phòng hay tạo việc dọn sau checkout; không ghi giờ kiểm tra giả. Đến hạn, tải lại danh sách để thấy cảnh báo xử lý tiếp.

## 2. Khách muốn ở thêm 30 phút

Chọn đơn đến hạn hôm nay. Ví dụ hiện tại 12:20, xin trả 12:50:

1. Dùng chức năng duyệt trả muộn hiện có: nhập 12:50, kiểm tra lịch/phí rồi duyệt.
2. Lưu khách vẫn sử dụng phòng, giờ kiểm tra thực tế và hạn kiểm tra tiếp 12:50 hôm nay.
3. Khi khách thực sự trả: chọn đã rời và thu hồi phòng, nhập giờ thu hồi thực tế, giờ bàn giao có căn cứ 12:50.
4. Hoàn tất báo cáo bàn giao của Phát, xác nhận trả phòng, xử lý số tiền còn thiếu và xác nhận lại nếu cần.

Mong đợi: phí 110.000đ nếu bàn giao cùng ngày lúc 12:50; phí chỉ ghi một lần. Lịch kiểm tra không thay thế duyệt trả muộn. Nếu lịch phòng bị chặn, không coi là đã duyệt.

## 3. Khách muốn thêm đêm

Dùng liên kết Gia hạn thêm đêm, hoàn tất chức năng gia hạn hiện có. Tải lại danh sách quá hạn.

Mong đợi: theo dõi theo hạn mới, không tự gia hạn chỉ vì nhập ghi chú; không phát sinh báo cáo bàn giao hoặc dọn sau checkout khi khách còn sử dụng phòng.

## 4. Biết giờ bàn giao

Nhập giờ khách giao chìa khóa 13:00, giờ xác nhận thu hồi 13:05, có căn cứ. Hoàn tất kiểm tra của Phát và trả phòng.

Mong đợi: phí theo 13:00; không dùng 13:05 để thay giờ bàn giao. Từ chối giờ bàn giao sau giờ thu hồi hoặc ở tương lai. Không yêu cầu làm lại báo cáo đã xác nhận.

## 5. Khách rời không báo, Admin chốt phí ngay

1. Staff xác nhận khách đã rời và thu hồi phòng; chọn chưa rõ giờ bàn giao, nhập giờ thu hồi và căn cứ thực tế.
2. Admin mở ngoại lệ phụ phí ở mục quyết toán, phần “Chốt phụ phí”. Nhập giờ bàn giao đã xác minh. Kiểm tra phép tính và số tiền hệ thống hiển thị, nhập căn cứ rồi bấm “Xác nhận phụ phí”. Không nhập số tiền hoặc chọn phần trăm thủ công.
3. Staff hoàn tất kiểm tra bàn giao và trả phòng.

Mong đợi: cộng đúng 110.000đ vào bảng quyết toán một lần; không tạo giờ khách rời giả; không tự miễn. Gửi lại form cũ hoặc mở hai tab chốt cùng hồ sơ phải không ghi thêm lần hai.

## 6. Chưa chốt được phí, cần trả phòng và dọn

1. Staff lưu khách đã rời, thu hồi nhưng chưa rõ giờ như case 5.
2. Admin chọn “Nhận theo dõi ngoại lệ”, ghi hạn xử lý trong 24 giờ và lý do.
3. Staff hoàn tất kiểm tra bàn giao của Phát, xác nhận trả phòng. Thiết bị thuê vẫn phải xác nhận thu hồi nếu có.
4. Mở dọn phòng, hoàn tất công việc dọn sau checkout.
5. Admin tải lại ngoại lệ: phòng vẫn xuất hiện “Chờ chốt phụ phí”, kể cả đã dọn hoặc dùng cho lượt khách khác.
6. Thử hoàn tất quyết toán khi còn ngoại lệ: phải bị chặn. Sau đó Admin chốt khoản thu với căn cứ; khoản phí cộng vào đúng đơn cũ. Xử lý số dư rồi hoàn tất hồ sơ theo chức năng hiện có.

Mong đợi: không giả định phí là 0đ; không xóa nợ; công việc dọn hoạt động như trước. Người phụ trách và hạn xử lý được lưu; không thay người phụ trách quyết toán khác đang có hoặc rút ngắn hạn của hồ sơ chung.

## 7. Miễn phí và xác minh bổ sung

- Miễn/giảm không tự diễn ra vì thiếu giờ. Admin chỉ chọn miễn trong mục quyết định riêng, bắt buộc lý do. Tiền phòng/các khoản khác không bị xóa.
- Thử yêu cầu bổ sung, Staff cập nhật căn cứ, Admin chốt giờ hoặc quyết định phí. Không yêu cầu xác minh bổ sung lần thứ hai; có thể nhận theo dõi ngoại lệ thay vì lặp vô hạn.
- Staff gửi thao tác Admin phải bị từ chối. Sửa số tiền xem trước trong request hoặc dùng form cũ không có căn cứ phải bị từ chối; server tự tính lại từ giá phòng và chính sách. 0đ được chấp nhận khi giờ bàn giao xác minh nằm trong khoảng miễn phụ thu; đây không phải miễn ngoại lệ.

## 8. Kiểm thử tính phí tự động tại màn Admin

Dùng dữ liệu test giá 220.000đ/đêm, ngày trả D; giờ thu hồi phải là một thời điểm thực tế đã xảy ra. Mỗi quyết định cuối dùng hồ sơ riêng, hoặc chỉ xem trước mà chưa bấm xác nhận để thử các lựa chọn khác nhau.

- Giờ bàn giao đã xác minh D 12:15: 0đ; D 12:15:01 hoặc 13:00: 110.000đ; D 18:00: 110.000đ; sau D 18:00: 220.000đ. Các giờ này không được sau giờ thu hồi.
- Không còn lựa chọn 50%/100%. Gửi lại request cũ có `feeBasis=half/full` phải bị server từ chối.
- Nếu thu hồi sang D+1: xác minh giờ bàn giao D+1 13:00 (không sau thu hồi), hệ thống tính 330.000đ, gồm một ngày quá hạn và 50%.
- Chưa nhập giờ thì nút xác nhận chưa bật. Không xác minh được giờ thì tiếp tục theo dõi hoặc kết thúc do không đủ căn cứ; miễn phí vẫn là quyết định riêng.
- Sau xác nhận, kiểm tra khoản thu xuất hiện một lần trên đúng đơn cũ, ngoại lệ ra khỏi danh sách, không tạo thêm việc trả/dọn phòng.

## 9. Đơn 116: kết thúc xác minh do không đủ căn cứ

Điều kiện: đơn 116, phòng 501 còn ngoại lệ chưa xử lý, ví dụ “Chờ chốt phụ phí”; chưa được chốt khoản thu hoặc miễn trước đó. Phòng đã trả không cần trả lại lần nữa.

1. Ghi lại số dư và các khoản đã ghi nhận của đơn 116 trước khi thao tác.
2. Admin mở Xét duyệt, mở “Kết thúc xác minh — không đủ căn cứ tính phí”.
3. Thử bỏ trống lý do: không được lưu. Sau đó ghi đúng các bước đã xác minh và thông tin còn thiếu. Không bịa nguồn hay kết quả kiểm tra.
4. Bấm “Xác nhận kết thúc xác minh”. Ngoại lệ phải biến mất khỏi danh sách; không hiển thị là miễn phụ phí. Quyết định, lý do, Admin và thời điểm được lưu trong lịch sử của hệ thống.
5. Mở quyết toán đơn 116: số dư, các khoản thu và khoản nợ khác phải giữ nguyên; không có khoản thu phụ phí mới từ quyết định này. Nếu còn nợ hoặc khoản khác chờ xử lý thì vẫn phải giải quyết trước khi hoàn tất hồ sơ.
6. Khi tất cả điều kiện hiện có đã đủ, hoàn tất hồ sơ: không còn bị chặn bởi ngoại lệ phụ phí này. Không phát sinh thêm việc trả phòng hoặc dọn phòng.
7. Gửi lại form cũ/mở tab cũ để chốt phí: không được tạo khoản thu mới; hồ sơ đã kết thúc không mở lại qua thao tác xác minh của Staff. Staff không được thực hiện quyết định Admin.

## Chung: trả phòng tới dọn phòng

Trước trả phòng, phải đủ báo cáo bàn giao và các điều kiện hiện có. Trả thành công chuyển chờ dọn; mở công việc post-checkout của Phát, xác nhận đã dọn và phòng sẵn sàng. Phòng có lỗi thiết bị chưa xử lý vẫn theo quy tắc chặn của Phát. Không tự mở phòng sau 45 phút và không ghi thêm phí khi tải lại/bấm lại.

## Kiểm tra tự động đã chạy

- Maven offline package (biên dịch và đóng gói WAR).
- `java -cp "target/test-classes;target/classes" dao.RoomDepartureFlowCheck`
- `java -cp "target/test-classes;target/classes" dao.DepartureFeePolicyCheck`
- `node src/test/js/room-departure-record-check.cjs`
- `node src/test/js/departure-fee-policy-check.cjs`
- Kiểm tra cú pháp JavaScript và `git diff --check`.

Các kiểm tra này chưa thay thế kiểm thử SQL Server, JSP thực tế, phân quyền và giao dịch đồng thời trên ứng dụng đang chạy.
