# Hồ sơ cá nhân – Luồng nghiệp vụ và các trường hợp xử lý

Phân tích từ mã nguồn HotelPage và [HotelDB_13.12.sql](../../HotelDB_13.12.sql) ngày 13/12/2026. Các kết quả bên dưới là hành vi dự kiến khi đọc code, chưa phải kết quả chạy kiểm thử. Mỗi mã trong bảng dùng để tra cứu một tình huống.

Phạm vi gồm hồ sơ của chính người đang đăng nhập, ảnh đại diện, đổi mật khẩu từ menu tài khoản và những nơi sử dụng lại dữ liệu hồ sơ. Trang quản lý khách hàng `/customers` và quản trị tài khoản `/users` có luồng riêng. Các URL bên dưới được tính từ context path của ứng dụng.

## 1. Ai có thể thực hiện thao tác nào?

| Thao tác | Customer | Staff | Admin |
|---|---|---|---|
| Mở hồ sơ | Menu tài khoản | Bấm tên trên dashboard | Bấm tên trên dashboard |
| Xem, sửa, hủy, lưu hồ sơ cá nhân | Có | Có | Có |
| Nguồn tên đăng nhập và tên hiển thị | User | User | User |
| Nguồn họ tên, email, điện thoại và địa chỉ | Customer | AccountContact | AccountContact |
| Đổi ảnh đại diện | Có | Không | Không |
| Đổi mật khẩu | Menu tài khoản | Thanh bên hồ sơ | Thanh bên hồ sơ |
| Quay lại dashboard từ hồ sơ | Dùng điều hướng trang khách | `/staff/dashboard` | `/dashboard` |
| Sửa username, quyền, trạng thái hoặc hồ sơ người khác qua `/profile` | Không | Không | Không |

**Luồng chính** — Đăng nhập → mở hồ sơ → xem dữ liệu → chọn **Chỉnh sửa hồ sơ** → sửa thông tin → chọn **Lưu** → kiểm tra dữ liệu → ghi hai bảng trong một giao dịch → cập nhật session → tải lại hồ sơ và báo thành công. **Hủy** sẽ tải lại trang. Tải ảnh và đổi mật khẩu là hai thao tác độc lập với nút Lưu.

## 2. Kiểm tra truy cập trước khi xử lý

[AuthenticationFilter](../src/main/java/filter/AuthenticationFilter.java) áp dụng cho `/profile`, `/avatar` và `/change-password`. Filter đặt chính sách không lưu cache, kiểm tra session rồi đọc lại tài khoản bằng UserID. Riêng `/avatar/image` tự kiểm tra tại servlet, xem mục 7.

| Mã | Tình huống | Kết quả |
|---|---|---|
| A01 | Chưa đăng nhập, session hết hạn, thiếu loggedUser hoặc đối tượng sai kiểu | Chuyển đến `/login`. Không tự lưu URL hồ sơ để quay lại. |
| A02 | Không thể truy vấn tài khoản trong filter | HTTP 503. Dừng trước khi xử lý hồ sơ. |
| A03 | Tài khoản không còn tồn tại, không active hoặc quyền ngoài customer, staff, admin | Hủy session, chuyển đến `/login?error=account-status`. |
| A04 | Quyền hoặc mật khẩu trong DB khác session, kể cả khi quyền mới vẫn hợp lệ | Xử lý như A03. Áp dụng cả khi người dùng đang sửa rồi mới nhấn Lưu. |
| A05 | Tài khoản hợp lệ | Nạp lại loggedUser từ DB. Cả ba quyền được qua `/profile` và `/change-password` vì filter xét hai đường dẫn này trước nhóm URL dành cho khách. |
| A06 | Staff hoặc admin gửi trực tiếp POST `/avatar` | HTTP 403 ngay tại filter. |
| A07 | POST hồ sơ hoặc đổi mật khẩu thiếu hoặc sai CSRF token khi phiên vẫn hợp lệ | HTTP 403, yêu cầu tải lại trang. Đọc tham số csrfToken trước, chỉ dùng header X-CSRF-Token nếu thiếu tham số. |
| A08 | Gửi thêm userId, customerId, username, role, accountStatus, avatar hoặc password trong form hồ sơ | Servlet bỏ qua các trường này. Tài khoản đích luôn lấy theo loggedUser.id. |

## 3. Xem, chỉnh sửa và hủy

