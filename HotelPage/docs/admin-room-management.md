# Quản lý phòng và hạng phòng của Admin

**Cập nhật ngày 14/12/2026** theo mã nguồn HotelPage và [HotelDB_13.12.sql](../../HotelDB_13.12.sql). Tài liệu giữ nguyên 101 mã tình huống để đối chiếu với các lần kiểm thử trước. Các URL tính từ đường dẫn gốc của ứng dụng.

| Cần tra cứu | Mã tình huống | Nội dung |
|---|---|---|
| Truy cập và tra cứu | Q01–Q08, DS01–DS15 | Quyền admin, bộ lọc, phân trang, xem trước và thống kê |
| Quản lý hạng | H01–H23, B01–B09 | Tạo, sửa, ảnh, sức chứa, mở bán, ngừng bán và xóa |
| Khai báo phòng | P01–P12 | Giới hạn tầng, cấp số và xử lý hai người cùng tạo phòng |
| Thay đổi phòng | K01–K07, V01–V13 | Kiểm tra đơn, chuyển phòng tạm, đổi hạng, ngừng, mở lại và xóa |
| Bảo trì | BT01–BT14 | Tạo, sửa, gia hạn, hủy và kết thúc sớm |

Mục 10 giải thích các quy tắc dễ nhầm. Mục 11 hướng dẫn cập nhật cơ sở dữ liệu. Mục 12 ghi phạm vi đã kiểm thử.

## 1. Luồng tổng thể

1. Admin vào **Quản lý phòng** tại `/room`. Nếu chưa có hạng, chọn **Thêm hạng phòng**, nhập thông tin và ảnh. Hạng vừa lưu ở trạng thái **Tạm ẩn**.
2. Chọn **Thêm phòng** từ đầu trang hoặc từ menu của hạng. Chọn số lượng theo tầng, hạng dùng chung và hạng riêng nếu cần. Hệ thống tự cấp số phòng.
3. Quay lại nhóm hạng, chọn **Mở bán lại** và xác nhận. Khách có thể tìm thấy hạng khi đáp ứng điều kiện tìm kiếm và còn phòng cho kỳ lưu trú.
4. Trong vận hành, dùng **Bảo trì** khi biết khoảng thời gian gián đoạn, **Ngừng khai thác** khi muốn giữ hồ sơ nhưng chưa có ngày mở lại, hoặc **Ngừng bán** để ẩn cả hạng khỏi luồng nhận đơn mới.
5. Khi loại bỏ hồ sơ, kiểm tra lịch sử từng phòng trước, sau đó kiểm tra các liên kết của hạng. Không có thao tác xóa hạng kèm toàn bộ phòng.

| Đối tượng | Dữ liệu quyết định | Ý nghĩa |
|---|---|---|
| Hạng phòng | `RoomType.RoomTypeID`, `IsActive` | Quản lý tên, ảnh, mô tả, giá, giường, sức chứa, phụ thu và quyền mở bán chung. |
| Phòng vật lý | `Room.RoomNumber`, `FloorNumber`, `RoomTypeID`, `Status` | Một phòng thuộc một hạng tại một thời điểm. Admin đổi được hạng, số và tầng cố định. |
| Trạng thái hôm nay | `Room.Status` và `RoomMaintenance` | Phòng lưu `available` được hiển thị là `maintenance` nếu lịch đang hiệu lực. `out_of_service` là ngừng khai thác. |
| Lưu trú và vệ sinh | Booking có trạng thái `checked_in`, cờ `NeedsCleaning` | Hai nhãn độc lập với trạng thái vận hành. “Đang hoạt động” vẫn có thể đang có khách hoặc cần dọn. Admin chỉ xem hai nhãn này tại đây. |
| Khả năng nhận đơn | Hạng mở bán, số phòng phù hợp, lịch và các đơn đang giữ chỗ | Phải xét cả kỳ khách ở. Không thể lấy tổng số phòng trong nhóm làm số phòng bán được. |

## 2. Quyền truy cập và xử lý chung

| Mã | Tình huống | Kết quả |
|---|---|---|
| Q01 | GET `/room` không có view | Đường dẫn chung. Session có `loggedUser` vai trò admin vào danh sách quản trị, người khác đi theo luồng tìm phòng. `action=availability` có nhánh riêng. |
| Q02 | Chưa đăng nhập vào đường dẫn quản trị được bảo vệ | Filter chuyển đến `/login`. Nếu tài khoản mất, bị khóa, đổi quyền hoặc mật khẩu, hủy session và chuyển đến `/login?error=account-status`. Không đọc được tài khoản trả 503. |
| Q03 | Đã đăng nhập nhưng sai quyền | Từ chối 403. Với các request được bảo vệ, filter kiểm tra lại tài khoản. GET danh sách chung ở Q01 dựa trên session. |
| Q04 | Ghi dữ liệu | Cần quyền admin và CSRF khớp session qua `csrfToken` hoặc header `X-CSRF-Token`. Thiếu hoặc sai trả 403. |
| Q05 | Gửi action quản trị không hỗ trợ hoặc view lạ | POST trả 400, GET view lạ trả 404. DELETE trên `/room` chỉ nhận `action=delete` với admin, sai điều kiện tại servlet trả 403. |
| Q06 | GET `/room?view=update`, `delete` hoặc `floor-settings` | Chuyển về danh sách. Sửa và xóa phòng dùng hộp thoại. Không có màn hình cấu hình tầng hoạt động qua các URL này. |
| Q07 | GET `/room-type` không có view | Chuyển 302 về `/room?page-index=…`. View tạo và sửa dùng chung form. GET sale/delete trả 404. Dùng POST từ danh sách để đổi trạng thái bán hoặc xóa. |
| Q08 | Đóng hộp thoại hoặc hủy trước khi gửi | Không ghi thay đổi. Nếu đã lưu lịch bảo trì thành công, đóng hộp thoại chỉ tải lại danh sách, không hoàn tác lịch. |

## 3. Danh sách, bộ lọc và xem trước

