<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@ page import="model.Customer" %>
<%
    // Get customer object from request (used to render user profile)
    Customer customer = (Customer) request.getAttribute("customer");
    if (customer == null) {
        customer = new Customer();
    }
%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <meta charset="UTF-8">
        <title>Hồ sơ cá nhân</title>

        <!-- Bootstrap & Custom CSS -->
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/profile.css?v=profile-cover-3">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
    </head>

    <body>

        <%@include file="/WEB-INF/include/header.jsp" %>

        <main class="${customerWorkspace ? 'guest-profile' : 'profile-container'}">
            <c:if test="${managementUser}">
                <div class="profile-sidebar glass-card">
                    <img src="<%= request.getContextPath() + (customer.getAvatar() != null && !customer.getAvatar().trim().isEmpty()
                            ? "/avatar/image" : "/assets/img/avatar.jpg")%>" alt="Ảnh đại diện" class="img-thumbnail">
                    <h4><c:out value="${empty loggedUser.displayName ? loggedUser.username : loggedUser.displayName}"/></h4>
                    <p><c:out value="${customer.email}"/></p>
                    <div class="account-section">
                        <button class="account-btn active"><span>Chi tiết tài khoản</span></button>
                            <a class="profile-password-link" href="<c:url value='/change-password'/>">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true">
                                    <rect x="5" y="10" width="14" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/>
                                </svg>
                                Đổi mật khẩu
                            </a>
                    </div>
                </div>
            </c:if>

            <div class="${customerWorkspace ? 'guest-profile-card' : 'profile-main glass-card'}">
                <%
                    String success = request.getParameter("success");
                    String error = request.getParameter("error");

                    if ("updated".equals(success)) {
                %>
                <div class="alert alert-success" role="alert">
                    Cập nhật hồ sơ thành công.
                </div>
                <%
                } else if (error != null) {
                    String message = "Không thể cập nhật hồ sơ.";

                    switch (error) {
                        case "invalid-name":
                            message = "Vui lòng kiểm tra tên hiển thị và độ dài các trường.";
                            break;
                        case "invalid-email":
                            message = "Vui lòng nhập email hợp lệ.";
                            break;
                        case "update-failed":
                            message = "Cập nhật không thành công. Thông tin cũ vẫn được giữ nguyên.";
                            break;

                        case "avatar-too-large":
                            message = "Ảnh không được vượt quá 5 MB.";
                            break;

                        case "avatar-invalid-request":
                            message = "Không thể tải ảnh lên. Vui lòng thử lại.";
                            break;

                    }
                %>
                <div class="alert alert-danger" role="alert">
                    <%= message%>
                </div>
                <%
                    }
                %>

                <c:if test="${customerWorkspace}">
                    <%@ include file="customer-summary.jspf" %>
                </c:if>
                <form id="form-1" method="post" action="<c:url value='/profile'/>" ${customerWorkspace ? 'hidden' : ''}>
