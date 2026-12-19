# Rà soát RDS phần phòng và đặt phòng

Ngày 19/12/2026 · RDS_My_Part_Updated.docx · Nhánh ThanhDat, HEAD 29c0014 và các thay đổi chưa commit tại thời điểm đọc.

**Chưa nên nộp nguyên bản.** Phần cần sửa trước là điều kiện để bán hạng phòng, thời điểm gán số phòng, hạn khách tự hủy và trạng thái vệ sinh khi đưa phòng vào khai thác lại. Đây đều là các điểm có thể kiểm chứng bằng tình huống cụ thể khi demo.

Phạm vi gồm phần chữ, bảng và SQL của 15 UC trong II và III. Đối chiếu tĩnh với Java, JSP, JavaScript, HotelDB_Finall.sql và script online_type_only.sql. Chưa chạy hệ thống với SQL Server, xác minh script đã triển khai, so ảnh màn hình hay kiểm tra dàn trang Word. Các câu tiếng Anh bên dưới mô tả hành vi hiện có. Nhóm cần xác nhận chính sách mong muốn nếu có khác biệt với code.

## 1. Các đoạn cần sửa trước khi review

### UC-14 và UC-18 — Khách đặt hạng phòng, lễ tân gán số phòng

UC-14 POST-1, bước 7, BR-34, BR-37 và SQL số 10 vẫn ghi giữ phòng vật lý tạm. UC-18 BR-UC18-1 tiếp tục mô tả ẩn số phòng tạm. Với đơn online mới, lúc này chưa có số phòng để ẩn. Mỗi phòng đã chọn có một dòng ghi hạng phòng, khách và giá. Số lượng còn có thể bán giảm trong thời gian giữ chỗ.

**POST-1 đề xuất**

> The customer has a pending booking and a pending wallet payment request. The hotel holds the requested number of rooms by room type for 15 minutes. Each reserved room has a recorded guest breakdown and nightly rate. Reception assigns physical room numbers at check-in.

**UC-18 đề xuất**

> Before room assignment, the customer sees the booked room type and a notice that reception will assign the room at check-in. After assignment, the customer can see the assigned room number.

Ở III, sửa mô tả BookingDetail và SQL số 10. Tham số thứ ba RoomNumber nhận NULL, IsProvisionalRoom bằng 0. Bỏ mô tả chọn số phòng khi tạo đơn. Ghi rõ thời điểm kết thúc UC-14 là lúc bàn giao cho UC-20. Nếu thanh toán sau đó thất bại, không thể suy ra đơn đã bị xóa. Khi gửi lại cùng yêu cầu đã tạo thành công, hệ thống mở thanh toán của đơn cũ.

Nguồn liên quan gồm BookingDAO.java dòng 186–246, BookingConfirmationServlet.java dòng 80–85 và 168–179, online_type_only.sql dòng 9–18.

### UC-19 — Hạn tự hủy và tiền hoàn là hai quyết định riêng

PRE-2 và BR-39 đang giới hạn đến hết ngày nhận phòng. Đối với đơn online theo chính sách cọc, điều kiện thực tế tính theo ngày nhận phòng sớm nhất, giờ khách sạn. Mốc này áp dụng cho cả lựa chọn trả trước 50% và 100%. Đơn hết hạn giữ chỗ hoặc đã nhận phòng không đủ điều kiện.

> A customer may cancel their own active online booking while it is pending or confirmed. For bookings under the online deposit policy, cancellation closes at noon on the day after the earliest scheduled check-in date, in hotel local time. For other eligible online bookings, cancellation closes at the start of the check-in date.

> Under the online deposit policy, cancellations made at least seven calendar days before check-in receive a full refund of verified payments. For later eligible cancellations, the wallet refund equals the amount paid above the required deposit, with a minimum refund of zero. The deposit is half the booking total after discounts, rounded to the nearest whole VND with halves rounded up.

Với đơn online đủ điều kiện không thuộc chính sách cọc, code hoàn toàn bộ số đã trả. Ghi rõ nhánh này nếu nhóm vẫn hỗ trợ dữ liệu cũ. Cập nhật điều kiện hiện nút Hủy tại UC-17/18. Đừng dùng mốc no-show để khẳng định mọi đơn đều được giữ đến trưa hôm sau.

