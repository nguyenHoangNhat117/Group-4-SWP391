<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:url var="customerBackUrl" value="/customers"><c:param name="view" value="list"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/><c:param name="page-index" value="${listPage}"/></c:url>
<!DOCTYPE html>
<html lang="vi" class="cm-html">
<head>
    <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Chi tiết khách hàng | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-modern.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/customer-bookings.css?v=10'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/customer-management.css?v=2'/>">
</head>
<body class="cm-body"><div class="body-wrapper">
<%@ include file="/WEB-INF/include/header.jsp" %>
<main class="cm-page cm-detail-page" aria-labelledby="cm-title">
    <a class="cm-back" href="<c:out value='${customerBackUrl}'/>"><span aria-hidden="true">←</span> Quay lại danh sách</a>
    <div class="cm-hero"><c:choose><c:when test="${not empty accountCreatedLabel}"><p class="cm-created">Ngày tạo tài khoản <span><c:out value="${accountCreatedLabel}"/></span></p></c:when><c:otherwise><p class="cm-created">Hồ sơ khách hàng</p></c:otherwise></c:choose><h1 id="cm-title">Chi tiết khách hàng</h1><p>Mã #<c:out value="${customerDetail.customerID}"/><c:if test="${not empty customerDetail.firstName or not empty customerDetail.lastName}"> · <c:out value="${customerDetail.lastName} ${customerDetail.firstName}"/></c:if></p></div>
    <section id="customer-profile" class="cm-panel cm-profile" aria-labelledby="cm-profile-title">
        <div class="cm-section-heading"><h2 id="cm-profile-title">Hồ sơ khách hàng</h2></div>
        <dl class="cm-profile-grid">
            <div><dt>Họ</dt><dd><c:choose><c:when test="${not empty customerDetail.lastName}"><c:out value="${customerDetail.lastName}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
            <div><dt>Tên</dt><dd><c:choose><c:when test="${not empty customerDetail.firstName}"><c:out value="${customerDetail.firstName}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
            <div><dt>Email</dt><dd><c:choose><c:when test="${not empty customerDetail.email}"><c:out value="${customerDetail.email}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
            <div><dt>Điện thoại</dt><dd><c:choose><c:when test="${not empty customerDetail.phone}"><c:out value="${customerDetail.phone}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
            <div><dt>Tên đăng nhập</dt><dd><c:choose><c:when test="${customerDetail.user.id gt 0}"><c:out value="${customerDetail.user.username}"/></c:when><c:otherwise><span class="cm-muted">Chưa có tài khoản website</span></c:otherwise></c:choose></dd></div>
            <div><dt>Tên hiển thị</dt><dd><c:choose><c:when test="${not empty customerDetail.user.displayName}"><c:out value="${customerDetail.user.displayName}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
            <div><dt>Quốc gia</dt><dd><c:choose><c:when test="${not empty customerDetail.country}"><c:out value="${customerDetail.country}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
            <div><dt>Thành phố</dt><dd><c:choose><c:when test="${not empty customerDetail.city}"><c:out value="${customerDetail.city}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
                    <div class="cm-field-wide"><dt>Đường / địa chỉ</dt><dd><c:choose><c:when test="${not empty customerDetail.street}"><c:out value="${customerDetail.street}"/></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose></dd></div>
        </dl>
    </section>
    <section id="account-status" class="cm-panel cm-account-status" aria-labelledby="account-status-title">
        <div class="cm-section-heading"><h2 id="account-status-title">Trạng thái tài khoản</h2></div>
        <c:choose><c:when test="${customerDetail.user.id eq 0}"><p class="cm-accountless-note">Hồ sơ khách chưa có tài khoản website.</p></c:when><c:otherwise><div class="cm-current-status"><span>Trạng thái hiện tại</span><span class="cm-status cm-status-${customerDetail.user.accountStatus}"><ui:displayLabel value="${customerDetail.user.accountStatus}"/></span></div><p class="cm-helper cm-helper-last">Thông tin tài khoản do Admin quản lý.</p></c:otherwise></c:choose>
    </section>
    <section id="booking-history" class="cm-booking-history" aria-labelledby="cm-history-title">
        <div class="cm-section-heading cm-history-heading"><div><h2 id="cm-history-title">Lịch sử đặt phòng</h2><p>Theo dõi kỳ lưu trú, trạng thái đặt phòng và chi tiết thanh toán của khách hàng.</p></div></div>
        <c:if test="${not empty historyNotice}"><p class="cm-notice cm-notice-warning" role="status"><c:out value="${historyNotice}"/></p></c:if>
        <c:choose>
            <c:when test="${historyUnavailable}"><div class="cm-empty" role="status"><h3>Chưa thể tải lịch sử đặt phòng</h3><p>Vui lòng thử lại sau ít phút.</p></div></c:when>
            <c:when test="${empty bookings}"><div class="cm-empty"><h3>Khách hàng chưa có lịch sử đặt phòng</h3><p>Các đặt phòng của khách hàng sẽ được hiển thị tại đây.</p></div></c:when>
            <c:otherwise>
                <div class="cm-bookings-labels" aria-hidden="true"><span>Đặt phòng</span><span>Ngày đặt</span><span>Kỳ lưu trú</span><span>Tổng cộng</span><span>Trạng thái</span><span>Thanh toán</span><span>Chi tiết</span></div>
                <div class="cm-bookings"><c:forEach var="booking" items="${bookings}">
                    <c:set var="summary" value="${bookingDetailsMap[booking.id]}"/><c:set var="paidAmount" value="${paidAmountMap[booking.id]}"/><c:set var="remainingAmount" value="${remainingAmountMap[booking.id]}"/>
                    <details class="cm-booking" id="cm-booking-${booking.id}">
                        <summary class="cm-booking-summary">
                            <span class="cm-booking-cell"><span class="cm-booking-mobile-label">Đặt phòng</span><strong class="cm-booking-id">#<c:out value="${booking.id}"/></strong></span>
                            <span class="cm-booking-cell"><span class="cm-booking-mobile-label">Ngày đặt</span><span><c:if test="${not empty booking.bookingDate}"><c:out value="${booking.bookingDate.format(historyDayFormat)}"/></c:if></span></span>
                            <span class="cm-booking-cell cm-booking-dates"><span class="cm-booking-mobile-label">Kỳ lưu trú</span><c:choose><c:when test="${not empty summary.checkIn}"><span><ui:stayDateTime date="${summary.checkIn}" arrival="${true}"/></span><span><ui:stayDateTime date="${summary.checkOut}" arrival="${false}"/></span></c:when><c:otherwise>Chưa có lịch lưu trú</c:otherwise></c:choose></span>
                            <span class="cm-booking-cell cm-booking-total"><span class="cm-booking-mobile-label">Tổng cộng</span><ui:money amount="${empty summary ? booking.totalPrice : summary.orderTotal}"/></span>
                            <span class="cm-booking-cell"><span class="cm-booking-mobile-label">Trạng thái</span><%@ include file="/WEB-INF/history/booking-status.jspf" %></span>
                            <span class="cm-booking-cell cm-booking-payment"><span class="cm-booking-mobile-label">Thanh toán</span><c:choose><c:when test="${lateRefundPendingMap[booking.id]}"><span class="cm-payment-note">Đã nhận tiền sau khi đơn bị hủy. Khoản hoàn vào ví đang được xử lý.</span></c:when><c:when test="${booking.status eq 'cancelled' and refundedMap[booking.id]}"><span class="cm-payment-state cm-payment-paid">Đã hủy - Đã hoàn tiền</span></c:when><c:when test="${booking.status eq 'cancelled'}"><span class="cm-payment-state">Đã hủy - Chưa hoàn tiền</span></c:when><c:when test="${empty paidAmount or paidAmount le 0}"><span class="cm-payment-state cm-payment-pending">Chưa thanh toán</span></c:when><c:when test="${remainingAmount gt 0}"><span class="cm-payment-state">Đã thanh toán một phần</span><span class="cm-payment-amount">Đã thu <ui:money amount="${paidAmount}"/></span><span class="cm-payment-amount">Còn lại <ui:money amount="${remainingAmount}"/></span></c:when><c:otherwise><span class="cm-payment-state cm-payment-paid">Đã thanh toán đủ</span></c:otherwise></c:choose></span>
                            <span class="cm-booking-toggle"><span class="cm-booking-open-label">Xem chi tiết</span><span class="cm-booking-close-label">Thu gọn</span><svg viewBox="0 0 20 20" aria-hidden="true"><path d="m5 7 5 5 5-5"/></svg></span>
                        </summary>
                        <div class="cm-booking-content"><%@ include file="/WEB-INF/history/customer-booking-details.jspf" %></div>
                    </details>
                </c:forEach></div>
                <c:if test="${historyTotalPages gt 1}"><nav class="cm-pagination cm-history-pagination" aria-label="Phân trang lịch sử đặt phòng">
                    <c:choose><c:when test="${historyPage gt 1}"><c:url var="previousHistoryUrl" value="/customers"><c:param name="view" value="detail"/><c:param name="id" value="${customerDetail.customerID}"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/><c:param name="page-index" value="${listPage}"/><c:param name="history-page" value="${historyPage - 1}"/></c:url><a href="<c:out value='${previousHistoryUrl}'/>#booking-history">Trang trước</a></c:when><c:otherwise><span aria-disabled="true">Trang trước</span></c:otherwise></c:choose>
                    <span class="cm-history-page-label">Trang <c:out value="${historyPage}"/> / <c:out value="${historyTotalPages}"/></span>
                    <c:choose><c:when test="${historyPage lt historyTotalPages}"><c:url var="nextHistoryUrl" value="/customers"><c:param name="view" value="detail"/><c:param name="id" value="${customerDetail.customerID}"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/><c:param name="page-index" value="${listPage}"/><c:param name="history-page" value="${historyPage + 1}"/></c:url><a href="<c:out value='${nextHistoryUrl}'/>#booking-history">Trang sau</a></c:when><c:otherwise><span aria-disabled="true">Trang sau</span></c:otherwise></c:choose>
                </nav></c:if>
            </c:otherwise>
        </c:choose>
    </section>
</main><%@ include file="/WEB-INF/include/footer.jsp" %>
</div></body></html>