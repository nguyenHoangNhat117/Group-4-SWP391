<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@page import="java.time.format.DateTimeFormatter"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport"
              content="width=device-width, initial-scale=1">

        <title>Chi tiết đặt phòng</title>
        <link rel="stylesheet" href="<c:url value='/assets/css/counter-static-qr.css?v=5'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/extension-calendar.css?v=7'/>">
        <script defer src="<c:url value='/assets/js/extension-calendar.js?v=workflow-1'/>"></script>

        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/general.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-ui.css">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-management.css?v=counter-ui-3'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/online-arrivals.css?v=4'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/late-checkout.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-cancellation.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/departure-completion.css?v=1'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-admin-suite.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/management.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/staff-desk.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/reservations.css?v=2'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/equipment-workflow.css?v=5'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-supplies.css?v=6'/>">
        <script defer src="<c:url value='/assets/js/room-supplies.js?v=workflow-1'/>"></script>
        <script defer src="<c:url value='/assets/js/equipment-workflow.js?v=workflow-1'/>"></script>
    <link rel="stylesheet" href="<c:url value='/assets/css/guest-stay.css?v=10'/>">
    <script defer src="<c:url value='/assets/js/guest-limits.js?v=workflow-1'/>"></script>
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-tabs.css?v=3'/>">
        <script defer src="<c:url value='/assets/js/booking-tabs.js?v=continuous-1'/>"></script>
    <link rel="stylesheet" href="<c:url value='/assets/css/booking-immediate.css?v=1'/>">
