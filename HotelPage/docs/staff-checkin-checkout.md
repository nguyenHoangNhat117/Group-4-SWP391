# Xử lý đơn phòng tại quầy từ lúc khách đến đến khi đóng hồ sơ

Tài liệu mô tả luồng staff trong HotelPage theo mã nguồn và giao diện hiện có. Các mã TH dùng để tra cứu tình huống trong tài liệu này. Các bước đối chiếu với khách, kiểm tra thực địa và bàn giao chìa khóa là thao tác tại quầy. Hệ thống chỉ lưu những thông tin được nhập hoặc xác nhận.

## Luồng chính

1. Mở **Quản lý đặt phòng → Lưu trú hôm nay** hoặc **Tất cả đơn**. Tìm đơn, đối chiếu người đặt, ngày lưu trú, số phòng, hạng phòng, số khách và số tiền đã thu.
2. Kiểm tra đơn đã xác nhận. Xử lý giao dịch chờ và tiền cọc theo nguồn đơn trước khi nhận phòng.
3. Mở **Nhận phòng**, đối chiếu CCCD hoặc hộ chiếu, chọn phòng thực tế và nhập khách đã đến từng phòng. Xác nhận rồi kiểm tra trạng thái `checked_in` trước khi giao chìa khóa.
4. Trong kỳ ở, ghi nhận khách đến sau, dịch vụ, thuê thiết bị, sự cố và thay đổi thời gian lưu trú.
5. Khi khách rời đi, kiểm tra phòng và thiết bị, thu lại chìa khóa, ghi giờ bàn giao nếu cần. Rà soát bảng kê với khách, xử lý các khoản chênh lệch và xác nhận **Trả phòng**.
6. Kiểm tra đơn đã chuyển sang `checked_out`. Theo dõi dọn từng phòng và quyết toán hồ sơ. Chọn **Hoàn tất hồ sơ** khi đủ điều kiện để chuyển sang `completed`.

## 1. Tiếp nhận và kiểm tra đơn

| Mã | Tình huống | Staff xử lý và kết quả |
|---|---|---|
| TH01 | Khách có mã đặt phòng | Tìm theo mã, mở chi tiết. Kiểm tra cả nguồn trực tuyến hoặc tại quầy để chọn đúng cách thu tiền. |
| TH02 | Khách quên mã hoặc có nhiều đơn | Tìm theo tên hoặc email. So khớp liên hệ, ngày ở và hạng phòng trước khi thao tác. |
| TH03 | Không tìm thấy đơn hoặc khách vãng lai | Bỏ bộ lọc ngày, trạng thái và nguồn, kiểm tra lại mã. Nếu chưa có đơn thì cần có booking hợp lệ trước khi nhận phòng. Tuyến /offline-booking hiện chuyển về danh sách, chưa thấy quy trình tạo đơn mới tại đó. |
| TH04 | Đơn online chờ thanh toán (`pending`) | Kiểm tra kết quả thanh toán online. Quầy chỉ thu số dư đơn online đã xác nhận. Nếu khách báo đã chuyển, đối soát trước khi đề nghị khách thanh toán lần nữa. |
| TH05 | Đơn tại quầy đang giữ chỗ | Kiểm tra hạn giữ mặc định 15 phút. Nếu được phép, cập nhật khuyến mãi trước lần thu đầu. Thu cọc theo đơn, mặc định 50%, hoặc thu đủ. Giao dịch thành công chuyển đơn sang `confirmed`. |
| TH06 | Hết hạn giữ chỗ hoặc đã hủy | Không nhận phòng bằng đơn đó. Kiểm tra giao dịch đến muộn và khoản hoàn nếu có. Khách vẫn muốn ở thì kiểm tra lại khả năng đặt phòng. |
| TH07 | Đơn đã cọc | Đối chiếu số đã thu sau hoàn. Đơn tại quầy phải đủ mức cọc lưu trên đơn. Đơn online hiện hành cần ở trạng thái đã xác nhận. Có thể thu phần còn lại trước hoặc trong kỳ ở. |
| TH08 | Đơn đã trả đủ | Bỏ qua thu tiền phòng lần nữa. Vẫn kiểm tra phát sinh trước khi khách rời đi. |
| TH09 | Đơn đã nhận phòng | Mở hồ sơ đang ở. Nếu là người đến sau, dùng cập nhật khách. Không check-in lần hai. |
| TH10 | Đơn đã trả phòng hoặc hoàn tất | Kiểm tra lịch sử, khoản thu, hoàn hoặc sự cố sau lưu trú. Không nhận phòng lại trên hồ sơ cũ. |
| TH11 | QR đang hoạt động hoặc cần đối soát | Mở lại QR và kiểm tra kết quả. Tạm dừng nhận phòng, thu trùng hoặc chốt đơn khi giao dịch chưa rõ. |
| TH12 | Khách đổi ý trước khi nhận phòng | Kiểm tra chính sách hủy, báo số giữ lại và số hoàn, ghi lý do. Sau khi nhận phòng, xử lý theo trả sớm. |