GET `/profile` lấy hoặc tạo CSRF token, nạp thông tin vào request attribute `customer` rồi chuyển nội bộ đến [profile.jsp](../src/main/webapp/WEB-INF/profile/profile.jsp). Tên biến customer dùng chung cho cả ba vai trò.

| Mã | Tình huống | Xử lý và kết quả trên màn hình |
|---|---|---|
| V01 | Customer có hồ sơ | CustomerDAO lấy Customer theo UserID và nối User. Thanh bên hiện tên rồi họ, email và ảnh. Hai ô username và displayName lấy từ loggedUser. |
| V02 | Customer chưa có bản ghi hoặc truy vấn Customer gặp SQLException | DAO trả null, JSP dùng đối tượng rỗng cho phần ảnh. Thông tin liên hệ trống, ảnh mặc định. Vẫn có thông tin tài khoản. Không hiện lỗi truy vấn riêng. |
| V03 | Staff hoặc admin có AccountContact | Hiện thông tin liên hệ, ảnh mặc định, tên hiển thị hoặc username nếu tên hiển thị trống. Có liên kết quay lại dashboard. |
| V04 | Staff hoặc admin chưa có AccountContact | Trả đối tượng trống. Có thể nhập và lưu lần đầu để tạo dòng liên hệ. |
| V05 | Đọc AccountContact gặp SQLException | Servlet ném ServletException với thông báo Unable to load profile. Thông thường trả HTTP 500. |
| V06 | Mở trang lần đầu hoặc sau khi lưu | Các ô chỉ đọc, quốc gia và thành phố bị khóa. Hiện Chỉnh sửa hồ sơ, ẩn Lưu và Hủy. Nút Chi tiết tài khoản không có xử lý chuyển trang riêng. |
| V07 | Chọn Chỉnh sửa hồ sơ | Mở tám trường, bật hai danh sách địa chỉ, hiện Lưu và Hủy, ẩn nút chỉnh sửa. Username luôn chỉ đọc. |
| V08 | Chọn Hủy | Trình duyệt tải lại URL hiện tại, bỏ dữ liệu đang sửa. Không gửi POST. Thông báo trên URL cũ có thể hiện lại. |
| V09 | Nhấn Lưu khi chưa thay đổi gì | Không so sánh dữ liệu cũ và mới. Nếu hợp lệ vẫn thực hiện giao dịch như bình thường. |
| V10 | JavaScript không chạy | Nút chỉnh sửa không mở khóa form, danh sách địa chỉ không tải và chọn ảnh không tự gửi. |

## 4. Kiểm tra dữ liệu khi lưu

POST `/profile` đọc UTF-8, kiểm tra session và CSRF, chuyển giá trị thiếu thành chuỗi rỗng rồi gọi Java `trim()` cho cả tám trường. Độ dài tính theo `String.length()` của Java. Khoảng trắng giữa các từ được giữ nguyên.

| Trường | Tham số | Bắt buộc | Tối đa | Quy tắc thực tế |
|---|---|---|---:|---|
| Tên đăng nhập | username | Không sửa | — | Servlet không đọc giá trị gửi lên |
| Tên hiển thị | displayName | Có | 100 | HTML required và maxlength. Server kiểm tra lại sau trim |
| Tên | firstName | Không | 50 | Không giới hạn loại ký tự |
| Họ | lastName | Không | 50 | Không giới hạn loại ký tự |
| Email | email | Không | 100 | HTML type=email. Server yêu cầu phần trước @, tên miền có dấu chấm và phần sau dấu chấm, không chứa khoảng trắng hoặc @ thứ hai |
| Điện thoại | phone | Không | 20 | Không kiểm tra định dạng, đầu số, chỉ chữ số hay tính duy nhất |
| Quốc gia | country | Không | 50 | Server chỉ kiểm tra độ dài |
| Thành phố | city | Giao diện yêu cầu nếu có quốc gia | 50 | Server không kiểm tra quan hệ với quốc gia |
| Đường | street | Không | 100 | Không bắt buộc khi đã có quốc gia hoặc thành phố |