Nguồn liên quan gồm BookingDAO.java dòng 945–1005 và 1288–1317, OnlineStayPolicy.java dòng 18–22 và 41–63, booking-policy-items.jspf dòng 12–16.

### UC-57 — Mở lại phòng và xác nhận vệ sinh

POST-2, 57.1 bước 2 và 4, Other Information, UI, Database Access và SQL số 6 đang cùng ghi tự động sạch. Cần cập nhật đồng thời.

> When reopening a room, the administrator selects Needs Cleaning (default) or Clean. The room returns to service with the selected housekeeping status. Reopening a room does not automatically resume sales of its room type.

> If the housekeeping selection is missing or invalid, the system leaves the room out of service and asks the administrator to select a valid status.

Trong III thay giá trị cố định NeedsCleaning = 0 bằng tham số theo lựa chọn. Bổ sung thao tác **Xác nhận đã dọn** trên panel UC-55 và liên kết đến luồng cập nhật thích hợp. Chỉ phòng đang khai thác, trống và cần dọn mới được xác nhận. Khi thành công, hệ thống ghi nhận sự kiện vệ sinh cùng người thực hiện. Sự kiện này cũng ảnh hưởng đến quyền xóa tại UC-58.

Nguồn liên quan gồm room-lifecycle.jspf dòng 17–24, admin-rooms.jspf dòng 262, RoomServlet.java dòng 861–875, RoomDAO.java dòng 259–272, 347 và 841–845.

### UC-68 và UC-69 — Điều kiện mở bán

UC-68 nên ghi rõ trạng thái ban đầu trong POST-1. UC-69 nhánh 69.2, 69.2.E1, BR-59 và SQL số 5 thiếu điều kiện thiết bị.

> A newly created room type is paused for sale. An administrator may open it for sale only when it has at least one room in operation and at least one configured equipment item. If either requirement is missing, the system keeps sales paused and identifies all missing requirements.

Trong III thêm quyền đọc RoomTypeEquipment và phép kiểm tra tồn tại theo RoomTypeID. Thể hiện cả ba thông báo thiếu phòng, thiếu thiết bị, thiếu cả hai. Không áp điều kiện thiết bị này vào truy vấn trang chủ nếu code chỉ kiểm tra lúc mở bán.

Nguồn liên quan gồm RoomTypeDAO.java dòng 118–153 và 197, admin-type-actions.jspf dòng 7–9 và 31–34, room.jsp dòng 367.

### UC-03, UC-04 và UC-14 — Hiển thị hạng phòng khác với khả năng đặt

BR-15 và POST-2 của UC-04 loại hạng hết phòng nhưng chính UI Design có nhãn Sold Out. Phòng đang khai thác vẫn có thể đã được đặt hết trong kỳ khách chọn.

> Search results include room types open for sale that fit the requested party per room. The system shows the remaining quantity for the selected dates. A sold-out room type remains visible, but the visitor cannot add it to the cart. The visitor also cannot add more rooms than the remaining quantity.

Tách bốn bước khi trình bày với mentor. Trang chủ xét hạng đang mở bán có phòng đang khai thác. Popup trang chủ tính tồn đêm nay. Kết quả tìm tính theo kỳ khách chọn. Khi xác nhận phải kiểm tra lại vì giỏ chưa giữ chỗ.

SQL số 4 UC-03, số 5 UC-04 và số 8 UC-14 chỉ xét đơn khác cancelled giao ngày. Sửa phần thiết kế để phản ánh giữ chỗ chưa gán, phòng đã gán, thời điểm kết thúc lưu trú, khách không đến, trả muộn và thời gian dọn. Ghi rõ cách kiểm tra khả năng xếp đủ phòng cho toàn kỳ ở phần xử lý sau truy vấn. Không thể tính đúng chỉ bằng đếm dòng SQL giao ngày.

