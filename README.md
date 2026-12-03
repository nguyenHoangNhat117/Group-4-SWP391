# Group 4 SWP391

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

```text
NewDB.sql
```

Dữ liệu mẫu liên kết: [`HotelDB.seed.sql`](HotelDB.seed.sql). Xem tài khoản, tình huống và cách chạy tại [`DATABASE_SAMPLE.md`](DATABASE_SAMPLE.md).

Với HotelDB đã cài từ bản cũ, chạy [migration giới hạn phòng](HotelPage/src/main/resources/db/room_inventory_settings.sql) trước khi triển khai. Quản trị viên cập nhật giới hạn tại **Quản lý phòng → Chỉnh giới hạn**.

Với HotelDB chưa có trạng thái tiện nghi, chạy [migration tiện nghi](HotelPage/src/main/resources/db/amenity_status.sql) trước khi triển khai trang quản lý tiện nghi.

Trước khi triển khai chức năng quản lý phòng, chạy [migration quản lý phòng](HotelPage/src/main/resources/db/room_management.sql) trên HotelDB sau migration tiện nghi. Migration tạo danh mục 5 tầng, cho phép đổi số phòng và giữ liên kết với đặt phòng và lịch sử dịch vụ. Migration giữ tầng đã gán. Admin có thể dùng bộ lọc **Chưa gán tầng** để tìm và gán tầng thực tế.

Để sửa hàng loạt số phòng sai tầng, chạy [script chuẩn hóa số phòng](HotelPage/src/main/resources/db/normalize_room_numbers.sql) sau migration quản lý phòng. Giữ `@Apply = 0` để xem bảng số cũ và số mới. Đặt `@Apply = 1` rồi chạy lại để áp dụng. Script ưu tiên số trống nhỏ nhất trên tầng đã gán và liệt kê riêng các phòng chưa gán tầng.

Để chỉnh số tầng và giới hạn phòng trên trang admin, chạy [migration cấu hình tầng](HotelPage/src/main/resources/db/configurable_room_floors.sql) sau `room_management.sql`. Có thể chạy lại migration trên bản cũ để mở cấu hình tầng 5. Vào **Quản lý phòng → Cấu hình tầng và số phòng** để chọn từ 1 đến 9 tầng và đặt giới hạn từng tầng. Tổng sức chứa bằng tổng các giới hạn.

Với HotelDB đã cài, sau khi triển khai bản bỏ mô tả tiện nghi, chọn database của ứng dụng trong SSMS rồi chạy [migration xóa cột mô tả tiện nghi](HotelPage/src/main/resources/db/drop_amenity_description.sql).

Với HotelDB đang dùng, chạy [migration giữ phòng online](HotelPage/src/main/resources/db/online_room_reservations.sql) trước khi triển khai bản có giữ phòng theo số phòng và lưu người lớn, trẻ em theo từng phòng.

Trước khi triển khai luồng tìm phòng và tính phụ thu trẻ em, chạy [migration sức chứa và phụ thu](HotelPage/src/main/resources/db/online_room_party_pricing.sql) sau `online_room_reservations.sql`. Có thể chạy lại migration này nếu đã dùng bản tính bé dưới 2 tuổi vào tổng sức chứa. Tổng sức chứa áp dụng cho khách từ 2 tuổi trở lên. Bé dưới 2 tuổi có giới hạn riêng theo hạng phòng. Với lần chạy đầu, các hạng phòng hiện có giữ tổng số suất, có phụ thu 0đ và nhận bé dưới 2 tuổi sau khi admin cấu hình.

Với HotelDB đã cài, chọn database đó trong SSMS rồi chạy [migration xóa bảng thông số phòng](HotelPage/src/main/resources/db/drop_room_type_specifications.sql). Bản cài mới từ `NewDB.sql` đã bỏ bảng này.

Trước khi triển khai UC65, chạy [migration đối soát thanh toán online](HotelPage/src/main/resources/db/online_payos_reconciliation.sql) trên database ứng dụng sau khi nhập schema gốc hoặc khi nâng cấp. Migration bổ sung dữ liệu đối soát cho các giao dịch payOS của khách hàng và có thể chạy lại.

## 3. Main Components

- Controller: Handle HTTP requests and application flow
- DAO: Handle database access
- Model: Represent application data
- Filter: Handle authentication
- JSP Views: Provide web pages
- Assets: CSS, JavaScript, icons and images
