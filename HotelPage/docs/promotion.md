# Promotion – luồng nghiệp vụ và xử lý voucher

Phân tích mã nguồn trong workspace ngày 13/12/2026, Git HEAD `b08de5e`, đối chiếu cả [bản SQL ngày 13/12](../../HotelDB_13.12.sql) và [migration voucher](../src/main/resources/db/voucher_campaign.sql). Đây là kết quả đọc code, chưa chạy thử với SQL Server hoặc payOS. Các mã P, Q và T dưới đây dùng để tra cứu trong tài liệu này.

**Ba thời điểm cần phân biệt** — Xem ưu đãi chỉ cho biết mã đang mở. Chọn mã cho biết số tiền dự kiến của một đơn. Chỉ khi tạo giao dịch chờ hoặc ghi nhận thu tiền thì hệ thống mới trừ lượt. Một giao dịch chờ đã giữ lượt có thể hoàn tất sau khi admin tắt mã.

## 1. Ai làm được gì?

| Người dùng | Thao tác và kết quả |
|---|---|
| Khách chưa đăng nhập và người dùng đã đăng nhập | Xem, sắp xếp, sao chép ưu đãi công khai và đi đến đặt phòng (P01). |
| Customer | Chọn hoặc bỏ một mã cho đơn của mình, xem giá, cọc hoặc trả đủ, xem lịch sử (P06–P08, P12). |
| Staff | Xem danh sách và chi tiết voucher (P02). Thêm, đổi, gỡ mã cho đơn offline, thu tiền mặt hoặc QR (P09–P11). Có thể thu số dư đơn online đã xác nhận, không áp mã mới vào số dư. |
| Admin | Xem, tạo, sửa, bật, tắt, ngừng áp dụng voucher (P02–P05). Bộ lọc tuyến thu tiền tại quầy chỉ cho Staff dù tầng truy cập dữ liệu có chấp nhận Admin. |
| Hệ thống và payOS | Tính lại giá, giữ lượt, đối soát, chốt giảm giá hoặc trả lượt, xử lý hết hạn (P07, P11–P12). |

## 2. Xem và quản lý chương trình

### P01. Khám phá ưu đãi

1. Mở **Ưu đãi** (`/promotions`). Hệ thống lấy ngày hiện tại theo `Asia/Ho_Chi_Minh`. Ngày xét là ngày tra cứu hoặc áp mã, không phải ngày nhận phòng. Không có điều kiện bắt buộc kỳ nghỉ nằm trong thời gian khuyến mãi.
2. Chỉ lấy mã đang bật, còn lượt, tỷ lệ dương, trần giảm để trống hoặc từ 1 đồng, đã đến ngày bắt đầu và chưa qua ngày kết thúc. Hai ngày biên đều hợp lệ. Dữ liệu cũ có thể thiếu một hoặc cả hai mốc, bỏ qua mốc trống.
3. Hiện số mã, tên chương trình hoặc mã, tỷ lệ thực dùng, số lượt còn, mức tối thiểu, trần, thời hạn. Mã có tên hiển thị thêm mã và giới hạn mỗi tài khoản. Trang chỉ ghi áp dụng theo hạng, không liệt kê cụ thể từng hạng. Chưa kiểm tra đơn, hạng phòng hay lịch sử của khách tại đây.
4. Mặc định giảm cao nhất trước, bằng nhau thì ID mới hơn trước. Từ hai mã, JavaScript cho đổi sang sắp hết hạn trước (thiếu ngày xếp cuối) hoặc tối thiểu thấp nhất trước (trống tính 0).
5. **Sao chép mã** ghi vào clipboard. Nếu bị từ chối, trình duyệt chọn đoạn mã để khách tự sao chép. Thiếu JavaScript thì nút sao chép và bộ sắp xếp vẫn ẩn. **Đặt phòng** mở `/booking` và không tự gắn mã.
6. Hết mã thì hiện “Hiện chưa có ưu đãi nào” và **Tìm phòng**. Lỗi SQL cũng trả về danh sách rỗng sau khi ghi log nên giao diện không phân biệt hai tình huống.

### P02. Tra cứu nội bộ

- Mở `/discounts` hoặc `?view=list`. Danh sách lấy mọi mã chưa lưu trữ theo ID giảm dần, gồm cả mã tắt, chưa tới ngày, hết hạn và hết lượt. Hiện mã, tên, nhóm, còn/tổng, %, thời gian, tối thiểu, trần và trạng thái. Nhãn hoạt động chỉ phản ánh công tắc. Chưa có tìm kiếm, lọc hay phân trang trong màn hình này.
- **Chi tiết** mở `?view=detail&id=…`, cho xem nhóm, số lượt còn, % thực áp dụng, ngày, tối thiểu, trần và trạng thái. Không hiển thị danh sách hạng phòng hay hạn mức mỗi khách. Admin có thể chuyển sang sửa. Tra cứu theo ID vẫn đọc được mã đã lưu trữ, trong khi màn sửa từ chối.
- Tài khoản phải hoạt động. Chưa đăng nhập được chuyển tới đăng nhập, sai quyền bị chặn. Staff chỉ được GET danh sách và chi tiết. Mọi POST quản trị kiểm tra CSRF, thiếu hoặc sai trả 403.

### P03. Tạo voucher

Admin mở **Tạo**, hệ thống lấy các hạng phòng đang hoạt động theo tên và ID. Mặc định bật mã và giới hạn một lượt/khách. Admin nhập thông tin, chọn hạng, xác nhận nếu cần rồi lưu. Hệ thống kiểm tra lại, tạo voucher và toàn bộ liên kết hạng phòng trong một giao dịch. Thành công quay về danh sách. Lỗi một liên kết sẽ hoàn tác cả mã. Khi dữ liệu sai, form hiển thị lỗi để sửa và gửi lại.

