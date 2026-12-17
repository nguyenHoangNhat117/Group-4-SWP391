<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<%@page contentType="text/html" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <meta charset="UTF-8">
        <title>Hồ sơ cá nhân</title>

        <!-- Bootstrap & Custom CSS -->
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/profile.css?v=profile-city-1">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
    </head>

    <body>

        <%@include file="/WEB-INF/include/header.jsp" %>

        <main class="${customerWorkspace ? 'guest-profile' : 'profile-container'}">
            <c:if test="${managementUser}">
                <div class="profile-sidebar glass-card">
                    <img
                        src="${pageContext.request.contextPath}${empty fn:trim(customer.avatar) ? '/assets/img/avatar.jpg' : '/avatar/image'}"
                        alt="Avatar"
                        class="img-thumbnail"
                        width="150"
                        height="150"
                        style="object-fit: cover; border-radius: 50%;"
                        >
                    <h4><c:out value="${empty loggedUser.displayName ? loggedUser.username : loggedUser.displayName}"/></h4>
                <p>${empty fn:trim(customer.email) ? 'Chưa cập nhật email' : fn:escapeXml(customer.email)}</p>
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
                <c:choose>
                    <c:when test="${not empty profileError}">
                        <div class="alert alert-danger" role="alert"><c:out value="${profileError}"/></div>
                    </c:when>
                    <c:when test="${param.success == 'updated'}">
                        <div class="alert alert-success" role="status">Cập nhật hồ sơ thành công.</div>
                    </c:when>
                </c:choose>

                <c:if test="${missingContact}">
                    <p role="status">Chưa có thông tin liên hệ. Chọn “Chỉnh sửa hồ sơ” để bổ sung.</p>
                </c:if>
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
                                <label class="form-label"><span>Tên đăng nhập</span></label>
                                <input type="text" class="form-control" name="username" value="${fn:escapeXml(loggedUser.username)}" readonly>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><span>Tên hiển thị</span></label>
                                <input type="text"
                                       class="form-control input_type"
                                       name="displayName" placeholder="Chưa cập nhật"
                                       value="${fn:escapeXml(editing ? draftName : loggedUser.displayName)}"
                                       maxlength="100"
                                       required
                                       readonly>
                            </div>
                        </div>

                        <div class="row g-3 mt-3">
                            <div class="col-md-6">
                                <label class="form-label"><span>Tên</span></label>
                                <input type="text" class="form-control input_type" placeholder="Chưa cập nhật" name="firstName" maxlength="50" value="${fn:escapeXml(customer.firstName)}" readonly>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><span>Họ</span></label>
                                <input type="text" class="form-control input_type" placeholder="Chưa cập nhật" name="lastName" maxlength="50" value="${fn:escapeXml(customer.lastName)}" readonly>
                            </div>
                        </div>

                        <div class="row g-3 mt-3">
                            <div class="col-md-6">
                                <label class="form-label"><span>Email</span></label>
                                <input type="email" class="form-control input_type" placeholder="Chưa cập nhật" name="email" maxlength="100" value="${fn:escapeXml(customer.email)}" readonly>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><span>Điện thoại</span></label>
                                <input type="text" class="form-control input_type" placeholder="Chưa cập nhật" name="phone" maxlength="20" value="${fn:escapeXml(customer.phone)}" readonly>
                            </div>
                        </div>
                    </div>

                    <c:if test="${customerWorkspace}">
                        <div class="mb-4">
                            <label class="form-label" for="city">Tỉnh/Thành phố</label>
                            <select id="city" name="city" class="form-select input_type" autocomplete="address-level1">
                                <option value="">Chưa cập nhật</option>
                                <c:forEach var="province" items="${provinces}">
                                    <option value="${province}" ${customer.city eq province ? 'selected' : ''}>${province}</option>
                                </c:forEach>
                            </select>
                        </div>
                    </c:if>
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

        <script>
            document.getElementById("avatarFile")
                    ?.addEventListener("change", async function () {

                        const file = this.files[0];
                        const errorBox = document.getElementById("avatarError");

                        function showAvatarMessage(message) {
                            errorBox.textContent = message;
                            errorBox.classList.remove("d-none");
                        }

                        errorBox.classList.replace("text-success", "text-danger");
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
                            showAvatarMessage("Chỉ chấp nhận ảnh JPG hoặc PNG.");
                            this.value = "";
                            return;
                        }

                        if (file.size > maxSize) {
                            showAvatarMessage("Ảnh không được vượt quá 5 MB.");
                            this.value = "";
                            return;
                        }

                        if (file.size === 0) {
                            showAvatarMessage("Vui lòng chọn tệp ảnh không rỗng.");
                            this.value = "";
                            return;
                        }

                        const form = this.form;
                        const body = new FormData(form);
                        const save = document.getElementById("saveBtn");
                        save.disabled = true;
                        this.disabled = true;
                        try {
                            const result = await fetch(form.action, {method: "POST", body});
                            if (result.redirected || [401, 403].includes(result.status)) {
                                showAvatarMessage("Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại.");
                            } else if (result.status === 204) {
                                const avatar = form.querySelector("img") || new Image(98, 98);
                                avatar.alt = "Ảnh đại diện";
                                avatar.hidden = false;
                                if (!avatar.parentNode) form.insertBefore(avatar, form.querySelector("label"));
                                avatar.src = "${pageContext.request.contextPath}/avatar/image?v=" + Date.now();
                                errorBox.classList.replace("text-danger", "text-success");
                                showAvatarMessage("Cập nhật ảnh đại diện thành công.");
                            } else if (result.status === 409) {
                                showAvatarMessage("Ảnh đã thay đổi ở phiên khác. Vui lòng tải lại trang.");
                            } else if (result.status === 413) {
                                showAvatarMessage("Ảnh không được vượt quá 5 MB.");
                            } else if ([400, 415].includes(result.status)) {
                                showAvatarMessage("Chọn ảnh JPG hoặc PNG hợp lệ, tối đa 16 triệu điểm ảnh và 8192 px mỗi chiều.");
                            } else {
                                showAvatarMessage("Không thể cập nhật ảnh. Vui lòng thử lại sau.");
                            }
                        } catch (error) {
                            showAvatarMessage("Mất kết nối. Vui lòng kiểm tra lại ảnh trước khi thử lại.");
                        } finally {
                            save.disabled = false;
                            this.disabled = false;
                            this.value = "";
                        }
                    });
        </script>

        <script>
            document.addEventListener("DOMContentLoaded", function () {
                const form = document.getElementById("form-1");
                const edit = document.getElementById("editBtn");

                form.addEventListener("submit", function (event) {
                    if (document.getElementById("avatarFile")?.disabled) {
                        event.preventDefault();
                        return;
                    }
                    document.getElementById("saveBtn").disabled = true;
                });
                <c:if test="${editing}">edit.click();</c:if>
            });
        </script>
    </body>
</html>