**Luồng chính.** Hệ thống tải các tầng đang bật, tất cả hạng và danh sách phòng phù hợp. Sau đó nhóm phòng theo hạng, sắp xếp và phân trang. Admin chọn bộ lọc, bấm **Tìm kiếm**, mở rộng nhóm hoặc chọn một phòng để xem trước.

| Mã | Thao tác hoặc điều kiện | Kết quả |
|---|---|---|
| DS01 | Chưa có hạng | Vẫn có nút thêm hạng. Nút thêm phòng đầu trang chỉ hiện khi đã có hạng. |
| DS02 | Không lọc hoặc chỉ lọc theo hạng | Kể cả hạng ẩn và hạng chưa có phòng vẫn có thể xuất hiện. Nhóm trống hiển thị thông báo chưa có phòng vật lý. |
| DS03 | Lọc số phòng | Cắt khoảng trắng, tìm đúng số nguyên dương. Để trống bỏ lọc. Nhập chữ, số âm, 0 hoặc số vượt kiểu int cho danh sách rỗng. Không tìm theo một phần số. |
| DS04 | Lọc hạng, tầng, trạng thái cùng lúc | Các điều kiện kết hợp bằng AND. Tầng 0 tìm phòng chưa gán tầng. Trạng thái nhận `available`, `maintenance`, `out_of_service` theo hôm nay. Khi lọc số, tầng hoặc trạng thái, ẩn nhóm không có phòng khớp. |
| DS05 | Tham số lọc bất thường | ID hạng hoặc tầng sai định dạng bị bỏ qua, trừ chuỗi tầng “0”. ID dương không khớp cho kết quả rỗng. Trạng thái lạ bị bỏ qua. Đặt lại quay về `/room`. |
| DS06 | Không chọn thứ tự giá | Phòng theo tầng tăng dần rồi số phòng, chưa gán tầng ở cuối. Hạng theo vị trí phòng đầu tiên trong kết quả, nhóm rỗng ở cuối theo ID. |
| DS07 | Giá tăng hoặc giảm | `sort=asc/desc` sắp xếp hạng theo giá đêm, bằng giá thì ID tăng. Giá trị khác dùng mặc định. |
| DS08 | Nhiều kết quả | 5 **hạng** mỗi trang. Trang không hợp lệ về 1, vượt giới hạn về trang cuối nếu có. Liên kết trang giữ bộ lọc. Với JavaScript, mỗi nhóm hiện 5 **phòng** đầu, có thể mở rộng và thu gọn. |
| DS09 | Xem bốn số thống kê | Đếm toàn bộ phòng sau lọc trên mọi trang, số đang có khách, cần dọn, đang bảo trì. Một phòng có thể đóng góp vào nhiều chỉ số. |
| DS10 | Xem đầu nhóm | Ảnh, tên, nhãn mở bán theo IsActive, giường, sức chứa, suất trẻ em, giá, tổng phòng và số đơn còn hiệu lực tính trên cả hạng. Khi lọc bớt phòng có thêm số khớp. |
| DS11 | Đếm đơn | Đếm BookingID khác nhau. Ưu tiên hạng lưu trên BookingDetail, thiếu mới dùng hạng hiện tại của phòng. Đơn hiệu lực gồm checked_in hoặc pending/confirmed còn hiệu lực có ngày trả sau hôm nay. Tổng lịch sử dùng để xét xóa gồm cả đơn đã hủy. |
| DS12 | Phòng thiếu tầng hoặc số không thuộc tầng | Hiển thị “Chưa gán tầng” khi thiếu tầng và “Kiểm tra mặt bằng” nếu cặp tầng, số phòng không nằm trong sơ đồ. Sửa phòng không thay đổi vị trí này. |
| DS13 | Xem trước `/room?view=preview&roomNumber=…` | Mở hộp thoại, lấy trạng thái từ dòng, lấy thông tin hạng kể cả hạng ẩn, dữ liệu thiết bị và đánh giá theo số phòng. Tính sao trung bình làm tròn một chữ số. Thiếu phòng hoặc hạng trả 404. |
| DS14 | GET `/room?view=admin-list` | Trả JSON toàn bộ phòng không phân trang, gồm số, tầng, ID hạng, trạng thái hiệu lực, quyền xóa và số đơn, lịch bảo trì, sự kiện dịch vụ. |
| DS15 | Lỗi SQL khi tải danh sách, tầng, sơ đồ hoặc lịch | Các API admin-list và maintenance trả JSON 500, trang JSP chuyển lỗi lên container. Không coi đó là kết quả tìm kiếm rỗng. |

## 4. Thêm và sửa hạng phòng

**Tạo.** GET `/room-type?view=create` → nhập thông tin → chọn ảnh → POST `/room-type?action=create` → kiểm tra dữ liệu, ảnh và tên trùng → lưu `RoomType` với `IsActive=0` → chuyển 303 về danh sách với `saved=1`.

**Sửa.** Từ menu hạng chọn **Sửa hạng phòng** → GET `/room-type?view=update&id=…` → nạp giá trị hiện tại → POST `action=update` → kiểm tra lại hạng, dữ liệu, ảnh, ảnh hưởng đến đơn và tên trùng → lưu. Giữ trạng thái mở bán. Thao tác này không cập nhật giá, phụ thu hoặc tên đã lưu trên các dòng đơn cũ.

### 4.1. Điều kiện lưu tại server