| Quy tắc | Dữ liệu được chấp nhận | Trường hợp bị chặn hoặc cảnh báo |
|---|---|---|
| Q01 – Mã | 4–20 chữ cái ASCII hoặc chữ số, lưu in hoa | Bỏ trống, dấu cách kể cả đầu/cuối, ký tự có dấu, gạch nối, gạch dưới đều không hợp lệ. Mã chỉ cần duy nhất trong nhóm đang bật theo chỉ mục SQL. |
| Q02 – Tên | Sau khi bỏ khoảng trắng hai đầu dài 5–100 ký tự | Không nhận ký tự điều khiển. |
| Q03 – Tổng lượt | Số nguyên 1–100.000 | Tạo mới thì toàn bộ là lượt còn. Khi sửa xem P04. |
| Q04 – Mỗi khách | Số nguyên 1–10 | Khi tạo không được vượt tổng lượt. Khi sửa chỉ kiểm tra 1–10. |
| Q05 – Tỷ lệ | Giá trị nguyên 1–100% | Trên 20% bắt buộc có trần. Trên 30% còn phải xác nhận. Đúng 20% có thể bỏ trần, đúng 30% không cần xác nhận. |
| Q06 – Tiền phòng tối thiểu | Trống hoặc số không âm chia hết cho 1.000 | 0 tương đương không yêu cầu. Không kiểm tra ngưỡng bằng tiền thiết bị. |
| Q07 – Giảm tối đa | Nếu nhập phải là số nguyên từ 10.000 đồng | Trần lớn hơn mức tối thiểu chỉ cảnh báo. Trần không bắt buộc chia hết cho 1.000. |
| Q08 – Định dạng tiền | Tối đa 16 chữ số, tối đa 9.999.999.999.999.999 đồng. Có thể dùng dấu chấm phân nhóm nghìn đúng vị trí | Không nhận số âm, phần lẻ, dấu phẩy hoặc phân nhóm sai. |
| Q09 – Ngày | Cần cả hai ngày hợp lệ. Bắt đầu từ hôm nay trở đi, kết thúc từ ngày bắt đầu trở đi | Tạo trong cùng ngày được nếu 23 giờ 59 phút 59 giây của ngày kết thúc vẫn ở tương lai. |
| Q10 – Hạng phòng | Ít nhất một hạng còn hoạt động khi ghi dữ liệu | ID sai, hạng vừa bị tắt hoặc biến mất làm lưu thất bại. Khi tạo ID lặp được gộp, khi sửa bị từ chối. Chọn hết chỉ lưu các ID hiện có, hạng tạo sau không tự được thêm. |
| Q11 – Trạng thái và nhóm | Có thể tạo ở trạng thái tắt. Mã mới mặc định nhóm GENERAL | Có nhãn mùa, dịp lễ, ngày quan trọng trong model. Form không cho chọn nhóm, không có logic tự áp theo mùa. |

**Trùng mã** — Có thể lưu nhiều bản tắt cùng mã, kể cả khi đã có một bản bật. Khi tạo, cập nhật hoặc bật dẫn đến hai bản bật trùng mã thì SQL từ chối. Mã đã hết hạn nhưng vẫn bật vẫn chiếm tên. Nếu dùng lại chuỗi mã cho ID khác, lịch sử và hạn mức theo ID được tách riêng.

### P04. Chỉnh sửa và xử lý đồng thời

1. Admin mở **Sửa**. Hệ thống lấy cấu hình, hạng liên kết, tổng lượt, số đang giữ và phiên bản. Mã cố định theo ID, server bỏ qua mã gửi lên. Không thay đổi nhóm.
2. Sửa tên, hạng, tỷ lệ, trần, ngưỡng, hạn mức, tổng số lượt, thời gian hoặc trạng thái theo Q02–Q10. Nếu đã đến ngày bắt đầu, khóa ngày này kể cả khi mã đang tắt. Nếu chưa bắt đầu hoặc chưa có ngày, ngày mới phải từ hôm nay. Ngày kết thúc phải từ hôm nay và không trước ngày bắt đầu. Có thể gia hạn mã đã hết hạn.
3. Xác nhận riêng từng thay đổi nếu có nhiều điều kiện cùng lúc. Tỷ lệ mới khác mức thực áp dụng cũ và trên 30% cần xác nhận, kể cả giảm từ 40% xuống 35%. Bỏ hạng cũ khi đã có lượt dùng hoặc giữ cần xác nhận. Tắt mã đang bật có giao dịch chờ cần xác nhận. Giảm hạn mức mỗi khách khi đã có lượt chỉ hiện cảnh báo, không xóa lịch sử.
4. Khi lưu, hệ thống khóa mã, đọc lại dữ liệu. Phiên bản cấu hình khác thì trả 409 và nạp giá trị mới nhất. Nếu chỉ phát sinh giữ/trả lượt làm tổng cấu hình không đổi, hệ thống dùng số lượt mới nhất để tính lại. Nếu tổng nhập nhỏ hơn số đã dùng tính cả giữ chỗ, trả 409 kèm mức tối thiểu.
5. Lưu số còn mới, cập nhật cấu hình và thay toàn bộ liên kết hạng trong cùng giao dịch. Lỗi thì hoàn tác. Đơn đã chốt hoặc giao dịch đã giữ dùng số tiền đã ghi. Đơn chỉ mới chọn mã sẽ phải tính lại. Sửa mã cũ bắt buộc bổ sung tên, hạn mức và hạng, sau đó chuyển sang cách tính mã có chương trình.

### P05. Tắt, bật và ngừng áp dụng

