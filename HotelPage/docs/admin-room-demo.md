# Kịch bản demo quản lý phòng và hạng phòng của Admin

**Luxe Escape · 14/12/2026 · 15 phút thao tác chính + 10 phút xử lý đơn đặt phòng**

> **Mở đầu** — “Em sẽ đưa một hạng phòng mới từ lúc chưa có phòng đến lúc khách có thể đặt. Sau đó em sẽ ngừng khai thác một phòng, mở lại và cho thấy khi nào hệ thống cho phép xóa hồ sơ.”

Kịch bản dùng các mã trong [các tình huống nghiệp vụ](admin-room-management.md). Những kết quả dưới đây là mốc cần quan sát khi trình diễn. Các ca cần dữ liệu riêng và kiểm tra kỹ thuật nằm ở phần 3 và 4.

## 1. Chuẩn bị trước buổi demo

- Dùng bản sao riêng của [HotelDB_13.12.sql](../../HotelDB_13.12.sql). Các thao tác tạo và xóa sẽ ghi dữ liệu. Giữ bản sao ban đầu để dùng lại cho buổi sau. Nếu nâng cấp DB cũ, kiểm tra [hướng dẫn migration](admin-room-management.md) ở mục 11 trước khi demo.
- Đăng nhập Admin, mở **Quản lý phòng** tại `/room`. Mở thêm cửa sổ riêng tư để tra cứu với vai trò khách. Hai cửa sổ cần dùng hai phiên khác nhau.
- Chuẩn bị [ảnh phòng A](../src/main/webapp/assets/img/roomType/deluxe-city-view.jpeg) và [ảnh phòng B](../src/main/webapp/assets/img/roomType/executive-club-room.jpeg). Chuẩn bị thêm một tệp sai định dạng để thử thông báo lỗi.
- Quy ước **T** là ngày hiện tại của khách sạn theo giờ Việt Nam. Ví dụ nếu T là 14/12/2026 thì T+2 là 16/12, T+4 là 18/12 và T+6 là 20/12. Khi đổi ngày trình diễn, tính lại các mốc.
- Bản mẫu có 6 hạng và 57 phòng. Tầng 1–5 đã đủ 10 phòng mỗi tầng. Tầng 6 còn **602, 605, 606**. Nếu dữ liệu khác, dùng ba số chưa khai báo mà form dự kiến cấp theo thứ tự. Nếu đã đầy, dùng lại bản sao ban đầu.

| Phòng | Dùng để demo | Điều cần giữ |
|---|---|---|
| 101 | Xem trước, chặn thao tác khi có khách, chặn xóa do lịch sử | Bản mẫu có đơn #54 ở trạng thái `checked_in`. Kiểm tra nhãn trước khi thao tác. |
| 602 | Kiểm tra chuyển đơn tạm | Ban đầu sạch và đang hoạt động. |
| 605 | Đổi hạng rồi chuyển về, làm phòng thay thế khi kiểm tra đơn | Giữ phòng này hoạt động và sạch cho phần 3. |
| 606 | Ngừng khai thác, mở lại, xóa phòng và xóa hạng | Không đặt phòng hay ghi sự kiện dịch vụ cho 606. |

### Dữ liệu nhập cho hai hạng

| Trường | A · Demo Garden | B · Demo Studio |
|---|---|---|
| Mô tả | Phòng hướng vườn, hai giường và ban công. | Phòng một giường, hướng sân trong. |
| Giá mỗi đêm | 850000 | 650000 |
| Giường | 2 | 1 |
| Khách tiêu chuẩn C | 2 | 2 |
| Suất trẻ em bổ sung K | 1 | 0 |
| Bé dưới 2 tuổi I | 1 | 0 |
| Phụ thu mỗi suất mỗi đêm P | 100000 | 0 |
| Tổng khách từ 2 tuổi tự tính | 3 | 2 |

## 2. Kịch bản thao tác chính

### Cảnh 1 · Truy cập và đọc danh sách — 2 phút

**Q01–Q08, DS01–DS15**