| Mã | Trường | Quy tắc và trường hợp bị từ chối |
|---|---|---|
| H01 | Tên | Gộp khoảng trắng liên tiếp thành một, bỏ khoảng trắng hai đầu, còn 1–50 ký tự. Không trùng hạng khác kể cả hạng ẩn. So sánh không phân biệt hoa thường, có phân biệt dấu. Sửa giữ tên của chính mình được phép. |
| H02 | Mô tả | Bỏ khoảng trắng hai đầu, còn 1–250 ký tự. Chỉ có khoảng trắng bị từ chối. |
| H03 | Giá mỗi đêm | 1.000–100.000.000 VND. |
| H04 | Số giường | 1–10. Không có kiểm tra tỷ lệ giường so với khách tại validator. |
| H05 | Khách tiêu chuẩn C | 1–10. Đây cũng là giới hạn người lớn. |
| H06 | Suất trẻ em bổ sung K, 2–11 tuổi | 0–5. Trẻ có thể dùng chỗ tiêu chuẩn còn dư trước khi tính suất bổ sung. |
| H07 | Bé dưới 2 tuổi I | 0–4, xét riêng ngoài tổng khách từ 2 tuổi. |
| H08 | Phụ thu mỗi trẻ bổ sung mỗi đêm P | 0–100.000.000 VND. K = 0 thì P bắt buộc bằng 0. K > 0 vẫn được miễn phí. |
| H09 | Tổng khách từ 2 tuổi | Server luôn tính `MaxTotalGuests = C + K`, bỏ qua tổng do trình duyệt gửi. |
| H10 | Giá trị số | Phải có giá trị nguyên chính xác, nằm trong khoảng kể cả hai đầu. Các trường có cận dưới 0 nếu trống được server hiểu là 0. Giá, giường và C để trống bị từ chối. |

**Ví dụ tính sức chứa.** Với C = 2, K = 1, I = 1, P = 100.000 đồng, một người lớn và một trẻ dùng hết hai chỗ tiêu chuẩn. Hai người lớn và một trẻ cộng 100.000 đồng mỗi đêm. Có thể thêm một bé dưới 2 tuổi. Ba người lớn, hai người lớn kèm hai trẻ hoặc hai bé dưới 2 tuổi đều vượt ít nhất một giới hạn.

### 4.2. Ảnh, phản hồi và lỗi lưu

| Mã | Tình huống | Xử lý |
|---|---|---|
| H11 | Tạo thiếu ảnh, hoặc sửa không chọn ảnh mới | Tạo bị chặn. Sửa giữ ảnh cũ bằng COALESCE. Có thể bỏ ảnh vừa chọn trước khi lưu. |
| H12 | Ảnh hợp lệ | JPG, JPEG hoặc PNG tối đa 10 MiB. Kiểm tra đuôi, MIME, định dạng thực tế và giải mã bằng ImageIO. Có tên tệp nhưng nội dung rỗng cũng không hợp lệ. |
| H13 | Sai loại, hỏng hoặc vượt 10 MiB khi còn đọc được form | Báo lỗi trên form. Cả request multipart giới hạn 50 MiB, khi getParts vượt giới hạn trả 413. |
| H14 | Lưu ảnh mới | Mặc định ghi vào `D:/Github/Group-4-SWP391/HotelPage/src/main/webapp/assets/img/roomType`. Nếu thiếu thư mục cha `img`, dùng `~/.hotel/room-type-images`. Có thể chọn thư mục khác bằng `hotel.roomTypeImageDirectory`. DB lưu đường dẫn tương đối. Khi dùng thư mục dự án, hệ thống vẫn đọc được ảnh cũ trong thư mục người dùng. |
| H15 | Tên trùng, kể cả lỗi SQL 2601/2627, hoặc ghi file/DB thất bại | Báo trùng tên hoặc lỗi lưu. Nếu đã tạo file mới mà lưu chưa thành công, cố xóa file mới. Sau khi commit thay ảnh hoặc xóa hạng, dọn ảnh upload cũ do ứng dụng tạo nếu không còn hạng nào tham chiếu. Giữ ảnh tài nguyên web. Lỗi dọn file chỉ ghi cảnh báo. |
| H16 | Lỗi kiểm tra trên form | Báo lỗi đầu tiên, đưa các giá trị về form. Nếu đã gửi ảnh phải chọn lại. Khi sửa, ID không hợp lệ trả 400, hạng không tồn tại trả 404. |
| H17 | Lưu thành công | Trở về `/room?page-index=…&saved=1`, mặc định trang 1. Chuyển hướng này không mang theo toàn bộ bộ lọc. |

### 4.3. Giảm sức chứa và đơn đã đặt

DAO khóa bản ghi hạng rồi so sánh từng giới hạn cũ và mới. Chỉ cần một giới hạn giảm là phải kiểm tra, kể cả khi tăng giới hạn khác để giữ nguyên tổng.

| Mã | Tình huống | Xử lý |
|---|---|---|
| H18 | Chỉ sửa tên, giá, mô tả, giường, ảnh, phụ thu hoặc tăng các giới hạn | Không chạy nhánh kiểm tra giảm sức chứa nếu cả C, K, I và tổng đều không giảm. |
| H19 | Giảm ít nhất một giới hạn | Xét từng dòng thuộc hạng của đơn pending/confirmed còn hiệu lực và ngày trả sau hôm nay. Xét thêm mọi đơn checked_in, kể cả khi đã đến ngày trả dự kiến. |
| H20 | Có số người lớn A và trẻ em B khi đặt | Cần 1 ≤ A ≤ C, B và số bé không âm, A + B ≤ tổng mới, số bé ≤ I và `max(0, A+B−C) ≤ K`. Đọc số bé NULL bằng getInt cho 0. |
| H21 | Dữ liệu cũ thiếu A hoặc B, chỉ biết tổng G | Chặn nếu giảm C và G > C mới, giảm tổng và G > tổng mới, giảm C hoặc K và G > C + K mới, hoặc giảm I và G − 1 > I mới. Đây là kiểm tra thận trọng khi thiếu cơ cấu khách. |
| H22 | Mọi dòng đều phù hợp hoặc không có đơn cần xét | Tiếp tục kiểm tra tên và lưu. Không bắt buộc hạng phải hết đơn mới được sửa. |
| H23 | Ít nhất một dòng không phù hợp | Trả 409, giữ nguyên hạng, hiển thị các mã đơn không trùng cùng liên kết chi tiết để admin xử lý trước khi lưu lại. Không tự hủy hay đổi hạng đơn. |

## 5. Mở bán, ngừng bán và xóa hạng

