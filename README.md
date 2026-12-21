# Group 4 SWP391

## Cập nhật theo dõi bàn giao phòng

Sau các migration `room_departure.sql`, `room_operations_v2.sql` và `room_supply_allocation_v3.sql`, chạy [room_departure_follow_up_v2.sql](HotelPage/src/main/resources/db/room_departure_follow_up_v2.sql) trên database đang dùng. Script thêm các trường theo dõi vào nhật ký hiện có, có thể chạy lại và giữ nguyên hồ sơ cũ. Clean and Build, sau đó triển khai lại WAR.

Staff mở **Quá hạn chưa bàn giao** để thấy phòng sắp đến hạn trong 30 phút và phòng quá hạn theo giờ trả có hiệu lực. Ghi riêng tình trạng liên hệ, tình trạng phòng và hạn theo dõi tiếp. Khi biết giờ khách trả, chỉ nhập giờ bàn giao thực tế; nếu chưa rõ giờ thì ghi giờ kiểm tra phòng. Khi đã thu hồi phòng, dùng báo cáo kiểm tra của đúng phòng trong **Dọn phòng và bàn giao**. Sau khi xác nhận báo cáo, hệ thống trở về hồ sơ bàn giao. Bấm **Xác nhận trả phòng** để ghi phụ phí trả muộn một lần và trả phòng nếu đủ điều kiện, hoặc giữ hồ sơ chờ quyết toán nếu còn khoản phải xử lý. Chỉ khi trả phòng hoàn tất mới tạo lượt dọn sau checkout theo quy trình hiện có.

Nếu đã thu hồi phòng nhưng không biết giờ khách rời đi, ghi giờ kiểm tra để Admin xác nhận giờ có căn cứ hoặc miễn phụ phí. Admin có thể yêu cầu xác minh bổ sung một lần. Phòng cuối đã chốt bàn giao còn nợ xuất hiện tại **Ngoại lệ lưu trú → Điều chỉnh và theo dõi quyết toán**, nơi Admin có thể nhận theo dõi và đặt hạn để staff hoàn tất trả phòng.

## Cập nhật quản lý lưu trú, dọn phòng và checkout (phat/checkout-room-operations)

1. Dừng ứng dụng và sao lưu database đang dùng. Chọn đúng database ứng dụng trong SSMS (HotelDB hoặc bản sao của nhóm).
2. Chạy [room_operations_v2.sql](HotelPage/src/main/resources/db/room_operations_v2.sql) trên schema 17.12 hiện hành. File có giao dịch và có thể chạy lại; không nhập lại dump dữ liệu.
3. Chạy [room_supply_allocation_v3.sql](HotelPage/src/main/resources/db/room_supply_allocation_v3.sql) để tách định mức theo độ tuổi và hạng phòng. File có thể chạy lại.
4. Với bộ dữ liệu demo 17.12, chạy [cleanup_legacy_demo_damage.sql](HotelPage/src/main/resources/db/cleanup_legacy_demo_damage.sql) để đóng hồ sơ demo cũ còn chờ duyệt.
5. Clean and Build WAR mới, triển khai lại trên Tomcat.

Admin vào Đồ dùng phòng, cấu hình riêng theo độ tuổi (người lớn, trẻ em, bé dưới 2 tuổi) hoặc tổng số lượng theo từng hạng phòng. Mỗi món chọn một cách cấp; cấu hình mới áp dụng cho lượt nhận phòng tiếp theo. Admin kiểm tra hai mức bồi thường thiết bị trong danh mục. Migration cung cấp định mức khởi tạo cho các món hiện có; mức hư hại ban đầu bằng 50% mức tối đa đã cấu hình để Admin đối chiếu và sửa theo bảng giá thực tế của khách sạn.

Staff vào **Dọn phòng** để chỉnh lịch mặc định (tầng 1–3: 11:00–11:30, tầng 4–6: 11:30–12:00), tạo lượt dọn bổ sung và ghi báo cáo. Từ chi tiết đơn, mở **Đồ dùng, trang thiết bị và bàn giao** để xác nhận cấp ban đầu, cấp thêm/thu hồi và kiểm tra checkout. Mỗi lượt kiểm tra đề xuất bổ sung đồ dùng miễn phí đến định mức hiện tại của phòng, kể cả lượt dọn bổ sung trong ngày; bồi thường đồ dùng hoặc thiết bị được ghi phí khi chốt báo cáo, không phát sinh hồ sơ chờ duyệt mới. Admin xem báo cáo bàn giao với bộ lọc có hoặc không phát sinh bồi thường. Các thao tác điều chỉnh giảm, theo dõi quyết toán và hồ sơ cũ còn chờ duyệt nằm tại Ngoại lệ lưu trú.

