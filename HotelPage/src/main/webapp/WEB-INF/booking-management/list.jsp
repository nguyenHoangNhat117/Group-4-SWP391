<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<%@page import="java.time.format.DateTimeFormatter"%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport"
              content="width=device-width, initial-scale=1">

        <title>Quản lý đặt phòng</title>

        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/general.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-admin-suite.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-ui.css">
        <%@ include file="/WEB-INF/include/date-picker.jsp" %>
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <c:url var="bookingListStyles" value="/assets/css/booking-management.css">
            <c:param name="v" value="staff-calendar-2"/>
        </c:url>
        <link rel="stylesheet" href="${bookingListStyles}">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/staff-desk.css?v=1'/>">
<link rel="stylesheet" href="<c:url value='/assets/css/reservations.css?v=1'/>">
    </head>

    <body class="management-page luxe-admin-suite luxe-admin-bookings">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp"%>

            <main class="staff-desk reservations"><div class="booking-list-shell">
                <c:set var="shortDate" value="${DateTimeFormatter.ofPattern('dd/MM/uuuu')}"/>
                <header class="desk-heading">
                    <div>
                        <p>Lễ tân · Lưu trú</p>
                        <h1>Quản lý đặt phòng</h1>
                    </div>
                    <a class="btn btn-primary" href="<c:url value='/departure-follow-up'/>">
                        <i class="bi bi-clock-history" aria-hidden="true"></i> Quá hạn chưa bàn giao
                    </a>
                </header>
                <c:set var="deskToday" value="<%= util.ReportPeriod.today().toString() %>"/>
                <nav class="desk-shortcuts" aria-label="Tra cứu nhanh đơn đặt phòng">
                    <a aria-current="${empty selectedStatus and empty param['from-date'] and empty param['to-date'] ? 'page' : 'false'}" href="<c:url value='/booking-management'/>"><i class="bi bi-list-ul" aria-hidden="true"></i>Tất cả đơn</a>
                    <a aria-current="${param['from-date'] eq deskToday and param['to-date'] eq deskToday ? 'page' : 'false'}" href="<c:url value='/booking-management?from-date=${deskToday}&amp;to-date=${deskToday}'/>"><i class="bi bi-calendar4-week" aria-hidden="true"></i>Lưu trú hôm nay</a>
                    <a aria-current="${selectedStatus eq 'pending' ? 'page' : 'false'}" href="<c:url value='/booking-management?status=pending'/>"><i class="bi bi-hourglass-split" aria-hidden="true"></i>Chờ xử lý</a>
                    <a aria-current="${selectedStatus eq 'checked_in' ? 'page' : 'false'}" href="<c:url value='/booking-management?status=checked_in'/>"><i class="bi bi-key" aria-hidden="true"></i>Đã nhận phòng</a>
                </nav>

                    <c:if test="${param.message == 'invalid-data'}">
                        <div class="alert alert-danger">
                            <span>Thông tin đặt phòng không hợp lệ.</span>
                        </div>
                    </c:if>

                    <c:if test="${param.message == 'booking-not-found'}">
                        <div class="alert alert-danger">
                            <span>Không tìm thấy đặt phòng.</span>
                        </div>
                    </c:if>

                    <c:if test="${invalidDates || invalidRoom}">
                        <div class="alert alert-warning" role="alert">
                            <c:if test="${invalidDates}"><p class="mb-0"><span>Chọn ngày lưu trú hợp lệ. Ngày kết thúc phải trùng hoặc sau ngày bắt đầu.</span></p></c:if>
                            <c:if test="${invalidRoom}"><p class="mb-0"><span>Nhập số phòng là số nguyên dương hợp lệ.</span></p></c:if>
                        </div>
                    </c:if>

                    <div class="card booking-filter-card mb-4">
                        <div class="card-body">
                            <form action="${pageContext.request.contextPath}/booking-management"
                                  method="get"
                                  class="booking-filter-grid">

                                <input type="hidden" name="view" value="list">

                                <div class="booking-filter-keyword">
                                    <label for="keyword"
                                           class="form-label fw-semibold">
                                        <span>Tìm kiếm</span>
                                    </label>

                                    <input type="text"
                                           id="keyword"
                                           name="keyword"
                                           class="form-control"
                                           value="${fn:escapeXml(keyword)}"
                                           placeholder="Mã đơn, tên, email">
                                </div>

                                <div class="booking-filter-room">
                                    <label for="room-number" class="form-label fw-semibold"><span>Số phòng</span></label>
                                    <input type="text" inputmode="numeric" pattern="[0-9]+" maxlength="10"
                                           id="room-number" name="room-number" class="form-control ${invalidRoom ? 'is-invalid' : ''}"
                                           value="${fn:escapeXml(roomInput)}">
                                </div>

                                <div class="booking-filter-field">
                                    <label for="status"
                                           class="form-label fw-semibold">
                                        <span>Trạng thái</span>
                                    </label>

                                    <select id="status"
                                            name="status"
                                            class="form-select">
                                        <option value="">Tất cả</option>

                                        <option value="pending"
                                                ${selectedStatus == 'pending' ? 'selected' : ''}>
                                            Chờ xử lý
                                        </option>

                                        <option value="confirmed"
                                                ${selectedStatus == 'confirmed' ? 'selected' : ''}>
                                            Đã xác nhận
                                        </option>

                                        <option value="checked_in"
                                                ${selectedStatus == 'checked_in' ? 'selected' : ''}>
                                            Đã nhận phòng
                                        </option>

                                        <option value="checked_out"
                                                ${selectedStatus == 'checked_out' ? 'selected' : ''}>
                                            Đã trả phòng
                                        </option>

                                        <option value="completed"
                                                ${selectedStatus == 'completed' ? 'selected' : ''}>
                                            Hoàn tất
                                        </option>

                                        <option value="cancelled"
                                                ${selectedStatus == 'cancelled' ? 'selected' : ''}>
                                            Đã hủy
                                        </option>
                                    </select>
                                </div>

                                <div class="booking-filter-field">
                                    <input type="hidden" name="sort" value="${param.sort == 'asc' ? 'asc' : param.sort == 'desc' ? 'desc' : ''}"><label for="source" class="form-label fw-semibold"><span>Nguồn đặt phòng</span></label>
                                    <select id="source" name="source" class="form-select">
                                        <option value="">Tất cả</option>
                                        <option value="online" ${selectedSource eq 'online' ? 'selected' : ''}>Trực tuyến</option>
                                        <option value="offline" ${selectedSource eq 'offline' ? 'selected' : ''}>Tại quầy (cũ)</option>
                                    </select>
                                </div>

                                <div class="booking-filter-field">
                                    <label for="from-date"
                                           class="form-label fw-semibold">
                                        <span>Từ ngày</span>
                                    </label>

                                    <div class="search-calendar-field">
                                        <i class="bi bi-calendar3" aria-hidden="true"></i>
                                        <input type="date"
                                               id="from-date"
                                               name="from-date" data-booking-calendar
                                               class="form-control"
                                               value="${fromDate}">
                                    </div>
                                </div>

                                <div class="booking-filter-field">
                                    <label for="to-date"
                                           class="form-label fw-semibold">
                                        <span>Đến ngày</span>
                                    </label>

                                    <div class="search-calendar-field">
                                        <i class="bi bi-calendar3" aria-hidden="true"></i>
                                        <input type="date"
                                               id="to-date"
                                               name="to-date" data-booking-calendar
                                               class="form-control"
                                               value="${toDate}">
                                    </div>
                                </div>

                                <div class="booking-filter-actions">
                                    <button type="submit" class="btn btn-primary">
                                        <span>Tìm kiếm</span>
                                    </button>
                                    <c:if test="${not empty keyword || not empty selectedStatus || not empty selectedSource || not empty roomInput
                                                  || not empty fromDate || not empty toDate || invalidDates}">
                                        <a href="<c:url value='/booking-management'/>" class="btn btn-outline-secondary">
                                            <span>Xóa bộ lọc</span>
                                        </a>
                                    </c:if>
                                </div>
                            </form>
                        </div>
                    </div>

                    <c:choose>
                        <c:when test="${not empty bookings}">
                            <div class="desk-results-title"><h2>Danh sách đặt phòng</h2><span>${totalBookings} đơn</span></div>
                            <div class="table-responsive booking-results" tabindex="0" role="region" aria-label="Kết quả đặt phòng">
                                <table class="table table-hover align-middle mb-0">
                                    <thead>
                                        <tr>
                                            <th><span>Mã đơn</span></th>
                                            <th scope="col"><span>Nguồn</span></th>
                                            <th><span>Khách hàng</span></th>
                                            <th><span>Ngày đặt</span></th>
                                            <th><span>Phòng / Lưu trú</span></th>
                                            <th><button type="button" class="management-sort" data-sort><span>Tổng tiền</span></button></th>
                                            <th><span>Trạng thái</span></th>
                                            <th class="text-center"><span>Thao tác</span></th>
                                        </tr>
                                    </thead>

                                    <tbody>
                                        <c:forEach var="booking" items="${bookings}">
                                            <tr>
                                                <td class="fw-semibold">#${booking.id}</td>
                                                <td><span class="badge rounded-pill ${booking.offline ? 'text-bg-secondary' : 'text-bg-primary'}">${booking.offline ? 'Tại quầy' : 'Trực tuyến'}</span></td>

                                                <td>
                                                    <c:choose>
                                                        <c:when test="${not empty booking.customer.firstName
                                                                        or not empty booking.customer.lastName}">
                                                            <c:out value="${booking.customer.lastName}"/>
                                                            <c:out value="${booking.customer.firstName}"/>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <span>Khách hàng #</span>${booking.customer.customerID}
                                                        </c:otherwise>
                                                    </c:choose>

                                                    <br>

                                                    <small class="text-muted">
                                                        <c:out value="${booking.customer.email}"/>
                                                    </small>
                                                </td>

                                                <td>
                                                    <time datetime="<c:out value='${booking.bookingDate}'/>"><c:out value="${empty booking.bookingDate ? '—' : booking.bookingDate.format(DateTimeFormatter.ofPattern('dd/MM/uuuu HH:mm'))}"/></time>
                                                </td>

                                                <td>
                                                    <c:choose>
                                                        <c:when test="${not empty booking.details}">
                                                            <c:forEach var="detail"
                                                                       items="${booking.details}">
                                                                <div class="booking-stay-row">
                                                                    <strong>
                                                                        <c:choose>
                                                                            <c:when test="${empty detail.roomNumber}">Chưa xếp phòng</c:when>
                                                                            <c:otherwise><span>Phòng #</span>${detail.roomNumber}</c:otherwise>
                                                                        </c:choose>
                                                                        <c:if test="${not empty detail.roomTypeName}"> · <c:out value="${detail.roomTypeName}"/></c:if>
                                                                    </strong>
                                                                    <br>
                                                                    <small class="text-muted">
                                                                        ${detail.checkInDate.format(shortDate)}
                                                                        →
                                                                        ${detail.checkOutDate.format(shortDate)}
                                                                    </small>
                                                                    <br>
                                                                    <small>
                                                                        ${detail.guestCount} khách <c:if test="${booking.status eq 'checked_in'}">· <c:out value="${detail.stayLabel}"/></c:if>
                                                                    </small>
                                                                </div>
                                                            </c:forEach>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <span class="text-muted">
                                                                <span>Chưa có chi tiết</span>
                                                            </span>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </td>

                                                <td class="text-nowrap">
                                        <fmt:formatNumber
                                            value="${booking.totalPrice}"
                                            maxFractionDigits="0"/>
                                        VND
                                        </td>

                                        <td>
                                            <c:choose>
                                                <c:when test="${booking.status == 'pending'}">
                                                    <span class="badge bg-warning text-dark">
                                                        <span>Chờ xử lý</span>
                                                    </span>
                                                </c:when>

                                                <c:when test="${booking.status == 'confirmed'}">
                                                    <span class="badge bg-primary">
                                                        <span>Đã xác nhận</span>
                                                    </span>
                                                </c:when>

                                                <c:when test="${booking.status == 'checked_in'}">
                                                    <span class="badge bg-info text-dark">
                                                        <span>Đã nhận phòng</span>
                                                    </span>
                                                </c:when>

                                                <c:when test="${booking.status == 'checked_out'}">
                                                    <span class="badge bg-secondary">
                                                        <span>Đã trả phòng</span>
                                                    </span>
                                                </c:when>

                                                <c:when test="${booking.status == 'completed'}">
                                                    <span class="badge bg-success">
                                                        <span>Hoàn tất</span>
                                                    </span>
                                                </c:when>

                                                <c:when test="${booking.status == 'cancelled'}">
                                                    <span class="badge bg-danger">
                                                        <span>${booking.noShow ? 'Khách không đến' : 'Đã hủy'}</span>
                                                    </span>
                                                </c:when>

                                                <c:otherwise>
                                                    <span class="badge bg-dark">
                                                        <ui:displayLabel value="${booking.status}"/>
                                                    </span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>

                                        <td class="text-center">
                                            <a href="${pageContext.request.contextPath}/booking-management?view=detail&amp;id=${booking.id}"
                                               class="btn btn-outline-primary btn-sm">
                                                <span>Chi tiết</span>
                                            </a>
                                        </td>
                                        </tr>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:when>

                        <c:otherwise>
                            <c:if test="${!invalidDates && !invalidRoom}">
                                <div class="booking-empty text-center" role="status">
                                    <span>Không tìm thấy đặt phòng.</span>
                                </div>
                            </c:if>
                        </c:otherwise>
                    </c:choose>

                    <c:if test="${totalPages > 1}">
                        <c:url var="previousPageUrl" value="/booking-management">
                            <c:param name="view" value="list"/>
                            <c:param name="page" value="${currentPage - 1}"/>
                            <c:param name="keyword" value="${keyword}"/>
                            <c:param name="room-number" value="${roomInput}"/>
                            <c:param name="source" value="${selectedSource}"/><c:param name="sort" value="${param.sort == 'asc' ? 'asc' : param.sort == 'desc' ? 'desc' : ''}"/>
                            <c:param name="status" value="${selectedStatus}"/>
                            <c:param name="from-date" value="${fromDate}"/>
                            <c:param name="to-date" value="${toDate}"/>
                        </c:url>

                        <c:url var="nextPageUrl" value="/booking-management">
                            <c:param name="view" value="list"/>
                            <c:param name="page" value="${currentPage + 1}"/>
                            <c:param name="keyword" value="${keyword}"/>
                            <c:param name="room-number" value="${roomInput}"/>
                            <c:param name="source" value="${selectedSource}"/><c:param name="sort" value="${param.sort == 'asc' ? 'asc' : param.sort == 'desc' ? 'desc' : ''}"/>
                            <c:param name="status" value="${selectedStatus}"/>
                            <c:param name="from-date" value="${fromDate}"/>
                            <c:param name="to-date" value="${toDate}"/>
                        </c:url>

                        <nav class="booking-pagination mt-4" aria-label="Trang đặt phòng">
                            <ul class="pagination justify-content-center flex-wrap">
                                <li class="page-item ${currentPage == 1 ? 'disabled' : ''}">
                                    <a class="page-link"
                                       href="${fn:escapeXml(previousPageUrl)}">
                                        <span>Trước</span>
                                    </a>
                                </li>

                                <c:forEach var="i" begin="1" end="${totalPages}">
                                    <c:url var="pageUrl" value="/booking-management">
                                        <c:param name="view" value="list"/>
                                        <c:param name="page" value="${i}"/>
                                        <c:param name="keyword" value="${keyword}"/>
                                        <c:param name="room-number" value="${roomInput}"/>
                                        <c:param name="source" value="${selectedSource}"/><c:param name="sort" value="${param.sort == 'asc' ? 'asc' : param.sort == 'desc' ? 'desc' : ''}"/>
                                        <c:param name="status" value="${selectedStatus}"/>
                                        <c:param name="from-date" value="${fromDate}"/>
                                        <c:param name="to-date" value="${toDate}"/>
                                    </c:url>

                                    <li class="page-item ${currentPage == i ? 'active' : ''}">
                                        <a class="page-link"
                                           href="${fn:escapeXml(pageUrl)}">
                                            ${i}
                                        </a>
                                    </li>
                                </c:forEach>

                                <li class="page-item ${currentPage == totalPages ? 'disabled' : ''}">
                                    <a class="page-link"
                                       href="${fn:escapeXml(nextPageUrl)}">
                                        <span>Tiếp</span>
                                    </a>
                                </li>
                            </ul>
                        </nav>
                    </c:if>
                </div>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp"%>
        </div>

        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
    <script src="${pageContext.request.contextPath}/assets/js/management.js"></script>
</body>
</html>