1. Mở `/room` ở cả hai cửa sổ. Admin thấy công cụ quản trị, khách thấy giao diện tìm phòng. Ở cửa sổ chưa đăng nhập, mở `/room?view=create` để minh họa chuyển đến đăng nhập.
2. Tại trang Admin, chỉ vào bốn số thống kê. Bấm **Xem thêm** rồi **Thu gọn** trong nhóm Standard. Chuyển sang trang 2 rồi quay lại. Mỗi trang có tối đa 5 hạng, mỗi nhóm ban đầu hiện tối đa 5 phòng.
3. Lọc tầng 6, dự kiến 7 phòng. Thêm hạng Premier, dự kiến còn 4 phòng gồm 603, 604, 607, 608. Thử số 101 khi vẫn lọc tầng 6 để thấy kết quả rỗng. Bấm **Xóa bộ lọc**, thử giá tăng rồi giảm.
4. Tìm 101, mở xem trước để giới thiệu ảnh, giá, sức chứa và đánh giá. Chỉ vào hai nhãn **Đang hoạt động** và **Đang có khách** nếu đơn #54 vẫn đang ở.

> “Đang hoạt động cho biết phòng còn được khai thác. Để giao phòng, nhân viên còn phải kiểm tra khách đang ở, vệ sinh và lịch của kỳ lưu trú.”

### Cảnh 2 · Thêm hạng, thử dữ liệu sai và sửa hạng — 3 phút

**H01–H18, B01–B04**

1. Chọn **Thêm hạng phòng**. Nhập dữ liệu A, thử giá 999, số giường 11, số bé 5 và bỏ ảnh. Sửa từng trường về giá trị hợp lệ sau khi trình duyệt báo lỗi. Thử tệp sai định dạng rồi chọn ảnh A.
2. Đổi K từ 0 sang 1. Quan sát ô phụ thu được bật và tổng khách đổi từ 2 lên 3. Nhập lại 100000 rồi lưu. Tìm **Demo Garden** bằng bộ lọc hạng vì nhóm chưa có phòng có thể nằm ở trang sau.
3. Chỉ vào **Tạm ẩn** và tổng 0 phòng. Chọn **Mở bán lại**. Popup hiện ngay “Hạng phòng phải có ít nhất một phòng đang hoạt động để mở bán.” Bấm **Đóng** hoặc nhấn Esc. Danh sách giữ nguyên bộ lọc và hạng vẫn tạm ẩn.
4. Tạo hạng B nhưng thử tên `demo   garden` trước. Hệ thống chuẩn hóa khoảng trắng, phát hiện trùng và yêu cầu chọn lại ảnh. Đổi thành **Demo Studio**, chọn ảnh B và lưu.
5. Mở **Sửa hạng phòng** của A. Đổi giá thành 900000, giữ nguyên ảnh và lưu. Mở lại để xác nhận giá mới và ảnh cũ. Sau đó thử thay ảnh, lưu và kiểm tra ảnh mới. Hạng vẫn tạm ẩn.

> “Với hạng A, một người lớn và một trẻ dùng hai chỗ tiêu chuẩn. Hai người lớn và một trẻ dùng thêm một suất, nên giá một đêm là 1.000.000 đồng trước khuyến mãi. Suất bổ sung không dùng cho người lớn. Bé dưới hai tuổi được xét riêng.”

### Cảnh 3 · Cấp số tự động và hai admin cùng tạo — 3 phút

**P01–P12**

1. Từ menu A chọn **Thêm phòng**. Mở cùng form trong hai tab Admin trước khi lưu. Xác nhận tầng 6 đang là 7/10 và các tầng khác đã đầy. Thử lưu khi chưa chọn số lượng.
2. Tab thứ hai chọn một phòng tầng 6, thấy số dự kiến **602**. Để nguyên tab.
3. Tab thứ nhất chọn một phòng tầng 6, hạng A, bấm **Lưu phòng**. Kiểm tra thông báo đã tạo 602. Quay lại tab thứ hai và lưu lựa chọn cũ.
4. Tab thứ hai phải báo sơ đồ đã thay đổi. Tải lại form, chọn hai phòng tầng 6. Dự kiến **605 và 606**. Chọn hạng chung A, mở **Chọn hạng riêng cho từng phòng** và đổi riêng 606 sang B. Kiểm tra lại trước khi lưu.
5. Mở **Thêm phòng** lần nữa. Tất cả các tầng đã đầy, nút lưu bị khóa. Quay về danh sách, xóa bộ lọc và kiểm tra tổng 60 phòng.

**Điểm kiểm tra** — A có 602 và 605, B có 606. Cả hai hạng vẫn tạm ẩn. Nếu tab thứ hai báo hết số thay vì thay đổi sơ đồ, kiểm tra lại số lượng đã chọn và số thực tế còn lại.