Các phòng đang lưu trú từ trước migration giữ số lượng, giá đã chốt và có thể xác nhận lại số đang được cấp qua công việc ban đầu. Báo cáo dọn phòng và bàn giao đã lưu là dữ liệu lịch sử. Các báo cáo sử dụng phiên bản số lượng từng món để ngăn ghi đúp khi nhiều tab hoặc nhân viên mở đồng thời.

Thiết bị cùng loại có nhiều chiếc có thể ghi thêm dòng tình trạng nếu các chiếc bị hư hại ở mức khác nhau. Sự cố do khách gây ra trong thời gian lưu trú hoặc khi kiểm tra bàn giao được tính theo mức bồi thường đã chốt. Sự cố lúc cấp ban đầu và khi dọn sau checkout thuộc xử lý của khách sạn. Chuyển từ bị hư hại sang hư hại hoàn toàn hoặc mất chỉ ghi phần chênh lệch đến mức tối đa. Sự cố chưa sửa xuất hiện trong danh sách công việc của Staff ngay sau khi báo cáo được xác nhận. Phòng còn sự cố hoặc chưa dọn xong được loại khỏi số phòng khả dụng và danh sách chọn phòng nhận khách. Đợt chỉnh giao diện và công việc sửa chữa sử dụng các bảng hiện hành, không cần migration bổ sung.

## Cập nhật database sau khi pull bản 17.12

**Máy đã có database cùng phiên bản 17.12 trước khi dọn bảng và cột**

Dừng Tomcat, sao lưu database và kiểm tra `DB_URL`. Trong SSMS, chọn đúng database ứng dụng rồi chạy từng file theo thứ tự dưới đây. Nếu có lỗi, dừng ở bước đó và đối chiếu dữ liệu trước khi tiếp tục. Mỗi file có giao dịch riêng. Các bước đã thành công vẫn có hiệu lực.

| Thứ tự | File | Thay đổi |
|---|---|---|
| 1 | [remove_stay_damage_rate.sql](HotelPage/src/main/resources/db/remove_stay_damage_rate.sql) | Kiểm tra giá đồ dùng và lịch sử phụ phí, gỡ `StayDamageRate` và hai cột liên kết. |
| 2 | [remove_booking_equipment.sql](HotelPage/src/main/resources/db/remove_booking_equipment.sql) | Gỡ `BookingEquipment` nếu mọi dòng thuê đều thuộc đơn đã hủy. Chi tiết thuê cũ chỉ còn trong backup. |
| 3 | [remove_unused_columns.sql](HotelPage/src/main/resources/db/remove_unused_columns.sql) | Xóa `BookingDetail.GuestName`, `RoomFloor.RequiredRoomTypeID` và `Equipment.DailyRentalPrice`. Script dừng nếu hai cột đầu có dữ liệu. Giá thuê cũ chỉ còn trong backup. |
| 4 | [remove_contact_addresses.sql](HotelPage/src/main/resources/db/remove_contact_addresses.sql) | Xóa vĩnh viễn Country, City, Street của AccountContact và Customer cùng Booking.ContactCountry, kể cả khi có dữ liệu. Kiểm tra bản sao lưu trước khi chạy. |
| 5 | [test_hotel_cleanup.sql](scripts/test_hotel_cleanup.sql) | Kiểm tra các cột, tổng dữ liệu và ràng buộc. Bản chuẩn có 38 bảng, 381 cột. Số dòng có thể khác giữa các máy. |

Nếu đã chạy bước 1–3 (38 bảng, 388 cột), chỉ chạy bước 4 và 5. Nếu chưa rõ trạng thái, có thể chạy lại cả năm bước trên bản 17.12. Không nhập lại dump hay tạo lại dữ liệu mẫu trên database đang dùng. Nếu dùng bản sao `HotelDB_Rooms`, cập nhật riêng bản sao đó. Bảng bổ sung của bản sao có thể làm tổng số bảng và cột khác bản chuẩn.

**Máy cài mới**

Chỉ khi chưa có database `HotelDB`, chạy [HotelDB_17.12.sql](HotelDB_17.12.sql) đã cập nhật rồi thực hiện bước 5. Bốn migration trên không thay thế các bước nâng cấp từ những phiên bản trước 17.12.

