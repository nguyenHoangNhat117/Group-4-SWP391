<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="notificationHomeUrl" value="/notifications"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Chi tiết thông báo | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-modern.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/notification.css?v=1'/>">
    <script src="<c:url value='/assets/js/notification.js?v=2'/>" defer></script>
    <c:set var="notificationAssetsIncluded" value="true" scope="request"/>
</head>
<body class="notification-body">
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="notification-page notification-detail-page" aria-labelledby="notification-detail-title">
        <a class="notification-back" href="<c:out value='${notificationHomeUrl}'/>">Về danh sách thông báo</a>
        <c:choose>
            <c:when test="${notificationUnavailable}">
                <section class="notification-empty" role="status"><h1 id="notification-detail-title">Chưa thể tải thông báo</h1><p>Vui lòng thử lại sau ít phút.</p><a class="notification-text-link" href="<c:out value='${notificationHomeUrl}'/>">Xem danh sách thông báo</a></section>
            </c:when>
            <c:otherwise>
                <article class="notification-detail">
                    <div class="notification-detail-top"><p class="notification-eyebrow">${notification.source eq 'manual' ? 'Thông báo từ khách sạn' : 'Cập nhật từ hệ thống'}</p><span class="notification-read-label ${not notification.read ? 'notification-read-label-unread' : ''}">${notification.read ? 'Đã đọc' : 'Chưa đọc'}</span></div>
                    <h1 id="notification-detail-title"><c:out value="${notification.title}"/></h1>
                    <p class="notification-detail-time"><time><c:out value="${notification.timeLabel}"/></time><span>Giờ Việt Nam</span></p>
                    <div class="notification-detail-body"><c:out value="${notification.body}"/></div>
                    <c:if test="${not empty notificationActionPath}">
                        <div class="notification-detail-actions">
                            <a class="notification-button" href="<c:out value='${pageContext.request.contextPath}'/><c:out value='${notificationActionPath}'/>">Xem thông tin liên quan</a>
                        </div>
                    </c:if>
                </article>
            </c:otherwise>
        </c:choose>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>

</body>
</html>