| Thao tác | Điều kiện và kết quả |
|---|---|
| Tắt tạm | Không có lượt chờ thì tắt ngay. Nếu có, lần đầu chuyển sang màn xác nhận (409). Xác nhận để tắt, quay lại để giữ nguyên. Mã còn trong danh sách và có thể bật lại. |
| Bật lại | Chỉ với mã chưa lưu trữ và không trùng mã đang bật. Không tự bổ sung lượt hay gia hạn. Mã có thể bật thành công mà vẫn không hiển thị công khai. |
| Ngừng áp dụng | Mở trang xác nhận, đánh dấu đồng ý và gửi phiên bản. Hệ thống tắt và lưu trữ, gỡ khỏi danh sách, giữ dữ liệu lịch sử. Không có chức năng khôi phục trong UI. |
| Phiên bản ngừng áp dụng cũ | Cấu hình thay đổi hoặc chuyển giữa có và không có lượt chờ thì phải xem và xác nhận lại. Thay đổi từ 1 sang 2 lượt chờ riêng lẻ không đổi cờ này. Gửi lại với mã đã lưu trữ được xử lý như đã hoàn tất. |
| Đang có giao dịch chờ | Tắt hoặc lưu trữ không tự hủy thanh toán, không trả lượt ngay. Chặn lần áp dụng mới. Giao dịch cũ đi tiếp theo P07 hoặc P11. |

## 3. Xét điều kiện và tính tiền

### Hai loại mã trong cùng hệ thống

| Tiêu chí | Mã cũ, ProgramName là NULL | Mã có tên chương trình |
|---|---|---|
| Tỷ lệ thực dùng | Nhỏ hơn giữa tỷ lệ lưu và 20% | Đúng tỷ lệ cấu hình |
| Hạng phòng | Bỏ qua liên kết hạng | Tất cả hạng trong đơn phải thuộc tập được phép. Chỉ một hạng sai cũng loại cả mã. |
| Hạn mức | Bỏ qua giới hạn cá nhân | Phải có ID khách hợp lệ, có hạng phòng và chưa chạm giới hạn. |
| Cơ sở xét tối thiểu và giảm | Tiền phòng gồm phụ thu trẻ em đã tính vào giá đêm | Tiền phòng cơ bản sau khi loại phụ thu trẻ em |
| Tiền thuê thiết bị | Không giảm | Không giảm |

Trong bản SQL ngày 13/12, **G90** lưu 90% nhưng thuộc nhóm cũ nên chỉ áp dụng 20%. **G95** lưu 95% cũng bị giới hạn 20% và đã hết hạn ngày 30/11/2026. **GIAMDEMO** không có tên chương trình, mức 20%, tối thiểu 1.000 đồng, trần 1.000.000 đồng. Đây là dữ liệu trong file, chưa xác minh database đang chạy.

### Thứ tự tính

1. Chỉ nhận một mã. Không chọn thì giữ nguyên tổng. Kiểm tra trạng thái, số lượt và ngày như P01. Khi ghi giao dịch, hệ thống khóa voucher theo mã và đọc lại các dòng phòng từ booking.
2. Với mã có tên, xét toàn bộ hạng và đếm số **booking khác nhau** của cùng khách, cùng ID voucher có thanh toán `pending`, `paid` hoặc `refunded`, loại booking đang tính. Số đã đếm phải nhỏ hơn hạn mức. `failed` không tính. Hạn mức dùng chung giữa online và tại quầy nếu cùng ID khách.
3. Tính tiền từng hạng theo tổng giá từng phòng nhân số đêm, loại phụ thu theo bảng trên. Bản nháp tính theo từng dòng hạng, lúc chốt nhóm theo ID hạng. Nếu tỷ lệ, tổng đơn, bất kỳ dòng phòng hoặc trần đã nhập không dương, mức giảm là 0. Tổng cơ sở phải không vượt tổng đơn và phải đạt ngưỡng, bằng ngưỡng được chấp nhận.
4. Với mỗi hạng, lấy phần nguyên của `tiền hạng × tỷ lệ / 100`. Cộng các kết quả rồi chặn bằng trần **một lần cho cả đơn**. Nếu có trần lẻ trong dữ liệu cũ, lấy phần nguyên của trần. Giảm bằng 0 thì loại mã.
5. Tổng phải trả bằng tiền phòng gồm phụ thu cộng tiền thiết bị rồi trừ giảm giá. Online chỉ đề xuất mã nếu còn số nguyên VND dương. Tính tiền cọc trên tổng sau giảm. Không áp thêm mã vào lần trả số dư.

**Ví dụ** — Hạng A có hai phòng giá 500.000 đồng/đêm trong hai đêm, hạng B một phòng 800.000 đồng một đêm. Tổng giá cơ bản 2.800.000 đồng, phụ thu 200.000 đồng, thiết bị 300.000 đồng. Tổng trước giảm 3.300.000 đồng.

- Mã có tên 15%, yêu cầu cả hai hạng, tối thiểu 2.800.000 đồng, trần 350.000 đồng. Hai hạng được giảm 300.000 và 120.000 đồng trước trần. Thực giảm **350.000 đồng**, phải trả **2.950.000 đồng**, cọc 50% **1.475.000 đồng**.
- Nếu ngưỡng là 3.000.000 đồng, mã trên không đạt dù tổng đơn 3.300.000 đồng. Nếu chỉ cho phép A, cũng không giảm riêng phần A.
- Mã cũ lưu 90%, không có trần, tính 20% trên 3.000.000 đồng. Giảm **600.000 đồng**, phải trả **2.700.000 đồng**.
- Ví dụ làm tròn riêng với hai hạng cùng giá 100.009 đồng và giảm 10%. Mỗi hạng giảm 10.000 đồng, cộng được 20.000 đồng. Nếu cộng giá trước rồi làm tròn sẽ sai thêm 1 đồng.

