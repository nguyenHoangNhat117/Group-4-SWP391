<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!doctype html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Thiết lập mật khẩu | Luxe Escape</title>
    <link rel="stylesheet" href="${ctx}/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/assets/css/general.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-modern.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-ui.css">
    <link rel="stylesheet" href="${ctx}/assets/css/account-management.css">
</head>
<body class="users-page">
    <main class="users-credential card">
        <h1>Thiết lập mật khẩu</h1>
        <c:choose>
            <c:when test="${setupUnavailable}">
                <p class="alert alert-warning" role="alert">Liên kết đã hết hạn hoặc được sử dụng. Hãy liên hệ quản trị viên để được gửi lại.</p>
            </c:when>
            <c:otherwise>
                <c:if test="${not empty setupError}">
                    <p class="alert alert-danger" role="alert"><c:out value="${setupError}"/></p>
                </c:if>
                <p id="setup-link-error" class="alert alert-warning" role="alert" hidden>Hãy mở liên kết thiết lập mật khẩu từ email.</p>
                <form id="credential-setup" action="${ctx}/users/setup" method="post">
                    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
                    <input type="hidden" name="token" value="<c:out value='${setupToken}'/>">
                    <label class="form-label" for="setup-password">Mật khẩu mới</label>
                    <input class="form-control" id="setup-password" name="password" type="password"
                           aria-describedby="setup-password-rules" minlength="8" maxlength="128" autocomplete="new-password" required>
                    <p class="form-text" id="setup-password-rules">Dùng 8–128 ký tự, có chữ hoa, chữ thường, số và ký tự đặc biệt.</p>
                    <label class="form-label" for="setup-confirmation">Nhập lại mật khẩu</label>
                    <input class="form-control" id="setup-confirmation" name="confirmation" type="password"
                           minlength="8" maxlength="128" autocomplete="new-password" required>
                    <button class="btn btn-primary mt-3" type="submit" disabled>Lưu mật khẩu</button>
                </form>
                <noscript><p>Bật JavaScript để sử dụng liên kết từ email.</p></noscript>
            </c:otherwise>
        </c:choose>
        <a href="${ctx}/login">Về trang đăng nhập</a>
    </main>
    <script src="${ctx}/assets/js/admin-users.js" defer></script>
</body>
</html>