**Hủy và không đến.** Với đơn online áp dụng chính sách cọc, hủy trước ít nhất 7 ngày được hoàn toàn bộ số đã thu. Gần hơn, hoàn phần đã thu vượt tiền cọc 50% vào ví. Đến 12 giờ trưa hôm sau ngày nhận mà khách chưa đến, đơn thuộc diện xử lý no-show theo cùng công thức. Ví dụ, đơn 2 triệu đã trả đủ thì hoàn 1 triệu, đã cọc đúng 1 triệu thì không còn khoản hoàn. Đơn tại quầy hủy trước ngày đến được hoàn tiền đã thu. Từ ngày đến, giữ tối đa mức cọc và không vượt tiền đã thu. Staff xác nhận đã chi khoản chờ hoàn bằng tiền mặt hoặc chuyển khoản có mã đối chiếu.

## 2. Nhận phòng

| Mã | Tình huống | Staff xử lý và kết quả |
|---|---|---|
| TH13 | Chưa tới ngày nhận | Chưa giao phòng. Kiểm tra lại ngày đặt và nhu cầu thay đổi lịch. |
| TH14 | Đến đúng ngày nhưng trước 14 giờ | Giờ nhận mặc định là 14 giờ. Mã nhận phòng kiểm tra ngày và tình trạng phòng, chưa thấy chặn cứng trước 14 giờ hay tự tính phí nhận sớm. Xác minh khả năng bàn giao thực tế trước khi đồng ý. |
| TH15 | Đến muộn trong đêm hoặc sáng hôm sau | Đơn online có chính sách cọc được nhận từ ngày nhận phòng dự kiến đến trước 12 giờ trưa hôm sau. Đơn tại quầy và đơn không thuộc chính sách này chỉ nhận đúng ngày. |
| TH16 | Thiếu giấy tờ, thông tin không khớp hoặc người nhận khác người đặt | Đối chiếu người liên hệ và giấy tờ, chuyển người phụ trách nếu chưa xác minh được. Không đánh dấu đã kiểm tra khi còn nghi vấn. Phiếu yêu cầu chọn CCCD hoặc hộ chiếu và xác nhận đã đối chiếu. |
| TH17 | Một phòng, khách đến đủ | Chọn đúng hạng và số phòng sẵn sàng, nhập số người thực đến, xác nhận. Hệ thống lưu giờ nhận thực tế, nhân viên xác minh và số khách. |
| TH18 | Đơn nhiều phòng | Gán đủ từng dòng, mỗi số phòng dùng một lần. Phòng giữ tạm vẫn cần kiểm tra lại. Thiếu một phòng hợp lệ thì chưa thể nhận cả đơn. |
| TH19 | Đoàn online đến từng đợt | Có thể ghi 0 ở phòng chưa ai đến, tổng toàn đơn phải có khách. Vẫn xếp đủ phòng. Nếu đơn có cơ cấu khách, nhập riêng người lớn, trẻ em và bé dưới 2 tuổi theo từng phòng. |
| TH20 | Trẻ đến trước người lớn hoặc vượt cơ cấu đặt | Không ghi trẻ ở một mình. Kiểm tra giới hạn từng nhóm, chỗ trẻ em, trẻ dưới 2 tuổi và sức chứa. Không chuyển số khách tùy ý giữa các phòng để vượt giới hạn. |
| TH21 | Đơn tại quầy có nhiều phòng | Nhập ít nhất 1 khách từng phòng, không vượt sức chứa. Xác nhận mỗi phòng có người từ đủ 18 tuổi đã đối chiếu giấy tờ. Tổng cả đơn tối đa 1.000 khách. |
| TH22 | Phòng bẩn, bảo trì, khách trước chưa trả, trùng lịch hoặc cần giữ cho đơn khác | Chọn phòng khác đủ điều kiện cùng hạng. Nếu thiếu phòng, phối hợp dọn hoặc xử lý lịch rồi kiểm tra lại. Không tự nâng hạng hay bỏ qua điều kiện. |
| TH23 | Hai staff cùng chọn một phòng hoặc bấm xác nhận bị lỗi | Tải lại đơn và tình trạng phòng. Nếu đã nhận thành công thì dừng. Nếu phòng vừa bị chiếm, chọn lại. Không giao chìa khóa khi chưa rõ kết quả. |