Từ menu hạng, chọn thao tác và xác nhận. Giao diện gửi POST đến `/room-type` với ID hạng, action, CSRF và thông tin trang. Khi hủy xác nhận, dữ liệu giữ nguyên.

| Mã | Tình huống | Kết quả |
|---|---|---|
| B01 | `sale` với `active=true`, có ít nhất một phòng có trạng thái lưu là available | Khóa và kiểm tra hạng, đặt IsActive = 1, chuyển về danh sách với `sale-updated=1`. Không yêu cầu có phòng trống ngay hôm nay. |
| B02 | Mở bán khi chưa có phòng hoặc tất cả phòng đều ngừng khai thác | Hạng chưa có phòng hiện ngay popup “Hạng phòng phải có ít nhất một phòng đang hoạt động để mở bán.” Nếu server phát hiện không còn phòng hoạt động sau khi xác nhận, chuyển về danh sách và hiện cùng popup. Hạng vẫn tạm ẩn. Phòng đang bảo trì theo lịch vẫn tính nếu trạng thái lưu là `available`, nhưng có thể hết chỗ trong kỳ bảo trì. |
| B03 | `sale` với `active=false` | Đặt IsActive = 0 kể cả khi còn đơn. Giữ phòng, lịch và các đơn đã tạo. Không thay đổi trạng thái vận hành từng phòng. |
| B04 | ID sai hoặc active khác chuỗi `true` hay `false` | 400. ID đúng định dạng nhưng hạng không còn khi đổi trạng thái trả 404. Gửi lại cùng trạng thái vẫn có thể thành công nếu đủ điều kiện. |
| B05 | Đổi hạng, xóa hoặc ngừng khai thác làm hạng cũ mất phòng đủ điều kiện cuối cùng | Tự chuyển hạng cũ về tạm ẩn trong giao dịch. Thêm phòng, chuyển phòng vào hạng đích hoặc mở lại phòng không tự bật bán hạng. |
| B06 | Hạng còn phòng, kể cả phòng ngừng khai thác, hoặc có bất kỳ đơn lịch sử nào | Giao diện ẩn nút xóa hạng. Muốn ngừng nhận đơn mới có thể chọn ngừng bán. |
| B07 | Không còn phòng và tổng số đơn bằng 0 | Hiện nút xóa. POST `action=delete`, DAO khóa hạng rồi xóa thật. Thành công chuyển về danh sách với `deleted=1`. |
| B08 | Nút có hiện nhưng DB còn tham chiếu | Backend dựa vào khóa ngoại. Ví dụ `DiscountRoomType` còn liên kết khuyến mãi, hoặc vừa có phòng/BookingDetail tham chiếu. SQL 547 hoàn tác và trả về danh sách với `error=in-use`. |
| B09 | Xóa với ID sai, hạng biến mất hoặc lỗi khác | ID không dương trả 400. Hạng không còn hoặc xóa lỗi chuyển về danh sách với `error=type-delete-failed`. |

## 6. Khai báo một hoặc nhiều phòng

**Luồng chính.** GET `/room?view=create` → đọc sơ đồ và hạng → chọn số lượng trên từng tầng → xem số dự kiến → chọn hạng chung, tùy chỉnh từng phòng → POST `/room?action=create` → khóa, tính lại sơ đồ, kiểm tra phiên bản và tạo cả lô.

| Mã | Tình huống | Xử lý |
|---|---|---|
| P01 | Mở từ menu của hạng | `room-type-id` chọn sẵn hạng. Danh sách lấy tất cả hạng kể cả tạm ẩn. Không có hạng hoặc hết số có thể khai báo thì khóa form và nút lưu. |
| P02 | Xác định mặt bằng | Chỉ tầng đang bật trong RoomFloor và có trong HotelRoomLayout. Tầng 1–6 lần lượt có các dải 101–110, 201–210, 301–310, 401–410, 501–510, 601–610. |
| P03 | Tính số còn đăng ký được | Lấy MaxRooms của tầng (tối đa 10 vị trí vật lý) trừ số hồ sơ đã gán tầng, thấp nhất 0. Loại mọi số đã tồn tại trên toàn khách sạn. Phòng có khách, cần dọn, bảo trì hay ngừng khai thác đều vẫn chiếm số. |
| P04 | Tầng còn số xen kẽ | Lấy theo thứ tự sơ đồ. Ví dụ đã có 101, 103 và 104 thì chọn thêm hai phòng được 102 và 105 nếu các số này chưa dùng. Không tự nhập hoặc chọn bỏ qua số đầu. |
| P05 | Chọn nhiều tầng, nhiều hạng | Duyệt tầng 1 đến 6. Mỗi vị trí lấy `type-tầng-chỉSố` từ chỉ số 0 nếu có, nếu trống dùng hạng chung. UI yêu cầu hạng chung, server vẫn có thể nhận đủ hạng riêng cho mọi vị trí. |
| P06 | Để trống hoặc chọn 0 tất cả tầng | Bỏ qua từng tầng trống hoặc 0. Nếu không còn lựa chọn, giao diện và server yêu cầu chọn số lượng. JS khóa nút trong khi gửi để tránh bấm lặp. |
| P07 | Gửi số phòng thủ công hay tên tham số ngoài danh sách cho phép | 400. Chỉ nhận action, csrfToken, room-type-id, quantity/version theo tầng 1–6 và type theo tầng với chỉ số 0–9. |
| P08 | Số lượng âm, sai định dạng, vượt 10, thiếu/sai phiên bản hoặc vượt số còn lại | Báo vượt số có thể khai báo. Tầng đã tắt hoặc không còn trong sơ đồ báo chọn tầng hợp lệ. |
| P09 | Một vị trí thiếu hạng, ID sai hoặc hạng đã bị xóa | Báo chọn hạng hợp lệ. Kiểm tra hạng tồn tại, không yêu cầu đang bán. Không lưu một phần lô. |
| P10 | Hai admin cùng mở form, một người lưu trước | Đọc lại giới hạn tầng, số đã dùng và số hồ sơ của từng tầng được chọn. Nếu không còn đủ số báo đầy, nếu phiên bản khác báo sơ đồ thay đổi. Lỗi trùng số 2601/2627 cũng báo sơ đồ thay đổi. Không tự thay số đã xem trước rồi lưu. |
| P11 | Lưu thành công | Khóa tầng, khóa các hạng theo ID, thêm từng Room với trạng thái available. Theo SQL mẫu, NeedsCleaning mặc định 0. Commit cả lô, chuyển 303 về `/room`, hiện một lần số lượng và liên kết đến từng số vừa tạo qua session. |
| P12 | Lỗi giữa lô | Rollback toàn bộ. Trả lại form với sơ đồ mới, hạng chung và các số lượng đã thu thập. Với lỗi đầy tầng hoặc đổi sơ đồ, bỏ các hạng ghi đè theo vị trí để tránh gán nhầm. Lỗi SQL khác báo không thể tạo phòng. |