| Mã | Dữ liệu hoặc thao tác | Kết quả |
|---|---|---|
| D01 | Tên hiển thị rỗng hoặc email sai theo kiểm tra HTML | Trình duyệt có thể chặn trước khi gửi. Người dùng vẫn ở form sửa. |
| D02 | Server nhận tên hiển thị thiếu, chỉ gồm khoảng trắng thông thường hoặc vượt 100 | Chuyển về `/profile?error=invalid-name`. |
| D03 | Email có giá trị nhưng sai mẫu, ví dụ abc@hotel | Chuyển về `/profile?error=invalid-email`. |
| D04 | Một trong bảy trường tùy chọn vượt giới hạn, kể cả email đúng mẫu nhưng dài 101 ký tự | Cùng trả invalid-name. Giao diện báo sai tên hiển thị dù lỗi có thể ở trường khác. |
| D05 | Nhiều lỗi cùng lúc | Server dừng ở lỗi đầu tiên theo thứ tự D02 → D03 → D04. |
| D06 | Độ dài đúng giới hạn, các điều kiện khác hợp lệ | Qua kiểm tra độ dài. Ví dụ tên 50, điện thoại 20 và đường 100 đều được chấp nhận. |
| D07 | Bỏ trống hoặc không gửi trường tùy chọn | DAO ghi NULL. Đây là cập nhật toàn bộ, gửi thiếu trường có thể xóa dữ liệu trước đó. |
| D08 | Điện thoại chứa chữ, họ tên chứa số hoặc ký tự đặc biệt | Qua kiểm tra server nếu đúng độ dài. JSP escape giá trị khi hiển thị. |
| D09 | Qua được kiểm tra JavaScript lúc submit | Khóa nút Lưu để hạn chế bấm hai lần. Server không có cơ chế loại bỏ yêu cầu trùng riêng cho profile. |

## 5. Quốc gia và thành phố

JSP lưu giá trị cũ vào data-saved-country và data-saved-city. JavaScript khôi phục hai giá trị trước khi gọi CountriesNow. Các yêu cầu này chạy trên trình duyệt.

| Mã | Tình huống | Kết quả |
|---|---|---|
| L01 | Mở hồ sơ có quốc gia đã lưu | Tải danh sách quốc gia và tải thành phố của quốc gia đó. Giữ giá trị cũ kể cả khi API không trả về giá trị tương ứng. |
| L02 | API quốc gia hoạt động | GET `/api/v0.1/countries/positions`, đọc item.name, lọc rỗng, sắp xếp và loại trùng khi tạo option. |
| L03 | Lỗi mạng, HTTP lỗi, dữ liệu sai hoặc danh sách tên rỗng | Thử GET `/api/v0.1/countries` với cùng cách đọc item.name. Nếu cả hai thất bại, giữ quốc gia cũ và hiển thị cảnh báo. |
| L04 | Chưa có hoặc bỏ chọn quốc gia | Xóa lựa chọn thành phố khi đổi về trống. Có thể lưu cả hai trường trống. |
| L05 | Chọn quốc gia mới | Xóa thành phố đang chọn, hiện Loading cities, gửi POST JSON chứa country tới `/api/v0.1/countries/cities`. |
| L06 | Đang tải thành phố hoặc có quốc gia nhưng chưa chọn thành phố | Chặn Lưu, yêu cầu chọn thành phố. Nếu API trả mảng rỗng và không có giá trị cũ thì cũng không thể lưu với quốc gia đó. |
| L07 | Đổi quốc gia liên tiếp | Mỗi lần tăng số thứ tự yêu cầu. Bỏ qua kết quả thành công hoặc lỗi đã lỗi thời. |
| L08 | API thành phố thành công | Khôi phục thành phố cũ chỉ khi tải lần đầu cho quốc gia đã lưu. Nếu đổi đi rồi chọn lại, người dùng phải chọn lại thành phố. |
| L09 | API thành phố lỗi với quốc gia đã lưu | Giữ thành phố cũ và cảnh báo. Có thể lưu nếu đã có thành phố cũ. |
| L10 | API thành phố lỗi với quốc gia mới | Để trống thành phố, chặn lưu đến khi chọn lại thành công hoặc bỏ quốc gia. |
| L11 | Gửi dữ liệu trực tiếp có quốc gia mà thiếu thành phố, hoặc cặp địa chỉ không khớp | Server vẫn chấp nhận nếu đúng độ dài và các điều kiện khác hợp lệ. |

Việc tải quốc gia không có cờ chặn lưu riêng. Hai yêu cầu dùng chung ô cảnh báo nên một kết quả thành công có thể xóa cảnh báo của yêu cầu kia.

## 6. Ghi dữ liệu và phản hồi

[ProfileServlet](../src/main/java/controller/ProfileServlet.java) gọi [ProfileDAO](../src/main/java/dao/ProfileDAO.java). DAO dùng PreparedStatement, tắt auto-commit và thực hiện các bước trên cùng một kết nối.