## 3. Xử lý trong thời gian lưu trú

| Mã | Tình huống | Staff xử lý và kết quả |
|---|---|---|
| TH24 | Người cùng đoàn đến sau | Đối chiếu giấy tờ, cập nhật tổng đã đến của đúng phòng. Ví dụ đã có 2 người, thêm 1 thì nhập 3. Không giảm số đã ghi nhận hoặc vượt giới hạn. |
| TH25 | Khách đến vượt số đặt hoặc nhập nhầm số cao hơn thực tế | Kiểm tra lại đơn và sức chứa. Chuyển xử lý riêng nếu cần thêm phòng hoặc sửa giảm. Chức năng cập nhật khách đến không hỗ trợ giảm. |
| TH26 | Dùng dịch vụ | Mở bảng kê, chọn phòng, ghi nội dung, số lượng và đơn giá. Kiểm tra tổng tăng đúng số tiền. Tránh nhập cùng khoản ở cả bảng kê và mục phát sinh chung. |
| TH27 | Thuê thiết bị | Chọn thiết bị còn hoạt động, kiểm tra tồn trong cả kỳ, số lượng và giá. Ngày bắt đầu từ hôm nay, ngày kết thúc sau ngày bắt đầu và không quá ngày trả. Tiền thuê bằng đơn giá ngày × số lượng × số ngày. |
| TH28 | Hỏng hoặc mất đồ có bảng giá và khách đồng ý | Chọn đúng vật dụng, số lượng, kiểm tra giá còn hiệu lực và xác nhận khách đồng ý trước khi ghi khoản bồi thường. Nếu giá thay đổi thì báo lại khách. |
| TH29 | Sự cố cần thẩm định hoặc khách không đồng ý | Ghi nhận phòng, vật dụng, tình trạng và căn cứ. Nếu là thiết bị thuê, kiểm tra đúng phòng đã thuê. Chuyển admin duyệt hoặc từ chối. Chỉ khoản được duyệt mới cộng vào công nợ. |
| TH30 | Ghi sai dịch vụ hoặc hủy thuê | Chọn khoản gốc, nhập lý do và mức giảm trong số dư còn lại. Chỉ trả lại tồn khi hủy toàn bộ phần thuê còn lại của thiết bị chưa giao. Chuyển admin khi điều chỉnh khiến số đã thu vượt tổng mới hoặc đơn đã trả phòng. |
| TH31 | Khách muốn ở thêm đêm | Chọn ngày trả mới, kiểm tra lịch và giá toàn đơn, giữ gia hạn 10 phút. Thu đủ tiền gia hạn bằng tiền mặt hoặc chuyển khoản rồi xác nhận. Kiểm tra ngày trả, tổng đơn và khoản thu mới. |
| TH32 | Không gia hạn được | Chỉ thêm 1–365 đêm. Các phòng phải đã xếp chính thức, còn hoạt động, cùng ngày trả, không trùng lịch và đủ tồn cho đơn chưa xếp. Nếu vướng một phòng, không gia hạn cả đơn theo yêu cầu đó. |
| TH33 | Khách bỏ gia hạn, hết hạn giữ hoặc giá thay đổi | Hủy giữ nếu khách đổi ý. Nếu hết hạn hoặc giá thay đổi, báo giá lại. Nếu tiền đã về, đối soát trước khi thu tiếp. Giữ gia hạn còn hiệu lực chặn xử lý trả phòng. |

## 4. Bàn giao và trả phòng