## 7. Kiểm tra đơn trước khi thay đổi phòng

**Quy tắc hiệu lực.** Đơn hủy bị loại khỏi kiểm tra chiếm chỗ. Với pending, hàm `RoomOccupancySql.active` chấp nhận nếu có CreatedByUserID, hoặc HoldExpiresAt còn hạn, hoặc chưa có HoldExpiresAt và BookingDate mới hơn mốc 30 phút trước. Điều kiện trạng thái và ngày cụ thể còn tùy thao tác. Hết giữ chỗ không xóa lịch sử.

| Mã | Tình huống | Cách xử lý |
|---|---|---|
| K01 | Đổi sang hạng khác hoặc chuyển sang ngừng khai thác | Chặn nếu phòng có checked_in, hoặc pending/confirmed còn hiệu lực đã gán cố định (`IsProvisionalRoom=0`) với ngày trả sau hôm nay. Không cần đơn bắt đầu hôm nay. |
| K02 | Bảo trì có ngày bắt đầu và mở lại | Kiểm tra giao nhau với kỳ đã gán cố định theo mục 9. Đơn tương lai nằm ngoài lịch không tự động chặn. |
| K03 | Đơn pending/confirmed tạm gán phòng đang bị loại hoặc trùng lịch bảo trì | Thử xếp lại trong **cùng hạng** cho suốt kỳ ở. Có thể cập nhật RoomNumber của dòng tạm bị ảnh hưởng. Không tự chuyển khách đã nhận phòng. |
| K04 | Đơn giữ theo hạng, RoomNumber NULL | Vẫn phải chứng minh còn cách bố trí. Máy tính thử phương án nhưng không ghi số phòng cố định cho dòng chưa gán chỉ vì admin thao tác. |
| K05 | Nhiều kỳ trùng nhau | Nạp phòng có trạng thái lưu available, loại phòng bị rút, xét khoảng bảo trì, kỳ đã chiếm và thời gian trả muộn. Gom các kỳ liên quan và thử các cách xếp. Mỗi kỳ cần một phòng liên tục, không ghép đêm rời ở các phòng khác nhau. |
| K06 | Có phương án | Ghi lại những dòng tạm cần di chuyển có nguồn phòng cũ, kiểm tra chúng vẫn còn tạm gán đúng phòng. Ghi cùng giao dịch với thay đổi vận hành. |
| K07 | Không có phương án | Hoàn tác toàn bộ và trả HTTP 409. Trường `bookingIds` chứa mã đơn của nhóm kỳ lưu trú giao nhau mà hệ thống không xếp được. Nếu dòng tạm bị đổi đồng thời khiến câu lệnh cập nhật thất bại, giao dịch cũng hoàn tác và trả 500. |

**Đọc thông báo xung đột.** Khi đổi hạng, ngừng khai thác hoặc tạo/sửa lịch bảo trì, hộp thoại hiển thị khoảng ngày và các mã đơn dưới dạng `#77, #81`. Với đơn cố định, khoảng ngày trong thông báo thuộc dòng xung đột đầu tiên. Mỗi đơn trong danh sách có thể có ngày nhận và trả khác nhau. Với đơn tạm, danh sách cho biết nhóm cần rà soát. Admin kiểm tra từng đơn trước khi thử lại.

Các lỗi 409 khác như lịch bảo trì trùng nhau, phòng còn lịch mở hoặc phòng đã có lịch sử chỉ trả `message`. Riêng H23 trả trang sửa hạng kèm liên kết đến từng đơn bị ảnh hưởng.

**Ví dụ.** Hạng A có 101 và 102. Đơn tạm ở 101 từ ngày 10 đến 13. Khi bảo trì 101 từ 11 đến 12, nếu 102 trống suốt 10–13 thì có thể chuyển đơn sang 102. Nếu 102 đã có khách cố định đêm 12, việc chỉ trống đêm 11 chưa đủ. Nếu đơn ở 101 đã gán cố định thì chặn ngay khi trùng lịch, dù 102 trống.

## 8. Sửa, ngừng khai thác, mở lại và xóa phòng

**Luồng chính.** Chọn thao tác ở dòng phòng → kiểm tra nội dung hộp thoại → lưu hoặc xác nhận. JS gửi đến `/room`, nhận JSON chứa `message`. Khi thành công, đóng hộp thoại và tải lại URL hiện tại. Phòng có thể biến mất khỏi bộ lọc vừa dùng nếu đã đổi hạng hoặc trạng thái.