### Cảnh 4 · Mở bán, ngừng bán và đổi hạng — 2 phút

**B01–B06, V01–V04**

1. Mở bán A và B. Ở cửa sổ khách, tìm một phòng cho hai người lớn từ T+7 đến T+9, không giới hạn giá. Kiểm tra hai hạng xuất hiện khi còn phòng. Chỉ tìm kiếm, chưa đặt đơn.
2. Chọn **Ngừng bán** A. Hủy xác nhận lần đầu để thấy dữ liệu giữ nguyên, sau đó xác nhận. Tìm lại ở cửa sổ khách, A biến mất. Admin vẫn thấy 602 và 605. Mở bán lại A.
3. Tìm 605, bấm **Sửa**, chuyển sang B. Số 605 và tầng 6 giữ nguyên. A còn 1 phòng, B có 2. Chuyển **605 trở về A** để B chỉ còn 606. Xóa bộ lọc nếu vừa đổi hạng khiến dòng biến mất.

> “Ngừng bán tác động đến đơn mới của cả hạng. Đổi hạng chỉ thay đổi phòng được chọn. Đơn đã nhận vẫn được hệ thống kiểm tra trước khi giảm số phòng có thể phục vụ.”

### Cảnh 5 · Chứng minh hệ thống bảo vệ khách đang ở — 2 phút

**K01, V04, V05, V08, V09**

1. Tìm phòng có nhãn **Đang có khách**, ưu tiên 101 trong bản mẫu. Thử đổi sang A rồi thử **Ngừng khai thác**. Cả hai thao tác phải bị chặn và hiển thị mã đơn liên quan, dự kiến #54.
2. Bấm **Xóa** để xem lý do phải giữ hồ sơ. Đóng hộp thoại. Nếu 101 đã trả phòng, chỉ dùng phòng này để chứng minh chặn xóa lịch sử và chọn phòng khác đang có khách cho bước đầu.

### Cảnh 6 · Đóng phòng cuối cùng, mở lại và xóa — 3 phút

**B05–B09, V05–V13**

1. Xác nhận B đang mở bán và **chỉ có 606**. Chọn **Ngừng khai thác** 606. B tự chuyển sang **Tạm ẩn**. Số 606 vẫn chiếm vị trí, tầng 6 vẫn đủ 10 phòng. Thử mở bán B và xác nhận. Danh sách hiện popup báo chưa có phòng đang hoạt động.
2. Chọn **Mở lại** 606. Kiểm tra nhãn **Đã dọn** và thông báo nhắc mở bán lại hạng. B vẫn tạm ẩn. Chủ động mở bán B, sau đó ngừng bán lại để chuẩn bị xóa.
3. Trên bản demo, bấm **Xóa** 606, hủy lần đầu rồi xác nhận lần thứ hai. Xóa được vì chưa có đơn hay sự kiện dịch vụ. Mở lại phòng không tạo lịch sử dịch vụ.
4. Xóa bộ lọc, tìm lại B. Khi tổng phòng và tổng số đơn đều bằng 0, menu hiện **Xóa hạng phòng**. Xác nhận xóa. Mở form thêm phòng để chỉ ra số **606** đã được giải phóng, sau đó quay lại mà không lưu.

**Mốc cuối phần chính** — B đã xóa. A còn 602 cần dọn và 605 sạch. Nếu bắt đầu đúng bản mẫu và không có thay đổi khác, khách sạn còn **59 phòng và 7 hạng**.

## 3. Demo nâng cao với đơn đặt phòng — khoảng 10 phút

Chạy từng tình huống trên bản sao độc lập sau cảnh 4, với hai phòng 602 và 605 cùng hạng A đang hoạt động và sạch.