Sau khi kiểm tra SQL, Clean and Build dự án, gỡ bản triển khai cũ khỏi Tomcat rồi triển khai WAR mới để loại bỏ servlet `/walkin-account`. Kiểm tra đăng ký thông thường, hồ sơ khách, quản lý tài khoản, danh sách đánh giá và đặt phòng chỉ với họ tên, số điện thoại, email. Mở chi tiết đơn cũ và kiểm tra luồng thu tiền, bàn giao phòng tại quầy.

## Database quản lý phòng 30 phòng

Ứng dụng mặc định kết nối tới `HotelDB`. Để dùng bản sao 30 phòng, đặt biến môi trường hoặc thuộc tính JVM `DB_URL=jdbc:sqlserver://127.0.0.1:1433;databaseName=HotelDB_Rooms;encrypt=false` rồi khởi động lại ứng dụng. Nếu tài khoản SQL Server của máy khác cấu hình mặc định, đặt thêm `DB_USER` và `DB_PASSWORD`.

Máy đã có `HotelDB_Rooms` với 30 phòng không cần chạy lại. Để dựng trên máy khác từ bản HotelDB có cùng danh mục, ảnh và schema hiện hành, dừng các thao tác ghi rồi chạy trong SSMS theo thứ tự sau.

1. [Sao lưu và tạo bản sao độc lập](HotelPage/src/main/resources/db/hotel_rooms_clone.sql). Script từ chối ghi đè database đích. Giữ tệp sao lưu ở nơi hạn chế truy cập vì có dữ liệu khách hàng.
2. [Thiết lập 6 tầng và 6 hạng](HotelPage/src/main/resources/db/hotel_rooms_30.sql). Script kiểm tra các đơn đang hoạt động và lịch sử trước khi lưu. Nếu báo lỗi, dừng triển khai để kiểm tra dữ liệu nguồn.

Mỗi tầng dùng 5 trong 10 vị trí. Phòng đã rút khỏi mặt bằng vẫn có số phòng lịch sử trong `BookingDetail.AssignedRoomNumber`, các sự kiện dịch vụ tương ứng nằm trong `RoomServiceEventArchive`. Đơn thuộc hạng đã loại bỏ giữ tên và giá lúc đặt. Hai database độc lập, không tự đồng bộ giao dịch mới.


## Đồng bộ voucher Customer cho máy demo tháng 12/2026

Chỉ dùng trên **HotelDB demo riêng**, đã nhập dữ liệu nền. Sao lưu trước khi chạy và dừng ứng dụng.
Script **tắt các voucher khác đang bật**, giữ lịch sử thanh toán và tạo phiên bản mới cho mã đã dùng hoặc khác điều kiện.
Chạy lại sau khi sử dụng voucher sẽ cấp lại 10 lượt cho mã đã dùng. Không chạy trên dữ liệu thật.

Từ thư mục gốc của repo, dùng Windows Authentication và sửa địa chỉ nếu SQL Server của ứng dụng khác máy mặc định.

```powershell
sqlcmd -S 127.0.0.1,1433 -E -C -b -f 65001 -i scripts/setup-demo-vouchers.sql
```

Nếu dùng SSMS, chọn HotelDB và chạy lần lượt từng file UTF-8, dừng khi có lỗi.

1. [Cập nhật cấu trúc voucher](HotelPage/src/main/resources/db/voucher_campaign.sql)
2. [Đồng bộ bốn voucher demo](scripts/sync-demo-vouchers.sql)
3. [Kiểm tra danh sách Customer](scripts/check-customer-vouchers.sql)

Mỗi hạng phòng Deluxe, Standard, Premier, Executive, Grand Family Suite và Presidential Suite cần có đúng một bản ghi đang bật.
Nếu có thanh toán đang chờ gắn với voucher đang bật, bước đồng bộ sẽ dừng.
Sau khi chạy thành công, mở lại ứng dụng và vào `/promotions`. Từ 14 đến hết 31/12/2026 theo giờ Việt Nam,
kết quả cuối cùng gồm DECEMBER2026III (35%), DECEMBER2026II (30%), DECEMBER2026I (25%) và DECEMBER2026 (20%).
Tổng số bản ghi có thể khác nhau do các mã cũ vẫn được giữ lại. Sau ngày 31/12/2026 cả bốn mã đều hết hạn.