| Bước | Customer | Staff và admin |
|---|---|---|
| 1 | UPDATE User.DisplayName theo UserID và Role = customer | UPDATE User.DisplayName theo UserID và Role thuộc admin, staff |
| 2 | Yêu cầu đúng một dòng User | Yêu cầu đúng một dòng User. Kiểm tra AccountContact bằng UPDLOCK, HOLDLOCK rồi thêm dòng theo UserID nếu thiếu |
| 3 | UPDATE bảy trường liên hệ của Customer theo UserID | UPDATE bảy trường liên hệ của AccountContact theo UserID |
| 4 | Đúng một dòng liên hệ thì commit | Đúng một dòng liên hệ thì commit |

| Mã | Tình huống | Kết quả |
|---|---|---|
| S01 | Ghi thành công | Sau commit mới cập nhật loggedUser.displayName trong session. Redirect `/profile?success=updated`, GET lại dữ liệu và hiện “Cập nhật hồ sơ thành công.” |
| S02 | Thiếu Customer khi lưu | UPDATE Customer không có dòng. Rollback cả tên hiển thị. Không tự tạo Customer. |
| S03 | Thiếu AccountContact khi lưu | Tạo và cập nhật trong cùng giao dịch. Nếu bước sau lỗi thì rollback cả dòng vừa tạo. |
| S04 | UPDATE User hoặc UPDATE liên hệ ảnh hưởng số dòng khác 1 | Rollback, trả false. |
| S05 | Email khác NULL trùng với dòng khác trong cùng bảng | Theo SQL 13.12, mỗi bảng có unique index riêng. SQL từ chối, rollback và báo lỗi chung. Nhiều dòng NULL được phép. |
| S06 | Lỗi SQL trong giao dịch hoặc không mở được kết nối | DAO ghi log, cố rollback nếu đã vào giao dịch và trả false. Servlet không cập nhật tên trong session. |
| S07 | DAO trả false | Redirect `/profile?error=update-failed`. Không phân biệt lỗi email trùng, thiếu dòng hay lỗi DB. Nếu DB vẫn lỗi, lần GET sau có thể dừng ở filter. |
| S08 | Lỗi validation phía server hoặc lưu thất bại rồi GET lại thành công | Trở về chế độ xem với dữ liệu DB. Các giá trị vừa gõ không được giữ để sửa tiếp. |
| S09 | Hai tab cùng sửa một hồ sơ | Không so sánh phiên bản hoặc thời điểm đọc. Lần lưu thành công sau có thể ghi đè cả những trường được tab trước cập nhật. |
| S10 | URL có cả success=updated và error | JSP ưu tiên thông báo thành công. Mã error lạ hiện Unable to update profile. Thông báo dựa trên URL, không phải bằng chứng DB đã ghi. |

Thông báo lỗi trong JSP dùng tiếng Anh. `invalid-name` hiện “Display name is invalid.”, `invalid-email` hiện “Please enter a valid email.” và `update-failed` hiện “Update failed. No changes were saved.”

## 7. Ảnh đại diện

### 7.1. Tải lên hoặc thay ảnh

Customer bấm **Tải ảnh đại diện** → chọn file → JavaScript kiểm tra → tự gửi form multipart riêng, trường `img`, POST `/avatar`. Không cần mở chế độ chỉnh sửa. Giới hạn chính xác là 5 × 1024 × 1024 byte, bằng ngưỡng vẫn được phép.

