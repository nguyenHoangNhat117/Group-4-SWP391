<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="staffNotificationUrl" value="/staff/notifications"/>
<!DOCTYPE html>
<html lang="vi">
<head><title>Quản lý thông báo | Luxe Escape</title><%@ include file="head.jspf" %></head>
<body class="sn-body"><div class="body-wrapper">
<%@ include file="/WEB-INF/include/header.jsp" %>
<main class="sn-page" aria-labelledby="sn-title">
    <div class="sn-heading management-hero">
        <div><p class="sn-eyebrow">Nhân viên khách sạn</p><h1 id="sn-title">Thông báo cho khách hàng</h1><p class="sn-intro">Soạn lời nhắn, cập nhật dịch vụ và gửi thông tin cần thiết tới Customer.</p></div>
        <a class="sn-button" href="<c:out value='${staffNotificationUrl}'/>?view=create">Soạn thông báo</a>
    </div>
    <c:if test="${not empty notice}"><div class="sn-notice" role="status"><c:out value="${notice}"/></div></c:if>
    <form class="sn-filters" method="get" action="<c:out value='${staffNotificationUrl}'/>">
        <div class="sn-field sn-search"><label for="sn-search">Tìm theo tiêu đề</label><input id="sn-search" name="q" type="search" maxlength="100" value="<c:out value='${search}'/>" placeholder="Nhập tiêu đề thông báo"></div>
        <div class="sn-field"><label for="sn-status">Trạng thái</label><select id="sn-status" name="status"><option value="all" ${selectedStatus eq 'all' ? 'selected' : ''}>Tất cả</option><option value="draft" ${selectedStatus eq 'draft' ? 'selected' : ''}>Bản nháp</option><option value="published" ${selectedStatus eq 'published' ? 'selected' : ''}>Đã gửi</option><option value="withdrawn" ${selectedStatus eq 'withdrawn' ? 'selected' : ''}>Đã thu hồi</option></select></div>
        <button class="sn-button sn-button-secondary" type="submit">Tìm kiếm</button><a class="sn-button sn-button-clear" href="<c:out value='${staffNotificationUrl}'/>">Xóa bộ lọc</a>
    </form>
    <p class="sn-helper">Chỉ hiển thị thông báo thủ công do bạn tạo. Thông báo tự động được hệ thống xử lý riêng.</p>
    <c:choose>
        <c:when test="${empty staffNotifications}"><section class="sn-empty"><h2>Chưa có thông báo phù hợp</h2><p>Bắt đầu từ một mẫu có sẵn hoặc tự soạn nội dung cho khách hàng.</p><a class="sn-button" href="<c:out value='${staffNotificationUrl}'/>?view=create">Tạo bản nháp đầu tiên</a></section></c:when>
        <c:otherwise>
            <div class="sn-results"><span><c:out value="${totalNotifications}"/> thông báo</span><span>Mới nhất trước</span></div>
            <div class="sn-table-wrap"><table class="sn-table"><thead><tr><th scope="col">Thông báo</th><th scope="col">Trạng thái</th><th scope="col">Người nhận</th><th scope="col">Đã đọc</th><th scope="col">Thời gian</th><th scope="col">Thao tác</th></tr></thead><tbody>
                <c:forEach var="item" items="${staffNotifications}"><c:url var="detailUrl" value="/staff/notifications"><c:param name="view" value="detail"/><c:param name="id" value="${item.id}"/></c:url>
                    <tr><td class="sn-title-cell"><a href="<c:out value='${detailUrl}'/>"><c:out value="${item.title}"/></a><small>#<c:out value="${item.id}"/></small></td><td><span class="sn-status sn-status-${item.status}"><c:out value="${item.statusLabel}"/></span></td><td><c:out value="${item.recipientCount}"/></td><td><c:out value="${item.readCount}"/> / <c:out value="${item.recipientCount}"/></td><td><c:out value="${item.timeLabel}"/></td><td><a class="sn-button sn-button-secondary sn-button-compact" href="<c:out value='${detailUrl}'/>">Xem chi tiết</a></td></tr>
                </c:forEach>
            </tbody></table></div>
            <c:if test="${totalPages gt 1}"><nav class="sn-pagination" aria-label="Phân trang thông báo">
                <c:if test="${currentPage gt 1}"><c:url var="previousUrl" value="/staff/notifications"><c:param name="q" value="${search}"/><c:param name="status" value="${selectedStatus}"/><c:param name="page" value="${currentPage - 1}"/></c:url><a href="<c:out value='${previousUrl}'/>">Trang trước</a></c:if>
                <span>Trang <c:out value="${currentPage}"/> / <c:out value="${totalPages}"/></span>
                <c:if test="${currentPage lt totalPages}"><c:url var="nextUrl" value="/staff/notifications"><c:param name="q" value="${search}"/><c:param name="status" value="${selectedStatus}"/><c:param name="page" value="${currentPage + 1}"/></c:url><a href="<c:out value='${nextUrl}'/>">Trang sau</a></c:if>
            </nav></c:if>
        </c:otherwise>
    </c:choose>
</main><%@ include file="/WEB-INF/include/footer.jsp" %>
</div></body></html>