## 1. Project Structure

```text
HotelPage/
│
├── nb-configuration.xml
├── pom.xml
│
└── src/
    ├── main/
    │   ├── java/
    │   │   ├── controller/
    │   │   ├── dao/
    │   │   ├── db/
    │   │   ├── filter/
    │   │   ├── model/
    │   │   └── util/
    │   │
    │   └── webapp/
    │       ├── assets/
    │       │   ├── css/
    │       │   ├── icons/
    │       │   └── img/
    │       ├── META-INF/
    │       ├── script/
    │       └── WEB-INF/
    │           ├── booking/
    │           ├── customer/
    │           ├── details/
    │           ├── discount/
    │           ├── error/
    │           ├── history/
    │           ├── include/
    │           ├── login/
    │           ├── pay/
    │           ├── profile/
    │           ├── register/
    │           ├── reports/
    │           ├── room/
    │           ├── roomType/
    │           └── web.xml
    │
    └── test/
        └── java/
```

## 2. Database

Chạy [migration voucher](HotelPage/src/main/resources/db/voucher_campaign.sql) trên HotelDB trước khi triển khai UC40 và UC55. Migration có thể chạy lại, giữ liên kết thanh toán hiện có và áp dụng tính duy nhất của mã cho các voucher đang bật. Voucher cũ giữ trần 20% khi tính tiền. Voucher mới hỗ trợ mức giảm 1–100% trên giá phòng cơ bản. Tỷ lệ trên 20% cần mức giảm tối đa, tỷ lệ trên 30% cần xác nhận khi tạo. Hệ thống kiểm tra thời gian hiệu lực của mã, hạng phòng và giới hạn tài khoản khi tính giá thanh toán.

Trước khi triển khai UC-27, chạy [migration trả phòng muộn](HotelPage/src/main/resources/db/late_checkout.sql) trên HotelDB. Thời gian dự trù dọn phòng mặc định 45 phút, điều chỉnh bằng thuộc tính JVM `hotel.lateCheckout.cleaningMinutes`. Giờ nhận phòng lấy từ cấu hình `hotel.stay.checkIn` hiện có.

Chạy tiếp [migration theo dõi bàn giao](HotelPage/src/main/resources/db/departure_follow_up.sql) để bật danh sách **Quá hạn chưa bàn giao** trong màn quản lý đặt phòng. Lễ tân ghi nhận tình trạng, nguồn xác minh và giờ bàn giao nếu biết. Giờ ghi chú chỉ phục vụ đối chiếu. Với phòng đã bàn giao nhưng thiếu căn cứ về giờ, tài khoản admin xử lý ngoại lệ tại **Duyệt phụ phí**. Lễ tân tiếp tục quyết toán các khoản đã ghi nhận, trả phòng và xác nhận dọn xong.

Để kiểm tra trên Windows, chạy `mvn verify` từ thư mục `HotelPage`, rồi chạy `java -Dhotel.stay.checkIn=15:00 -cp "target/test-classes;target/classes;target/HotelPage-1.0-SNAPSHOT/WEB-INF/lib/*" dao.LateCheckoutIntegrationCheck`. Bài kiểm tra tạo và xóa một database riêng trên SQL Server theo cấu hình `DBContext`.

Chạy [migration UC-28](HotelPage/src/main/resources/db/stay_charges.sql) sau các migration thiết bị và thanh toán tại quầy. Nếu đã cài UC-28 trước khi có phương thức hoàn vào ví, chạy lại script này. Staff mở **Phụ phí lưu trú** từ chi tiết đơn. Admin mở mục cùng tên để xác minh và duyệt bồi thường. Khi phòng đã trả, Staff vẫn có thể ghi nhận khoản bồi thường vừa được duyệt. Mục **Thu / hoàn tại quầy** mặc định hoàn vào ví cho đơn liên kết tài khoản khách hàng đang hoạt động. Tiền mặt và chuyển khoản ghi nhận sau khi đã thực tế thu hoặc chi. Chạy `dao.StayChargeIntegrationCheck` với cùng classpath để kiểm tra UC-28 trên database riêng.

Khi cài mới, chạy [cấu hình thiết bị](HotelPage/src/main/resources/db/room_equipment_defaults.sql) rồi chạy [room_supplies_checkout.sql](HotelPage/src/main/resources/db/room_supplies_checkout.sql) trên database của ứng dụng. Script tạo danh mục đồ dùng và số lượng mặc định theo giường và sức chứa. Các lần sau giữ nguyên cấu hình đã lưu. Đặt `@ResetCapacityDefaults = 1` nếu muốn áp dụng lại số lượng chuẩn.