| Mã | Tình huống | Kết quả |
|---|---|---|
| V01 | **Sửa** → POST `update` | Chỉ đổi RoomTypeID. Giữ số, tầng, trạng thái, cờ vệ sinh và lịch theo số phòng. Hạng đích có thể tạm ẩn. |
| V02 | Gửi thêm trường như tầng, trạng thái hoặc lặp roomNumber khi sửa | 400. Thiếu hoặc sai số dương của phòng/hạng cũng 400. Phòng không còn trả 404. Hạng đích không tồn tại khi DAO kiểm tra trả 409. |
| V03 | Chọn lại hạng cũ | Vẫn có thể trả 200 vì thực hiện UPDATE, không chạy kiểm tra giảm tồn do đổi hạng. |
| V04 | Đổi hạng thực sự | Khóa hạng cũ và mới theo thứ tự ID. Kiểm tra K01. Nếu trạng thái lưu cũ available, kiểm tra cả K03–K07 cho hạng cũ. Lịch bảo trì mở không tự chặn đổi hạng. Phòng ngừng khai thác cũng có thể đổi hạng. |
| V05 | **Ngừng khai thác** → POST `retire-room` | Phải hết lịch bảo trì đang chạy và sắp tới. Nếu còn, trả 409, yêu cầu kết thúc hoặc hủy lịch trước. Sau đó kiểm tra đơn như V04. |
| V06 | Ngừng thành công | Đặt out_of_service, giữ số và lịch sử. Xét tự ẩn hạng theo B05. Gửi lại yêu cầu ngừng cho phòng đã ngừng có thể vẫn thành công nếu không có lịch mở. |
| V07 | **Mở lại** → POST `reopen-room` | Chỉ áp dụng cho `out_of_service` khi hạng còn tồn tại. Trong cùng giao dịch, đặt `Status='available'` và `NeedsCleaning=1`. Nếu `roomTypeInactive=true`, giao diện nhắc admin mở bán lại hạng khi sẵn sàng. Nếu cờ bằng `false`, chỉ báo phòng cần dọn. Trạng thái khác trả 409. |
| V08 | **Xóa** khi đã có lịch sử | Giao diện cho biết số đơn khác nhau, số lịch bảo trì, số sự kiện dịch vụ. Gợi ý ngừng khai thác nếu phòng chưa ngừng. Không có nút xác nhận xóa thật trong trường hợp này. |
| V09 | Xét lịch sử tại DB | Chặn xóa nếu số phòng khớp `BookingDetail.RoomNumber` **hoặc** `BookingDetail.AssignedRoomNumber`, kể cả khi số hiện tại đã thành NULL. Mỗi BookingID chỉ tính một lần. Một sự kiện dịch vụ hoặc một lịch bảo trì cũng đủ chặn xóa. Vẫn tính đơn hủy, lịch đã hủy và lịch đã kết thúc. Nếu lịch sử phát sinh sau khi mở hộp thoại, server trả 409. |
| V10 | Xóa phòng chưa có lịch sử | Xác nhận xóa vĩnh viễn. UI dùng DELETE `?action=delete&roomNumber=…`, servlet cũng nhận POST delete. DAO xóa có điều kiện, nếu trạng thái lưu available vẫn kiểm tra tồn hạng. Thiếu chỗ cho đơn chưa gán sẽ rollback dù nút xóa khả dụng. |
| V11 | Xóa thành công | Trả 200, giải phóng số để cấp lại nếu phù hợp sơ đồ, xét tự ẩn hạng cũ. Không bắt buộc ngừng khai thác trước khi xóa. |
| V12 | Xóa với số sai hoặc phòng đã mất | Số không phải số nguyên dương trả 400, không tìm thấy trả 404. Thông báo yêu cầu số nguyên dương. |
| V13 | Lỗi DB trong changeRoom | DAO ném SQLException, servlet ghi log và trả HTTP 500 với JSON message. Các thao tác vận hành tra phòng trước, không tìm thấy trả 404. |

## 9. Quản lý bảo trì

**Luồng chính.** Chọn **Bảo trì** trên phòng chưa ngừng khai thác → tải lịch → nhập ngày bắt đầu, ngày mở lại, lý do → lưu. Sau khi thêm, hủy hoặc kết thúc thành công, hộp thoại vẫn mở và tải lại lịch. Khi đóng, danh sách phòng được làm mới.

