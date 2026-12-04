<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="notificationHomeUrl" value="/notifications"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Thông báo của bạn | Luxe Escape</title>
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
    <main class="notification-page" aria-labelledby="notification-page-title">
        <a class="notification-back" href="${pageContext.request.contextPath}/">Về trang chủ</a>
        <div class="notification-heading-row">
            <div>
                <p class="notification-eyebrow">Tài khoản của bạn</p>
                <h1 id="notification-page-title">Thông báo</h1>
                <p class="notification-intro">Cập nhật về kỳ nghỉ, giao dịch và những tin mới từ Luxe Escape.</p>
            </div>
            <c:if test="${not notificationUnavailable and unreadCount gt 0}">
                <form class="notification-read-all-form" action="<c:out value='${notificationHomeUrl}'/>" method="post">
                    <input type="hidden" name="action" value="read-all">
                    <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="filter" value="<c:out value='${notificationFilter}'/>">
                    <button class="notification-button notification-button-outline" type="submit">Đánh dấu tất cả đã đọc</button>
                </form>
            </c:if>
        </div>
        <c:if test="${not notificationUnavailable}">
            <div class="notification-unread-summary" aria-live="polite">
                <span class="notification-unread-dot" aria-hidden="true"></span>
                <c:choose>
                    <c:when test="${unreadCount gt 0}">Bạn có <strong><c:out value="${unreadCount}"/></strong> thông báo chưa đọc.</c:when>
                    <c:otherwise>Bạn đã xem hết thông báo mới.</c:otherwise>
                </c:choose>
            </div>
        </c:if>
        <nav class="notification-filters" aria-label="Lọc thông báo">
            <a href="<c:out value='${notificationHomeUrl}'/>" class="notification-filter ${notificationFilter eq 'all' ? 'notification-filter-active' : ''}"
               aria-current="${notificationFilter eq 'all' ? 'page' : 'false'}">Tất cả</a>
            <a href="<c:out value='${notificationHomeUrl}'/>?filter=unread" class="notification-filter ${notificationFilter eq 'unread' ? 'notification-filter-active' : ''}"
               aria-current="${notificationFilter eq 'unread' ? 'page' : 'false'}">Chưa đọc</a>
            <a href="<c:out value='${notificationHomeUrl}'/>?filter=read" class="notification-filter ${notificationFilter eq 'read' ? 'notification-filter-active' : ''}"
               aria-current="${notificationFilter eq 'read' ? 'page' : 'false'}">Đã đọc</a>
        </nav>
        <c:choose>
            <c:when test="${notificationUnavailable}">
                <section class="notification-empty" role="status">
                    <h2>Chưa thể tải thông báo</h2>
                    <p>Vui lòng thử lại sau ít phút.</p>
                    <a class="notification-button notification-button-outline" href="<c:out value='${notificationHomeUrl}'/>">Thử lại</a>
                </section>
            </c:when>
            <c:when test="${empty notifications}">
                <section class="notification-empty">
                    <div class="notification-empty-icon" aria-hidden="true">
                        <svg viewBox="0 0 24 24" fill="none"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9ZM10 21h4"/></svg>
                    </div>
                    <h2><c:choose><c:when test="${notificationFilter eq 'unread'}">Không có thông báo chưa đọc</c:when><c:when test="${notificationFilter eq 'read'}">Chưa có thông báo đã đọc</c:when><c:otherwise>Bạn chưa có thông báo nào</c:otherwise></c:choose></h2>
                    <p>Những cập nhật dành cho bạn sẽ xuất hiện tại đây.</p>
                    <c:if test="${notificationFilter ne 'all'}"><a class="notification-text-link" href="<c:out value='${notificationHomeUrl}'/>">Xem tất cả thông báo</a></c:if>
                </section>
            </c:when>
            <c:otherwise>
                <div class="notification-results-heading"><span><c:out value="${totalNotifications}"/> thông báo</span><span>Mới nhất trước</span></div>
                <div class="notification-inbox">
                    <c:forEach var="item" items="${notifications}">
                        <c:url var="notificationDetailUrl" value="/notifications"><c:param name="id" value="${item.id}"/></c:url>
                        <article class="notification-item ${not item.read ? 'notification-item-unread' : ''}">
                            <span class="notification-item-icon" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9ZM10 21h4"/></svg></span>
                            <div class="notification-item-main">
                                <div class="notification-item-meta"><span>${item.source eq 'manual' ? 'Khách sạn' : 'Hệ thống'}</span><span class="notification-meta-separator" aria-hidden="true">·</span><time><c:out value="${item.timeLabel}"/></time></div>
                                <h2><a href="<c:out value='${notificationDetailUrl}'/>"><c:out value="${item.title}"/></a></h2>
                                <p class="notification-item-preview"><c:out value="${item.body}"/></p>
                                <span class="notification-read-label ${not item.read ? 'notification-read-label-unread' : ''}">${item.read ? 'Đã đọc' : 'Chưa đọc'}</span>
                            </div>
                        </article>
                    </c:forEach>
                </div>
                <c:if test="${totalPages gt 1}">
                    <nav class="notification-pagination" aria-label="Phân trang thông báo">
                        <c:choose><c:when test="${currentPage gt 1}"><c:url var="notificationPreviousUrl" value="/notifications"><c:param name="filter" value="${notificationFilter}"/><c:param name="page" value="${currentPage - 1}"/></c:url><a href="<c:out value='${notificationPreviousUrl}'/>">Trang trước</a></c:when><c:otherwise><span aria-disabled="true">Trang trước</span></c:otherwise></c:choose>
                        <span class="notification-current-page" aria-current="page">Trang <c:out value="${currentPage}"/> / <c:out value="${totalPages}"/></span>
                        <c:choose><c:when test="${currentPage lt totalPages}"><c:url var="notificationNextUrl" value="/notifications"><c:param name="filter" value="${notificationFilter}"/><c:param name="page" value="${currentPage + 1}"/></c:url><a href="<c:out value='${notificationNextUrl}'/>">Trang sau</a></c:when><c:otherwise><span aria-disabled="true">Trang sau</span></c:otherwise></c:choose>
                    </nav>
                </c:if>
            </c:otherwise>
        </c:choose>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>

</body>
</html>
