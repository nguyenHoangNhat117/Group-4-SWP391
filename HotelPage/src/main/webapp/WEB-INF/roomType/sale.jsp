<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><span>Quản lý mở bán loại phòng</span></title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/general.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
</head>
<body>
    <div class="body-wrapper">
        <%@ include file="../include/header.jsp" %>
        <main class="container py-5">
            <h1><span><c:out value="${roomType.active ? 'Ngừng bán loại phòng' : 'Mở bán lại loại phòng'}"/></span></h1>
            <p><strong><c:out value="${roomType.name}"/></strong></p>
            <p><span>Số phòng:</span> <strong>${roomType.roomCount}</strong></p>
            <p><span>Số đơn đặt phòng đang hiệu lực:</span> <strong>${roomType.activeBookingCount}</strong></p>
            <c:if test="${roomType.active}">
                <p><span>Các đơn đặt phòng hiện có vẫn được giữ nguyên.</span></p>
            </c:if>
            <form action="${pageContext.request.contextPath}/room-type?action=sale" method="post" class="d-flex gap-2">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}"/>
                <input type="hidden" name="id" value="${roomType.id}"/>
                <input type="hidden" name="page-index" value="<c:out value="${param['page-index']}"/>"/>
                <input type="hidden" name="active" value="${not roomType.active}"/>
                <button type="submit" class="btn btn-primary">
                    <span><c:out value="${roomType.active ? 'Ngừng bán loại phòng' : 'Mở bán lại loại phòng'}"/></span>
                </button>
                <a href="${pageContext.request.contextPath}/room" class="btn btn-secondary">
                    <span>Không</span>
                </a>
            </form>
        </main>
        <%@ include file="../include/footer.jsp" %>
    </div>
</body>
</html>
