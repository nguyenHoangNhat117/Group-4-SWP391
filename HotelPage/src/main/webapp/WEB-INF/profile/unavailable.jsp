<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html>
<html lang="vi">
<head>
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Không thể xem hồ sơ</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
</head>
<body>
<main class="container py-5">
    <h1>Không thể xem hồ sơ</h1>
    <c:choose>
        <c:when test="${requestScope.missingProfile}">
            <p>Không tìm thấy hồ sơ khách hàng. Vui lòng liên hệ bộ phận hỗ trợ.</p>
        </c:when>
        <c:otherwise>
            <p>Hệ thống tạm thời không thể tải hồ sơ. Vui lòng thử lại sau.</p>
        </c:otherwise>
    </c:choose>
    <a class="btn btn-primary" href="<c:url value='/profile'/>">Thử lại</a>
    <a class="btn btn-link" href="<c:url value='/'/>">Về trang chủ</a>
</main>
</body>
</html>