## 4. Đặt phòng và thanh toán online

### P06. Chọn, đổi hoặc bỏ mã ở bước xác nhận

1. Customer mở `/booking-confirmation` với bản nháp đúng khách. Hệ thống tính tiền từng hạng, phụ thu, thiết bị và tạo danh sách mã phù hợp theo mục 3. Mỗi lựa chọn gồm mã và số tiền tiết kiệm. Nếu không có, khách vẫn có thể tiếp tục không dùng mã. Lỗi SQL khi báo giá cũng xóa toàn bộ danh sách đề xuất.
2. Chọn một mã để cập nhật tiền giảm, tổng phải trả và số thu lần này. Đổi mã thay thế lựa chọn trước. Chọn **Không áp dụng voucher** để trở về giá gốc. Thao tác này không giữ lượt. Đổi hoặc bỏ thiết bị làm hệ thống báo giá lại, có thể yêu cầu xem lại trước khi xác nhận.
3. Chọn cọc 50% hoặc trả đủ 100%. Cọc bằng một nửa tổng sau giảm, làm tròn nửa đồng lên. Tổng phải là số nguyên lớn hơn 1 đồng mới cho chia cọc. Ví dụ 101 đồng cọc 51, còn 50. Nếu còn 1 đồng, chỉ có thể trả đủ.
4. Xác nhận thông tin liên hệ và đồng ý chính sách. Server lấy lại danh sách hợp lệ, kiểm tra lựa chọn thanh toán. Mã đã mất khỏi danh sách thì báo mã hết lượt hoặc thay đổi, hiển thị lại để chọn mã khác hoặc bỏ mã. Thông tin, thiết bị hoặc chính sách chưa hợp lệ cũng dừng ở đây.
5. Nếu có đơn online chờ khác, trả xung đột và ghi nhớ lựa chọn để kiểm tra lại khi quay về. Nếu giá, phòng hoặc thiết bị thay đổi, yêu cầu xem lại phần liên quan. Gửi lại cùng khóa bản nháp đã xử lý có thể lấy đơn đã tạo.
6. Khi chốt, hệ thống lưu booking chờ, từng phòng, thiết bị và thanh toán ví chờ trong cùng giao dịch. Đọc lại mã theo dữ liệu thật, so tổng sau giảm với mức server vừa tính. Hết lượt, sai điều kiện hoặc lệch tiền thì hoàn tác cả giao dịch và báo xung đột voucher. Thành công chuyển sang P07.

**Giới hạn kiểm tra giá** — Mức đối chiếu là giá server tính lại khi nhận yêu cầu. Nếu tỷ lệ đổi từ lúc khách mở trang tới trước lúc gửi và mã vẫn hợp lệ, giá server có thể đã đổi dù không phát sinh xung đột. Không thấy bước đối chiếu trực tiếp với số tiền khách đã nhìn thấy trên trình duyệt.

### P07. Giữ lượt và thanh toán ví

- Khi tạo thanh toán `pending`, kiểm tra chủ đơn, trạng thái, hạn giữ, giao dịch chờ khác và tổng đã trả. Có mã chỉ khi tổng đã trả bằng 0. Lưu ID mã, **toàn bộ số giảm của đơn** và số phải thu đợt này. Trừ đúng một lượt với điều kiện còn lượt. Tổng booking lúc này vẫn là giá trước giảm.
- Ví đủ tiền và đơn hợp lệ thì trừ số phải thu, ghi lịch sử ví, chuyển thanh toán sang `paid`, trừ mức giảm đã lưu khỏi tổng booking và chuyển đơn chờ sang `confirmed`. Không trừ lượt lần hai. Các lần sau thanh toán phần còn lại trên tổng đã giảm.
- Ví thiếu tiền thì giữ giao dịch chờ, tạo yêu cầu nạp qua payOS theo số thiếu hoặc mức nạp tối thiểu nếu cao hơn. Khi nạp được xác minh, hệ thống thử thanh toán lại. Mở lại giao dịch đang chờ dùng khoản đã giữ. Việc rời trang hoặc chưa tạo được link chưa đủ để kết luận đã trả lượt.
- Khi xử lý ví phát hiện hết thời gian, đơn sai trạng thái, số phải thu không nguyên dương hoặc vượt số còn nợ, giao dịch chờ bị đóng thành `failed` và trả một lượt nếu có mã. Nếu số đã trả đã thay đổi so với yêu cầu gửi lại, không tự thu kỳ kế tiếp.
- Đơn online chính giữ 15 phút. Tác vụ nền chạy lại sau mỗi 30 giây và một số màn hình cũng gọi xử lý hết hạn. Đơn online chờ quá hạn chuyển sang hủy. Nếu thiếu mốc giữ thì dùng 30 phút từ khi đặt. Câu lệnh trả lượt theo lô chỉ lấy đơn đã hủy có `OnlineRequestKey`, thanh toán còn `pending` và có ID mã. Đổi sang `failed` rồi cộng lại theo từng ID. Chạy lại không cộng lần nữa cho dòng đã thất bại.

### P08. Các nhánh thanh toán khác còn trong code