| Mã | Tình huống | Staff xử lý và kết quả |
|---|---|---|
| TH34 | Trả trước ngày dự kiến | Thông báo giữ nguyên tiền phòng, xác nhận khách đồng ý trên phiếu rồi quyết toán. Không tự giảm hoặc hoàn các đêm không dùng. |
| TH35 | Trả đúng ngày, lúc hoặc trước 12 giờ | Không phát sinh phí muộn. Nếu đã có duyệt trả muộn, vẫn ghi giờ bàn giao thực tế để chốt phí. |
| TH36 | Xin ở thêm vài giờ trong ngày trả | Chọn giờ sau 12 giờ và sau hiện tại, kiểm tra lịch và phí dự kiến. Hệ thống kiểm tra thời gian dọn mặc định 45 phút trước lượt sau. Nếu phù hợp, duyệt giờ và thông báo khách. |
| TH37 | Không đủ thời gian dọn hoặc đã có giờ duyệt | Không duyệt thêm. Nếu vướng lịch, đề nghị giờ sớm hơn còn khả thi. Nếu đã duyệt, theo dõi giờ đó và ghi lúc bàn giao thực tế. |
| TH38 | Khách trả muộn không xin trước, trả sớm hơn hoặc trễ hơn giờ duyệt | Ghi nhận bàn giao ngay khi nhận lại phòng. Phí chốt theo giờ thực tế. Thời gian sau đó chờ thanh toán không làm tăng phí. |
| TH39 | Quá hạn, không liên lạc được | Mở theo dõi bàn giao, ghi kết quả không liên lạc được và nội dung đã xác minh. Tiếp tục theo dõi, chưa coi phòng là trống. |
| TH40 | Quá hạn, khách vẫn ở | Ghi nhận khách còn ở, thống nhất thời điểm rời phòng hoặc kiểm tra gia hạn. Chưa bàn giao thì chưa phân phòng cho lượt sau. |
| TH41 | Phòng trống, biết giờ khách rời | Nhập giờ bàn giao đã xác minh và ghi chú. Thời điểm phải từ ngày trả đến hiện tại. Hệ thống chốt phụ phí theo giờ đã xác minh. |
| TH42 | Phòng trống, không rõ giờ khách rời | Ghi giờ kiểm tra và căn cứ. Bổ sung giờ bàn giao nếu xác minh được, nếu không thì chuyển admin duyệt bỏ phụ phí. Không lấy giờ phát hiện phòng trống làm giờ khách rời. |
| TH43 | Đoàn muốn trả riêng một phòng | Thao tác trả phòng áp dụng cả booking. Chưa xác nhận trả cả đơn nếu còn phòng đang ở. Chưa thấy chức năng tách đơn hoặc trả từng phòng trong luồng này. |

### Cách tính trả muộn

| Giờ bàn giao thực tế | Phí trên tổng đơn giá một đêm của các phòng | Ví dụ tổng 1.200.000 đồng/đêm |
|---|---:|---:|
| Đến hết 12 giờ trưa ngày trả | 0% | 0 đồng |
| Sau 12 giờ đến đúng 18 giờ | 50%, làm tròn lên đến đồng | 600.000 đồng |
| Sau 18 giờ hoặc bàn giao sang ngày sau | 100% | 1.200.000 đồng |

Ví dụ khách được duyệt đến 17 giờ nhưng giao phòng lúc 18 giờ 05 thì tính 100%. Nếu giao lúc 17 giờ 55 và thanh toán xong lúc 18 giờ 10 thì tính 50%. Cách tính này áp dụng cho phụ phí trả muộn. Gia hạn qua đêm có quy trình báo giá và thu riêng.

## 5. Quyết toán, dọn phòng và đóng hồ sơ

**Số dư = tổng đơn đã cập nhật − (tổng đã thu − tổng đã hoàn).** Dùng tổng hiện tại trên hệ thống để tránh cộng lại gia hạn, dịch vụ hoặc phí đã ghi sổ.