| Tình huống | Chuẩn bị và thao tác Admin | Kết quả cần chỉ ra |
|---|---|---|
| H19–H23 · Giảm sức chứa | Chuẩn bị một đơn A đã xác nhận cho **2 người lớn**, ngày trả sau T. Sửa A, giảm C từ 2 xuống 1, giữ K = 1. Thử lại với đơn đã nhận phòng trên bản riêng. | Dù tổng mới vẫn là 2, khách người lớn vượt C. Form trả 409, có liên kết tới mã đơn. Hạng vẫn giữ C = 2. Thử tăng C lên 3 để thấy trường hợp được lưu. |
| K03–K06 · Dời đơn tạm | Gán tạm 602 từ T+7 đến T+10, 605 trống suốt kỳ. Ngừng khai thác 602. | Đơn chuyển sang 605, giữ nguyên hạng. |
| K04, V10 · Đơn chưa gán số | Cả hai phòng chưa có lịch sử riêng. Chuẩn bị hai dòng đơn giữ theo hạng A cho cùng kỳ, cả hai có `RoomNumber=NULL`. Thử xóa 605. | Nút xóa có thể hiện nhưng server từ chối vì một phòng còn lại không đủ phục vụ hai lượt ở cùng kỳ. 605 vẫn tồn tại. |
| B08 · Hạng còn liên kết | Chuẩn bị hạng thử chưa có phòng hoặc đơn nhưng còn liên kết `DiscountRoomType`. Thử xóa hạng. | Có thể thấy nút xóa nhưng khóa ngoại chặn thao tác. Danh sách báo hạng đang được sử dụng. |

**Kiểm tra trước và sau khi dời đơn.** Trong SQL Server, chọn đúng DB demo rồi chạy truy vấn chỉ đọc dưới đây. Dùng mã đơn thực tế trên màn hình. Không giả định mọi đơn online đều có sẵn số phòng tạm. Nếu `RoomNumber` đang NULL, dùng tình huống giữ theo hạng.

```sql
SELECT b.BookingID, b.Status, d.BookingDetailID, d.RoomNumber,
       d.AssignedRoomNumber, d.IsProvisionalRoom, d.CheckInDate,
       d.CheckOutDate, d.BookedAdults, d.BookedChildren, d.BookedInfants
FROM BookingDetail d
JOIN Booking b ON b.BookingID = d.BookingID
LEFT JOIN Room r ON r.RoomNumber = d.RoomNumber
JOIN RoomType t ON t.RoomTypeID = COALESCE(d.RoomTypeID, r.RoomTypeID)
WHERE t.Name = N'Demo Garden' AND b.Status IN ('pending','confirmed','checked_in')
ORDER BY d.CheckInDate, b.BookingID;
```

## 4. Khi cần chứng minh các nhánh khó tạo trên giao diện

Không cần làm gián đoạn ứng dụng đang trình diễn để gây lỗi SQL. Mở mã kiểm thử tương ứng và kết quả chạy trên DB tạm. Các nhánh dưới đây bổ sung cho phần thao tác trực tiếp.

| Nhóm | Cách minh họa |
|---|---|
| Q02–Q07, DS14–DS15 | Dùng phiên sai quyền thử trang tạo phòng, dự kiến 403. Admin mở `/room?view=admin-list` để xem JSON. GET `/room-type?view=sale` hoặc `view=delete` trả 404. Xem thêm [kiểm tra phân quyền](../src/test/java/util/RolePermissionCheck.java). |
| DS01, DS12, P07–P12 | Trên DB trống, nút thêm phòng chỉ xuất hiện khi đã có hạng. Dữ liệu sai tầng có cảnh báo kiểm tra mặt bằng. Dùng [kiểm thử tích hợp](../src/test/java/dao/LateCheckoutIntegrationCheck.java) để chỉ ra một tầng thay đổi làm toàn bộ lô bị hoàn tác. |
| H11–H17, V13 | [RoomOperationCheck](../src/test/java/controller/RoomOperationCheck.java) mô phỏng lỗi DB, xác nhận HTTP 500 JSON và kiểm tra dọn ảnh cũ. Hạng dùng chung ảnh vẫn cần được kiểm tra tham chiếu trước khi dọn file. |

### Các câu hỏi thường gặp khi bảo vệ

| Câu hỏi | Thao tác hoặc câu trả lời ngắn |
|---|---|
| Hạng có K = 0 thì có được đưa trẻ em vào ở không? | Dùng Demo Studio trước khi xóa. Một người lớn và một trẻ 2–11 tuổi vừa đủ hai chỗ tiêu chuẩn. Hai người lớn và một trẻ vượt giới hạn. |
| Có thể thay đổi số phòng hoặc tầng khi sửa không? | Mở **Sửa** của 605. Form chỉ cho đổi hạng. Server từ chối yêu cầu sửa có thêm trường tầng hoặc số phòng lặp. |
