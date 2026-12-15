<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
    <%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
        <%@ taglib prefix="c" uri="jakarta.tags.core" %>

            <%@page contentType="text/html" pageEncoding="UTF-8" %>

                <!DOCTYPE html>
                <html lang="vi">

                <head>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
                    <title>${empty selectedBooking ? 'Lịch sử đặt phòng' : 'Chi tiết đặt phòng'} | Luxe Escape</title>

                    <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
                    <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">
                    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
                    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
                    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
                    <c:if test="${ownHistory}">
                        <link rel="stylesheet" href="<c:url value='/assets/css/booking-journey.css?v=2'/>">
                    </c:if>
                    <link rel="stylesheet" href="<c:url value='/assets/css/customer-bookings.css?v=22'/>">
                </head>

                <body class="${ownHistory ? 'customer-bookings-page booking-journey' : 'staff-bookings-history-page'}">

                    <div class="body-wrapper">

                        <%@include file="/WEB-INF/include/header.jsp" %>

                            <main>
                                <div class="container luxe-history-shell py-4">

                                    <!-- ================================================= -->
                                    <!-- PAGE HEADER                                       -->
                                    <!-- ================================================= -->
                                    <c:choose>
                                        <c:when test="${loggedUser.role == 'admin' || loggedUser.role == 'staff'}">
                                            <header class="staff-history-header">
                                                <div>
                                                    <span class="luxe-eyebrow">Hồ sơ khách hàng</span>
                                                    <h1>Lịch sử đặt phòng — Khách hàng
                                                        #${requestScope.historyCustomerId}</h1>
                                                </div>
                                                <c:if test="${totalCustomerBookings > 0}">
                                                    <div class="staff-history-counter">
                                                        <strong>${totalCustomerBookings}</strong>
                                                        <span>đơn đặt phòng</span>
                                                    </div>
                                                </c:if>
                                            </header>
                                        </c:when>

                                        <c:when test="${ownHistory and not empty selectedBooking}">
                                            <c:set var="booking" value="${selectedBooking}"/>
                                            <c:url var="backToList" value="/history">
                                                <c:param name="view" value="bookings"/>
                                                <c:param name="status" value="${returnFilter}"/>
                                                <c:param name="page" value="${returnPage}"/>
                                            </c:url>
                                            <a class="stay-back" href="<c:out value='${backToList}'/>#paid-booking-${booking.id}">← Lịch sử đặt phòng</a>
                                            <div class="stay-detail-header" id="paid-booking-${booking.id}">
                                                <div>
                                                    <div class="stay-heading">
                                                        <h1>Đơn đặt phòng #${booking.id}</h1>
                                                        <%@ include file="booking-status.jspf" %>
                                                    </div>
                                                    <p class="stay-booked">Đặt ngày ${booking.bookingDate.format(historyDayFormat)}</p>
                                                </div>
                                                <c:if test="${cancellableMap[booking.id] or reviewActions[booking.id] != null}">
                                                    <div class="stay-management">
                                                        <%@ include file="booking-detail-actions.jspf" %>
                                                    </div>
                                                </c:if>
                                            </div>
                                        </c:when>
                                        <c:otherwise>
                                            <div class="guest-cover guest-panel"><h1>Lịch sử đặt phòng</h1></div>
                                        </c:otherwise>
                                    </c:choose>

                                    <!-- ================================================= -->
                                    <!-- NOTICES / ALERTS                                  -->
                                    <!-- ================================================= -->
                                    <div class="luxe-alerts">
                                        <c:choose>
                                            <c:when test="${onlinePaymentNotice == 'payment-success'}">
                                                <div class="luxe-alert luxe-alert--success" role="status">
                                                    <strong>Thanh toán đã được xác nhận.</strong> Bạn có thể xem chi
                                                    tiết số tiền đã thu và số dư trong biên lai từng đơn.
                                                </div>
                                            </c:when>
                                            <c:when test="${onlinePaymentNotice == 'payment-refunded'}">
                                                <div class="luxe-alert luxe-alert--info" role="status">
                                                    <strong>Đã hoàn tiền vào ví thành viên.</strong> Vui lòng kiểm tra
                                                    số dư và lịch sử giao dịch của bạn.
                                                </div>
                                            </c:when>
                                            <c:when test="${onlinePaymentNotice == 'payment-returned-checking'}">
                                                <div class="luxe-alert luxe-alert--info" role="status">
                                                    <strong>Giao dịch đang được payOS xử lý.</strong> Trạng thái đơn sẽ
                                                    tự động cập nhật sau ít phút.
                                                </div>
                                            </c:when>
                                            <c:when test="${onlinePaymentNotice == 'payment-cancelled'}">
                                                <div class="luxe-alert luxe-alert--warning" role="status">
                                                    Liên kết thanh toán hoặc đơn đặt phòng này đã bị hủy.
                                                </div>
                                            </c:when>
                                        </c:choose>

                                        <c:if test="${param.message == 'pending-booking' and selectedBooking.status == 'pending'}">
                                            <div class="luxe-alert luxe-alert--warning" role="alert">
                                                Đơn <strong>#${openBookingId}</strong> đang chờ thanh toán. Vui lòng
                                                hoàn tất thanh toán hoặc hủy đơn này trước khi tạo đặt phòng mới.
                                            </div>
                                        </c:if>

                                        <c:if test="${param.message == 'review-unavailable'}">
                                            <div class="luxe-alert luxe-alert--warning" role="status">
                                                Đơn đặt phòng này hiện không đủ điều kiện để đánh giá thêm.
                                            </div>
                                        </c:if>

                                        <c:if test="${param.message == 'cancel-success'}">
                                            <div class="luxe-alert luxe-alert--success" role="status">
                                                Đã hủy đặt phòng thành công. Nếu đủ điều kiện hoàn tiền, số tiền đã được
                                                cộng vào ví thành viên.
                                            </div>
                                        </c:if>

                                        <c:if test="${param.message == 'cannot-cancel'}">
                                            <div class="luxe-alert luxe-alert--danger" role="alert">
                                                Đơn đặt phòng đã qua thời hạn hủy hoặc trạng thái đơn vừa thay đổi.
                                            </div>
                                        </c:if>

                                        <c:if test="${param.message == 'invalid-booking'}">
                                            <div class="luxe-alert luxe-alert--danger" role="alert">
                                                Thông tin đặt phòng không hợp lệ.
                                            </div>
                                        </c:if>

                                        <c:if test="${param.message == 'booking-not-found' or (ownHistory and not empty param.openBookingId and empty selectedBooking)}">
                                            <div class="luxe-alert luxe-alert--danger" role="alert">
                                                Không tìm thấy đơn đặt phòng yêu cầu.
                                            </div>
                                        </c:if>
                                    </div>

                                    <!-- ================================================= -->
                                    <c:choose>
                                        <c:when test="${ownHistory and not empty selectedBooking}">
                                            <div class="stay-receipt">
                                                <%@ include file="customer-booking-details.jspf" %>
                                            </div>
                                        </c:when>
                                        <c:otherwise>
                                    <!-- ================================================= -->
                                    <c:if test="${totalCustomerBookings > 0}">
                                        <c:set var="activeFilter"
                                            value="${empty statusFilter ? 'all' : statusFilter}" />
                                        <nav class="booking-filter-bar" aria-label="Lọc theo trạng thái đặt phòng">
                                            <ul class="booking-filter-tabs" role="list">
                                                <c:url var="tabAllUrl" value="/history">
                                                    <c:param name="id" value="${requestScope.historyCustomerId}" />
                                                    <c:param name="view" value="bookings" />
                                                    <c:param name="status" value="all" />
                                                </c:url>
                                                <li>
                                                    <a href="<c:out value='${tabAllUrl}'/>"
                                                        class="booking-filter-tab ${activeFilter == 'all' ? 'is-active' : ''}"
                                                        ${activeFilter=='all' ? 'aria-current="page"' : '' }>
                                                        <span>Tất cả</span>
                                                        <span
                                                            class="booking-filter-count">${statusTabCounts['all']}</span>
                                                    </a>
                                                </li>

                                                <c:url var="tabPendingUrl" value="/history">
                                                    <c:param name="id" value="${requestScope.historyCustomerId}" />
                                                    <c:param name="view" value="bookings" />
                                                    <c:param name="status" value="pending" />
                                                </c:url>
                                                <li>
                                                    <a href="<c:out value='${tabPendingUrl}'/>"
                                                        class="booking-filter-tab ${activeFilter == 'pending' ? 'is-active' : ''} ${statusTabCounts['pending'] > 0 ? 'has-attention' : ''}"
                                                        ${activeFilter=='pending' ? 'aria-current="page"' : '' }>
                                                        <span>Chờ thanh toán</span>
                                                        <span
                                                            class="booking-filter-count">${statusTabCounts['pending']}</span>
                                                    </a>
                                                </li>

                                                <c:url var="tabActiveUrl" value="/history">
                                                    <c:param name="id" value="${requestScope.historyCustomerId}" />
                                                    <c:param name="view" value="bookings" />
                                                    <c:param name="status" value="active" />
                                                </c:url>
                                                <li>
                                                    <a href="<c:out value='${tabActiveUrl}'/>"
                                                        class="booking-filter-tab ${activeFilter == 'active' ? 'is-active' : ''}"
                                                        ${activeFilter=='active' ? 'aria-current="page"' : '' }>
                                                        <span>Sắp tới &amp; Đang ở</span>
                                                        <span
                                                            class="booking-filter-count">${statusTabCounts['active']}</span>
                                                    </a>
                                                </li>

                                                <c:url var="tabCompletedUrl" value="/history">
                                                    <c:param name="id" value="${requestScope.historyCustomerId}" />
                                                    <c:param name="view" value="bookings" />
                                                    <c:param name="status" value="completed" />
                                                </c:url>
                                                <li>
                                                    <a href="<c:out value='${tabCompletedUrl}'/>"
                                                        class="booking-filter-tab ${activeFilter == 'completed' ? 'is-active' : ''}"
                                                        ${activeFilter=='completed' ? 'aria-current="page"' : '' }>
                                                        <span>Đã hoàn tất</span>
                                                        <span
                                                            class="booking-filter-count">${statusTabCounts['completed']}</span>
                                                    </a>
                                                </li>

                                                <c:url var="tabCancelledUrl" value="/history">
                                                    <c:param name="id" value="${requestScope.historyCustomerId}" />
                                                    <c:param name="view" value="bookings" />
                                                    <c:param name="status" value="cancelled" />
                                                </c:url>
                                                <li>
                                                    <a href="<c:out value='${tabCancelledUrl}'/>"
                                                        class="booking-filter-tab ${activeFilter == 'cancelled' ? 'is-active' : ''}"
                                                        ${activeFilter=='cancelled' ? 'aria-current="page"' : '' }>
                                                        <span>Đã hủy / Không nhận phòng</span>
                                                        <span
                                                            class="booking-filter-count">${statusTabCounts['cancelled']}</span>
                                                    </a>
                                                </li>
                                            </ul>
                                        </nav>
                                    </c:if>

                                    <!-- ================================================= -->
                                    <!-- BOOKING LIST                                      -->
                                    <!-- ================================================= -->
                                    <c:choose>
                                        <c:when test="${not empty requestScope.bookings}">

                                            <c:choose>
                                                <c:when test="${ownHistory}">
                                                    <div class="history-table-wrap">
                                                        <table class="history-table" aria-label="Lịch sử đặt phòng">
                                                            <thead>
                                                                <tr>
                                                                    <th scope="col">Mã đơn</th>
                                                                    <th scope="col">Phòng / Lưu trú</th>
                                                                    <th scope="col" class="text-center">Trạng thái</th>
                                                                    <th scope="col">Thanh toán</th>
                                                                    <th scope="col" class="text-end">Tổng đơn</th>
                                                                    <th scope="col" class="text-center">Thao tác</th>
                                                                </tr>
                                                            </thead>
                                                            <tbody>
                                                                <c:forEach var="booking" items="${requestScope.bookings}">
                                                                    <%@ include file="customer-booking-summary.jspf" %>
                                                                </c:forEach>
                                                            </tbody>
                                                        </table>
                                                    </div>
                                                </c:when>
                                                <%-- STAFF / ADMIN VIEW: REFINED DATA TABLE --%>
                                                                    <%--=========================================--%>
                                                                        <c:otherwise>
                                                                            <div
                                                                                class="table-responsive staff-bookings-table-wrap">
                                                                                <table
                                                                                    class="table table-hover align-middle mb-0"
                                                                                    role="table">
                                                                                    <thead>
                                                                                        <tr>
                                                                                            <th scope="col">Mã đơn</th>
                                                                                            <th scope="col">Ngày đặt
                                                                                            </th>
                                                                                            <th scope="col">Thời gian
                                                                                                lưu trú</th>
                                                                                            <th scope="col">Tổng cộng
                                                                                            </th>
                                                                                            <th scope="col">Trạng thái
                                                                                            </th>
                                                                                            <th scope="col">Thanh toán
                                                                                            </th>
                                                                                            <th scope="col"
                                                                                                class="text-end">Thao
                                                                                                tác</th>
                                                                                        </tr>
                                                                                    </thead>
                                                                                    <tbody>
                                                                                        <c:forEach var="booking"
                                                                                            items="${requestScope.bookings}">
                                                                                            <tr id="paid-booking-${booking.id}"
                                                                                                class="staff-booking-row">
                                                                                                <td
                                                                                                    class="fw-semibold text-nowrap">
                                                                                                    #${booking.id}</td>
                                                                                                <td class="text-nowrap">
                                                                                                    ${fn:substring(booking.bookingDate,
                                                                                                    8,
                                                                                                    10)}/${fn:substring(booking.bookingDate,
                                                                                                    5,
                                                                                                    7)}/${fn:substring(booking.bookingDate,
                                                                                                    0, 4)}
                                                                                                </td>
                                                                                                <td>
                                                                                                    <c:choose>
                                                                                                        <c:when
                                                                                                            test="${not empty booking.details}">
                                                                                                            ${fn:substring(booking.details[0].checkInDate,
                                                                                                            8,
                                                                                                            10)}/${fn:substring(booking.details[0].checkInDate,
                                                                                                            5,
                                                                                                            7)}/${fn:substring(booking.details[0].checkInDate,
                                                                                                            0, 4)}
                                                                                                            <span
                                                                                                                class="text-muted">&rarr;</span>
                                                                                                            ${fn:substring(booking.details[0].checkOutDate,
                                                                                                            8,
                                                                                                            10)}/${fn:substring(booking.details[0].checkOutDate,
                                                                                                            5,
                                                                                                            7)}/${fn:substring(booking.details[0].checkOutDate,
                                                                                                            0, 4)}
                                                                                                        </c:when>
                                                                                                        <c:otherwise>
                                                                                                            <span
                                                                                                                class="text-muted">Không
                                                                                                                có</span>
                                                                                                        </c:otherwise>
                                                                                                    </c:choose>
                                                                                                </td>
                                                                                                <td
                                                                                                    class="fw-bold staff-booking-price text-nowrap">
                                                                                                    <ui:money
                                                                                                        amount="${booking.totalPrice}" />
                                                                                                </td>
                                                                                                <td>
                                                                                                    <%@ include
                                                                                                        file="booking-status.jspf"
                                                                                                        %>
                                                                                                </td>
                                                                                                <td>
                                                                                                    <c:set
                                                                                                        var="paidAmount"
                                                                                                        value="${paidAmountMap[booking.id]}" />
                                                                                                    <c:set
                                                                                                        var="remainingAmount"
                                                                                                        value="${remainingAmountMap[booking.id]}" />
                                                                                                    <c:set
                                                                                                        var="paymentState"
                                                                                                        value="${bookingDetailsMap[booking.id].paymentState}" />
                                                                                                    <c:if
                                                                                                        test="${empty paymentState}">
                                                                                                        <c:set
                                                                                                            var="paymentState"
                                                                                                            value="${refundedMap[booking.id] ? 'refunded'
                                                            : empty paidAmount or paidAmount <= 0 ? 'unpaid'
                                                            : booking.status == 'cancelled' ? 'paid_without_refund'
                                                            : remainingAmount > 0 ? 'partial' : 'paid'}" />
                                                                                                    </c:if>
                                                                                                    <%@ include
                                                                                                        file="booking-payment-badge.jspf"
                                                                                                        %>
                                                                                                        <c:if
                                                                                                            test="${booking.status != 'cancelled' and paidAmount > 0 and remainingAmount > 0}">
                                                                                                            <dl
                                                                                                                class="customer-booking-payment-summary small mb-0 mt-1">
                                                                                                                <div>
                                                                                                                    <dt>Đã
                                                                                                                        thu
                                                                                                                    </dt>
                                                                                                                    <dd>
                                                                                                                        <ui:money
                                                                                                                            amount="${paidAmount}" />
                                                                                                                    </dd>
                                                                                                                </div>
                                                                                                                <div>
                                                                                                                    <dt>Còn
                                                                                                                        lại
                                                                                                                    </dt>
                                                                                                                    <dd>
                                                                                                                        <ui:money
                                                                                                                            amount="${remainingAmount}" />
                                                                                                                    </dd>
                                                                                                                </div>
                                                                                                            </dl>
                                                                                                        </c:if>
                                                                                                </td>
                                                                                                <td
                                                                                                    class="text-end text-nowrap">
                                                                                                    <button
                                                                                                        class="btn luxe-btn-details btn-sm booking-details-toggle"
                                                                                                        type="button"
                                                                                                        data-bs-toggle="collapse"
                                                                                                        data-bs-target="#booking-details-${booking.id}"
                                                                                                        aria-expanded="false"
                                                                                                        aria-controls="booking-details-${booking.id}">
                                                                                                        <span
                                                                                                            class="booking-details-show">Xem
                                                                                                            chi
                                                                                                            tiết</span>
                                                                                                        <span
                                                                                                            class="booking-details-hide">Thu
                                                                                                            gọn</span>
                                                                                                    </button>
                                                                                                </td>
                                                                                            </tr>
                                                                                            <tr
                                                                                                class="staff-booking-details-row">
                                                                                                <td colspan="7"
                                                                                                    class="p-0 border-0">
                                                                                                    <div class="collapse"
                                                                                                        id="booking-details-${booking.id}">
                                                                                                        <div
                                                                                                            class="p-3 p-md-4 staff-booking-details-panel">
                                                                                                            <div
                                                                                                                class="d-flex flex-wrap justify-content-between align-items-start gap-3 mb-3">
                                                                                                                <div>
                                                                                                                    <h5
                                                                                                                        class="mb-2">
                                                                                                                        Chi
                                                                                                                        tiết
                                                                                                                        đặt
                                                                                                                        phòng
                                                                                                                        #${booking.id}
                                                                                                                    </h5>
                                                                                                                    <p
                                                                                                                        class="mb-1">
                                                                                                                        <strong>Ngày
                                                                                                                            đặt:</strong>
                                                                                                                        ${fn:substring(booking.bookingDate,
                                                                                                                        8,
                                                                                                                        10)}/${fn:substring(booking.bookingDate,
                                                                                                                        5,
                                                                                                                        7)}/${fn:substring(booking.bookingDate,
                                                                                                                        0,
                                                                                                                        4)}
                                                                                                                    </p>
                                                                                                                    <c:if
                                                                                                                        test="${not empty booking.specialRequest}">
                                                                                                                        <p
                                                                                                                            class="mb-1">
                                                                                                                            <strong>Yêu
                                                                                                                                cầu
                                                                                                                                đặc
                                                                                                                                biệt:</strong>
                                                                                                                            <c:out
                                                                                                                                value="${booking.specialRequest}" />
                                                                                                                        </p>
                                                                                                                    </c:if>
                                                                                                                    <c:if
                                                                                                                        test="${booking.status == 'cancelled'}">
                                                                                                                        <p
                                                                                                                            class="mb-1">
                                                                                                                            <strong>Ngày
                                                                                                                                hủy:</strong>
                                                                                                                            ${fn:substring(booking.cancellationDate,
                                                                                                                            8,
                                                                                                                            10)}/${fn:substring(booking.cancellationDate,
                                                                                                                            5,
                                                                                                                            7)}/${fn:substring(booking.cancellationDate,
                                                                                                                            0,
                                                                                                                            4)}
                                                                                                                        </p>
                                                                                                                        <c:if
                                                                                                                            test="${not empty booking.cancellationReason}">
                                                                                                                            <p
                                                                                                                                class="mb-1">
                                                                                                                                <strong>Lý
                                                                                                                                    do
                                                                                                                                    hủy:</strong>
                                                                                                                                <c:out
                                                                                                                                    value="${booking.cancellationReason}" />
                                                                                                                            </p>
                                                                                                                        </c:if>
                                                                                                                    </c:if>
                                                                                                                </div>
                                                                                                                <div
                                                                                                                    class="text-md-end">
                                                                                                                    <div
                                                                                                                        class="text-muted small">
                                                                                                                        Tổng
                                                                                                                        tiền
                                                                                                                    </div>
                                                                                                                    <div
                                                                                                                        class="fw-bold fs-5 staff-booking-price">
                                                                                                                        <ui:money
                                                                                                                            amount="${booking.totalPrice}" />
                                                                                                                    </div>
                                                                                                                </div>
                                                                                                            </div>

                                                                                                            <h6
                                                                                                                class="fw-bold mb-3">
                                                                                                                Chi tiết
                                                                                                                phòng
                                                                                                            </h6>
                                                                                                            <c:forEach
                                                                                                                var="detail"
                                                                                                                items="${booking.details}">
                                                                                                                <div
                                                                                                                    class="card mb-2">
                                                                                                                    <div
                                                                                                                        class="card-body">
                                                                                                                        <div
                                                                                                                            class="row g-3">
                                                                                                                            <div
                                                                                                                                class="col-12 col-md-6">
                                                                                                                                <p
                                                                                                                                    class="mb-1">
                                                                                                                                    <strong>Phòng:</strong>
                                                                                                                                    <c:choose>
                                                                                                                                        <c:when
                                                                                                                                            test="${empty detail.roomNumber}">
                                                                                                                                            Phòng
                                                                                                                                            sẽ
                                                                                                                                            được
                                                                                                                                            xếp
                                                                                                                                            khi
                                                                                                                                            nhận
                                                                                                                                            phòng
                                                                                                                                        </c:when>
                                                                                                                                        <c:otherwise>
                                                                                                                                            <a
                                                                                                                                                href="${pageContext.request.contextPath}/details?roomNumber=${detail.roomNumber}">#${detail.roomNumber}</a>
                                                                                                                                        </c:otherwise>
                                                                                                                                    </c:choose>
                                                                                                                                    <c:if
                                                                                                                                        test="${not empty detail.roomTypeName}">
                                                                                                                                        &middot;
                                                                                                                                        <c:out
                                                                                                                                            value="${detail.roomTypeName}" />
                                                                                                                                    </c:if>
                                                                                                                                </p>
                                                                                                                                <p
                                                                                                                                    class="mb-1">
                                                                                                                                    <strong>Nhận
                                                                                                                                        phòng:</strong>
                                                                                                                                    ${fn:substring(detail.checkInDate,
                                                                                                                                    8,
                                                                                                                                    10)}/${fn:substring(detail.checkInDate,
                                                                                                                                    5,
                                                                                                                                    7)}/${fn:substring(detail.checkInDate,
                                                                                                                                    0,
                                                                                                                                    4)}
                                                                                                                                </p>
                                                                                                                                <p
                                                                                                                                    class="mb-1">
                                                                                                                                    <strong>Trả
                                                                                                                                        phòng:</strong>
                                                                                                                                    ${fn:substring(detail.checkOutDate,
                                                                                                                                    8,
                                                                                                                                    10)}/${fn:substring(detail.checkOutDate,
                                                                                                                                    5,
                                                                                                                                    7)}/${fn:substring(detail.checkOutDate,
                                                                                                                                    0,
                                                                                                                                    4)}
                                                                                                                                </p>
                                                                                                                            </div>
                                                                                                                            <div
                                                                                                                                class="col-12 col-md-6">
                                                                                                                                <c:if
                                                                                                                                    test="${empty booking.adults}">
                                                                                                                                    <p
                                                                                                                                        class="mb-1">
                                                                                                                                        <strong>Số
                                                                                                                                            khách:</strong>
                                                                                                                                        ${detail.guestCount}
                                                                                                                                    </p>
                                                                                                                                </c:if>
                                                                                                                                <p
                                                                                                                                    class="mb-1">
                                                                                                                                    <strong>Giá
                                                                                                                                        mỗi
                                                                                                                                        đêm:</strong>
                                                                                                                                    <ui:money
                                                                                                                                        amount="${detail.pricePerNight}" />
                                                                                                                                </p>
                                                                                                                                <c:if
                                                                                                                                    test="${not empty detail.specialRequest}">
                                                                                                                                    <p
                                                                                                                                        class="mb-0">
                                                                                                                                        <strong>Yêu
                                                                                                                                            cầu
                                                                                                                                            về
                                                                                                                                            phòng:</strong>
                                                                                                                                        <c:out
                                                                                                                                            value="${detail.specialRequest}" />
                                                                                                                                    </p>
                                                                                                                                </c:if>
                                                                                                                            </div>
                                                                                                                        </div>
                                                                                                                    </div>
                                                                                                                </div>
                                                                                                            </c:forEach>
                                                                                                        </div>
                                                                                                    </div>
                                                                                                </td>
                                                                                            </tr>
                                                                                        </c:forEach>
                                                                                    </tbody>
                                                                                </table>
                                                                            </div>
                                                                        </c:otherwise>
                                            </c:choose>

                                            <!-- ================================================= -->
                                            <!-- PAGINATION (PRESERVES STATUS FILTER)              -->
                                            <!-- ================================================= -->
                                            <c:if test="${totalPages > 1}">
                                                <c:set var="activeFilter"
                                                    value="${empty statusFilter ? 'all' : statusFilter}" />
                                                <nav aria-label="Phân trang lịch sử đặt phòng"
                                                    class="d-flex justify-content-center w-100 p-0 mt-4 customer-booking-pagination">
                                                    <ul class="pagination flex-wrap justify-content-center mb-0">
                                                        <c:url var="prevPageUrl" value="/history">
                                                            <c:param name="id"
                                                                value="${requestScope.historyCustomerId}" />
                                                            <c:param name="view" value="bookings" />
                                                            <c:if test="${activeFilter != 'all'}">
                                                                <c:param name="status" value="${activeFilter}" />
                                                            </c:if>
                                                            <c:param name="page" value="${currentPage - 1}" />
                                                        </c:url>
                                                        <li class="page-item ${currentPage == 1 ? 'disabled' : ''}">
                                                            <a class="page-link"
                                                                href="<c:out value='${prevPageUrl}'/>">Trước</a>
                                                        </li>

                                                        <c:forEach var="i" begin="1" end="${totalPages}">
                                                            <c:choose>
                                                                <c:when test="${not ownHistory or totalPages <= 7 or i == 1 or i == totalPages or (i >= currentPage - 1 and i <= currentPage + 1)}">
                                                                    <c:url var="pageUrl" value="/history">
                                                                        <c:param name="id"
                                                                            value="${requestScope.historyCustomerId}" />
                                                                        <c:param name="view" value="bookings" />
                                                                        <c:if test="${activeFilter != 'all'}">
                                                                            <c:param name="status" value="${activeFilter}" />
                                                                        </c:if>
                                                                        <c:param name="page" value="${i}" />
                                                                    </c:url>
                                                                    <li class="page-item ${currentPage == i ? 'active' : ''}">
                                                                        <a class="page-link" ${currentPage==i
                                                                            ? 'aria-current="page"' : '' }
                                                                            href="<c:out value='${pageUrl}'/>">${i}</a>
                                                                    </li>
                                                                </c:when>
                                                                <c:when test="${i == currentPage - 2 or i == currentPage + 2}">
                                                                    <li class="page-item align-self-center px-1" aria-hidden="true">…</li>
                                                                </c:when>
                                                            </c:choose>
                                                        </c:forEach>

                                                        <c:url var="nextPageUrl" value="/history">
                                                            <c:param name="id"
                                                                value="${requestScope.historyCustomerId}" />
                                                            <c:param name="view" value="bookings" />
                                                            <c:if test="${activeFilter != 'all'}">
                                                                <c:param name="status" value="${activeFilter}" />
                                                            </c:if>
                                                            <c:param name="page" value="${currentPage + 1}" />
                                                        </c:url>
                                                        <li
                                                            class="page-item ${currentPage == totalPages ? 'disabled' : ''}">
                                                            <a class="page-link"
                                                                href="<c:out value='${nextPageUrl}'/>">Tiếp</a>
                                                        </li>
                                                    </ul>
                                                </nav>
                                            </c:if>

                                        </c:when>

                                        <%--=================================================--%>
                                            <%-- EMPTY STATES (FILTERED VS ZERO BOOKINGS) --%>
                                                <%--=================================================--%>
                                                    <c:otherwise>
                                                        <div class="customer-bookings-empty">
                                                            <div class="customer-bookings-empty__icon"
                                                                aria-hidden="true">
                                                                <svg width="28" height="28" viewBox="0 0 24 24"
                                                                    fill="none">
                                                                    <path
                                                                        d="M4 19V7.5C4 6.12 5.12 5 6.5 5H17.5C18.88 5 20 6.12 20 7.5V19M4 19H2M4 19H20M20 19H22M8 10H16M8 14H12"
                                                                        stroke="currentColor" stroke-width="1.5"
                                                                        stroke-linecap="round" />
                                                                </svg>
                                                            </div>

                                                            <c:choose>
                                                                <c:when test="${totalCustomerBookings > 0}">
                                                                    <h2>Không có đơn đặt phòng nào trong mục này</h2>
                                                                    <p>Thử chuyển sang trạng thái khác hoặc xem toàn bộ
                                                                        lịch sử đặt phòng.</p>
                                                                    <c:url var="resetFilterUrl" value="/history">
                                                                        <c:param name="id"
                                                                            value="${requestScope.historyCustomerId}" />
                                                                        <c:param name="view" value="bookings" />
                                                                    </c:url>
                                                                    <a href="<c:out value='${resetFilterUrl}'/>"
                                                                        class="btn luxe-btn-forest">Xem tất cả đặt
                                                                        phòng</a>
                                                                </c:when>

                                                                <c:when
                                                                    test="${loggedUser.role == 'admin' || loggedUser.role == 'staff'}">
                                                                    <h2>Khách hàng chưa có lịch sử đặt phòng</h2>
                                                                    <p>Chưa ghi nhận đơn đặt phòng nào thuộc tài khoản
                                                                        khách hàng #${requestScope.historyCustomerId}.
                                                                    </p>
                                                                </c:when>

                                                                <c:otherwise>
                                                                    <h2>Bạn chưa có kỳ nghỉ nào tại Luxe Escape</h2>
                                                                    <p>Khám phá các hạng phòng tinh tế của chúng tôi và
                                                                        lên kế hoạch cho kỳ nghỉ tiếp theo.</p>
                                                                    <a href="${pageContext.request.contextPath}/booking"
                                                                        class="btn luxe-btn-forest">Khám phá hạng
                                                                        phòng</a>
                                                                </c:otherwise>
                                                            </c:choose>
                                                        </div>
                                                    </c:otherwise>
                                    </c:choose>

                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </main>

                            <%@include file="/WEB-INF/include/footer.jsp" %>

                    </div>

                    <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>

                    <c:if test="${ownHistory and fn:length(selectedBooking.details) > 1 and not empty cancellationRefundMap}">
                        <dialog class="booking-dialog luxe-cancel-dialog" id="booking-cancel-dialog"
                            aria-labelledby="booking-cancel-title" aria-describedby="booking-cancel-message">
                            <div class="booking-dialog-body">
                                <span class="luxe-eyebrow">Xác nhận hủy đặt phòng</span>
                                <h2 id="booking-cancel-title" class="booking-dialog-title">Hủy toàn bộ đơn đặt phòng?
                                </h2>
                                <p id="booking-cancel-message">Yêu cầu hủy trực tuyến sẽ áp dụng cho toàn bộ <strong
                                        data-dialog-cancel-rooms></strong> phòng trong đơn này.</p>
                                <dl class="booking-dialog-summary">
                                    <dt>Dự kiến hoàn vào ví thành viên</dt>
                                    <dd data-dialog-cancel-refund></dd>
                                </dl>
                            </div>
                            <form class="booking-dialog-actions" method="dialog">
                                <button type="submit" value="keep" autofocus>Giữ đặt phòng</button>
                                <button type="submit" value="continue">Tiếp tục bước xác nhận hủy</button>
                            </form>
                        </dialog>
                        <script src="<c:url value='/assets/js/booking-history.js?v=2'/>" defer></script>
                    </c:if>

                    <c:if test="${not empty confirmedOnlineRequestKey}">
                        <span hidden id="confirmed-room-selection"
                            data-request-key="<c:out value='${confirmedOnlineRequestKey}'/>"
                            data-room-url="<c:url value='/room'/>"></span>
                        <script src="<c:url value='/assets/js/confirmed-room-selection.js'/>" defer></script>
                    </c:if>
                </body>

                </html>