| Mã | Tình huống | Staff xử lý và kết quả |
|---|---|---|
| TH44 | Số dư dương | Thu toàn bộ phần còn thiếu. Đơn tại quầy dùng tiền mặt hoặc QR payOS khi được cấu hình. Đơn online hiện hành dùng tiền mặt hoặc chuyển khoản tại quầy. Kiểm tra tiền thực nhận trước khi xác nhận. |
| TH45 | Khách chưa trả đủ hoặc có giao dịch chờ | Chưa xác nhận trả phòng. Đối soát giao dịch, xử lý QR và kiểm tra lại số dư. Nếu đã ghi bàn giao thì giữ giờ đó. |
| TH46 | Số dư bằng 0 | Kiểm tra không còn giữ gia hạn, đủ xác nhận trả sớm hoặc bàn giao, không còn thanh toán chờ. Xác nhận trả phòng. Hệ thống lưu giờ trả, chuyển sang `checked_out` và đánh dấu mọi phòng chờ dọn. |
| TH47 | Số dư âm | Kiểm tra khoản phải hoàn, thực hiện hoàn theo chức năng tương ứng và lưu đối chiếu. Hoàn vào ví cần tài khoản khách đang hoạt động. Giao dịch trả phòng kiểm tra không còn nợ phải thu, còn bước hoàn tất yêu cầu số dư đúng 0. |
| TH48 | Bồi thường chờ duyệt lúc khách đi | Nếu đủ điều kiện khác, có thể trả phòng. Theo dõi đến khi admin duyệt hoặc từ chối. Không hoàn tất khi khoản này còn chờ. |
| TH49 | Phát hiện hư hỏng sau khi trả | Ghi sự cố trên hồ sơ đã trả hoặc đã hoàn tất nếu đủ điều kiện. Xử lý duyệt, thu bổ sung khoản sau lưu trú hoặc hoàn chênh lệch qua bảng kê. Không nhận phòng lại. |
| TH50 | Dọn xong một phần hoặc toàn bộ | Sau khi dọn và kiểm tra, xác nhận riêng từng số phòng. Không xác nhận nếu phòng đang có khách hoặc đã có lượt trả mới hơn. Phòng chưa dọn vẫn bị loại khi xếp phòng mới. |
| TH51 | Đóng hồ sơ | Từ `checked_out`, kiểm tra số dư 0, không có giao dịch chờ, QR cần đối soát hoặc bồi thường chờ duyệt. Chọn **Hoàn tất hồ sơ**. Việc dọn phòng có thể xác nhận trước hoặc sau bước này. |

### Ví dụ quyết toán trọn đơn

Khách đặt 2 đêm, giá 1.200.000 đồng/đêm, đã cọc 1.200.000 đồng. Phát sinh dịch vụ 150.000 đồng, thuê thiết bị 100.000 đồng và giao phòng lúc 15 giờ ngày trả. Phí trả muộn là 600.000 đồng. Tổng đơn là 3.250.000 đồng. Staff thu thêm **2.050.000 đồng**. Nếu còn một sự cố đang chờ duyệt thì theo dõi riêng, chưa cộng tiền đề xuất vào số phải thu.

## Phạm vi kiểm chứng

Đối chiếu mã nguồn, chưa chạy giao dịch thực tế với cơ sở dữ liệu và payOS. Hướng dẫn tập trung vào đơn online theo chính sách cọc hiện hành và đơn tại quầy đã có trong hệ thống. Đơn online cũ có thể không có cùng nút thu tiền. Chưa thấy luồng riêng cho đổi phòng giữa kỳ, tách hóa đơn, nhận sớm có phụ phí hay tự động miễn giảm do tranh chấp.

- [Màn hình quản lý đơn](../src/main/webapp/WEB-INF/booking-management/list.jsp) và [thao tác tại quầy](../src/main/webapp/WEB-INF/booking-management/counter-payment.jsp)
- [Điều kiện xếp phòng](../src/main/java/dao/OnlineCheckInDAO.java), [khách online](../src/main/java/dao/OnlineStayArrivals.java) và [khách tại quầy](../src/main/java/dao/OfflineChildStayDAO.java)
- [Nghiệp vụ tại quầy](../src/main/java/dao/OfflineOperationsDAO.java), [chi phí lưu trú](../src/main/java/dao/StayChargeDAO.java) và [chính sách trả muộn](../src/main/java/util/LateCheckoutPolicy.java)
- [Chính sách online](../src/main/java/util/OnlineStayPolicy.java), [xử lý hủy đơn](../src/main/java/dao/BookingDAO.java) và [đóng hồ sơ](../src/main/webapp/WEB-INF/booking-management/departure-completion.jspf)
