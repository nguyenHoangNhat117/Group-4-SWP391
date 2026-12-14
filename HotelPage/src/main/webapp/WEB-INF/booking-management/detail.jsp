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
        <link rel="stylesheet" href="<c:url value='/assets/css/extension-calendar.css'/>">
        <script defer src="<c:url value='/assets/js/extension-calendar.js'/>"></script>

        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/general.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-ui.css">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-management.css?v=counter-ui-3'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/online-arrivals.css?v=3'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/late-checkout.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-cancellation.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/departure-completion.css?v=1'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-admin-suite.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/management.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/staff-desk.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/reservations.css?v=2'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/equipment-workflow.css?v=1'/>">
        <script defer src="<c:url value='/assets/js/equipment-workflow.js?v=1'/>"></script>
    </head>

    <body class="management-page luxe-admin-suite luxe-admin-bookings">
        <div class="body-wrapper booking-detail-page">
            <%@include file="/WEB-INF/include/header.jsp"%>

            <main class="staff-desk reservations">
                <div class="booking-detail-shell booking-list-shell">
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
                            <span class="folio-label">Hồ sơ lưu trú</span><h1><span>Đặt phòng #</span>${booking.id}</h1>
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

                    <c:set var="awaitingReconciliation" value="${not empty cancellationResult and cancellationResult.paid gt cancellationResult.cancellationRetained + cancellationResult.refunded}"/>
                    <div class="booking-status-grid mb-4">
                        <section class="booking-status-panel">
                            <h2>Khách đặt</h2>
                            <strong><c:choose><c:when test="${not empty booking.contact}"><c:out value="${booking.contact.name}"/></c:when>
                            <c:otherwise><c:out value="${booking.customer.firstName}"/> <c:out value="${booking.customer.lastName}"/></c:otherwise></c:choose></strong>
                        </section>
                        <section class="booking-status-panel">
                            <h2><span>Đặt phòng</span></h2>
                            <span class="booking-pill booking-pill--${bookingTone}" id="current-booking-status">
                                <c:choose>
                                    <c:when test="${not empty bookingStatusLabel}"><span><c:out value="${bookingStatusLabel}"/></span></c:when>
                                    <c:otherwise><ui:displayLabel value="${booking.status}"/></c:otherwise>
                                </c:choose>
                            </span>
                        </section>
                        <section class="booking-status-panel">
                            <h2><span>Thanh toán</span></h2>
                            <span class="booking-pill booking-pill--${awaitingReconciliation ? 'warning' : not empty cancellationResult or paid ? 'success' : 'warning'}">
                                <span><c:out value="${awaitingReconciliation ? 'Chờ đối soát' : not empty cancellationResult ? 'Đã quyết toán hủy' : paid ? 'Đã thanh toán đủ' : 'Chưa thanh toán đủ'}"/></span>
                            </span>
                        </section>
                    </div>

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
                                <a class="btn btn-outline-primary mb-3" href="<c:out value='${counterBookingUrl}'/>#${guestUpdateAnchor}">Cập nhật số khách thực tế</a>
                            </c:when>
                        </c:choose>
                    </c:if>
                    <c:if test="${empty offlineCreator and booking.onlineDepositPolicy and booking.status ne 'cancelled'}">
                        <c:if test="${not empty operations.folioReason}"><p class="alert alert-warning">Tài chính còn mở · <c:out value="${operations.folioReason}"/></p></c:if>
                        <%@include file="online-actions.jspf"%>
                    </c:if>
                    <%@include file="online-cancellation.jspf"%>
                    <c:if test="${not empty nextStatuses}">
                        <div class="card mb-4">
                            <div class="card-header">
                                <strong><span>Cập nhật trạng thái đặt phòng</span></strong>
                            </div>

                            <div class="card-body">
                                <p class="small text-muted mb-3"><span>Các thao tác khả dụng phụ thuộc vào trạng thái hiện tại của đơn.</span></p>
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

                    <section class="card booking-data-card mb-4" aria-labelledby="stay-heading">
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

                    <c:if test="${not empty stayExtensionMessage or (booking.status eq 'checked_in' and not empty booking.details)}">
                        <section class="card booking-data-card mb-4" id="stay-extension" aria-labelledby="stay-extension-heading">
                            <h2 class="card-header" id="stay-extension-heading">Gia hạn thời gian lưu trú</h2>
                            <div class="card-body">
                                <c:if test="${not empty stayExtensionMessage}">
                                    <div class="alert alert-info" role="status"><c:out value="${stayExtensionMessage}"/></div>
                                </c:if>
                                <c:if test="${booking.status eq 'checked_in' and not empty booking.details}">
                                    <c:choose>
                                        <c:when test="${stayExtensionUnavailable}">
                                            <p class="text-danger mb-0">Chưa tải được thông tin giữ phòng. Tải lại trước khi thu tiền gia hạn.</p>
                                        </c:when>
                                        <c:otherwise>
                                            <c:set var="extension" value="${empty stayExtensionHold ? stayExtensionQuote : stayExtensionHold}"/>
                                            <c:if test="${not empty extension}">
                                                <dl class="row mb-3">
                                                    <dt class="col-sm-3">Phòng</dt><dd class="col-sm-9"><c:out value="${extension.rooms}"/></dd>
                                                    <dt class="col-sm-3">Ngày trả hiện tại</dt><dd class="col-sm-9"><c:out value="${extension.from}"/></dd>
                                                    <dt class="col-sm-3">Ngày trả mới</dt><dd class="col-sm-9"><c:out value="${extension.to}"/></dd>
                                                    <dt class="col-sm-3">Số đêm thêm</dt><dd class="col-sm-9"><c:out value="${extension.nights}"/></dd>
                                                    <dt class="col-sm-3">Số tiền cần thu</dt><dd class="col-sm-9"><fmt:formatNumber value="${extension.amount}" maxFractionDigits="0"/> VND</dd>
                                                </dl>
                                            </c:if>
                                            <c:choose>
                                                <c:when test="${not empty stayExtensionHold}">
                                                    <p>Giữ phòng đến <strong><c:out value="${stayExtensionHold.expiresAt}"/></strong> (giờ Việt Nam).</p>
                                                    <p>Khi khách chuyển khoản, hướng dẫn khách quét mã QR tại quầy. Kiểm tra tài khoản khách sạn đã nhận đủ tiền trước khi xác nhận.</p>
                                                    <form action="${pageContext.request.contextPath}/booking-management" method="post" class="row g-3 align-items-end">
                                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                        <input type="hidden" name="action" value="stay-extension-confirm">
                                                        <input type="hidden" name="booking-id" value="${booking.id}">
                                                        <input type="hidden" name="request-key" value="${stayExtensionHold.key}">
                                                        <div class="col-md-4">
                                                            <label class="form-label" for="extension-payment-method">Phương thức thu</label>
                                                            <select class="form-select" id="extension-payment-method" name="payment-method" required>
                                                                <option value="" selected disabled>Chọn phương thức thu</option>
                                                                <option value="cash">Tiền mặt</option>
                                                                <option value="bank_transfer">Chuyển khoản tại quầy</option>
                                                            </select>
                                                        </div>
                                                        <div class="col-md-auto">
                                                            <button class="btn btn-primary" type="submit">Đã nhận tiền và gia hạn</button>
                                                        </div>
                                                    </form>
                                                    <p class="form-text mt-3">Nếu lượt giữ hết hạn, kiểm tra lại lịch phòng trước khi xử lý khoản đã nhận.</p>
                                                    <form action="${pageContext.request.contextPath}/booking-management" method="post" class="mt-3">
                                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                        <input type="hidden" name="action" value="stay-extension-cancel">
                                                        <input type="hidden" name="booking-id" value="${booking.id}">
                                                        <input type="hidden" name="request-key" value="${stayExtensionHold.key}">
                                                        <button class="btn btn-outline-secondary" type="submit">Hủy giữ phòng</button>
                                                    </form>
                                                </c:when>
                                                <c:otherwise>
                                                    <c:if test="${not empty stayExtensionQuote}">
                                                        <form action="${pageContext.request.contextPath}/booking-management" method="post" class="mb-3">
                                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                            <input type="hidden" name="action" value="stay-extension-hold">
                                                            <input type="hidden" name="booking-id" value="${booking.id}">
                                                            <input type="hidden" name="request-key" value="${stayExtensionQuote.key}">
                                                            <input type="hidden" name="quoted-from" value="${stayExtensionQuote.from}">
                                                            <input type="hidden" name="new-checkout" value="${stayExtensionQuote.to}">
                                                            <input type="hidden" name="quoted-amount" value="${stayExtensionQuote.amount}">
                                                            <button class="btn btn-primary" type="submit">Giữ phòng để thanh toán</button>
                                                        </form>
                                                    </c:if>
                                                    <form action="${pageContext.request.contextPath}/booking-management" method="post" class="row g-3 align-items-end">
                                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                        <input type="hidden" name="action" value="stay-extension-quote">
                                                        <fieldset class="col-12"><legend class="fs-6">Chọn phòng gia hạn</legend>
                                                            <c:forEach var="r" items="${operations.rooms}">
                                                                <c:if test="${not empty r.StayStartedAt and empty r.StayEndedAt and empty r.HandedBackAt}">
                                                                    <label class="me-3"><input type="checkbox" name="extensionRoom" value="${r.RoomNumber}" data-checkout="${r.CheckOutDate}"> #${r.RoomNumber}</label>
                                                                </c:if>
                                                            </c:forEach>
                                                        </fieldset>
                                                        <input type="hidden" name="booking-id" value="${booking.id}">
                                                        <div class="col-md-4">
                                                            <label class="form-label" for="new-checkout">Ngày trả phòng mới</label>
                                                            <input class="form-control" type="date" id="new-checkout" name="new-checkout" value="${stayExtensionQuote.to}" required>
                                                            <small id="extension-hint" role="status"></small>
                                                            <div id="extension-calendar" hidden>
                                                                <div class="ext-month">
                                                                    <button type="button" aria-label="Tháng trước">‹</button>
                                                                    <strong aria-live="polite"></strong>
                                                                    <button type="button" aria-label="Tháng sau">›</button>
                                                                </div>
                                                                <div class="ext-days"></div>
                                                            </div>
                                                        </div>
                                                        <div class="col-md-auto">
                                                            <button class="btn btn-outline-primary" type="submit">Xem tiền gia hạn</button>
                                                        </div>
                                                    </form>
                                                </c:otherwise>
                                            </c:choose>
                                        </c:otherwise>
                                    </c:choose>
                                </c:if>
                            </div>
                        </section>
                    </c:if>

                    <section class="card booking-data-card mb-4" aria-labelledby="payment-heading">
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

                    <div class="card shadow-sm mb-4">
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
                        <section class="card booking-data-card mb-4" aria-labelledby="cancel-record-heading">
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
            <script src="<c:url value='/assets/js/booking-detail.js'/>"></script>
        </c:if>
        <c:if test="${booking.onlineDepositPolicy}">
            <script defer src="<c:url value='/assets/js/offline-counter.js?v=rooms-4'/>"></script>
        </c:if>
        <c:if test="${not empty lateCheckout}">
            <script defer src="<c:url value='/assets/js/late-checkout.js?v=2'/>"></script>
        </c:if>
    </body>
</html>