| Nhánh | Cách áp mã và khác biệt |
|---|---|
| Đặt một hạng qua `/payment?draft=…` chuyển tới `/checkout` | Tính danh sách bằng tổng một hạng và ID khách. Nếu lựa chọn sai, hiển thị lỗi phương thức hoặc voucher. Sau khi kiểm tra ngày, giá, phòng, liên hệ và đồng ý, tạo booking trước rồi chuyển sang thanh toán ví. Khác P06, hai bước này tách giao dịch, không truyền tổng dự kiến vào lần tạo thanh toán ví. Lỗi sau khi tạo có thể để lại đơn chờ. |
| Trang `/payment` cho đơn không theo chính sách online mới | Lần đầu có ô nhập mã tối đa 50 ký tự và danh sách công khai, chưa lọc theo khách. Có lựa chọn 10%, 20% hoặc 100%, có thể bị cố định theo lựa chọn trước. Nhánh tiền mặt kiểm tra lại mã, giảm tổng, ghi `paid` và trừ lượt cùng giao dịch. Mã sai, đã trả tiền hoặc giảm hết tổng thì từ chối. Không được thu song song khi có giao dịch chờ. |
| Chuyển khoản từ form cũ | POST chuyển qua ví. Form cũ không thấy trường CSRF hay `wallet-paid` mà nhánh này yêu cầu. Cần kiểm thử tích hợp trước khi kết luận nút chuyển khoản dùng được. |
| Đơn còn giao dịch payOS trực tiếp | Ưu tiên tra cứu giao dịch hiện có. Khi tiền khớp và đơn đủ điều kiện, chốt theo mức giảm đã lưu. Đóng/hết hạn không nhận tiền thì chuyển chờ thành thất bại và trả lượt. Nếu có tiền nhưng không thể xác nhận, xem P12. Giao dịch chưa rõ kết quả tiếp tục đối soát. |

## 5. Áp dụng tại quầy

### P09. Thêm, đổi hoặc gỡ mã

1. Staff mở `/counter-payment` cho đơn do nhân viên tạo, đang chờ và đã thu 0 đồng. Form thay đổi mã chỉ xuất hiện khi không có QR đang hoạt động hoặc cần đối soát. Server kiểm tra thêm hạn giữ, không có khoản `paid`, quyền, CSRF và khóa thông tin thu tiền. Bản thông tin trong phiên có hạn 30 phút, tối đa 20 bản. Hạn giữ phòng là mốc riêng.
2. Nhập mã tối đa 50 ký tự, bỏ khoảng trắng hai đầu và bấm **Cập nhật khuyến mãi**. Nhập mã khác để thay, để trống để gỡ. Tra cứu trong SQL nên việc phân biệt hoa thường tùy collation. Mã sai thì báo không hợp lệ, hết hạn, hết lượt hoặc tiền phòng chưa đủ và không ghi đè mã cũ.
3. Thành công chỉ lưu chuỗi mã vào `Booking.OfflinePromotionCode`, chưa giữ lượt, chưa giảm tổng lưu trên booking. Khi tải lại, hệ thống tính lại số phải trả, tiền cọc và số dư. Mã đã lưu mà nay không dùng được sẽ chặn thu cho đến khi đổi hoặc gỡ. Nếu đã tạo QR, hiển thị số đã chốt trên QR.
4. Khi thu, tính lại theo ID khách và phòng thực tế. So sánh cả tổng gốc, đã thu và phải trả với dữ liệu đã báo. Nếu lệch thì yêu cầu tải lại. Do chỉ lưu chuỗi mã trước khi thu, nếu có mã khác cùng chuỗi được bật thay thế, lần tra cứu sau có thể dùng ID mới.

### P10. Ghi nhận tiền mặt

- Đơn offline mặc định giữ 15 phút, có thể cấu hình từ 1 đến 1.440 phút. Tỷ lệ cọc mặc định 50%, lúc thu đọc tỷ lệ đã lưu trên đơn. Lần đầu chọn cọc theo chính sách hoặc thu đủ. Tiền cọc làm tròn lên đến đồng. Lần sau chỉ thu số dư. Đơn online đã xác nhận không được nhập mã mới tại quầy.
- Staff xác nhận đã nhận tiền. Hệ thống kiểm tra thời hạn, trạng thái, số tiền nguyên, các khoản chưa đối soát và khóa yêu cầu. Chỉ lần đầu của đơn đang chờ mới tính mã. Trừ một lượt, ghi giao dịch `paid` với số giảm, cập nhật tổng sau giảm và xác nhận đơn, ghi sự kiện trong cùng giao dịch. Gửi lại cùng khóa đã ghi cùng phương thức không tạo khoản thu mới.
- Tổng sau giảm bằng 0 được phép xác nhận tiền mặt cho đơn chờ. QR đòi số tiền dương. Nếu hết lượt trong lúc thu, giao dịch bị hoàn tác. Gia hạn lưu trú và thu số dư không tự áp lại mã ban đầu.

### P11. Tạo và đối soát QR payOS

1. Chọn QR khi đã cấu hình. Hệ thống kiểm tra hạn, số tiền, tỷ lệ, báo giá và giao dịch chờ. QR tối đa 10 phút và không vượt hạn giữ của đơn chờ, cần còn hơn 60 giây. Đã có QR hoạt động thì dùng lại. Có khoản cần đối soát thì không tạo thêm.
2. Trừ một lượt khi tạo thanh toán chờ. Lưu tổng gốc, đã thu và tổng sau giảm để đối chiếu. Nếu kết quả tạo liên kết chưa rõ thì tiếp tục tra cứu. Nếu tạo bị từ chối dứt điểm và được đánh dấu `rejected`, chuyển thanh toán chờ sang thất bại và trả lượt.
3. Nhận đúng tiền, payOS báo đã trả đủ và dữ liệu đơn khớp thì đóng QR, đánh dấu `paid`, dùng tổng sau giảm đã lưu, xác nhận đơn và ghi sự kiện. Không giảm lần nữa.
4. QR hủy/hết hạn và chưa có tiền thì đóng, đánh dấu `failed`, trả một lượt. Tiền thiếu/thừa, trạng thái báo đã trả nhưng số tiền lệch hoặc dữ liệu đơn không khớp thì chuyển `review`. Không tự trả lượt của khoản đang chờ chỉ vì cần đối soát. QR đã đóng nhưng có tiền đến muộn cũng có thể vào `review`.