| Mã | Tình huống | Xử lý |
|---|---|---|
| BT01 | GET `/room?view=maintenance&roomNumber=…` | Trả ngày hiện tại `today`, ngày mở lại muộn nhất `latestReopen` và danh sách `periods` theo ngày bắt đầu. Mỗi lịch có `id`, `start`, `reopen`, `reason`, `inProgress`. Chỉ lấy lịch chưa hủy, chưa kết thúc và còn ngày mở lại sau hôm nay. Phòng không tồn tại trả 404. |
| BT02 | POST `schedule-maintenance` | Giao diện nhận dd/mm/yyyy, chuyển sang yyyy-MM-dd cho starts-on và reopens-on. Sai định dạng bị JS chặn hoặc server trả 400 khi không phân tích được ngày. |
| BT03 | Kiểm tra ngày và lý do | Lịch mới phải bắt đầu từ hôm nay trở đi. Khi sửa lịch đang chạy, giữ ngày bắt đầu cũ dù đã qua. Ngày mở lại phải sau cả hôm nay và ngày bắt đầu, tối đa `today.plusYears(1)` tính cả ngày giới hạn. Lý do phải có nội dung và dài tối đa 250 ký tự. Vi phạm tại DAO trả 409. |
| BT04 | Phòng đã ngừng hoặc trùng lịch chưa đóng | 409. Hai khoảng trùng nếu ngày bắt đầu cũ trước ngày mở lại mới và ngày mở lại cũ sau ngày bắt đầu mới. Cho phép nhiều lịch không giao nhau. |
| BT05 | Hai lịch liền nhau | Lịch 10–13 chặn ngày 10, 11, 12. Lịch sau được bắt đầu ngày 13. Nếu không có lịch tiếp theo thì ngày 13 hết hiệu lực tự động, không cần bấm mở phòng. |
| BT06 | POST update-maintenance với maintenance-id | Khóa lịch đang chạy hoặc sắp tới, giữ nguyên ngày bắt đầu, sửa ngày mở lại và lý do. Loại chính lịch đang sửa khi kiểm tra trùng. Xét đơn và tồn cho thời gian còn lại, ngày mở lại phải sau hôm nay và ngày bắt đầu, trong một năm từ hôm nay. Cập nhật và dời đơn tạm trong cùng giao dịch, lỗi hoàn tác cả hai. |
| BT07 | Đơn gán cố định pending, confirmed, checked_in còn hiệu lực giao với lịch | 409 kèm khoảng ngày và bookingIds. Kiểm tra ngày nhận trước ngày mở lại và ngày kết thúc hiệu lực sau ngày bắt đầu. Có tính thời gian gia hạn lưu trú còn hiệu lực khi khớp ngày trả. |
| BT08 | Bắt đầu hôm nay và khách đã nhận phòng, ngày nhận không sau hôm nay | Vẫn chặn khi khách chưa checkout kể cả ngày trả dự kiến là hôm nay hoặc đã qua. Lịch tương lai sau kỳ ở có thể được phép. |
| BT09 | Khách được duyệt trả muộn | Xét giờ trả đã duyệt cộng thời gian dọn. Nếu ảnh hưởng đến giờ nhận phòng, khoảng bị chiếm có thể kéo dài. Lịch bảo trì giao với khoảng chặn trên phòng bị từ chối 409. |
| BT10 | Tạo hoặc sửa lịch hợp lệ | Ghi lịch, tính lại số phòng còn đáp ứng được và thử chuyển đơn tạm theo K03–K07. Thành công trả 200 rồi tải lại danh sách lịch. Nếu không đủ phòng, hoàn tác cả lịch lẫn việc chuyển đơn. Khi sửa thất bại, lịch cũ vẫn có hiệu lực. |
| BT11 | Hủy lịch tương lai | POST `cancel-maintenance` với đúng phòng và `maintenance-id` khi ngày bắt đầu > hôm nay. Ghi `CancelledAt` theo UTC và giữ lịch sử. Vì bảo trì chưa bắt đầu, giữ nguyên `NeedsCleaning`. Phòng sạch vẫn sạch, phòng đang cần dọn vẫn cần dọn. |
| BT12 | Kết thúc sớm | POST `end-maintenance` khi ngày bắt đầu ≤ hôm nay < ngày mở lại. Ghi `EndedAt` theo UTC và đặt `Room.NeedsCleaning=1` trong cùng giao dịch. Khi thành công, lịch ngừng chặn phòng và giao diện báo **Cần dọn** như V07. Giữ nguyên vị trí các đơn tạm đã dời. Nếu lịch không còn hợp lệ, trả 409 và giữ nguyên cờ vệ sinh. Nếu ghi cờ thất bại, hoàn tác cả giao dịch và trả 500. |
| BT13 | Không tìm được đúng phòng hoặc lịch | Phòng không tồn tại trả 404. Khi sửa, thiếu `maintenance-id` hoặc ID không phải số nguyên dương trả 400. ID dương không thuộc phòng, lịch đã đóng hoặc hết hạn trả 409. Khi hủy hoặc kết thúc, ID không hợp lệ hay sai thời điểm đều trả 409. |
| BT14 | Lỗi SQL khi tải, tạo, sửa, hủy hoặc kết thúc lịch | Trả HTTP 500 với JSON chứa `message`. Giao diện giữ hộp thoại và báo lỗi. Khi gửi thay đổi mà phản hồi không phải JSON, giao diện cảnh báo phiên có thể đã hết hạn và đề nghị tải lại. |

### Sửa hoặc gia hạn một lịch đã có

1. Vào **Bảo trì** của phòng, chọn **Sửa lịch** ở đúng dòng. Form nạp ngày bắt đầu, ngày mở lại và lý do. Ngày bắt đầu chỉ đọc.
2. Sửa ngày mở lại hoặc lý do. Chọn **Hủy sửa** để bỏ nội dung vừa nhập mà vẫn giữ lịch. Nút **Hủy lịch** ở dòng lịch tương lai sẽ hủy chính lịch đó.
3. Chọn **Cập nhật lịch**. Trình duyệt gửi POST `/room?action=update-maintenance&roomNumber=…` kèm `maintenance-id`, `reopens-on`, `reason` và header CSRF. Server đọc lại ngày bắt đầu từ bản ghi đã khóa.
4. Hệ thống kiểm tra lịch khác, đơn cố định, trả muộn và khả năng xếp lại các đơn tạm. Nếu lịch đã bắt đầu, phần kiểm tra đơn tính từ hôm nay. Muốn thay đổi ngày bắt đầu, admin cần xử lý lịch cũ rồi tạo lịch khác.

Ví dụ, ngày 14/12/2026 có thể gia hạn lịch đang chạy đến hết giới hạn mở lại ngày 14/12/2027. Ngày 15/12/2027 vượt giới hạn. Với ngày hiện tại là 29/02/2028, ngày mở lại muộn nhất là 28/02/2029. Nếu cần đóng lâu hơn, xử lý các lịch còn mở trước khi chọn **Ngừng khai thác**.

## 10. Những điểm cần chú ý khi đối chiếu giao diện và dữ liệu

| Điểm đối chiếu | Hành vi hiện tại |
|---|---|
| Form tạo và sửa hạng | Cùng giới hạn theo mục 4.1. Tổng khách chỉ đọc, được JS và server tính lại theo C + K. |
| Tầng 6 | SQL mẫu đặt MaxRooms = 10 như năm tầng còn lại. Khi giảm MaxRooms, hồ sơ hiện có vẫn được giữ, chỉ giới hạn số phòng mới. |
| Nhãn trẻ em trên thẻ hạng | Thẻ hiển thị MaxChildren. Đây là số suất bổ sung. Với một người lớn, trẻ có thể chiếm chỗ tiêu chuẩn còn dư. |
| Có lịch sử và có đơn bị ảnh hưởng | Kiểm tra xóa phòng nhìn vào liên kết lịch sử theo số phòng. Kiểm tra tồn nhìn cả đơn chưa gán. Vì vậy không có lịch sử vẫn có thể thiếu tồn, và hết đơn hiệu lực vẫn có thể bị chặn xóa. |
| Chọn thao tác khi phòng cuối cùng tạm đóng | Bảo trì theo lịch vẫn giữ điều kiện mở bán của hạng. Ngừng khai thác phòng cuối đủ điều kiện làm hạng tự ẩn. Khi đưa phòng trở lại, kiểm tra và mở bán hạng riêng. |
| Tổng đơn hiệu lực và giảm sức chứa | Cùng dùng định nghĩa đơn hiệu lực gồm checked_in và pending/confirmed đủ điều kiện. Không dùng riêng con số trên giao diện để suy ra thao tác có bị chặn hay không. |