Nguồn liên quan gồm RoomTypeDAO.java dòng 22–54, DetailsServlet.java dòng 56–64, RoomDAO.java dòng 103–114, RoomServlet.java dòng 287–304, room.jsp dòng 231–232 và 285, RoomTypeInventory.java dòng 30–71, 84–95 và 126–145.

## 2. Các điểm cần đồng bộ tiếp

| UC | Nhận xét và cách sửa | Đối chiếu |
|---|---|---|
| 02 | Điều kiện mở bán, có phòng đang khai thác và sắp giá tăng dần khớp. Thay “available” bằng “in operation” khi nói về điều kiện lên danh mục để tránh hiểu là còn trống đêm nay. | HomeServlet.java 30, RoomTypeDAO.java 22–54 |
| 14 | PRE-2 yêu cầu đăng nhập ngay từ đầu nhưng bước 1 và E1 cho phép khách vãng lai. Nếu giữ phạm vi từ lúc chọn phòng, ghi Guest được lập giỏ, Customer mới được xác nhận. Chuyển điều kiện đăng nhập đến bước 3. | RoomServlet.java 405–440, BookingConfirmationServlet.java 40–90 |
| 14 | Bổ sung nhánh Bỏ phòng ngay tại màn xác nhận. Nếu còn phòng, giữ thông tin đã nhập và lựa chọn thanh toán, tính lại báo giá. Bỏ phòng cuối thì quay lại chọn phòng. | booking-confirmation.jsp 172–174, BookingConfirmationServlet.java 94–121 |
| 14 | E5 đang buộc mọi ca đổi giá về chọn phòng. Khi làm mới được giá hoặc voucher thay đổi, hiển thị báo giá để khách xem và xác nhận lại. Chỉ khóa xác nhận khi còn xung đột chưa giải quyết. | BookingConfirmationServlet.java 152–161 và 188–213, booking-confirmation.jsp 41–65 và 287 |
| 04, 17, 18 | SQL hết hạn đơn thiếu hoàn lượt voucher. Với thanh toán pending gắn voucher thuộc đơn online đã hủy có mã yêu cầu, hệ thống chuyển thanh toán sang failed và trả lại số lượt. SQL còn có nhánh 30 phút cho bản ghi cũ thiếu hạn giữ chỗ. Đối chiếu lại quyền cập nhật Payment và Discount. | BookingDAO.java 1428–1457, RoomServlet.java 269, HistoryServlet.java 194 |
| 17, 18 | Đã thấy giới hạn 5 đơn/trang và 5 nhóm trạng thái khớp. Khi mô tả chi tiết, tách số đã thu, số hoàn, số giữ lại và số còn phải thu. Không dùng trạng thái đơn thay cho trạng thái thanh toán. | HistoryServlet.java 40–55 và 246–315 |
| 54, 55, 58 | SQL lịch sử, đếm và bảo vệ xóa phải xét (IsProvisionalRoom = 0 AND RoomNumber khớp) OR AssignedRoomNumber khớp. Với xóa, kiểm tra thêm lịch sử dịch vụ và tồn còn đủ. Không hứa luôn có thể ngừng khai thác thay cho xóa nếu vẫn vướng đơn. | RoomDAO.java 195–203, 290, 808–820 |
| 54 | Thêm nhãn Chờ sửa thiết bị trên ô phòng. Có điểm cần nhóm xác nhận trong code. Bộ đếm Sẵn sàng xét trống và sạch, còn ô phòng ưu tiên báo chờ sửa. Một phòng trống sạch đang chờ sửa có thể được đếm là sẵn sàng. | admin-rooms.jspf 144, RoomServlet.java 492–496 |
| 56 | Số tầng 1–6 là dữ liệu hiện có. Quy tắc nên ghi các tầng đang hoạt động theo cấu hình, mỗi tầng có giới hạn riêng. Schema cho phép số tầng 1–9. | RoomDAO.java 655–682, HotelDB_Finall.sql 2478–2483 và 3891 |
| 68, 69 | Các giới hạn tên, mô tả, giá, giường và sức chứa khớp. Khi giảm số giường, bất kỳ lượt ở thuộc phạm vi kiểm tra đều chặn. Khi giảm sức chứa, xét nhóm khách có còn phù hợp. | RoomTypeValidator.java 14–32, RoomTypeDAO.java 260–288 |
| 68, 69, 70 | Không cam kết lưu và xóa tệp ảnh luôn thành công cùng giao dịch dữ liệu. Dọn ảnh có thể lỗi riêng. UC-70 cần nêu tác động xóa liên kết thiết bị theo khóa ngoại, không xóa danh mục thiết bị. | RoomTypeServlet.java 327–366, RoomTypeDAO.java 324–366, HotelDB_Finall.sql 3606–3608 |