## 6. P12. Theo dõi lượt, hủy, hoàn tiền và báo cáo

| Sự kiện | Lượt còn | Hạn mức khách và số tiền |
|---|---|---|
| Xem, sao chép, chọn, lưu mã offline | Không đổi | Chưa chiếm lượt. |
| Tạo khoản chờ có mã | −1 | Chiếm hạn mức ngay. Tổng booking chưa giảm. |
| Khoản chờ thành công | Không trừ thêm | Vẫn chiếm một lượt. Chốt tổng sau giảm. |
| Thu trực tiếp thành công | −1 | Chiếm lượt và chốt tổng cùng lúc. |
| Khoản chờ được đóng thất bại qua nhánh trả lượt | +1 | Dòng thất bại không tính hạn mức. |
| Hủy sau khi đã thu, hoàn một phần hoặc toàn bộ thông thường | Không tự cộng | Khoản còn `paid` hoặc đã `refunded` vẫn tính. |
| payOS trực tiếp nhận tiền nhưng đơn chờ không thể chốt, chuyển sang hoàn | +1 nếu trước đó còn chờ | Tiền được ghi hoàn vào ví theo phần chưa hoàn. Dòng `refunded` vẫn được tính trong lịch sử dùng mã. |

**Cách đọc số liệu quản trị**

- Đã sử dụng theo quản trị = số **dòng thanh toán** có mã ở trạng thái `pending`, `paid`, `refunded`. Đang giữ là phần `pending` nằm trong số này. Tổng hiển thị = còn lại + đã sử dụng. Hạn mức mỗi khách đếm **đơn khác nhau**, không đếm số dòng.
- Ví dụ còn 6, có 2 khoản đã trả, 1 đang chờ, 1 đã hoàn. Danh sách hiện 6/10. Sửa tổng thành 4 thì còn 0, sửa thành 3 bị chặn, sửa thành 12 thì còn 8. Nếu khoản chờ thất bại và được trả lượt thì còn 9/12.
- Riêng nhánh payOS trực tiếp vừa trả lượt vừa ghi `refunded`, tổng hiển thị có thể tăng so với tổng cấu hình trước đó. Đây là khác biệt giữa phép cộng lượt và truy vấn đếm, cần kiểm thử.

**Tiền hoàn khi hủy được phép**

- Online theo chính sách mới, hủy chậm nhất 7 ngày trước ngày nhận thì hoàn toàn bộ đã trả. Gần hơn thì hoàn phần đã trả vượt cọc 50% của tổng sau giảm, tối thiểu 0. Hủy sau khi đã dùng mã không khôi phục giá gốc để tính cọc.
- Offline trước ngày nhận hoàn toàn bộ đã thu. Từ ngày nhận giữ tối đa mức cọc trên tổng sau giảm, không vượt đã thu. Tạo khoản hoàn nếu còn tiền, không cho hủy khi còn thanh toán chờ cần đối soát.
- Lịch sử thanh toán hiển thị mã và số giảm ghi tại giao dịch. Chi tiết đơn cộng khoản giảm đã nhận, loại khoản nhận sau hủy, đồng thời tính phần đang giữ cho đơn online chờ để tránh trừ hai lần. Chi tiết quản lý booking có cột mã. Báo cáo thanh toán lấy mã và tỷ lệ hiện tại từ bảng voucher, nên % có thể khác tỷ lệ thực áp lúc mua, nhất là khi sửa mã hoặc dùng mã cũ. Dùng `Payment.DiscountAmount` để xác định số tiền giảm đã ghi, đọc kèm trạng thái thanh toán.
- Có mẫu thông báo ưu đãi chung cho Staff. Không thấy luồng tự gửi thông báo khi tạo hoặc bật mã, tự chọn mã tiết kiệm nhất, cộng dồn nhiều mã, lưu mã vào ví cá nhân hay tác vụ đổi công tắc khi hết hạn.

## 7. Bảng tình huống kiểm thử

Đây là các kết quả dự kiến theo code. Với các dòng cần kiểm chứng, nên ghi lại trạng thái booking, thanh toán, lượt còn và hạn mức trước/sau. Dùng mã đang bật, đúng ngày, đủ lượt, khách chưa dùng và đơn đủ điều kiện làm dữ liệu nền trừ khi dòng kiểm thử quy định khác.