Với database cũ đã có `RoomSupply` và `StayDamageRate`, dừng ứng dụng, sao lưu database rồi chạy [remove_stay_damage_rate.sql](HotelPage/src/main/resources/db/remove_stay_damage_rate.sql). Script kiểm tra giá đồ dùng và thông tin phụ phí trước khi gỡ hai cột liên kết và bảng giá cũ. Nếu kiểm tra thất bại, đối chiếu dữ liệu trước khi chạy lại. Bản `HotelDB_17.12.sql` đã cập nhật không cần bước này.

Để thử trên database phát triển đã cài [luồng bàn giao quá hạn](HotelPage/src/main/resources/db/room_departure.sql), đặt `@SeedStaffDemo = 1` ở cuối cùng file đó. Khối mẫu dùng vị trí trống trên mặt bằng và in số phòng, mã đơn. Staff tìm **Mẫu phụ phí** trong **Đơn đặt phòng** để thử kiểm đếm đồ dùng và báo thiết bị hư hoặc mất. Ca cuối nằm trong **Quá hạn chưa bàn giao**. Chạy lại giữ các đơn và kết quả kiểm đếm đã có.

- Admin mở **Đồ dùng phòng** để thêm, sửa hoặc tạm ngưng đồ dùng. Giá 0 là miễn phí. Tại **Cấu hình theo hạng phòng**, nhập tổng số lượng thực cấp cho mỗi phòng, đặt 0 để bỏ món. Khi thêm đồ dùng hoặc hạng phòng mới, cần lưu cấu hình cho hạng phòng tương ứng.
- Khi nhận từng phòng, hệ thống lưu tên, giá và số lượng đã cấp. Các phòng đã nhận trước khi nâng cấp giữ nguyên dữ liệu cũ.
- Staff mở mục **Trả phòng**, nhập số còn dùng được và kiểm tra thiết bị. Phí đồ dùng bằng số đã trừ nhân đơn giá lúc nhận phòng. Staff chốt một lần, kể cả khi không phát sinh phí. Thiết bị cố định không cho thuê thêm.
- Admin mở **Phụ phí lưu trú → Sự cố & Bồi thường** để xem báo cáo và duyệt hoặc từ chối bồi thường thiết bị. Phòng quá hạn cũng cần chốt kiểm tra. Giờ bàn giao và miễn phí trả muộn được xử lý riêng. Chỉ hoàn tất khi đã xử lý các khoản chờ và quyết toán đủ.

Trước khi triển khai UC-26, chạy [migration giữ phòng khi gia hạn](HotelPage/src/main/resources/db/stay_extension.sql) sau khi nhập schema hoặc khi nâng cấp HotelDB. Lượt giữ có hiệu lực 10 phút trên cả luồng đặt online và tại quầy.

Trước khi triển khai thanh toán online bằng ví, chạy [migration thanh toán ví](HotelPage/src/main/resources/db/wallet_booking_payment.sql) trên database đã có `WalletTopUp`. Luồng giữ lựa chọn cọc 50%/trả 100%, nạp phần thiếu tối thiểu 2.000đ và tự thanh toán booking sau khi xác minh nạp tiền. QR ban đầu hết hạn cùng thời gian giữ phòng 15 phút; tiền được xác minh khi booking hết hạn/hủy chỉ được cộng vào ví.

Kiểm tra tích hợp ví: từ thư mục `HotelPage`, chạy `mvn test-compile package -DskipTests`, rồi `java -cp "target/test-classes;target/classes;target/HotelPage-1.0-SNAPSHOT/WEB-INF/lib/*" dao.WalletBookingPaymentIntegrationCheck` (Windows). Kiểm tra dùng SQL Server theo cấu hình `DBContext`, tạo database `WalletBookingTest_*` riêng và tự xóa sau khi chạy; tài khoản kiểm thử cần quyền tạo/xóa database. Không gọi payOS hay sửa dữ liệu trong database ứng dụng.

```text
NewDB.sql
```

Dữ liệu mẫu liên kết: [`HotelDB.seed.sql`](HotelDB.seed.sql). Xem tài khoản, tình huống và cách chạy tại [`DATABASE_SAMPLE.md`](DATABASE_SAMPLE.md).