## 3. Chuẩn viết phần II và III

1. **Một mã BR có một nghĩa.** BR-51 ở UC-14 là kế hoạch thanh toán, ở UC-18 là bảo toàn giá lịch sử. BR-37 cũng được định nghĩa lại nhiều lần. Đối chiếu danh mục BR chung trước khi cấp mã. Trong bảng a chỉ dẫn mã, bảng b chỉ định nghĩa quy tắc riêng. Không tự đổi mã chung khi chưa kiểm tra bản nhóm.
2. **Viết kết quả mà người dùng kiểm chứng được.** Chuyển lock, draft key, CSRF, database transaction, tên cột và câu truy vấn sang III. Ví dụ thay “locks and verifies” bằng “If the last room has already been reserved, the system shows the remaining quantity and creates no booking.”
3. **Gắn ngoại lệ đúng bước.** Nếu UC-58/70 đặt điều kiện không còn tham chiếu ở PRE, nói rõ lịch sử hoặc liên kết mới phát sinh sau khi mở hộp thoại. Nếu người dùng vẫn có thể yêu cầu xóa khi đang có liên kết, chuyển kiểm tra đó vào luồng xử lý.
4. **Phân biệt chính sách và cách hiển thị.** Tách quyền Review/Pay khỏi sắp xếp và phân trang trong BR-UC17-1. Mốc 15 phút, 7 ngày và 12 giờ trưa hôm sau trả lời ba câu hỏi khác nhau. Ghi thời điểm bắt đầu và kết quả tại biên.

## 4. Ca kiểm thử đề xuất khi demo

Đây là kết quả mong đợi theo code đã đọc, chưa phải biên bản chạy thử.

| Tình huống | Kết quả cần quan sát |
|---|---|
| Có một phòng đang khai thác nhưng đã kín lịch | Hạng vẫn hiện, báo hết phòng, không thêm được vào giỏ. |
| Hai khách cùng xem phòng cuối rồi lần lượt xác nhận | Giỏ chưa giữ chỗ. Chỉ một đơn mới giữ được suất cuối, chưa có số phòng. |
| Thay đổi giá khi khách đang xem xác nhận | Nếu làm mới được giá, khách thấy báo giá mới và quyết định lại. Không tự chấp nhận giá mới. |
| Đơn online có voucher hết hạn chưa thanh toán, sau đó tải lịch sử hai lần | Đơn chuyển sang hủy, lượt voucher đã giữ được trả đúng một lần. |
| Nhận ngày 20/12, tổng sau giảm 1.000.000 đồng, đã trả đủ, hủy ngày 13/12 hoặc 14/12 | Hai đơn thử tương ứng hoàn 1.000.000 và 500.000 đồng. Nếu chỉ cọc 500.000 và hủy ngày 14/12 thì hoàn 0 đồng. |
| Hai đơn đã xác nhận theo chính sách cọc, chưa nhận phòng ngày 20/12, thử hủy ngày 21/12 lúc 11 giờ 59 và 12 giờ | Trước trưa còn được tự hủy nếu đủ điều kiện. Đúng trưa đã hết hạn. |
| Mở lại phòng theo mặc định rồi xác nhận đã dọn | Phòng trở lại khai thác ở trạng thái cần dọn. Khi đủ điều kiện và xác nhận, phòng chuyển sạch và có lịch sử dịch vụ. |
| Mở bán hạng lần lượt thiếu phòng, thiếu thiết bị, thiếu cả hai, đủ cả hai | Ba ca đầu báo đúng điều kiện thiếu. Ca cuối cho phép mở bán. |