| ID | Thao tác hoặc điều kiện | Kết quả cần đối chiếu |
|---|---|---|
| T01 | Guest xem ưu đãi rồi vào quản trị | Xem công khai được, quản trị yêu cầu đăng nhập. |
| T02 | Staff mở chi tiết, sau đó thử tạo hoặc sửa | Đọc được, ghi bị chặn. Customer không được quản trị. |
| T03 | Admin gửi form thiếu hoặc sai CSRF | 403, dữ liệu giữ nguyên. |
| T04 | Mã chưa bắt đầu, hết hạn, tắt, hết lượt, tỷ lệ 0, trần 0 | Từng điều kiện riêng đều đủ để loại khỏi trang công khai. |
| T05 | Ngày đầu, ngày cuối, ngày ở sau hạn | Vẫn xét được nếu ngày áp mã trong hạn. |
| T06 | Không có mã, một mã, nhiều mã | Lần lượt hiện trạng thái rỗng, không có sắp xếp, có sắp xếp khi JS chạy. |
| T07 | Clipboard bị chặn, bấm đặt phòng | Có thể sao chép thủ công, không tự áp mã. |
| T08 | Tạo mã abc1, mã 3 hoặc 21 ký tự, mã có dấu cách | Lưu ABC1, từ chối từng mã sai. |
| T09 | Hai mã cùng chuỗi, một bật một tắt, sau đó bật cả hai | Lưu được hai bản, bật bản thứ hai bị chặn. |
| T10 | Tên 4, 5, 100, 101 ký tự | Chỉ 5 và 100 hợp lệ trong bốn mẫu. |
| T11 | Tổng lượt 0, 1, 100.000, 100.001 | Hai giá trị giữa hợp lệ. |
| T12 | Tổng 2, hạn mức 3 khi tạo và khi sửa | Tạo bị chặn, sửa có thể lưu. Hạn mức 0 hoặc 11 luôn bị chặn. |
| T13 | 0%, 1%, 20%, 20,5%, 21%, 30%, 31%, 100%, 101% | Chỉ giá trị nguyên 1–100. Từ 21 cần trần, từ 31 cần thêm xác nhận khi tạo. |
| T14 | Tối thiểu trống, 0, 1.500, 2.000 | Chỉ 1.500 bị từ chối trong các mẫu này. |
| T15 | Trần 9.999, 10.000, 10.001, lớn hơn ngưỡng | 9.999 bị chặn, hai giá trị tiếp hợp lệ, vượt ngưỡng chỉ cảnh báo. |
| T16 | Bắt đầu hôm qua, kết thúc trước bắt đầu, tạo trong hôm nay | Hai trường hợp đầu bị chặn. Cùng ngày theo Q09. |
| T17 | Không chọn hạng, hạng bị tắt trong lúc lưu | Không lưu mã hoặc liên kết dang dở. |
| T18 | Sửa ngày bắt đầu đã đến, gia hạn ngày kết thúc | Chặn đổi ngày bắt đầu, cho gia hạn hợp lệ. |
| T19 | Hai Admin sửa cùng phiên bản | Bản lưu sau có thay đổi xung đột nhận 409, tải cấu hình mới. |
| T20 | Đang sửa thì khách giữ lượt cuối, giảm tổng dưới số đã dùng | Đọc lại lượt khi lưu, không cho số còn âm. |
| T21 | Mã đã dùng, bỏ hạng cũ, đổi lên 35%, tắt khi có giao dịch chờ | Cần đủ các xác nhận liên quan. Hủy xác nhận thì chưa lưu thay đổi. |
| T22 | Mở trang ngừng áp dụng rồi có lượt chờ đầu tiên | Phiên bản cũ bị từ chối. Xác nhận lại để lưu trữ. |
| T23 | Đơn A+B, mã chỉ cho A | Mã có tên bị loại toàn đơn. Mã cũ không bị điều kiện hạng này. |
| T24 | Hạn mức 1, khách có đơn khác chờ, đã trả, đã hoàn hoặc thất bại | Ba trạng thái đầu chặn. Thất bại không chiếm hạn mức. Khách khác vẫn có thể dùng nếu còn lượt. |
| T25 | Đơn chỉ đủ ngưỡng sau khi cộng phụ thu trẻ em hoặc thiết bị | Mã có tên không đạt. Mã cũ tính phụ thu, không cộng thiết bị vào ngưỡng. |
| T26 | Đủ đúng ngưỡng, số giảm cộng lại vượt trần | Đạt điều kiện, cắt theo một trần toàn đơn. |
| T27 | Tỷ lệ dương nhưng từng hạng làm tròn ra 0 | Không đề xuất, không ghi nhận giảm. |
| T28 | Giảm 100% có trần đủ lớn | Nếu tổng còn 0 thì online loại, QR từ chối, tiền mặt tại quầy cho xác nhận. Nếu còn phí thiết bị nguyên dương vẫn có thể dùng online. |
| T29 | Chọn rồi bỏ mã, đổi thiết bị | Tính lại tổng, không trừ lượt ở bước xem. |
| T30 | Hai khách cùng lấy lượt cuối | Chỉ giao dịch trừ lượt thành công được giữ mã. Kiểm tra không có số âm hoặc booking dở dang ở P06. |
| T31 | Giá thay đổi giữa báo giá server và lưu đơn | P06 trả xung đột và hoàn tác. Đổi trước khi gửi thì kiểm tra lại giá thực chốt như lưu ý P06. |
| T32 | Ví thiếu, nạp đủ trước hạn, gửi lại yêu cầu | Một lần trừ lượt, một lần chốt giảm, không thu nhầm kỳ kế. |
| T33 | Ví chờ quá hạn, chạy xử lý hết hạn hai lần | Đơn P06 hủy, giao dịch có mã thất bại, trả đúng một lượt. Kiểm tra riêng P08 vì thiếu khóa đơn online. |
| T34 | Admin tắt hoặc lưu trữ sau khi khách đã giữ | Lần áp mới bị chặn. Giao dịch hợp lệ đã giữ vẫn chốt số giảm trước đó. |
| T35 | Đã cọc, nhập mã lần hai | Không giảm thêm. Số dư bằng tổng sau giảm trừ đã thu. |
| T36 | Staff thêm, đổi, gỡ mã trước thu rồi nhập mã sai | Chỉ đổi chuỗi mã khi hợp lệ, gỡ thành trống, không giữ lượt. |
| T37 | Mã offline hết lượt sau khi lưu, hoặc giá thay đổi lúc thu | Báo lỗi hoặc yêu cầu tải lại, không thu theo giá cũ. |
| T38 | QR đang mở, thử đổi mã hoặc tạo QR nữa | Chặn đổi mã, dùng lại QR đang hoạt động. |
| T39 | QR nhận đúng, bị từ chối tạo, hết hạn không tiền, nhận thiếu hoặc thừa | Lần lượt chốt, trả lượt, trả lượt, đối soát. Đối soát chưa đồng nghĩa với trả lượt. |
| T40 | Hủy sau thu và hoàn đủ hoặc một phần | Tiền hoàn dựa trên tổng sau giảm, lịch sử dùng mã vẫn tính. |
| T41 | payOS trực tiếp nhận tiền sai khi còn chờ và chuyển hoàn | Kiểm tra lượt còn tăng, hạn mức vẫn tính và tổng hiển thị có thể tăng. |
| T42 | Đổi tỷ lệ sau khi đã thanh toán | Số giảm đã ghi không đổi. Đối chiếu tỷ lệ mới trên báo cáo với số tiền gốc ở lịch sử. |