</head>

    <body class="booking-immediate disable-animation management-page luxe-admin-suite luxe-admin-bookings">
        <div class="body-wrapper booking-detail-page">
            <%@include file="/WEB-INF/include/header.jsp"%>

            <main class="staff-desk reservations">
                <div class="booking-detail-shell booking-list-shell" id="booking-folio">
                    <c:set var="dateFormat" value="${DateTimeFormatter.ofPattern('dd/MM/uuuu')}"/>
                    <c:set var="dateTimeFormat" value="${DateTimeFormatter.ofPattern('dd/MM/uuuu HH:mm')}"/>
                    <c:set var="bookingTone" value="${booking.status == 'completed' ? 'success'
                                                      : booking.status == 'cancelled' ? 'danger'
                                                      : booking.status == 'pending' ? 'warning'
                                                      : booking.status == 'confirmed' or booking.status == 'checked_in' ? 'info' : 'neutral'}"/>
                    <c:set var="bookingStatusLabel" value="${booking.status == 'pending' ? 'Chờ xử lý'
                                                           : booking.status == 'confirmed' ? 'Đã xác nhận'
                                                           : booking.status == 'checked_in' ? 'Đã nhận phòng'
                                                           : booking.status == 'checked_out' ? 'Đã trả phòng'
                                                           : booking.status == 'completed' ? 'Hoàn tất'
                                                           : booking.noShow ? 'Khách không đến'
                                                           : booking.status == 'cancelled' ? 'Đã hủy' : ''}"/>

                    <div class="booking-detail-heading">
                        <div>
                            <h1><span>Đặt phòng #</span>${booking.id}</h1>
                            <p>
                                <span>Ngày tạo:</span>
                                <c:choose>
                                    <c:when test="${not empty booking.bookingDate}">
                                        <time datetime="${booking.bookingDate}">${booking.bookingDate.format(dateTimeFormat)}</time>
                                        </c:when>
                                        <c:otherwise>—</c:otherwise>
                                </c:choose>
                            </p>
                        </div>
                        <a href="${pageContext.request.contextPath}/booking-management" class="btn btn-outline-secondary">
                            <span aria-hidden="true">&larr;</span>
                            <span>Danh sách</span>
                        </a>
                        <c:set var="awaitingReconciliation" value="${not empty cancellationResult and cancellationResult.paid gt cancellationResult.cancellationRetained + cancellationResult.refunded}"/>
                        <div class="booking-status-grid">
                            <div class="booking-status-panel">
                                <span class="folio-caption">Khách đặt</span>
                                <strong><c:choose><c:when test="${not empty booking.contact}"><c:out value="${booking.contact.name}"/></c:when>
                                <c:otherwise><c:out value="${booking.customer.firstName}"/> <c:out value="${booking.customer.lastName}"/></c:otherwise></c:choose></strong>
                            </div>
                            <div class="booking-status-panel">
                                <span class="folio-caption">Đặt phòng</span>
                                <span class="booking-pill booking-pill--${bookingTone}" id="current-booking-status">
                                    <c:choose>
                                        <c:when test="${not empty bookingStatusLabel}"><span><c:out value="${bookingStatusLabel}"/></span></c:when>
                                        <c:otherwise><ui:displayLabel value="${booking.status}"/></c:otherwise>
                                    </c:choose>
                                </span>
                            </div>
                            <div class="booking-status-panel">
                                <span class="folio-caption">Thanh toán</span>
                                <span class="booking-pill booking-pill--${awaitingReconciliation ? 'warning' : not empty cancellationResult or paid ? 'success' : 'warning'}">
                                    <span><c:out value="${awaitingReconciliation ? 'Chờ đối soát' : not empty cancellationResult ? 'Đã quyết toán hủy' : paid ? 'Đã thanh toán đủ' : 'Chưa thanh toán đủ'}"/></span>
                                </span>
                            </div>
                        </div>
                    </div>

                    <%-- UC09: người tạo và điểm vào thu tiền tại quầy --%>
                    <c:if test="${not empty offlineCreator}">
                        <div class="alert alert-info d-flex flex-wrap justify-content-between align-items-center gap-3">
                            <span>
                                <span>Offline booking · Người tạo:</span>
                                <strong>
                                    <c:out value="${offlineCreator}"/>
                                </strong>
                            </span>

                            <c:if test="${sessionScope.loggedUser.role eq 'staff' and booking.status ne 'confirmed' and booking.status ne 'checked_in'}">
                                <a class="btn btn-primary"
                                   href="${pageContext.request.contextPath}/counter-payment?bookingId=${booking.id}">
                                    <span>Thu tiền tại quầy / xem số dư</span>
                                </a>
                            </c:if>
                        </div>
                    </c:if>

                    <c:if test="${param.message == 'status-updated'}">
                        <div class="booking-success" role="status">
                            <span class="booking-success-icon" aria-hidden="true">✓</span>
                            <strong><span>Đã cập nhật trạng thái đặt phòng.</span></strong>
                        </div>
                    </c:if>
                    <c:if test="${param.message eq 'online-cancelled'}">
                        <div class="alert alert-success" role="status">Đã hủy đặt phòng.</div>
                    </c:if>
                    <c:if test="${param.message eq 'cancellation-review'}">
                        <div class="alert alert-warning" role="alert">Chưa thể hủy. Kiểm tra lại trạng thái đơn, giao dịch chờ và số tiền trước khi xác nhận.</div>
                    </c:if>

                    <c:if test="${param.message == 'invalid-transition'}">
                        <div class="alert alert-danger" role="alert">
                            <span>Không thể chuyển sang trạng thái đặt phòng này.</span>
                        </div>
                    </c:if>

                    <c:if test="${param.message == 'payment-required'}">
                        <div class="alert alert-warning" role="alert">
                            <span>Cần thanh toán trước khi xác nhận đặt phòng. Với đặt phòng tại quầy, hãy dùng màn thu tiền tại quầy.</span>
                        </div>
                    </c:if>
                    <c:forEach var="reason" items="wrong-date,room-not-ready,room-occupied,room-conflict,invalid-booking,failed">
                        <c:if test="${param.message == 'online-check-in-'.concat(reason)}">
                            <c:set var="checkInErrors" value="${{
                                'wrong-date': 'Chỉ nhận phòng vào đúng ngày đã đặt. Hãy kiểm tra lại ngày lưu trú trước khi tiếp tục.',
                                'room-not-ready': 'Có phòng chưa sẵn sàng, đang chờ dọn hoặc không đủ sức chứa cho số khách đã đặt.',
                                'room-occupied': 'Có phòng vẫn còn khách chưa trả phòng.',
                                'room-conflict': 'Có phòng đã được đơn khác đặt trong khoảng ngày lưu trú này.',
                                'invalid-booking': 'Đơn này hiện không đủ điều kiện thực hiện thao tác. Hãy tải lại chi tiết đơn.',
                                'failed': 'Chưa cập nhật được kỳ lưu trú. Vui lòng thử lại.'
                            }}"/>
                            <div class="alert alert-warning" role="alert"><span><c:out value="${checkInErrors[reason]}" default="${reason}"/></span></div>
                        </c:if>
                    </c:forEach>

                    <div id="folio-totals"></div>
                    <nav class="folio-tabs" aria-label="Chi tiết đặt phòng" hidden>
                        <button type="button" data-view="overview">Tổng quan</button>
                        <button type="button" data-view="guests">Khách lưu trú</button>
                        <button type="button" data-view="extension">Gia hạn &amp; trả muộn</button>
                        <button type="button" data-view="payment">Thanh toán</button>
                        <button type="button" data-view="departure">Trả phòng</button>
                    </nav>
                    <div id="folio-notices"></div>
                    <c:if test="${sessionScope.loggedUser.role eq 'staff'}">
                        <c:url var="counterBookingUrl" value="/counter-payment">
                            <c:param name="bookingId" value="${booking.id}"/>
                        </c:url>
                        <c:choose>
                            <c:when test="${(booking.status eq 'confirmed' or not empty operations.checkIn) and empty activeQr}">
                                <a class="btn btn-primary mb-3" href="<c:out value='${counterBookingUrl}'/>#checkin-heading">Xếp phòng và nhận phòng</a>
                            </c:when>
                            <c:when test="${booking.status eq 'checked_in' and (not empty offlineCreator
                                            or not booking.onlineDepositPolicy or counterUnavailable or not empty activeQr)}">
                                <c:set var="guestUpdateAnchor" value="${not empty offlineCreator ? 'booked-rooms-heading' : 'online-arrivals'}"/>
                                <a class="btn btn-outline-primary mb-3" data-pane="guests" href="<c:out value='${counterBookingUrl}'/>#${guestUpdateAnchor}">Cập nhật số khách thực tế</a>
                            </c:when>
                        </c:choose>
                    </c:if>
                    <c:if test="${empty offlineCreator and booking.onlineDepositPolicy and booking.status ne 'cancelled'}">
                        <c:if test="${not empty operations.folioReason}"><p class="alert alert-warning">Tài chính còn mở · <c:out value="${operations.folioReason}"/></p></c:if>
                        <%@include file="online-actions.jspf"%>
                    </c:if>
                    <%@include file="online-cancellation.jspf"%>
                    <c:if test="${not empty nextStatuses}">
                        <div class="card mb-4" data-pane="overview">
                            <div class="card-header">
                                <strong><span>Cập nhật trạng thái đặt phòng</span></strong>
                            </div>

                            <div class="card-body">
                                <form id="booking-status-form" action="${pageContext.request.contextPath}/booking-management"
                                      method="post"
                                      class="row g-3 align-items-end">

                                    <input type="hidden"
                                           name="csrfToken"
                                           value="${sessionScope.csrfToken}">

                                    <input type="hidden"
                                           name="action"
                                           value="update-status">

                                    <input type="hidden"
                                           name="booking-id"
                                           value="${booking.id}">

                                    <div class="col-md-8">
                                        <label for="status"
                                               class="form-label fw-semibold">
                                            <span>Trạng thái mới</span>
                                        </label>

                                        <select id="status"
                                                name="status"
                                                class="form-select"
                                                required>

                                            <option value="" selected disabled>
                                                Chọn trạng thái mới
                                            </option>

                                            <c:forEach var="status"
                                                       items="${nextStatuses}">
                                                <option value="${status}">
                                                    <c:choose>
                                                        <c:when test="${status == 'confirmed'}">
                                                            Đã xác nhận
                                                        </c:when>
                                                        <c:when test="${status == 'cancelled'}">
                                                            Đã hủy
                                                        </c:when>
                                                        <c:when test="${status == 'checked_in'}">
                                                            Đã nhận phòng
                                                        </c:when>
                                                        <c:when test="${status == 'checked_out'}">
                                                            Đã trả phòng
                                                        </c:when>
                                                        <c:when test="${status == 'completed'}">
                                                            Hoàn tất
                                                        </c:when>
                                                        <c:otherwise>
                                                            <c:out value="${status}"/>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </option>
                                            </c:forEach>
                                        </select>
                                    </div>

                                    <div class="col-md-4">
                                        <button type="submit"
                                                class="btn btn-primary w-100">
                                            <span>Cập nhật trạng thái</span>
                                        </button>
                                    </div>
                                </form>

                                <dialog class="booking-status-dialog" id="booking-status-dialog"
                                        aria-labelledby="booking-dialog-title" aria-describedby="booking-dialog-description">
                                    <div class="booking-dialog-content">
                                        <h2 id="booking-dialog-title"><span>Xác nhận đổi trạng thái</span></h2>
                                        <p id="booking-dialog-description"><span>Áp dụng thay đổi này cho đặt phòng?</span></p>
                                        <div class="booking-dialog-transition">
                                            <span id="booking-dialog-current"></span>
                                            <span aria-hidden="true">&rarr;</span>
                                            <strong id="booking-dialog-next"></strong>
                                        </div>
                                        <div class="booking-dialog-actions">
                                            <button type="button" class="btn btn-outline-secondary" id="booking-dialog-back" autofocus>
                                                <span>Quay lại</span>
                                            </button>
                                            <button type="button" class="btn btn-primary" id="booking-dialog-submit">
                                                <span>Xác nhận cập nhật</span>
                                            </button>
                                        </div>
                                    </div>
                                </dialog>
                            </div>
                        </div>
                    </c:if>

                    <section class="card booking-data-card mb-4" data-pane="overview" aria-labelledby="stay-heading">
                        <h2 class="card-header" id="stay-heading"><span>Thông tin lưu trú</span></h2>
                        <c:choose>
                            <c:when test="${not empty booking.details}">
                                <div class="table-responsive booking-table-scroll" role="region" aria-labelledby="stay-heading" tabindex="0">
                                    <table class="table booking-detail-table">
                                        <thead>
                                            <tr>
                                                <th scope="col">
                                                    <span>Phòng</span> /
                                                    <span>Hạng phòng</span>
                                                </th>
                                                <th scope="col"><span>Nhận phòng</span></th>
                                                <th scope="col"><span>Trả phòng</span></th>
                                                <th scope="col" class="text-center"><span>Số khách</span></th>
                                                <th scope="col" class="text-end"><span>Giá mỗi đêm</span></th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            <c:forEach var="detail" items="${booking.details}">
                                                <tr>
                                                    <th scope="row" class="booking-room">
                                                        <c:if test="${booking.status eq 'checked_in'}"><small class="d-block"><c:out value="${detail.stayLabel}"/></small></c:if>
                                                        <span class="booking-table-id">
                                                            <c:choose>
                                                                <c:when test="${empty detail.roomNumber}">Chưa xếp phòng</c:when>
                                                                <c:otherwise><span>Phòng #</span>${detail.roomNumber}</c:otherwise>
                                                            </c:choose>
                                                        </span>
                                                        <c:if test="${not empty detail.roomTypeName}">
                                                            <span class="booking-room-type"><c:out value="${detail.roomTypeName}"/></span>
                                                        </c:if>
                                                        <c:forEach var="rental" items="${detail.equipmentRentals}">
                                                            <span class="booking-room-type">${rental.quantity} &times; <c:out value="${rental.name}"/></span>
                                                        </c:forEach>
                                                    </th>
                                                    <td class="booking-stay-date">
                                                        <time datetime="${detail.checkInDate}">${detail.checkInDate.format(dateFormat)}</time>
                                                    </td>
                                                    <td class="booking-stay-date">
                                                        <time datetime="${detail.checkOutDate}">${detail.checkOutDate.format(dateFormat)}</time>
                                                    </td>
                                                    <td class="text-center">
                                                        <c:set var="arrival" value="${operations.onlineArrivalRooms[detail.id]}"/>
                                                        <c:if test="${not empty arrival}"><span class="small">Đã đặt: </span></c:if>
                                                        <c:choose>
                                                            <c:when test="${not empty detail.bookedAdults}">
                                                                ${detail.bookedAdults} <span>người lớn</span>
                                                                · ${detail.bookedChildren} <span>trẻ em</span>
                                                                <c:if test="${not empty detail.bookedInfants}">
                                                                    · ${detail.bookedInfants} <span>bé dưới 2 tuổi</span>
                                                                </c:if>
                                                            </c:when>
                                                            <c:when test="${not booking.offline}"><span>Chưa có phân bổ theo phòng</span></c:when>
                                                            <c:otherwise>${detail.guestCount}</c:otherwise>
                                                        </c:choose>
                                                        <c:if test="${not empty arrival}">
                                                            <div class="small mt-1">
                                                                Đã đến: <strong><c:out value="${arrival.arrived}" default="Chưa có số liệu theo phòng"/></strong>
                                                            </div>
                                                        </c:if>
                                                    </td>
                                                    <td class="text-end">
                                                        <span class="booking-money">
                                                            <fmt:formatNumber value="${detail.pricePerNight}" maxFractionDigits="0"/>
                                                            <small>VND</small>
                                                        </span>
                                                    </td>
                                                </tr>
                                            </c:forEach>
                                        </tbody>
                                    </table>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <p class="booking-table-empty"><span>Không tìm thấy chi tiết đặt phòng.</span></p>
                            </c:otherwise>
                        </c:choose>
                    </section>

                    <%@ include file="stay-extension.jspf" %>

                    <section class="card booking-data-card mb-4" data-pane="payment" aria-labelledby="payment-heading">
                        <h2 class="card-header" id="payment-heading"><span>Chi tiết thanh toán</span></h2>
                        <c:choose>
                            <c:when test="${not empty payments}">
                                <div class="table-responsive booking-table-scroll" role="region" aria-labelledby="payment-heading" tabindex="0">
                                    <table class="table booking-detail-table">
                                        <thead>
                                            <tr>
                                                <th scope="col"><span>Mã</span></th>
                                                <th scope="col"><span>Ngày</span></th>
                                                <th scope="col" class="text-end"><span>Số tiền</span></th>
                                                <th scope="col"><span>Phương thức</span></th>
                                                <th scope="col"><span>Trạng thái</span></th>
                                                <th scope="col"><span>Giao dịch</span></th>
                                                <th scope="col"><span>Giảm giá</span></th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            <c:forEach var="payment" items="${payments}">
                                                <c:set var="paymentTone" value="${payment.paymentStatus == 'paid' ? 'success'
                                                                                  : payment.paymentStatus == 'pending' ? 'warning'
                                                                                  : payment.paymentStatus == 'failed' ? 'danger' : 'neutral'}"/>
                                                <tr>
                                                    <th scope="row" class="booking-table-id">#${payment.id}</th>
                                                    <td>
                                                        <c:choose>
                                                            <c:when test="${not empty payment.paymentDate}">
                                                                <time datetime="${payment.paymentDate}">${payment.paymentDate.format(dateTimeFormat)}</time>
                                                                </c:when>
                                                                <c:otherwise>—</c:otherwise>
                                                        </c:choose>
                                                    </td>
                                                    <td class="text-end">
                                                        <span class="booking-money">
                                                            <fmt:formatNumber value="${payment.amount}" maxFractionDigits="0"/>
                                                            <small>VND</small>
                                                        </span>
                                                    </td>
                                                    <td>
                                                        <c:choose>
                                                            <c:when test="${payment.paymentMethod == 'bank_transfer'}">
                                                                <span>Chuyển khoản</span>
                                                            </c:when>
                                                            <c:otherwise><ui:displayLabel value="${payment.paymentMethod}"/></c:otherwise>
                                                        </c:choose>
                                                    </td>
                                                    <td>
                                                        <span class="booking-pill booking-pill--${paymentTone}">
                                                            <ui:displayLabel value="${payment.paymentStatus}"/>
                                                        </span>
                                                    </td>
                                                    <td class="booking-table-reference">
                                                        <c:out value="${empty payment.transactionCode ? '—' : payment.transactionCode}"/>
                                                    </td>
                                                    <td><c:out value="${empty payment.discount.code ? '—' : payment.discount.code}"/></td>
                                                </tr>
                                            </c:forEach>
                                        </tbody>
                                    </table>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <p class="booking-table-empty"><span>Chưa có giao dịch thanh toán cho đặt phòng này.</span></p>
                            </c:otherwise>
                        </c:choose>
                    </section>

                    <div class="card shadow-sm mb-4" data-pane="overview">
                        <div class="card-header">
                            <strong><span>Thông tin khách hàng</span></strong>
                        </div>

                        <div class="card-body">
                            <div class="row g-3">
                                <div class="col-md-4">
                                    <strong><span>Mã khách hàng:</span></strong>
                                    <br>
                                    ${booking.customer.customerID}
                                </div>

                                <div class="col-md-4">
                                    <strong><span>Họ tên:</span></strong>
                                    <br>

                                    <c:choose>
                                        <c:when test="${not empty booking.contact}">
                                            <c:out value="${booking.contact.name}"/>
                                        </c:when>
                                        <c:when test="${not empty booking.customer.firstName
                                                        or not empty booking.customer.lastName}">
                                            <c:out value="${booking.customer.lastName}"/>
                                            <c:out value="${booking.customer.firstName}"/>
                                        </c:when>
                                        <c:otherwise>
                                            -
                                        </c:otherwise>
                                    </c:choose>
                                </div>

                                <div class="col-md-4">
                                    <strong><span>Tên đăng nhập:</span></strong>
                                    <br>
                                    <c:out value="${booking.customer.user.username}"/>
                                </div>

                                <div class="col-md-4">
                                    <strong><span>Email:</span></strong>
                                    <br>
                                    <c:out value="${empty booking.contact ? booking.customer.email : booking.contact.email}"/>
                                </div>

                                <div class="col-md-4">
                                    <strong><span>Điện thoại:</span></strong>
                                    <br>
                                    <c:out value="${empty booking.contact ? booking.customer.phone : booking.contact.phone}" default="-"/>
                                </div>

                                <div class="col-md-4">
                                    <strong><span>Địa chỉ:</span></strong>
                                    <br>
                                    <c:choose>
                                        <c:when test="${not empty booking.contact}"><c:out value="${booking.contact.country}"/></c:when>
                                        <c:otherwise>
                                            <c:out value="${booking.customer.street}"/>
                                            <c:out value="${booking.customer.city}"/>
                                            <c:out value="${booking.customer.country}"/>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </div>
                        </div>
                    </div>

                    <c:if test="${booking.status eq 'cancelled'}">
                        <section class="card booking-data-card mb-4" data-pane="overview" aria-labelledby="cancel-record-heading">
                            <h2 class="card-header" id="cancel-record-heading">${booking.noShow ? 'Thông tin vắng mặt' : 'Thông tin hủy đặt phòng'}</h2>
                            <div class="card-body">
                                <div class="row g-3">
                                    <div class="col-md-6">
                                        <strong><span>${booking.noShow ? 'Thời điểm ghi nhận' : 'Ngày hủy'}:</span></strong>
                                        <br>
                                        <c:choose>
                                            <c:when test="${not empty booking.cancellationDate}">
                                                <time datetime="${booking.cancellationDate}">${booking.cancellationDate.format(dateTimeFormat)}</time>
                                                </c:when>
                                                <c:otherwise>—</c:otherwise>
                                        </c:choose>
                                    </div>

                                    <div class="col-md-6">
                                        <strong><span>${booking.noShow ? 'Lý do vắng mặt' : 'Lý do hủy'}:</span></strong>
                                        <br>
                                        <c:out value="${booking.noShow ? 'Khách chưa nhận phòng khi đã qua ngày đến'
                                                        : empty booking.cancellationReason ? '-' : booking.cancellationReason}"/>
                                    </div>
                                </div>
                            </div>
                        </section>
                    </c:if>

                </div>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp"%>
        </div>

        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
        <c:if test="${not empty nextStatuses}">
            <script src="<c:url value='/assets/js/booking-detail.js?v=workflow-1'/>"></script>
        </c:if>
        <c:if test="${booking.onlineDepositPolicy}">
            <link rel="stylesheet" href="<c:url value='/assets/css/cash-confirm.css?v=1'/>">
            <script defer src="<c:url value='/assets/js/offline-counter.js?v=static-qr-2'/>"></script>
            <script defer src="<c:url value='/assets/js/booking-payment-feedback.js?v=workflow-1'/>"></script>
        </c:if>
        <c:if test="${not empty lateCheckout}">
            <script defer src="<c:url value='/assets/js/late-checkout.js?v=workflow-1'/>"></script>
        </c:if>
    <script defer src="<c:url value='/assets/js/booking-workflow.js?v=1'/>"></script>
</body>
</html>