| Mã | Tình huống | Kết quả |
|---|---|---|
| U01 | Hủy chọn file | Không gửi yêu cầu. |
| U02 | MIME ngoài image/jpeg và image/png, vượt giới hạn hoặc 0 byte | JavaScript kiểm tra theo thứ tự trên, báo lỗi dưới ảnh và xóa lựa chọn. Hộp chọn gợi ý .jpg, .jpeg, .png. |
| U03 | Không tìm được Customer theo UserID, kể cả DAO đọc lỗi rồi trả null | HTTP 403. |
| U04 | Container ném IllegalStateException lúc đọc part | Redirect `/profile?error=avatar-too-large`, báo giới hạn 5 MB. |
| U05 | Đọc multipart phát sinh ServletException | Redirect `/profile?error=avatar-invalid-request`, yêu cầu thử lại. |
| U06 | Servlet nhận part thiếu, rỗng, vượt giới hạn qua kiểm tra thủ công hoặc MIME sai | HTTP 400 với thông báo tương ứng. |
| U07 | Thiếu cấu hình avatarStoragePath | HTTP 500. web.xml hiện đặt thư mục `C:/HotelUploads/avatars`. Lỗi tạo thư mục nằm ngoài khối bắt lỗi sao chép. |
| U08 | MIME hợp lệ nhưng chữ ký đầu file không khớp | HTTP 400. Kiểm tra 3 byte đầu JPEG hoặc 8 byte PNG, chưa giải mã toàn bộ ảnh. |
| U09 | Ảnh hợp lệ | Tạo thư mục nếu thiếu. Sinh tên UUID với .jpg hoặc .png theo MIME, ghi file rồi cập nhật Customer.Avatar theo CustomerID. DB chỉ lưu tên file. |
| U10 | UPDATE avatar không đúng một dòng hoặc có ngoại lệ khi xử lý file, ghi DB | Cố xóa file mới và trả HTTP 500. File và DB không cùng một giao dịch. |
| U11 | Đổi ảnh thành công | Redirect `/profile`, hiển thị ảnh mới, không có thông báo thành công riêng. Không xóa file cũ. Không có nút xóa ảnh. |
| U12 | Đang sửa thông tin rồi tải ảnh thành công | Form ảnh không gửi tám trường hồ sơ. Khi tải lại trang, thay đổi chưa lưu bị mất. |
| U13 | Upload không kèm CSRF token | Form ảnh không gửi token và AvatarServlet không gọi checkCsrf. Filter vẫn kiểm tra phiên và quyền customer. |

### 7.2. Xem ảnh cá nhân và ảnh trong đánh giá

| Mã | Tình huống | Kết quả |
|---|---|---|
| I01 | Avatar trống | Trang hồ sơ dùng `/assets/img/avatar.jpg`. Nếu có tên file, dùng `/avatar/image`. Header công khai có onerror đổi về ảnh mặc định, ảnh trong hồ sơ không có cơ chế này. |
| I02 | GET `/avatar/image` không có reviewId | Đọc loggedUser từ session. Thiếu phiên hoặc user trả 401. Thiếu Customer hoặc avatar trả 404. Không kiểm tra lại trạng thái tài khoản như filter. |
| I03 | Có reviewId | Ưu tiên nhánh ảnh đánh giá, không cần đăng nhập. ID không phải số nguyên dương trả 400. |
| I04 | Review được duyệt | ReviewDAO nối Review → Booking → Customer và lấy avatar hiện tại. Thay ảnh sẽ thay cả ảnh hiển thị cho đánh giá cũ khi tải lại. |
| I05 | Review không tồn tại, chưa approved hoặc thiếu avatar | HTTP 404. DAO ném IllegalStateException khi truy vấn thì trả 503. |
| I06 | Tên file không hợp lệ | Bỏ tiền tố avatar/ nếu có. Chỉ nhận chữ Latin ASCII, số, gạch dưới, gạch ngang và đuôi jpg, jpeg, png. Sai trả 400. |
| I07 | Thiếu cấu hình, file không tồn tại, ngoài thư mục, là liên kết tượng trưng hoặc MIME không hỗ trợ | Thiếu cấu hình trả 500. Đường dẫn hoặc file không đạt trả 404. MIME ngoài JPEG/PNG trả 415. |
| I08 | File hợp lệ | Trả nội dung ảnh với Content-Type, Content-Length và Cache-Control no-store. |

## 8. Đổi mật khẩu từ tài khoản

Đây là form riêng tại `/change-password`. GET tạo token và hiển thị form. POST kiểm tra theo thứ tự dưới đây. Lỗi nhập liệu được chuyển nội bộ về form kèm thông báo.

