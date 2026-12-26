# Luxe Escape · Hotel Booking & Operations

![Java 11](https://img.shields.io/badge/Java-11-996515) ![Jakarta EE 10](https://img.shields.io/badge/Jakarta_EE-10-245782) ![SQL Server](https://img.shields.io/badge/Database-SQL_Server-993333) ![Build status](https://img.shields.io/badge/WAR_build-verified_locally-brightgreen) ![Test status](https://img.shields.io/badge/Tests-SQL_checks_%26_manual_cases-blue)

**EN** · A hotel sells a room category online, but its front desk must hand over a specific room that is clean, available and ready for the arriving party. Luxe Escape connects those two decisions. Guests can book and pay online, receptionists manage each room through checkout, and administrators can trace room availability, charges and revenue.

**VI** · Khách đặt theo hạng phòng, còn lễ tân phải giao đúng một phòng thực tế đủ sức chứa, đã dọn xong và sẵn sàng đón khách. Luxe Escape kết nối hai khâu này trong cùng ứng dụng. Khách tự đặt và thanh toán, lễ tân theo dõi từng phòng đến khi bàn giao, còn quản trị viên đối chiếu tồn phòng, phụ phí và doanh thu.

**SWP391 · Group 4** | Java web application · Ứng dụng web Java

![Luxe Escape lobby artwork used in the booking flow · Ảnh sảnh khách sạn trong giao diện đặt phòng](./HotelPage/src/main/webapp/assets/img/lobby.jpg)


## Contents · Mục lục

[Features / Tính năng](#features) · [Architecture / Kiến trúc](#architecture) · [Database / Dữ liệu](#database) · [Engineering / Kỹ thuật](#engineering) · [Repository / Thư mục](#structure) · [Quick start / Chạy thử](#quick-start) · [Contributions & roadmap / Đóng góp và hướng phát triển](#contributions)

<a id="features"></a>

## Features by role · Chức năng theo vai trò

| Actor · Vai trò | English | Tiếng Việt |
|---|---|---|
| Guest · Khách vãng lai | Search dates and party sizes, compare room categories, prices and reviews, prepare a booking, register or sign in. | Tìm theo ngày và thành phần đoàn, xem hạng phòng, giá và đánh giá, chuẩn bị đơn rồi đăng ký hoặc đăng nhập. |
| Customer · Khách hàng | Confirm a booking, apply eligible vouchers, pay a 50% deposit or the full amount, top up a wallet via payOS, track payments, cancel eligible bookings and review stays. Manage profile, avatar, password and notifications. | Xác nhận đơn, áp mã đủ điều kiện, đặt cọc 50% hoặc trả đủ, nạp ví qua payOS, xem lịch sử, hủy đơn theo chính sách và đánh giá kỳ nghỉ. Quản lý hồ sơ, ảnh đại diện, mật khẩu và thông báo. |
| Staff · Lễ tân và vận hành | Handle online arrivals and walk-ins, assign rooms, record actual occupants and collect cash or QR payments. Manage extensions, late departures, cleaning, supplies, inspections and settlement. Look up customers and vouchers, moderate reviews and manage notifications. | Tiếp nhận đơn online hoặc tại quầy, gán phòng, ghi khách thực tế, thu tiền mặt hoặc QR. Xử lý gia hạn, trả muộn, lịch dọn, cấp phát, kiểm kê và quyết toán. Tra khách hàng và voucher, kiểm duyệt đánh giá, quản lý thông báo. |
| Admin · Quản trị viên | Manage accounts, floors, rooms, room categories, equipment, supply allowances and voucher campaigns. Review handovers, fee adjustments, outstanding balances, wallet records and revenue reports. | Quản lý tài khoản, tầng, phòng, hạng phòng, thiết bị, định mức đồ dùng và chương trình khuyến mãi. Xem báo cáo bàn giao, xử lý điều chỉnh phí và công nợ, theo dõi ví và doanh thu. |

The dump also contains the legacy role names `manager` and `it_support`. Current login accepts `customer`, `staff` and `admin`. / Schema còn lưu hai tên quyền cũ. Ba quyền đăng nhập hiện hành được xác định trong [AuthSupport.java](./HotelPage/src/main/java/util/AuthSupport.java).

<details>
<summary>Screen guide · Các màn hình nên xem khi demo</summary>

| Role | Path relative to /hotel · Đường dẫn tương đối | What to look for · Điểm quan sát |
|---|---|---|
| Guest | `/home`, `/room` | Search inventory for a stay · Tìm phòng theo kỳ nghỉ |
| Customer | `/history`, `/wallet` | Booking history and balance · Lịch sử đặt phòng và số dư |
| Staff | `/booking-management`, `/counter-payment` | Open an order before collecting payment · Mở chi tiết đơn để thu tiền |
| Staff | `/room-operations`, `/departure-follow-up` | Inspection, handover and follow-up · Kiểm kê, bàn giao và theo dõi quá hạn |
| Admin | `/room?view=admin-list`, `/room-supplies` | Room lifecycle and supply policies · Vòng đời phòng và định mức cấp phát |
| Admin | `/dashboard`, `/reports`, `/hotel-wallet` | Revenue and financial oversight · Doanh thu và theo dõi dòng tiền |

</details>

### Product screenshots · Giao diện thực tế

**Guest · Tìm phòng.** Available categories, nightly rates and occupancy limits for the selected dates. / Khách so sánh hạng phòng còn trống, giá mỗi đêm và sức chứa trước khi thêm vào giỏ.

![Room search results with prices and available rooms · Kết quả tìm phòng theo ngày lưu trú](./docs/screenshots/room-search.png)

<details>
<summary>Staff · Kiểm tra bàn giao phòng tại quầy</summary>

A confirmed checkout inspection for room 202 shows the items issued, quantities returned in usable condition and compensation. / Báo cáo bàn giao phòng 202 ghi nhận số đồ dùng đã cấp, số còn dùng được và khoản bồi thường.

![Confirmed room handover inspection · Báo cáo kiểm tra bàn giao phòng 202 đã xác nhận](./docs/screenshots/room-handover.png)

</details>

<details>
<summary>Admin · Dashboard doanh thu</summary>

Administrators can filter by date and compare collections, refunds and net receipts. / Quản trị viên lọc theo kỳ để đối chiếu tổng đã thu, tiền hoàn và số còn lại trên biểu đồ theo ngày.

![Revenue dashboard with collections, refunds and daily chart · Dashboard doanh thu với số tiền thu, hoàn và biểu đồ theo ngày](./docs/screenshots/revenue-dashboard.png)

</details>

<a id="architecture"></a>

## Stack & architecture · Công nghệ và kiến trúc

Luxe Escape ships as one Maven WAR. Servlets coordinate requests, JSPs render HTML, and DAOs execute parameterized SQL via JDBC. / Ứng dụng đóng gói thành một WAR. Servlet điều phối yêu cầu, JSP dựng giao diện phía máy chủ, DAO truy cập SQL Server qua JDBC.

| Layer · Lớp | Implementation · Thành phần |
|---|---|
| Runtime & build | Java 11 target, Jakarta EE API 10.0.0 (provided), Apache Maven, Compiler Plugin 3.11.0, WAR Plugin 3.3.2 |
| Web | Jakarta Servlet, JSP, JSTL API 3.0.2 + GlassFish JSTL 3.0.1, HTML/CSS, JavaScript, Bootstrap 5.0.2, Bootstrap Icons, Litepicker, QRCode.js |
| Persistence · Dữ liệu | Microsoft SQL Server, T-SQL, Microsoft JDBC Driver 12.8.0.jre11. The POM also declares Jakarta Persistence 3.1.0 and Hibernate Core 6.2.7.Final. / POM cũng khai báo JPA và Hibernate, còn các DAO nghiệp vụ dùng JDBC. |
| Integrations · Tích hợp | payOS checkout and webhook, Jackson Databind 2.17.2, Jakarta Mail 2.0.1 over Gmail SMTP/STARTTLS |
| Operations · Vận hành | Servlet context listeners for expiry and reconciliation, server-sent events for notifications · Tác vụ nền xử lý hết hạn, đối soát và luồng thông báo SSE |

```mermaid
flowchart LR
    B[Browser / Trình duyệt] --> F[Servlet filters]
    F --> C[Servlet controllers]
    C --> V[JSP + JSTL]
    V --> B
    C --> D[DAO / JDBC]
    D --> S[(SQL Server / HotelDB)]
    C --> P[payOS]
    P -->|Webhook| C
    L[Background listeners] --> D
    L -->|Reconcile| P
    C --> M[Gmail SMTP]
```

[Dependency versions · Phiên bản thư viện](./HotelPage/pom.xml) · [Background jobs · Tác vụ nền](./HotelPage/src/main/java/listener)

<a id="database"></a>

## Data model · Thiết kế cơ sở dữ liệu

| Domain · Nhóm | Core relationships · Quan hệ chính |
|---|---|
| Identity · Danh tính | `User` supplies login and role. `Customer` and `AccountContact` hold profile data linked by user ID. / Tài khoản liên kết hồ sơ khách hoặc thông tin liên hệ nhân sự qua mã người dùng. |
| Inventory · Tồn phòng | `RoomFloor` → `Room` ← `RoomType`. A category defines capacity and pricing across physical rooms. / Tầng xác định vị trí, hạng xác định sức chứa và giá cho nhiều phòng vật lý. |
| Booking · Đặt phòng | `Customer` → `Booking` → `BookingDetail`. Each detail records a booked category and can receive a room number at check-in. / Mỗi dòng giữ hạng đã đặt và có thể được gán phòng khi khách đến. |
| Operations · Lưu trú | `RoomTypeSupply` and `RoomTypeEquipment` define standard allocations. `RoomOperationTask` tracks work against a booking detail. `RoomDepartureLog` and `StayCharge` retain handover and charge records. / Định mức theo hạng tách khỏi công việc, bàn giao và phụ phí phát sinh của từng lượt ở. |
| Money · Thanh toán | `Payment` links to a booking and optionally a `Discount`. `DiscountRoomType` scopes offers to categories. `Wallet`, `WalletTransaction` and `WalletTopUp` track balances, movements and top-ups. / Có thể lần từ đơn đến lần thu và mã giảm giá, hoặc từ ví đến lịch sử biến động và yêu cầu nạp. |
| Feedback · Phản hồi | `Review` refers to a booking. `NotificationRecipient` links a notification to its audience. / Đánh giá gắn với đơn, người nhận thông báo được lưu riêng. |

[Base schema and seed · Schema và dữ liệu mẫu](./HotelDB_Finall.sql) · [Feature migrations · Các bản nâng cấp](./HotelPage/src/main/resources/db) · [Earlier ERD snapshot · Sơ đồ ERD phiên bản trước](./HotelPage/docs/erd/HotelDB_ERD.png)

<details>
<summary>View the earlier ERD · Xem sơ đồ dữ liệu phiên bản trước</summary>

![Earlier HotelDB entity relationships · Quan hệ giữa các bảng trong phiên bản HotelDB trước](./HotelPage/docs/erd/HotelDB_ERD.png)

</details>

<!-- Replace with the diagram exported after migration / Bỏ dấu chú thích khi có ERD sau migration.
![Luxe Escape database ERD / Sơ đồ quan hệ dữ liệu](./docs/database-erd.png)
-->

<a id="engineering"></a>

## Engineering details · Điểm nhấn kỹ thuật

- **Room allocation · Gán phòng.** Online orders reserve a category while reception records the room and actual party at arrival. A multi-room order can therefore track separate arrivals, departures and charges. / Tách hạng đã bán khỏi phòng được giao giúp lễ tân nhận, trả và tính phụ phí riêng từng phòng trong cùng đơn. [Stay workflow · Quy trình lưu trú](./HotelPage/docs/luu-tru-tung-phong.md)
- **Wallet consistency · Nhất quán số dư.** The payment DAO locks booking and payment rows with `UPDLOCK, HOLDLOCK`. Its debit checks the available balance inside the transaction. / Đọc trạng thái và trừ ví trong cùng giao dịch, có điều kiện đủ số dư khi cập nhật, giúp xử lý hai lần xác nhận đồng thời. [WalletBookingPaymentDAO](./HotelPage/src/main/java/dao/WalletBookingPaymentDAO.java)
- **Payment reconciliation · Đối soát.** The webhook checks the payOS signature before processing the event. Background jobs also reconcile online and counter QR payments. / Webhook xác minh chữ ký trước khi xử lý, tác vụ nền đối soát các giao dịch online và QR tại quầy còn chờ. [Webhook](./HotelPage/src/main/java/controller/PayOSWebhookServlet.java) · [Reconciler](./HotelPage/src/main/java/listener/OnlinePayOSReconciler.java)
- **Access and recovery · Phân quyền và khôi phục.** Protected routes reload the account and invalidate stale sessions after a role, password or status change. New passwords use salted PBKDF2-HMAC-SHA256 with 210,000 iterations. Recovery OTPs expire after five minutes. Profile updates check a CSRF token. / Hệ thống kiểm tra lại quyền từ DB, hủy phiên khi tài khoản thay đổi, băm mật khẩu mới với salt riêng và giới hạn thời gian dùng OTP. Form hồ sơ kiểm tra token CSRF. [Filter](./HotelPage/src/main/java/filter/AuthenticationFilter.java) · [Password storage](./HotelPage/src/main/java/util/PasswordUtil.java) · [Recovery](./HotelPage/src/main/java/util/PasswordRecovery.java) · [Profile](./HotelPage/docs/profile.md)
- **Verification · Kiểm thử.** The local Maven build produced the WAR and reported “No tests to run.” SQL checks validate cleanup migrations. Manual cases cover departure timing, handover and fee decisions. The repository has no configured CI workflow or published coverage figure. / Maven đã đóng gói WAR thành công và không tìm thấy bài test tự động để chạy. Có script kiểm tra migration và kịch bản thủ công cho bàn giao, trả muộn, xử lý phí. Chưa có workflow CI hay số liệu coverage được công bố. [SQL checks](./scripts/test_hotel_cleanup.sql) · [Departure test cases](./HotelPage/DEPARTURE_TEST_CASES.md)

<a id="structure"></a>

## Repository map · Cấu trúc thư mục

```text
.
├── HotelDB_Finall.sql           # Base schema + sample rows / Schema gốc và seed
├── scripts/                    # SQL checks and demo utilities / Kiểm tra và dữ liệu demo
├── docs/diagrams/              # Guest screen flow / Luồng màn hình khách
└── HotelPage/
    ├── pom.xml                 # Maven WAR build / Cấu hình đóng gói
    ├── docs/                   # Workflows, ERD, DBML / Tài liệu nghiệp vụ
    └── src/main/
        ├── java/
        │   ├── controller/     # HTTP endpoints / Điều phối yêu cầu
        │   ├── filter/         # Access, language, notifications / Bộ lọc
        │   ├── listener/       # Scheduled work / Tác vụ nền
        │   ├── dao/            # Queries and transactions / Truy vấn, giao dịch
        │   ├── db/             # JDBC connection settings / Kết nối
        │   ├── model/          # Domain objects and DTOs / Mô hình dữ liệu
        │   └── util/           # Booking policies and integrations / Quy tắc, tích hợp
        ├── resources/db/       # Version-specific SQL changes / Migration theo phiên bản
        └── webapp/             # WEB-INF (JSP), assets, scripts / Giao diện
```

<a id="quick-start"></a>

## Quick start · Cài đặt và chạy thử

**Prerequisites · Yêu cầu** — JDK 11+, Maven 3, Tomcat 10.1, SQL Server 2019+ with TCP/IP, and SSMS or `sqlcmd`. Commands below use PowerShell from the repository root. / Các lệnh dùng PowerShell tại thư mục chứa `HotelDB_Finall.sql`. Chọn JDK làm `JAVA_HOME` và đặt thư mục `bin` của Maven trên `PATH`.

### 1. Clone · Tải mã nguồn

```powershell
git clone https://github.com/nguyenHoangNhat117/Group-4-SWP391.git
cd Group-4-SWP391
```

### 2. Initialize HotelDB · Khởi tạo dữ liệu

Use a fresh local instance with no existing `HotelDB`. The dump creates the database (compatibility level 150) and inserts sample data. The first command uses Windows authentication with permission to create a database. / Dùng instance phát triển chưa có `HotelDB`. Lệnh đầu dùng tài khoản Windows có quyền tạo database. Với SSMS, mở dump và chạy toàn bộ, sau đó chọn lại **HotelDB** trước khi chạy từng migration.

```powershell
$server = '127.0.0.1,1433'
sqlcmd -S $server -E -C -b -i .\HotelDB_Finall.sql
if ($LASTEXITCODE -ne 0) { throw 'HotelDB import failed' }

$updates = @(
    'HotelPage/src/main/resources/db/room_inventory_settings.sql'
    'HotelPage/src/main/resources/db/room_type_sale_policy.sql'
    'HotelPage/src/main/resources/db/room_operations_v2.sql'
    'HotelPage/src/main/resources/db/room_supply_allocation_v3.sql'
    'HotelPage/src/main/resources/db/room_departure_follow_up_v2.sql'
    'HotelPage/src/main/resources/db/room_departure_fee_review.sql'
    'scripts/add-account-contact-city.sql'
    'scripts/add-customer-city.sql'
)
foreach ($file in $updates) {
    sqlcmd -S $server -d HotelDB -E -C -b -f 65001 -i $file
    if ($LASTEXITCODE -ne 0) { throw "Migration failed at $file" }
}
```

The migration directory also contains rollback, cleanup and demo scripts. On an existing database, back up first and select migrations for its current schema. The historical cleanup check expects the city columns to be absent. Run it only at that migration stage. / Với DB đã sử dụng, sao lưu và chọn migration theo phiên bản. Script kiểm tra dọn schema cũ yêu cầu chưa có cột thành phố, trong khi màn hình hồ sơ hiện tại sử dụng cột này.

### 3. Configure the application · Cấu hình ứng dụng

Create a SQL login mapped to a database user with read/write access to `HotelDB`. Set these variables in the shell used to start Tomcat. / Tạo login SQL và ánh xạ sang user có quyền đọc, ghi trên `HotelDB`. Thay giá trị mẫu, đặt biến trong cùng cửa sổ khởi động Tomcat. Nếu chạy từ IDE, cấu hình biến cho tiến trình server.

```powershell
$env:DB_URL = 'jdbc:sqlserver://127.0.0.1:1433;databaseName=HotelDB;encrypt=true;trustServerCertificate=true'
$env:DB_USER = '<local-sql-login>'
$env:DB_PASSWORD = '<local-sql-password>'
$env:APP_BASE_URL = 'http://localhost:8080/hotel'
$env:CATALINA_HOME = 'C:\Tools\apache-tomcat-10.1'  # actual installation / đường dẫn thực tế
```

| Feature · Chức năng | Additional settings · Cấu hình bổ sung |
|---|---|
| Recovery and account mail · Email OTP và tài khoản | `SMTP_USER`, `SMTP_APP_PASSWORD` for Gmail SMTP, plus `APP_BASE_URL` for account links · Dùng Gmail và mật khẩu ứng dụng, đặt URL gốc để tạo liên kết. |
| Online payments and QR · Thanh toán và QR | `PAYOS_CLIENT_ID`, `PAYOS_API_KEY`, `PAYOS_CHECKSUM_KEY`, `HOTEL_PUBLIC_BASE_URL` (public HTTPS URL including context, e.g. `https://your-host.example/hotel`). Register `/payment/payos-webhook` under that base with payOS. / Đặt khóa của kênh thanh toán và URL HTTPS có context, cấu hình webhook tương ứng trong payOS. |
| Avatar uploads · Tải ảnh đại diện | Give Tomcat write access to the configured `avatarStoragePath`, default `C:/HotelUploads/avatars`. / Cấp quyền ghi thư mục ảnh hoặc chỉnh đường dẫn trong [web.xml](./HotelPage/src/main/webapp/WEB-INF/web.xml). |

### 4. Build and deploy · Đóng gói và triển khai

```powershell
mvn -f HotelPage/pom.xml clean package
if ($LASTEXITCODE -ne 0) { throw 'WAR build failed' }
Copy-Item .\HotelPage\target\HotelPage-1.0-SNAPSHOT.war "$env:CATALINA_HOME\webapps\hotel.war"
& "$env:CATALINA_HOME\bin\catalina.bat" run
```

Open the home page, search for a future stay, then open a room category. To test a customer flow with a password you control, register a local account. / Mở trang chủ, chọn ngày lưu trú trong tương lai và xem một hạng phòng. Đăng ký tài khoản cục bộ để thử luồng khách hàng với mật khẩu tự đặt. [Home · Trang chủ](http://localhost:8080/hotel/home) · [Register · Đăng ký](http://localhost:8080/hotel/register)

### 5. Seed accounts · Tài khoản mẫu

| Actor · Vai trò | Username | Entry point · Điểm vào |
|---|---|---|
| Guest · Khách vãng lai | No login · Không cần đăng nhập | `/home` |
| Customer · Khách hàng | `customer` | `/history` |
| Staff · Nhân viên | `staff` | `/staff/dashboard` |
| Admin · Quản trị viên | `admin` | `/dashboard` |

The dump stores password hashes for these users. Obtain the demo passwords from the project maintainer for staff and admin walkthroughs. / Dump lưu mật khẩu các tài khoản trên ở dạng băm. Để demo nghiệp vụ nhân viên và quản trị, lấy mật khẩu tương ứng từ người quản lý dữ liệu mẫu.

<a id="contributions"></a>

## Contributions & roadmap · Đóng góp cá nhân và hướng phát triển

**Personal contribution · Phần việc cá nhân** — Replace the bracketed fields with one feature you owned and evidence a reviewer can inspect. / Điền một tính năng bạn phụ trách và dẫn chứng có thể đối chiếu.

| Name & role · Họ tên và vai trò | Scope · Phạm vi | Decision & trade-off · Quyết định và đánh đổi | Evidence & outcome · Minh chứng và kết quả |
|---|---|---|---|
| [Name / Họ tên] · [Role / Vai trò] | [Use case, module] | [Constraint, solution, reason / Ràng buộc, cách xử lý, lý do] | [PR or commit / PR hoặc commit] · [Test case or measured result / Ca kiểm thử hoặc kết quả đo] |

**Planned work · Kế hoạch dự kiến** — Fill in after the team agrees on scope. / Điền sau khi nhóm thống nhất phạm vi.

- [ ] [Feature / Tính năng] — [Who benefits and how / Người dùng và giá trị] — [Acceptance criterion / Tiêu chí nghiệm thu]
- [ ] [Engineering improvement / Cải tiến kỹ thuật] — [Current limitation / Hạn chế hiện tại] — [Verification method / Cách kiểm chứng]