<input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                    <!-- Personal Details Section -->
                    <div class="form-section">
                        <h5><span>Thông tin cá nhân</span></h5>
                        <div class="row g-3">
                            <div class="col-md-6">
                                <label class="form-label" for="username">Tên đăng nhập</label>
                                <input type="text" class="form-control" id="username" name="username" value="${fn:escapeXml(loggedUser.username)}" readonly>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label" for="displayName">Tên hiển thị</label>
                                <input type="text"
                                       class="form-control input_type"
                                       id="displayName" name="displayName"
                                       value="${fn:escapeXml(loggedUser.displayName)}"
                                       maxlength="100"
                                       required
                                       readonly>
                            </div>
                        </div>

                        <div class="row g-3 mt-3">
                            <div class="col-md-6">
                                <label class="form-label" for="firstName">Tên</label>
                                <input type="text" class="form-control input_type" id="firstName" name="firstName" maxlength="50" value="${fn:escapeXml(customer.firstName)}" readonly>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label" for="lastName">Họ</label>
                                <input type="text" class="form-control input_type" id="lastName" name="lastName" maxlength="50" value="${fn:escapeXml(customer.lastName)}" readonly>
                            </div>
                        </div>

                        <div class="row g-3 mt-3">
                            <div class="col-md-6">
                                <label class="form-label" for="email">Email</label>
                                <input type="email" class="form-control input_type" id="email" name="email" maxlength="100" value="${fn:escapeXml(customer.email)}" readonly>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label" for="phone">Điện thoại</label>
                                <input type="text" class="form-control input_type" id="phone" name="phone" maxlength="20" value="${fn:escapeXml(customer.phone)}" readonly>
                            </div>
                        </div>
                    </div>

                    <!-- Address Section -->
                    <div class="form-section">
                        <h5><span>Địa chỉ</span></h5>
                        <div class="row g-3">
                            <div class="col-md-6">
                                <label class="form-label" for="country">Quốc gia</label>

                                <select id="country"
                                        name="country"
                                        class="form-control input_type"
                                        data-saved-country="${fn:escapeXml(customer.country)}"
                                        disabled>
                                    <option value="${fn:escapeXml(customer.country)}"
                                            selected>
                                        ${empty customer.country
                                          ? 'Chọn quốc gia'
                                          : fn:escapeXml(customer.country)}
                                    </option>
                                </select>

                            </div>
                            <div class="col-md-6">
                                <label class="form-label" for="city">Thành phố</label>

                                <select id="city"
                                        name="city"
                                        class="form-control input_type"
                                        data-saved-city="${fn:escapeXml(customer.city)}"
                                        disabled>
                                    <option value="${fn:escapeXml(customer.city)}"
                                            selected>
                                        ${empty customer.city
                                          ? 'Chọn thành phố'
                                          : fn:escapeXml(customer.city)}
                                    </option>
                                </select>

                                <div id="locationError"
                                     class="small text-danger mt-2 d-none"
                                     role="alert">
                                </div>

                            </div>
                        </div>

                        <div class="row g-3 mt-3">
                            <div class="col-12">
                                <label class="form-label" for="street">Đường</label>
                                <input type="text" class="form-control input_type" id="street" name="street" maxlength="100" value="${fn:escapeXml(customer.street)}" readonly>
                            </div>
                        </div>
                    </div>

                    <!-- Action Buttons -->
                    <div class="form-actions">
                        <a id="cancelBtn" class="btn btn-cancel-custom d-none" href="<c:url value='/profile'/>"><span>Hủy</span></a>
                        <c:if test="${not customerWorkspace}">
                            <button id="editBtn" type="button" class="btn btn-save-custom"><span>Chỉnh sửa hồ sơ</span></button>
                        </c:if>
                        <button id="saveBtn" type="submit" class="btn btn-save-custom d-none"><span>Lưu</span></button>
                    </div>
                </form>
            </div>
        </main>

        <!-- Include common site footer -->
        <%@include file="/WEB-INF/include/footer.jsp" %>

        <!-- Bootstrap JavaScript -->
        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>

        <!-- Toggle Edit Mode Script -->
        <script type="text/javascript">
            window.addEventListener('DOMContentLoaded', function () {
                const form = document.getElementById("form-1");
                const inputElements = form.querySelectorAll(".input_type");
                const cancelBtn = document.getElementById("cancelBtn");
                const editBtn = document.getElementById("editBtn");
                const saveBtn = document.getElementById("saveBtn");

                const summary = document.getElementById("profileSummary");
                if (summary) {
                    const avatar = document.querySelector(".guest-avatar img");
                    if (avatar) {
                        const showInitials = () => avatar.hidden = true;
                        avatar.addEventListener("error", showInitials);
                        if (avatar.complete && !avatar.naturalWidth) showInitials();
                    }
                }
                // Enable inputs when 'Edit Profile' is clicked
                editBtn.addEventListener("click", function () {
                    if (summary) {
                        summary.hidden = true;
                        document.querySelector(".guest-camera").hidden = true;
                        document.getElementById("avatarError").classList.add("d-none");
                        form.hidden = false;
                    }
                    inputElements.forEach(x => {
                        x.readOnly = false;
                        x.classList.add("default_input");

                        if (x.tagName === "SELECT") {
                            x.disabled = false;
                        }
                    });

                    cancelBtn.classList.remove("d-none");
                    saveBtn.classList.remove("d-none");
                    editBtn.classList.add("d-none");
                    if (summary) form.elements.displayName.focus();
                });
            });
        </script>

        <!-- Auto-submit avatar on file change -->

        <script>
            document.getElementById("avatarFile")?.addEventListener("change", function () {

                        const file = this.files[0];
                        const errorBox = document.getElementById("avatarError");

                        function showError(message) {
                            errorBox.textContent = message;
                            errorBox.classList.remove("d-none");
                        }

                        errorBox.textContent = "";
                        errorBox.classList.add("d-none");

                        if (!file) {
                            return;
                        }

                        const maxSize = 5 * 1024 * 1024;

                        const allowedTypes = [
                            "image/jpeg",
                            "image/png"
                        ];

                        if (!allowedTypes.includes(file.type)) {
                            showError("Chỉ chấp nhận ảnh JPG hoặc PNG.");
                            this.value = "";
                            return;
                        }

                        if (file.size > maxSize) {
                            showError("Ảnh không được vượt quá 5 MB.");
                            this.value = "";
                            return;
                        }

                        if (file.size === 0) {
                            showError("Vui lòng chọn tệp ảnh có nội dung.");
                            this.value = "";
                            return;
                        }

                        // Valid image: submit to existing AvatarServlet.
                        this.form.submit();
                    });
        </script>


        <!-- Dynamic Country/City Dropdown -->
        <script>
            document.addEventListener("DOMContentLoaded", function () {
                const country = document.getElementById("country");
                const city = document.getElementById("city");
                const error = document.getElementById("locationError");
                const form = document.getElementById("form-1");
                const saveBtn = document.getElementById("saveBtn");

                const savedCountry = country.dataset.savedCountry || "";
                const savedCity = city.dataset.savedCity || "";

                let cityReady = true;
                let countryRequest = 0;

                function showError(message) {
                    error.textContent = message;
                    error.classList.toggle("d-none", !message);
                }

                function setOptions(select, values, selected, placeholder) {
                    select.innerHTML = "";

                    const defaultOption = new Option(
                            placeholder, "", false, !selected
                            );
                    select.add(defaultOption);

                    // Preserve the saved value even if it is absent
                    // from the remote API response.
                    const items = [...new Set(
                                [...values, ...(selected ? [selected] : [])]
                                )];

                    items.forEach(value => {
                        select.add(new Option(value, value));
                    });

                    select.value = selected || "";
                }


                async function loadCountries() {
                    const endpoints = [
                        "https://countriesnow.space/api/v0.1/countries/positions",
                        "https://countriesnow.space/api/v0.1/countries"
                    ];

                    for (const url of endpoints) {
                        try {
                            const response = await fetch(url);
                            if (!response.ok) {
                                throw new Error("HTTP " + response.status);
                            }

                            const data = await response.json();

                            if (data.error || !Array.isArray(data.data)) {
                                throw new Error("Invalid country data");
                            }

                            const names = data.data
                                    .map(item => item.name)
                                    .filter(Boolean)
                                    .sort((a, b) => a.localeCompare(b));

                            if (names.length === 0) {
                                throw new Error("Empty country list");
                            }

                            setOptions(
                                    country,
                                    names,
                                    savedCountry,
                                    "Chọn quốc gia"
                                    );

                            showError("");
                            return;

                        } catch (e) {
                            console.warn(
                                    "Failed to load countries:",
                                    url,
                                    e
                                    );
                        }
                    }

                    // Both API requests failed.
                    // Preserve the existing country.
                    setOptions(
                            country,
                            [],
                            savedCountry,
                            "Chọn quốc gia"
                            );

                    showError(
                            "Không thể tải danh sách quốc gia. " +
                            "Vui lòng kiểm tra kết nối và thử lại."
                            );
                }


                async function loadCities(selectedCountry, initialLoad = false) {
                    const requestId = ++countryRequest;

                    if (!selectedCountry) {
                        setOptions(city, [], "", "Chọn thành phố");
                        cityReady = true;
                        return;
                    }

                    cityReady = false;

                    if (!initialLoad) {
                        setOptions(city, [], "", "Đang tải thành phố…");
                    }

                    try {
                        const response = await fetch(
                                "https://countriesnow.space/api/v0.1/countries/cities",
                                {
                                    method: "POST",
                                    headers: {
                                        "Content-Type": "application/json"
                                    },
                                    body: JSON.stringify({
                                        country: selectedCountry
                                    })
                                }
                        );

                        if (!response.ok) {
                            throw new Error("City API unavailable");
                        }

                        const data = await response.json();

                        if (!Array.isArray(data.data)) {
                            throw new Error("Invalid city response");
                        }

                        // Ignore an outdated response.
                        if (requestId !== countryRequest) {
                            return;
                        }

                        const selected = initialLoad &&
                                selectedCountry === savedCountry
                                ? savedCity : "";

                        setOptions(
                                city,
                                data.data,
                                selected,
                                "Chọn thành phố"
                                );

                        cityReady = true;
                        showError("");

                    } catch (e) {
                        if (requestId !== countryRequest) {
                            return;
                        }

                        if (selectedCountry === savedCountry) {
                            setOptions(
                                    city, [], savedCity,
                                    "Chọn thành phố"
                                    );
                            cityReady = true;

                            showError(
                                    "Không thể tải danh sách thành phố. " +
                                    "Thành phố đã lưu vẫn được giữ nguyên."
                                    );
                        } else {
                            setOptions(
                                    city, [], "",
                                    "Chọn thành phố"
                                    );

                            cityReady = false;

                            showError(
                                    "Không thể tải danh sách thành phố cho quốc gia này. " +
                                    "Vui lòng thử lại."
                                    );
                        }
                }
                }

                country.addEventListener("change", function () {
                    showError("");
                    loadCities(country.value);
                });

                form.addEventListener("submit", function (event) {
                    if (!cityReady ||
                            (country.value && !city.value)) {

                        event.preventDefault();

                        showError(
                                "Vui lòng chọn thành phố trước khi lưu."
                                );

                        return;
                    }

                    // Avoid accidental double submission.
                    saveBtn.disabled = true;
                });

                // Restore the saved state before API calls.
                setOptions(
                        country, [], savedCountry,
                        "Chọn quốc gia"
                        );

                setOptions(
                        city, [], savedCity,
                        "Chọn thành phố"
                        );

                function loadLocations() {
                    loadCountries();
                    if (savedCountry) loadCities(savedCountry, true);
                }
                if (form.hidden) {
                    document.getElementById("editBtn").addEventListener("click", loadLocations, {once: true});
                } else {
                    loadLocations();
                }
            });
        </script>
    </body>
</html>