| Mã | Tình huống | Kết quả |
|---|---|---|
| P01 | Quá 10 yêu cầu trong 15 phút theo UserID | HTTP 429. Bộ đếm riêng, chạy sau CSRF và trước kiểm tra dữ liệu, gồm cả lần gửi sai. |
| P02 | Mật khẩu hiện tại thiếu, rỗng hoặc dài hơn 128 | Yêu cầu nhập mật khẩu hiện tại. |
| P03 | Mật khẩu mới không đạt | Yêu cầu 8–128 ký tự, có chữ hoa, chữ thường, số và ký tự đặc biệt, không khoảng trắng hoặc ký tự điều khiển. Không trim mật khẩu. |
| P04 | Xác nhận khác mật khẩu mới | Báo mật khẩu xác nhận không khớp. |
| P05 | Lỗi tải lại tài khoản hoặc lỗi SQL lúc đổi | HTTP 503 và thông báo dịch vụ tạm thời không khả dụng. |
| P06 | Tài khoản, quyền, trạng thái hoặc mật khẩu không còn hợp lệ khi đọc lại | Kết thúc phiên, xóa cookie liên quan, chuyển đến login?error=account-status. |
| P07 | Mật khẩu hiện tại không đúng hoặc mật khẩu mới trùng mật khẩu hiện tại | Báo lỗi tương ứng, không ghi DB. |
| P08 | Hợp lệ | Băm mật khẩu mới. UPDATE có điều kiện theo ID, hash cũ, quyền và trạng thái active. |
| P09 | UPDATE không thành công do điều kiện không còn khớp | Kết thúc phiên và chuyển đến login?error=account-status. |
| P10 | UPDATE đúng một dòng | Hủy phiên, xóa cookie ghi nhớ và cookie phiên. Chuyển đến `/login?success=reset` để đăng nhập lại. Các phiên cũ bị loại khi qua filter lần tiếp theo. |
| P11 | Servlet bắt IllegalStateException do phiên không còn hợp lệ | Nếu phản hồi chưa gửi, trả HTTP 403 yêu cầu tải lại và đăng nhập. |

## 9. Ảnh hưởng đến các chức năng khác

| Mã | Thay đổi | Hệ quả cần kiểm tra |
|---|---|---|
| E01 | Customer đổi email | Đăng nhập bằng email và tra cứu quên mật khẩu dùng Customer.Email. Email mới có hiệu lực sau khi lưu, không có bước xác thực email mới trong profile. Username giữ nguyên. |
| E02 | Customer xóa email | Vẫn có thể đăng nhập bằng username. Không thể tra cứu tài khoản này để gửi OTP qua địa chỉ đã xóa. |
| E03 | Staff hoặc admin đổi email | Đăng nhập dùng AccountContact.Email. Hàm getUserByEmail của luồng quên mật khẩu chỉ tra customer active. |
| E04 | Email khớp username của người khác hoặc trùng email ở bảng còn lại | Profile không kiểm tra chéo. Hai unique index chỉ bảo đảm riêng từng bảng. Nếu một định danh khớp nhiều tài khoản khi đăng nhập, UserDAO từ chối vì không xác định được một tài khoản duy nhất. |
| E05 | Customer đồng thời có dòng AccountContact từ lúc tạo tài khoản | Profile chỉ cập nhật Customer và User.DisplayName. Dòng AccountContact có thể giữ email cũ, trong khi đăng ký có kiểm tra cả hai bảng. |
| E06 | Role lưu khác kiểu viết hoa thường | Filter kiểm tra danh sách quyền không phân biệt hoa thường nhưng ProfileServlet so sánh chính xác chuỗi customer. Dữ liệu vai trò không chuẩn có thể đi sai nhánh. |

## 10. Đối chiếu mã nguồn

| Phần | Tệp liên quan |
|---|---|
| Phiên, quyền, CSRF | [AuthenticationFilter](../src/main/java/filter/AuthenticationFilter.java), [AuthSupport](../src/main/java/util/AuthSupport.java) |
| Điều hướng | [header.jsp](../src/main/webapp/WEB-INF/include/header.jsp), [public-header.jsp](../src/main/webapp/WEB-INF/include/public-header.jsp), [dashboard-sidebar.jsp](../src/main/webapp/WEB-INF/include/dashboard-sidebar.jsp), [management-profile-header.jsp](../src/main/webapp/WEB-INF/include/management-profile-header.jsp) |
| Xem, sửa, lưu và địa chỉ | [profile.jsp](../src/main/webapp/WEB-INF/profile/profile.jsp), [ProfileServlet](../src/main/java/controller/ProfileServlet.java), [ProfileDAO](../src/main/java/dao/ProfileDAO.java), [CustomerDAO](../src/main/java/dao/CustomerDAO.java) |
| Ảnh | [AvatarServlet](../src/main/java/controller/AvatarServlet.java), [AvatarImageServlet](../src/main/java/controller/AvatarImageServlet.java), [ReviewDAO](../src/main/java/dao/ReviewDAO.java), [web.xml](../src/main/webapp/WEB-INF/web.xml) |
| Mật khẩu, đăng nhập và email | [ChangePasswordServlet](../src/main/java/controller/ChangePasswordServlet.java), [ChangePasswordDAO](../src/main/java/dao/ChangePasswordDAO.java), [UserDAO](../src/main/java/dao/UserDAO.java), [ForgotPasswordServlet](../src/main/java/controller/ForgotPasswordServlet.java) |