## 8. Đối chiếu kỹ thuật

### Dữ liệu và điểm xử lý

| Dữ liệu | Vai trò |
|---|---|
| `Discount` | Cấu hình, mã, số còn, ngày, tỷ lệ, trần, ngưỡng, trạng thái, tên, nhóm, hạn mức. Chỉ mục `UX_Discount_ActiveCode` lọc mã bật. Ràng buộc lưu trữ buộc tắt. |
| `RoomType`, `DiscountRoomType` | Nguồn hạng hoạt động và cặp khóa voucher–hạng. Khi áp kiểm tra tập ID đã gắn. |
| `Booking`, `BookingDetail` | Chủ đơn, mã tạm tại quầy, tổng, hạn giữ, hạng, giá từng đêm và phụ thu. |
| `Payment` | Giữ liên kết `DiscountID` và số tiền `DiscountAmount`, trạng thái quyết định đếm lượt. Không lưu bản chụp tỷ lệ tại thời điểm áp. |
| `Wallet`, `WalletTopUp`, `WalletTransaction`, `CounterQrCheckout` | Thu ví, nạp thiếu, lưu biến động và đối soát số tiền QR. Không có bước phát voucher vào ví. |

### Nguồn kiểm tra theo luồng

- **P01** — [PromotionServlet](../src/main/java/controller/PromotionServlet.java), [trang ưu đãi](../src/main/webapp/WEB-INF/promotion/promotions.jsp), [sắp xếp và sao chép](../src/main/webapp/assets/js/customer-offers.js).
- **P02–P05** — [AuthenticationFilter](../src/main/java/filter/AuthenticationFilter.java), [AuthSupport](../src/main/java/util/AuthSupport.java), [DiscountServlet](../src/main/java/controller/DiscountServlet.java), [các màn quản trị](../src/main/webapp/WEB-INF/discount/), [JS tạo](../src/main/webapp/assets/js/voucher-create.js), [JS sửa](../src/main/webapp/assets/js/voucher-update.js).
- **Điều kiện và số tiền** — [DiscountDAO](../src/main/java/dao/DiscountDAO.java) với `getActivePromotions`, `getOnlineVoucherTotals`, `quoteForBooking`, `eligible`, [Discount](../src/main/java/model/Discount.java), [VoucherPolicy](../src/main/java/util/VoucherPolicy.java), [OnlineBookingDraft](../src/main/java/model/OnlineBookingDraft.java). Các hàm `getValidDiscount`, `getDiscountIDByCode`, `decreaseDiscountQuantity` không thấy nơi gọi trong Java hiện tại. Không dùng riêng chúng để suy ra luồng thực.
- **P06–P08** — [BookingConfirmationServlet](../src/main/java/controller/BookingConfirmationServlet.java), [RoomStayServlet](../src/main/java/controller/RoomStayServlet.java), [BookingDAO](../src/main/java/dao/BookingDAO.java), [OnlineStayPolicy](../src/main/java/util/OnlineStayPolicy.java), [PaymentServlet](../src/main/java/controller/PaymentServlet.java), [PaymentDAO](../src/main/java/dao/PaymentDAO.java), [xử lý ví](../src/main/java/dao/WalletBookingPaymentDAO.java), [đối soát payOS](../src/main/java/dao/OnlinePayOSDAO.java).
- **P09–P11** — [màn thu tại quầy](../src/main/webapp/WEB-INF/booking-management/counter-payment.jsp), [CounterPaymentServlet](../src/main/java/controller/CounterPaymentServlet.java), [OfflineBookingDAO](../src/main/java/dao/OfflineBookingDAO.java), [OfflineOperationsDAO](../src/main/java/dao/OfflineOperationsDAO.java), [CounterQrDAO](../src/main/java/dao/CounterQrDAO.java).
- **P12** — [tác vụ hết hạn](../src/main/java/listener/OfflineHoldExpiryListener.java), [chi tiết lịch sử](../src/main/java/model/BookingHistoryDetails.java), [lịch sử giao dịch](../src/main/webapp/WEB-INF/history/payments.jsp), [truy vấn báo cáo](../src/main/java/dao/ReportRecordsDAO.java), [màn báo cáo](../src/main/webapp/WEB-INF/reports/payments.jsp).

### Mã phản hồi cần phân biệt khi kiểm thử quản trị

- **400** — dữ liệu tạo/sửa sai, trạng thái đích sai, thiếu xác nhận ngừng áp dụng hoặc thao tác POST lạ. Nếu bỏ trống action thì chuyển về danh sách.
- **403** — thiếu quyền hoặc CSRF không hợp lệ. **404** — view không tồn tại, không tìm thấy bản ghi hoặc sửa mã đã lưu trữ. GET sửa có ID sai định dạng chuyển về danh sách.
- **409** — trùng mã khi tạo/sửa, xung đột phiên bản, tổng lượt không đủ hoặc thiếu xác nhận ở bước sửa/tắt. Bật nhanh trùng mã chuyển về danh sách với thông báo lỗi.
- **500** — lỗi SQL tạo mã ngoài lỗi trùng và hạng không hợp lệ. **503** — lỗi tải dữ liệu quản trị, tải hạng hoặc lưu cập nhật. Trang công khai và danh sách báo giá có cách xử lý rỗng riêng như P01, P06.