[Script khởi tạo danh mục thiết bị](HotelPage/src/main/resources/db/equipment_rental.sql) dành cho máy chưa cài tính năng này. Nếu đã có danh mục, làm theo [hướng dẫn cập nhật 17.12](#cập-nhật-database-sau-khi-pull-bản-1712) ở đầu tài liệu để giữ dữ liệu cục bộ.

Trước khi triển khai chức năng quản lý phòng, chạy [migration quản lý phòng](HotelPage/src/main/resources/db/room_management.sql) trên HotelDB. Migration tạo danh mục 5 tầng, cho phép đổi số phòng và giữ liên kết với đặt phòng và lịch sử dịch vụ. Migration giữ tầng đã gán. Admin có thể dùng bộ lọc **Chưa gán tầng** để tìm và gán tầng thực tế.

Với DB cũ, chạy [migration xóa lịch bảo trì phòng](HotelPage/src/main/resources/db/remove_room_maintenance.sql) trước khi nâng cấp ứng dụng. Script xóa lịch sử bảo trì và dừng nếu còn lịch đang mở.

Trước khi triển khai bản **Quản lý phòng**, chạy [migration vận hành phòng](HotelPage/src/main/resources/db/room_operations.sql) sau `room_management.sql`. Sau khi áp dụng các migration đặt phòng theo hạng và giữ phòng online, chạy [migration vòng đời phòng](HotelPage/src/main/resources/db/room_lifecycle.sql). Migration bổ sung tên hạng đã đặt và số phòng đã gán. Tên hạng của đơn cũ được điền theo dữ liệu còn truy được khi nâng cấp. Các phòng cũ ngoài mặt bằng cần Admin đối chiếu trên danh sách.

Admin chọn số lượng cần thêm theo tầng và chọn hạng phòng chung hoặc theo từng số dự kiến. Hệ thống cấp số trống nhỏ nhất theo [mặt bằng khách sạn](HotelPage/src/main/java/model/HotelRoomLayout.java). Cả phòng hoạt động và ngừng khai thác đều tính trong 10 phòng vật lý mỗi tầng. Số phòng và tầng cố định sau khi tạo. Dùng các thao tác **Sửa**, **Ngừng khai thác** hoặc **Mở lại** ngay tại danh sách phòng.

Với HotelDB đang dùng, chạy [migration giữ phòng online](HotelPage/src/main/resources/db/online_room_reservations.sql) trước khi triển khai bản có giữ phòng theo số phòng và lưu người lớn, trẻ em theo từng phòng.

Trước khi triển khai luồng tìm phòng và tính phụ thu trẻ em, chạy [migration sức chứa và phụ thu](HotelPage/src/main/resources/db/online_room_party_pricing.sql) sau `online_room_reservations.sql`. Có thể chạy lại migration này nếu đã dùng bản tính bé dưới 2 tuổi vào tổng sức chứa. Tổng sức chứa áp dụng cho khách từ 2 tuổi trở lên. Bé dưới 2 tuổi có giới hạn riêng theo hạng phòng. Với lần chạy đầu, các hạng phòng hiện có giữ tổng số suất, có phụ thu 0đ và nhận bé dưới 2 tuổi sau khi admin cấu hình.

Để ghi nhận khách thực tế theo từng nhóm trong đơn online, chạy [migration khách đến theo nhóm](HotelPage/src/main/resources/db/online_arrival_party.sql) sau `offline_room_actual_guest_count.sql` và `online_room_party_pricing.sql`. Tổng số khách đã ghi trước đây vẫn được giữ nguyên để lễ tân đối chiếu.

Với HotelDB đã cài, chọn database đó trong SSMS rồi chạy [migration xóa bảng thông số phòng](HotelPage/src/main/resources/db/drop_room_type_specifications.sql). Bản cài mới từ `NewDB.sql` đã bỏ bảng này.

Trước khi triển khai UC65, chạy [migration đối soát thanh toán online](HotelPage/src/main/resources/db/online_payos_reconciliation.sql) trên database ứng dụng sau khi nhập schema gốc hoặc khi nâng cấp. Migration bổ sung dữ liệu đối soát cho các giao dịch payOS của khách hàng và có thể chạy lại.

## 3. Main Components

- Controller: Handle HTTP requests and application flow
- DAO: Handle database access
- Model: Represent application data
- Filter: Handle authentication
- JSP Views: Provide web pages
- Assets: CSS, JavaScript, icons and images