## 11. Cập nhật cơ sở dữ liệu

| Trường hợp | Cách thực hiện |
|---|---|
| Khởi tạo mới | Dùng [HotelDB_13.12.sql](../../HotelDB_13.12.sql) đã cập nhật. Sáu tầng có giới hạn 10 phòng mỗi tầng. Ràng buộc `CK_Room_Status` chỉ nhận `available` và `out_of_service`. |
| Nâng cấp DB đang dùng | Kiểm tra đã áp dụng [room_operations.sql](../src/main/resources/db/room_operations.sql) và [room_lifecycle.sql](../src/main/resources/db/room_lifecycle.sql). Chọn đúng database đích rồi chạy [admin_room_management.sql](../src/main/resources/db/admin_room_management.sql) một lần. |
| Migration báo lỗi 51001 | Giao dịch đã hoàn tác. Xác định các phòng lưu `maintenance` thiếu lịch đang hiệu lực theo ngày Việt Nam. Bổ sung ngày và lý do bảo trì thực tế rồi chạy lại. Một lịch chỉ bắt đầu trong tương lai không đáp ứng điều kiện này. |

Khi nâng cấp thành công, phòng bảo trì kiểu cũ chuyển sang `available` và vẫn bị chặn theo lịch hiện hành. Script chỉ đổi `MaxRooms` của tầng 6 từ 1 thành 10. Nếu khách sạn chủ động giới hạn tầng 6 ở một phòng, cần xem lại cấu hình này trước khi chạy.

## 12. Phạm vi kiểm thử ngày 14/12/2026

Maven đã đóng gói thành công. Tomcat Jasper biên dịch được ba trang danh sách phòng, tạo phòng và form hạng. Cả 7 chương trình kiểm thử độc lập đều đạt khi chạy trực tiếp. Các kiểm tra tích hợp SQL dùng database tạm.

| Chương trình | Nội dung đã kiểm tra |
|---|---|
| [LateCheckoutIntegrationCheck](../src/test/java/dao/LateCheckoutIntegrationCheck.java) | Giới hạn và phiên bản tầng, mở lại phòng cần dọn, chặn xóa theo số đã gán, giảm sức chứa với khách đang ở, mã đơn xung đột, sửa lịch, dời đơn tạm và hoàn tác khi thiếu phòng. BT11–BT12 kiểm tra cờ vệ sinh khi hủy, kết thúc sớm, gửi lại yêu cầu và hoàn tác khi lỗi ghi cờ. |
| [RoomMaintenanceCheck](../src/test/java/dao/RoomMaintenanceCheck.java) | Ngày giới hạn trong năm nhuận, ngày bắt đầu, ngày mở lại, độ dài và nội dung lý do khi tạo hoặc sửa lịch. |
| [RoomOperationCheck](../src/test/java/controller/RoomOperationCheck.java) | Giả lập lỗi SQL khi mở lại phòng để kiểm tra JSON 500 và kiểm tra dọn ảnh upload cũ trong thư mục tạm. |
| Các bộ kiểm tra liên quan | [Phân quyền](../src/test/java/util/RolePermissionCheck.java), [thông báo](../src/test/java/dao/StaffNotificationIntegrationCheck.java), [chi phí lưu trú](../src/test/java/dao/StayChargeIntegrationCheck.java) và [thanh toán ví](../src/test/java/dao/WalletBookingPaymentIntegrationCheck.java). |

Đã kiểm tra phép tính C + K và trạng thái ô phụ thu bằng JavaScript trên cả hai form. Chưa kiểm thử trực tiếp trên trình duyệt hoặc áp dụng migration lên DB chính. 101 mã tình huống là danh mục nghiệp vụ, chưa có kiểm thử tự động riêng cho từng mã.

## 13. Nguồn để tra cứu

- [AuthenticationFilter](../src/main/java/filter/AuthenticationFilter.java) và [AuthSupport](../src/main/java/util/AuthSupport.java) kiểm tra phiên, quyền và CSRF.
- [RoomServlet](../src/main/java/controller/RoomServlet.java) và [RoomDAO](../src/main/java/dao/RoomDAO.java) xử lý danh sách, tạo lô, đổi hạng, vận hành, bảo trì và xóa.
- [RoomTypeServlet](../src/main/java/controller/RoomTypeServlet.java), [RoomTypeDAO](../src/main/java/dao/RoomTypeDAO.java), [RoomTypeValidator](../src/main/java/util/RoomTypeValidator.java) và [RoomTypeImageServlet](../src/main/java/controller/RoomTypeImageServlet.java) xử lý hạng và ảnh.
- [HotelRoomLayout](../src/main/java/model/HotelRoomLayout.java), [RoomTypeInventory](../src/main/java/dao/RoomTypeInventory.java), [RoomOccupancySql](../src/main/java/util/RoomOccupancySql.java) và [OnlineStayPolicy](../src/main/java/util/OnlineStayPolicy.java) quy định sơ đồ, cách xếp phòng, thời gian chiếm chỗ và sức chứa.
- [Danh sách](../src/main/webapp/WEB-INF/room/room.jsp), [tạo phòng](../src/main/webapp/WEB-INF/room/create.jsp), [form hạng](../src/main/webapp/WEB-INF/roomType/form.jsp), [trường tạo hạng](../src/main/webapp/WEB-INF/roomType/create-fields.jspf), [hộp thoại](../src/main/webapp/WEB-INF/room/room-lifecycle.jspf) và [JavaScript vận hành](../src/main/webapp/assets/js/admin-room-lifecycle.js) thể hiện thao tác trên trình duyệt.
