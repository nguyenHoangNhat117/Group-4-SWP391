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
            <c:param name="v" value="staff-calendar-3"/>
        </c:url>
        <link rel="stylesheet" href="${bookingListStyles}">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-stay.css'/>">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/staff-desk.css?v=3'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/reservations.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-desk.css?v=6'/>">
        <script defer src="<c:url value='/assets/js/booking-desk.js'/>"></script>
    </head>

    <body class="management-page luxe-admin-suite luxe-admin-bookings">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp"%>

            <main class="staff-desk reservations"><div class="booking-list-shell" id="booking-desk">
                <fmt:setLocale value="vi_VN" scope="page"/>
                <ui:workspaceBanner section="" title="Quản lý đặt phòng">
                    <a class="btn btn-primary" href="<c:url value='/departure-follow-up'/>">
                        <i class="bi bi-clock-history" aria-hidden="true"></i> Quá hạn chưa bàn giao
                    </a>
                </ui:workspaceBanner>

                <%-- Enter in a search field should retain the current task. --%>
                <button type="submit" form="bd-filter" hidden name="task" value="${deskTask}">Tìm kiếm</button>
                <nav class="bd-cards" aria-label="Công việc hôm nay">
                    <button type="submit" form="bd-filter" name="task" value="${deskTask eq 'arrivals' ? '' : 'arrivals'}" aria-pressed="${deskTask eq 'arrivals'}">
                        <i class="bi bi-calendar-check" aria-hidden="true"></i>Nhận hôm nay<strong><c:out value="${deskCounts.arrivals}" default="—"/></strong>
                    </button>
                    <button type="submit" form="bd-filter" name="task" value="${deskTask eq 'staying' ? '' : 'staying'}" aria-pressed="${deskTask eq 'staying'}">
                        <i class="bi bi-door-open" aria-hidden="true"></i>Đang lưu trú<strong><c:out value="${deskCounts.staying}" default="—"/></strong>
                    </button>
                    <button type="submit" form="bd-filter" name="task" value="${deskTask eq 'departures' ? '' : 'departures'}" aria-pressed="${deskTask eq 'departures'}">
                        <i class="bi bi-box-arrow-right" aria-hidden="true"></i>Trả hôm nay<strong><c:out value="${deskCounts.departures}" default="—"/></strong>
                    </button>
                    <button type="submit" form="bd-filter" name="task" value="${deskTask eq 'overdue' ? '' : 'overdue'}" aria-pressed="${deskTask eq 'overdue'}">
                        <i class="bi bi-clock-history" aria-hidden="true"></i>Quá hạn trả<strong><c:out value="${deskCounts.overdue}" default="—"/></strong>
                    </button>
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
                                  id="bd-filter">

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
                                           placeholder="Mã đơn, tên, SĐT, email, phòng">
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
                                            Đang lưu trú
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

                                <div>
                                    <label for="bd-payment" class="form-label">Thanh toán</label>
                                    <select id="bd-payment" class="form-select" name="payment">
                                        <option value="">Tất cả</option>
                                        <option value="paid" ${deskPayment eq 'paid' ? 'selected' : ''}>Đã thu đủ</option>
                                        <option value="due" ${deskPayment eq 'due' ? 'selected' : ''}>Còn thiếu</option>
                                    </select>
                                </div>
                                <div class="bd-buttons">
                                    <button type="button" id="bd-more" aria-controls="bd-extra" aria-expanded="${not empty roomInput or not empty selectedSource or not empty fromDate or not empty toDate or invalidDates}"><i class="bi bi-sliders"></i> Bộ lọc</button>
                                    <button class="bd-submit" type="submit" name="task" value="${deskTask}">Tìm kiếm</button>
                                    <a href="<c:url value='/booking-management'/>">Đặt lại</a>
                                </div>
                                <div id="bd-extra">
                                <div class="booking-filter-room">
                                    <label for="room-number" class="form-label fw-semibold"><span>Số phòng</span></label>
                                    <input type="text" inputmode="numeric" pattern="[0-9]+" maxlength="10"
                                           id="room-number" name="room-number" class="form-control ${invalidRoom ? 'is-invalid' : ''}"
                                           value="${fn:escapeXml(roomInput)}">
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
                                            <th>Mã đơn</th><th>Khách hàng</th><th>Phòng</th><th>Lưu trú</th>
                                            <th scope="col" class="text-end"><button type="button" class="management-sort" data-sort title="Sắp xếp theo tổng tiền"><span>Tổng tiền</span></button></th>
                                            <th scope="col" class="text-center"><span>Trạng thái</span></th>
                                            <th scope="col" class="text-center"><span>Thao tác</span></th>
                                        </tr>
                                    </thead>

                                    <tbody>
                                        <c:forEach var="booking" items="${bookings}">
                                            <tr>

                                                <td title="Đặt lúc ${booking.bookingDate.format(DateTimeFormatter.ofPattern('dd/MM/uuuu HH:mm'))}">
                                                    <b>#${booking.id}</b><c:if test="${booking.offline}"><small>Tại quầy</small></c:if>
                                                </td>
                                                <td class="bd-customer"><b>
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
                                                    </b>
                                                    <small><c:out value="${empty booking.customer.phone ? booking.customer.email : booking.customer.phone}"/></small>
                                                </td>
                                                <c:set var="roomCount" value="${fn:length(booking.details)}"/>
                                                <c:set var="first" value="${booking.details[0]}"/>
                                                <c:set var="sameDates" value="${true}"/>
                                                <c:set var="sameEnd" value="${true}"/>
                                                <c:forEach var="room" items="${booking.details}">
                                                    <c:if test="${room.checkInDate ne first.checkInDate or room.checkOutDate ne first.checkOutDate}"><c:set var="sameDates" value="${false}"/></c:if>
                                                    <c:if test="${room.checkOutDate ne first.checkOutDate}"><c:set var="sameEnd" value="${false}"/></c:if>
                                                </c:forEach>
                                                <td>
                                                    <c:choose>
                                                        <c:when test="${roomCount eq 0}">—</c:when>
                                                        <c:when test="${roomCount eq 1}">
                                                            <b>${empty first.roomNumber ? 'Chưa xếp phòng' : '#'}${first.roomNumber}</b>
                                                            <small><c:out value="${first.roomTypeName}"/></small>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <button class="bd-rooms" type="button" aria-haspopup="dialog" aria-controls="rooms-${booking.id}">
                                                                <c:set var="shownRooms" value="0"/>
                                                                <c:forEach var="room" items="${booking.details}">
                                                                    <c:if test="${not empty room.roomNumber and shownRooms lt 2}">
                                                                        #${room.roomNumber}
                                                                        <c:set var="shownRooms" value="${shownRooms + 1}"/>
                                                                    </c:if>
                                                                </c:forEach>
                                                                <c:choose>
                                                                    <c:when test="${shownRooms eq 0}">Chưa xếp phòng</c:when>
                                                                    <c:when test="${roomCount gt shownRooms}">+${roomCount - shownRooms}</c:when>
                                                                </c:choose>
                                                                <i class="bi bi-chevron-down" aria-hidden="true"></i>
                                                            </button>
                                                            <small>${roomCount} phòng</small>
                                                            <dialog id="rooms-${booking.id}" aria-label="Phòng của đơn #${booking.id}">
                                                                <div class="bd-modal-title"><h3>Đơn #${booking.id} · ${roomCount} phòng</h3><button type="button" aria-label="Đóng">×</button></div>
                                                                <c:forEach var="room" items="${booking.details}">
                                                                    <div class="bd-room">
                                                                        <div><b>${empty room.roomNumber ? 'Chưa xếp' : '#'}${room.roomNumber}</b><small><c:out value="${room.roomTypeName}"/></small></div>
                                                                        <div>${room.checkInDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))} → ${room.checkOutDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}
                                                                        <small><c:out value="${booking.status eq 'checked_in' ? room.stayLabel : ''}"/></small></div>
                                                                    </div>
                                                                </c:forEach>
                                                            </dialog>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </td>
                                                <td>
                                                    <c:choose>
                                                        <c:when test="${empty first.checkInDate or empty first.checkOutDate}">—</c:when>
                                                        <c:when test="${sameDates}">
                                                            ${first.checkInDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))} → ${first.checkOutDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}
                                                            <small>${first.checkOutDate.toEpochDay() - first.checkInDate.toEpochDay()} đêm</small>
                                                        </c:when>
                                                        <c:otherwise>${sameEnd ? 'Nhiều ngày nhận' : 'Nhiều ngày trả'}</c:otherwise>
                                                    </c:choose>
                                                </td>
                                                <td class="text-end"><b><ui:money amount="${booking.totalPrice}"/></b>
                                                    <c:if test="${booking.status ne 'cancelled' and not booking.noShow and deskPaid[booking.id] ne null}">
                                                        <c:set var="balance" value="${booking.totalPrice - deskPaid[booking.id]}"/>
                                                        <c:choose>
                                                            <c:when test="${balance gt 0}"><small class="bd-due">Thiếu <ui:money amount="${balance}"/></small></c:when>
                                                            <c:when test="${balance lt 0}"><small>Dư <ui:money amount="${-balance}"/></small></c:when>
                                                            <c:otherwise><small>Đã thu đủ</small></c:otherwise>
                                                        </c:choose>
                                                    </c:if>
                                                </td>
                                                <td class="text-center">
                                            <c:choose>
                                                <c:when test="${deskLate[booking.id]}"><span class="badge bd-overdue">Quá hạn trả</span></c:when>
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
                                                        <span>Đang lưu trú</span>
                                                    </span>
                                                </c:when>

                                                <c:when test="${booking.status == 'checked_out'}">
                                                    <span class="badge bg-secondary">
                                                        <span>Đã trả phòng</span>
                                                    </span>
                                                </c:when>

                                                <c:when test="${booking.status == 'completed'}">
                                                    <span class="badge bg-secondary">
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
                                            <a class="row-action inspect" href="${pageContext.request.contextPath}/booking-management?view=detail&amp;id=${booking.id}"
                                               aria-label="Xem đơn #${booking.id}" title="Xem đơn #${booking.id}">
                                                <ui:actionIcon name="eye"/>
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
                            <c:param name="task" value="${deskTask}"/><c:param name="payment" value="${deskPayment}"/>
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
                            <c:param name="task" value="${deskTask}"/><c:param name="payment" value="${deskPayment}"/>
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
                                        <c:param name="task" value="${deskTask}"/><c:param name="payment" value="${deskPayment}"/>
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
