<%-- 
    Document   : counter-payment
    Created on : Nov 5, 2026, 9:48:52 PM
    Author     : Nguyen Hoang Nhat
--%>

<%@page contentType="text/html" pageEncoding="UTF-8" import="java.time.format.DateTimeFormatter"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="ui" tagdir="/WEB-INF/tags"%>
<!DOCTYPE html>
<html lang="vi" class="uc09-page"><head>
    <link rel="stylesheet" href="<c:url value='/assets/css/counter-static-qr.css?v=2'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment-workflow.css?v=21'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-supplies.css?v=6'/>">
    <script defer src="<c:url value='/assets/js/quantity-input.js?v=1'/>"></script>
    <script defer src="<c:url value='/assets/js/room-supplies.js?v=4'/>"></script>
    <script defer src="<c:url value='/assets/js/equipment-workflow.js?v=14'/>"></script>
        <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
        <c:set var="receptionCheckIn" value="${not summary.offline and (summary.status eq 'confirmed' or not empty operations.checkIn) and empty activeQr}"/>
        <c:set var="pageTitle" value="${receptionCheckIn ? 'Nhận phòng' : (summary.offline ? 'Đặt phòng tại quầy' : 'Thu tiền tại quầy và trả phòng')}"/>
        <c:set var="counterBookingStatuses" value="${{
            'pending': 'Chờ thanh toán',
            'confirmed': 'Đã xác nhận',
            'checked_in': 'Đang lưu trú',
            'checked_out': 'Đã trả phòng',
            'completed': 'Hoàn tất',
            'cancelled': 'Đã hủy'
        }}"/>
        <c:set var="counterActions" value="${{
            'create': 'Tạo đơn',
            'payment': 'Thu tiền',
            'check_in': 'Nhận phòng',
            'check_out': 'Trả phòng',
            'late_checkout_approval': 'Duyệt trả phòng muộn',
            'late_checkout_handover': 'Ghi nhận bàn giao',
            'complete': 'Hoàn tất',
            'clean': 'Dọn phòng',
            'charge': 'Thêm phát sinh',
            'cancel': 'Hủy đơn',
            'refund': 'Chi tiền hoàn'
        }}"/>
        <title><c:out value="${pageTitle}"/></title>
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/general.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/luxe-ui.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/offline-booking.css?v=stable-1">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/offline-counter.css?v=check-in-7">
        <link rel="stylesheet" href="<c:url value='/assets/css/online-arrivals.css?v=4'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/late-checkout.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/departure-completion.css?v=1'/>">
        <c:if test="${receptionCheckIn}">
            <link rel="stylesheet" href="<c:url value='/assets/css/online-check-in.css?v=2'/>">
        </c:if>
    <link rel="stylesheet" href="<c:url value='/assets/css/guest-stay.css?v=10'/>">
    <script defer src="<c:url value='/assets/js/guest-limits.js?v=workflow-1'/>"></script>
<link rel="stylesheet" href="<c:url value='/assets/css/booking-immediate.css?v=1'/>">
    </head><body class="booking-immediate disable-animation offline-booking-page management-page counter-payment-page ${receptionCheckIn ? 'oc-reception' : ''}"><div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp"%>
            <main class="ob-page">
                <div class="management-hero">
                    <div>
                        <c:if test="${not receptionCheckIn}"><div class="eyebrow">LUXE ESCAPE</div></c:if>
                        <h1><span><c:out value="${pageTitle}"/></span> #${summary.bookingId}</h1>
                        <c:if test="${receptionCheckIn}"><span class="oc-reception-status"><c:out value="${counterBookingStatuses[summary.status]}"/></span></c:if>
                    </div>
                    <div class="d-flex flex-wrap gap-2">
                        <c:url var="bookingDetail" value="/booking-management">
                            <c:param name="view" value="detail"/>
                            <c:param name="id" value="${summary.bookingId}"/>
                        </c:url>
                        <a class="btn btn-light" href="<c:out value='${bookingDetail}'/>">Về chi tiết đơn</a>
                        <a class="btn btn-light" href="${pageContext.request.contextPath}/booking-management">
                            <span>Danh sách đặt phòng</span>
                        </a>
                    </div>
                </div>
                <c:if test="${not empty operationMessage}"><div class="oc-message" role="status"><c:out value="${operationMessage}"/></div></c:if>
                <c:if test="${not receptionCheckIn}">
                <div class="oc-overview ob-panel"><div><small><span>Khách lưu trú</span></small><strong><a class="ob-back" href="${pageContext.request.contextPath}/customers?view=detail&amp;id=${operations.customerId}"><c:out value="${summary.customerName}"/></a></strong></div>
                    <div><small><span>Trạng thái</span></small><strong><span><c:out value="${counterBookingStatuses[summary.status]}" default="${summary.status}"/></span></strong></div>
                    <c:if test="${summary.offline}">
                        <div><small><span>Người tạo</span></small><strong><c:out value="${summary.creator}"/></strong></div>
                    </c:if>
                    <c:if test="${summary.status eq 'pending'}">
                        <div>
                            <small>Giờ hết hạn giữ chỗ</small>
                            <strong><c:choose>
                                    <c:when test="${not empty summary.holdExpiresAt}"><c:out value="${summary.holdExpiresAt}"/></c:when>
                                    <c:when test="${not summary.offline and not empty summary.bookingDate}">
                                        <c:out value="${summary.bookingDate.plusMinutes(30).format(DateTimeFormatter.ofPattern('dd/MM/yyyy HH:mm'))}"/>
                                    </c:when>
                                    <c:otherwise>—</c:otherwise>
                                </c:choose></strong>
                        </div>
                    </c:if>
                </div>
                </c:if>
                <div class="oc-money"><div><small><span>Tổng sau giảm giá và phát sinh</span></small><strong><fmt:formatNumber value="${summary.payable}"/> VND</strong></div>
                    <div><small><span>Đã thu sau hoàn tiền</span></small><strong><fmt:formatNumber value="${summary.paid}"/> VND</strong></div>
                    <div class="oc-balance"><small><span>Còn phải thu</span></small><strong><fmt:formatNumber value="${summary.remaining}"/> VND</strong></div></div>
                <c:if test="${not empty summary.promotionError}"><div class="oc-message"><c:out value="${summary.promotionError}"/></div></c:if>
                    <section class="ob-panel oc-room-list" aria-labelledby="booked-rooms-heading">
                        <div class="oc-room-header">
                            <div>
                                <h2 id="booked-rooms-heading">Phòng đã đặt</h2>
                                <p class="oc-room-meta">${fn:length(operations.rooms)} phòng · Giờ nhận ${operations.standardCheckIn} · Giờ trả ${operations.standardCheckOut}</p>
                        </div>
                        <c:if test="${summary.offline and not empty operations.actualGuestCount}">
                            <div class="oc-arrival-total">
                                <span>Khách đã đến</span>
                                <strong>${operations.actualGuestCount}/${operations.plannedGuestCount}</strong>
                                <c:if test="${operations.allGuestsArrived}"><span class="oc-arrival-complete">Đã đến đủ</span></c:if>
                                </div>
                        </c:if>
                    </div>
                    <c:if test="${not empty operations.actualCheckInTime or not empty operations.actualCheckoutDate}">
                        <div class="oc-stay-record">
                            <c:if test="${not empty operations.actualCheckInTime}">
                                <span>Đã nhận phòng lúc <strong><c:out value="${operations.actualCheckInTime}"/></strong></span>
                            </c:if>
                            <c:if test="${not empty operations.actualCheckoutDate}">
                                <span>Trả phòng thực tế (giờ Việt Nam) <strong><c:out value="${operations.actualCheckoutDate}"/></strong></span>
                            </c:if>
                        </div>
                    </c:if>
                    <c:set var="canUpdateArrivals" value="${operations.canUpdateArrivals and empty activeQr}"/>
                    <ul class="oc-room-rows list-unstyled">
                        <c:forEach items="${operations.rooms}" var="room">
                            <c:set var="stayRoom" value="${operations.offlineRoomGuests[room.BookingDetailID]}"/>
                            <li class="oc-room-row">
                                <div class="oc-room-row-info">
                                    <div class="oc-room-identity">
                                        <strong><c:choose>
                                                <c:when test="${empty room.RoomNumber}">Chưa xếp phòng</c:when>
                                                <c:otherwise>Phòng #${room.RoomNumber}</c:otherwise>
                                            </c:choose></strong>
                                            <c:if test="${not empty room.RoomTypeName}">
                                            <span><c:out value="${room.RoomTypeName}"/></span>
                                        </c:if>
                                        <c:if test="${room.NeedsCleaning}"><span class="oc-badge"><span>Chờ dọn phòng</span></span></c:if>
                                        </div>
                                        <dl class="oc-room-fact">
                                            <dt>Lịch đặt</dt>
                                            <dd><fmt:formatDate value="${room.CheckInDate}" pattern="dd/MM/yyyy"/> → <fmt:formatDate value="${room.CheckOutDate}" pattern="dd/MM/yyyy"/></dd>
                                    </dl>
                                    <dl class="oc-room-fact">
                                        <dt>Khách theo đơn</dt>
                                        <dd><c:choose>
                                                <c:when test="${summary.offline}">${empty stayRoom ? room.GuestCount : stayRoom.plannedGuests} khách</c:when>
                                                <c:when test="${receptionCheckIn}">${room.GuestCount} khách</c:when>
                                                <c:when test="${not empty room.BookedAdults}">
                                                    ${room.BookedAdults} <span>người lớn</span>
                                                    · ${room.BookedChildren} <span>trẻ em</span>
                                                </c:when>
                                                <c:when test="${operations.online}"><span>Chưa có phân bổ theo phòng</span></c:when>
                                                <c:otherwise>${room.GuestCount} <span>khách</span></c:otherwise>
                                            </c:choose></dd>
                                            <c:if test="${summary.offline and stayRoom.legacyChildren gt 0}">
                                            <dd class="oc-room-meta">Gồm ${stayRoom.legacyChildren} trẻ dưới 6 tuổi theo đơn cũ</dd>
                                        </c:if>
                                    </dl>
                                    <c:if test="${summary.offline and (not empty operations.actualCheckInTime or stayRoom.actualGuests ne null or stayRoom.legacyActualChildren ne null)}">
                                        <dl class="oc-room-fact">
                                            <dt>Khách đã đến</dt>
                                            <dd><c:choose>
                                                    <c:when test="${stayRoom.actualGuests ne null}"><strong>${stayRoom.actualGuests} khách</strong></c:when>
                                                    <c:otherwise>Chưa ghi nhận</c:otherwise>
                                                </c:choose></dd>
                                                <c:if test="${stayRoom.legacyActualChildren ne null}">
                                                <dd class="oc-room-meta">${stayRoom.legacyActualChildren} trẻ thực tế đã ghi trước đây</dd>
                                            </c:if>
                                        </dl>
                                    </c:if>
                                </div>
                                <c:if test="${canUpdateArrivals and not operations.missingRoomGuestCounts and stayRoom.canUpdateArrivals}">
                                    <details class="oc-room-update">
                                        <summary><span class="visually-hidden">Phòng #${room.RoomNumber}: </span>Cập nhật khách đã đến</summary>
                                        <form method="post" action="<c:url value='/counter-payment'/>" class="oc-form">
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <input type="hidden" name="paymentKey" value="${paymentKey}">
                                            <input type="hidden" name="action" value="update_arrived_guests">
                                            <label>Tổng số khách đã đến phòng #${room.RoomNumber}
                                                <input class="ob-input" type="number" name="arrived-${room.BookingDetailID}"
                                                       min="${stayRoom.actualGuests + 1}" max="${stayRoom.arrivalLimit}" required>
                                            </label>
                                            <label class="oc-check">
                                                <input type="checkbox" name="identityVerified" value="yes" required>
                                                Đã đối chiếu giấy tờ của khách đến thêm
                                            </label>
                                            <button type="submit" class="ob-button ob-primary">Lưu số lượng khách đã đến</button>
                                        </form>
                                    </details>
                                </c:if>
                            </li>
                        </c:forEach>
                    </ul>
                    <c:if test="${canUpdateArrivals and operations.missingRoomGuestCounts}">
                        <details class="oc-room-update oc-room-update-batch">
                            <summary>Cập nhật số khách đã đến theo phòng</summary>
                            <form method="post" action="<c:url value='/counter-payment'/>" class="oc-form">
                                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                <input type="hidden" name="paymentKey" value="${paymentKey}">
                                <input type="hidden" name="action" value="update_arrived_guests">
                                <p class="ob-note">Đơn còn thiếu số liệu theo phòng. Nhập số khách đã đến cho những phòng bên dưới.</p>
                                <c:forEach items="${operations.rooms}" var="room">
                                    <c:set var="stayRoom" value="${operations.offlineRoomGuests[room.BookingDetailID]}"/>
                                    <c:if test="${stayRoom.canUpdateArrivals}">
                                        <label>Tổng số khách đã đến phòng #${room.RoomNumber}
                                            <input class="ob-input" type="number" name="arrived-${room.BookingDetailID}"
                                                   min="${empty stayRoom.actualGuests ? 1 : stayRoom.actualGuests}"
                                                   max="${stayRoom.arrivalLimit}" value="${stayRoom.actualGuests}" required>
                                        </label>
                                    </c:if>
                                </c:forEach>
                                <label class="oc-check">
                                    <input type="checkbox" name="identityVerified" value="yes" required>
                                    Đã xác nhận số khách và đối chiếu giấy tờ
                                </label>
                                <button type="submit" class="ob-button ob-primary">Lưu số lượng khách đã đến</button>
                            </form>
                        </details>
                    </c:if>
                    <c:if test="${not receptionCheckIn}"><details class="oc-room-policy">
                        <summary>Chính sách trả sớm</summary>
                        <p>Tiền phòng theo lịch đã chốt được giữ nguyên, không tự giảm hoặc hoàn tiền cho những đêm chưa ở. Nhân viên cần thông báo cho khách trước khi thu tiền.</p>
                    </details></c:if>
                </section>
                <c:set var="lateCheckoutPaymentTarget" value="#counter-balance"/>
                <%@include file="late-checkout.jspf"%>
                <c:if test="${empty activeQr}">
                    <%@include file="online-arrivals.jspf"%>
                </c:if>
                <c:if test="${not empty activeQr}">
                    <section class="ob-panel">
                        <h2>Đang đối soát QR</h2>
                        <p>Chờ đối soát hoàn tất trước khi ghi nhận khoản thu khác hoặc thao tác trên đơn.</p>
                        <a class="ob-button ob-primary" href="${pageContext.request.contextPath}/counter-payment?bookingId=${summary.bookingId}&amp;view=qr&amp;orderCode=${activeQr.OrderCode}">Mở lại QR / kiểm tra kết quả</a>
                    </section>
                </c:if>
                <c:if test="${empty activeQr}"><div class="oc-grid">
                        <c:if test="${summary.status eq 'checked_in'}"><section class="ob-panel"><%@include file="checkout-breakdown.jspf"%></section></c:if>
                        <c:if test="${summary.canPay and not receptionCheckIn}"><section class="ob-panel" id="counter-balance"><h2><span>Ghi nhận thu tiền</span></h2><form method="post" action="${pageContext.request.contextPath}/counter-payment" class="oc-form" ${summary.offline ? '' : 'data-manual-transfer'}>
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="paymentKey" value="${paymentKey}">
                                    <input type="hidden" name="action" value="pay">
                                    <label><span>Phương thức</span><select class="ob-input" name="method"><option value="cash">Tiền mặt</option><option value="bank_transfer" ${summary.offline and not qrConfigured ? 'disabled' : ''}>${summary.offline ? 'QR payOS' : 'Chuyển khoản tại quầy'}</option></select></label>
                                    <p class="ob-note" data-counter-method-note>Chỉ xác nhận sau khi nhận đủ tiền mặt.</p>
                                    <c:if test="${not summary.offline}">
                                        <div data-counter-static-qr hidden><img class="counter-static-qr" src="<c:url value='/assets/img/counter-transfer-qr.jpg'/>" alt="Mã QR chuyển khoản tại quầy của nhóm"></div>
                                    </c:if>
                                    <c:if test="${summary.offline and not qrConfigured}"><p class="ob-note">QR chưa được cấu hình. Liên hệ người phụ trách thanh toán.</p></c:if>
                                    <label><span>Khoản thu</span><select class="ob-input" name="percent">
                                            <c:if test="${summary.firstPayment and summary.depositPercent lt 100}"><option value="${summary.depositPercent}" data-amount="${summary.depositAmount}"><span>Tiền cọc</span> ${summary.depositPercent}%</option></c:if>
                                            <option value="100" selected data-amount="${summary.remaining}"><span>Toàn bộ số tiền còn lại</span></option></select></label><p><span>Số tiền cần thu lần này</span>: <strong data-counter-due><fmt:formatNumber value="${summary.remaining}"/> VND</strong></p><button type="submit" class="ob-button ob-primary"><span>Xác nhận đã nhận tiền</span></button></form></section></c:if>
                        <c:if test="${summary.canChange}"><section class="ob-panel"><h2><span>Cập nhật khuyến mãi</span></h2><form method="post" action="${pageContext.request.contextPath}/counter-payment" class="oc-form">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="paymentKey" value="${paymentKey}">
                                    <input type="hidden" name="action" value="promotion">
                                    <input class="ob-input" name="promotionCode" maxlength="50" value="${fn:escapeXml(summary.promotionCode)}"><button type="submit" class="ob-button ob-primary"><span>Cập nhật khuyến mãi</span></button></form></section></c:if>
                                <c:if test="${summary.status eq 'confirmed' or not empty operations.checkIn}">
                            <section class="ob-panel oc-checkin-panel" aria-labelledby="checkin-heading">
                                <h2 id="checkin-heading">${summary.offline ? 'Nhận phòng' : 'Phiếu nhận phòng'}</h2>
                                <c:choose>
                                    <c:when test="${not empty operations.checkInError}">
                                        <p class="ob-note" role="status"><c:out value="${operations.checkInError}"/></p>
                                    </c:when>
                                    <c:when test="${not empty operations.checkIn}">
                                        <form method="post" action="<c:url value='/counter-payment'/>" class="oc-form oc-checkin-form ${summary.offline ? '' : 'oc-checkin-form--online'}" data-check-in>
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <input type="hidden" name="paymentKey" value="${paymentKey}">
                                            <input type="hidden" name="action" value="check_in">
                                            <div class="oc-checkin-layout">
                                                <section class="oc-checkin-section" aria-labelledby="checkin-identity-heading">
                                                    <header class="oc-checkin-section-header">
                                                        <h3 id="checkin-identity-heading">Đối chiếu giấy tờ</h3>
                                                        <p>${summary.offline ? 'So ảnh với khách, kiểm tra hạn giấy tờ và đối chiếu họ tên với đơn.' : 'Đối chiếu ảnh, họ tên và hạn giấy tờ.'}</p>
                                                    </header>
                                                    <div class="oc-checkin-contacts">
                                                        <c:if test="${summary.offline}">
                                                        <div class="oc-checkin-contact">
                                                            <h4>Hồ sơ khách</h4>
                                                            <dl>
                                                                <dt>Tên</dt>
                                                                <dd><c:out value="${checkInCustomer.CustomerName}" default="Chưa có thông tin"/></dd>
                                                                <dt>Điện thoại</dt>
                                                                <dd><c:out value="${checkInCustomer.CustomerPhone}" default="Chưa có thông tin"/></dd>
                                                                <dt class="visually-hidden">Email</dt>
                                                                <dd class="oc-checkin-email" ${summary.offline ? 'tabindex="0"' : ''}><c:out value="${checkInCustomer.CustomerEmail}" default="Chưa có email"/></dd>
                                                            </dl>
                                                        </div>
                                                        </c:if>
                                                        <c:if test="${not summary.offline or not empty checkInCustomer.ContactName or not empty checkInCustomer.ContactPhone or not empty checkInCustomer.ContactEmail}">
                                                            <div class="oc-checkin-contact">
                                                                <h4>Liên hệ trên đơn</h4>
                                                                <dl>
                                                                    <dt>Tên</dt>
                                                                    <dd><c:out value="${checkInCustomer.ContactName}" default="Chưa có thông tin"/></dd>
                                                                    <dt>Điện thoại</dt>
                                                                    <dd><c:out value="${checkInCustomer.ContactPhone}" default="Chưa có thông tin"/></dd>
                                                                    <dt class="${summary.offline ? 'visually-hidden' : ''}">Email</dt>
                                                                    <dd class="oc-checkin-email" ${summary.offline ? 'tabindex="0"' : ''}><c:out value="${checkInCustomer.ContactEmail}" default="Chưa có email"/></dd>
                                                                </dl>
                                                            </div>
                                                        </c:if>
                                                    </div>
                                                    <div class="oc-checkin-document">
                                                        <c:choose>
                                                            <c:when test="${not summary.offline}">
                                                                <fieldset class="oc-reception-documents">
                                                                    <legend>Giấy tờ xuất trình</legend>
                                                                    <div>
                                                                        <label><input type="radio" name="documentType" value="cccd" required> CCCD</label>
                                                                        <label><input type="radio" name="documentType" value="passport" required> Hộ chiếu</label>
                                                                    </div>
                                                                </fieldset>
                                                            </c:when>
                                                            <c:otherwise>
                                                        <label for="checkin-document-type">Giấy tờ xuất trình
                                                            <select class="ob-input" id="checkin-document-type" name="documentType" required>
                                                                <option value="">Chọn loại giấy tờ</option>
                                                                <option value="cccd">CCCD</option>
                                                                <option value="passport">Hộ chiếu</option>
                                                            </select>
                                                        </label>
                                                            </c:otherwise>
                                                        </c:choose>
                                                        <label class="oc-check oc-checkin-verify">
                                                            <input type="checkbox" name="identityVerified" value="yes" required>
                                                            Đã kiểm tra và trả giấy tờ
                                                        </label>
                                                    </div>
                                                    <c:if test="${summary.offline}"><details class="oc-checkin-exception">
                                                        <summary>Khách đến khác tên trên đơn?</summary>
                                                        <p>Kiểm tra thông tin đơn và xác nhận ai thực sự lưu trú trước khi giao phòng.</p>
                                                    </details></c:if>
                                                </section>
                                                <section class="oc-checkin-section" aria-labelledby="checkin-rooms-heading">
                                                    <header class="oc-checkin-section-header oc-checkin-rooms-heading">
                                                        <h3 id="checkin-rooms-heading">${summary.offline ? 'Xếp phòng và ghi nhận khách' : 'Xếp phòng'}</h3>
                                                        <c:choose>
                                                            <c:when test="${summary.offline}"><p>Chọn đủ ${fn:length(operations.checkIn.slots)} phòng theo đơn đặt.</p></c:when>
                                                            <c:otherwise><span class="oc-checkin-room-count">${fn:length(operations.checkIn.slots)} phòng</span></c:otherwise>
                                                        </c:choose>
                                                    </header>
                                                    <c:set var="hasUnassignedSlot" value="${false}"/>
                                                    <c:if test="${not summary.offline}"><input type="hidden" name="partialSelection" value="yes"></c:if>
                                                    <div class="oc-checkin-rooms">
                                                        <c:forEach items="${operations.checkIn.slots}" var="slot">
                                                            <div class="oc-checkin-room">
                                                                <div class="oc-checkin-room-header">
                                                                    <h4><c:out value="${slot.typeName}"/></h4>
                                                                    <c:if test="${not summary.offline}">
                                                                        <p class="ob-note">
                                                                            <strong>${slot.guests} khách đã đặt</strong>
                                                                            <c:if test="${not operations.checkIn.groupedArrivals or slot.bookedInfants eq null}">
                                                                                <c:if test="${slot.bookedAdults gt 0}"> · ${slot.bookedAdults} người lớn</c:if>
                                                                                <c:if test="${slot.bookedChildren gt 0}"> · ${slot.bookedChildren} trẻ em</c:if>
                                                                                <c:if test="${slot.bookedInfants gt 0}"> · ${slot.bookedInfants} bé dưới 2 tuổi</c:if>
                                                                            </c:if>
                                                                        </p>
                                                                    </c:if>
                                                                </div>
                                                                <c:if test="${not summary.offline}">
                                                                    <label class="oc-receive-room">
                                                                        <input type="checkbox" name="receive" value="${slot.id}" ${empty slot.options ? 'disabled' : 'checked'}>
                                                                        Nhận phòng này
                                                                    </label>
                                                                </c:if>
                                                                <c:choose>
                                                                    <c:when test="${slot.retained}">
                                                                        <input type="hidden" name="room-${slot.id}" value="${slot.assigned}" data-assigned-room>
                                                                        <p class="oc-checkin-retained">Giữ phòng <strong>#${slot.assigned}</strong></p>
                                                                            </c:when>
                                                                    <c:when test="${not summary.offline}">
                                                                        <c:set var="hasUnassignedSlot" value="${true}"/>
                                                                        <div class="oc-reception-room-entry">
                                                                            <label for="assign-room-${slot.id}">Số phòng</label>
                                                                            <div class="oc-reception-room-input">
                                                                                <span aria-hidden="true">#</span>
                                                                                <input class="ob-input" id="assign-room-${slot.id}" name="room-${slot.id}"
                                                                                       type="text" inputmode="numeric" pattern="[0-9]{1,10}" maxlength="10"
                                                                                       autocomplete="off" data-assigned-room data-manual-room data-auto-room="${operations.checkIn.suggested[slot.id]}"
                                                                                       aria-describedby="room-feedback-${slot.id}">
                                                                            </div>
                                                                            <p id="room-feedback-${slot.id}" class="oc-reception-room-feedback" aria-live="polite"></p>
                                                                            <div class="oc-reception-room-choices" data-room-choices hidden>
                                                                                <p id="room-choices-${slot.id}">Phòng có thể xếp</p>
                                                                                <div role="group" aria-labelledby="room-choices-${slot.id}">
                                                                                    <c:forEach var="roomNumber" items="${slot.options}">
                                                                                        <button type="button" data-room-choice="${roomNumber}" aria-pressed="false">#${roomNumber}</button>
                                                                                    </c:forEach>
                                                                                </div>
                                                                            </div>
                                                                        </div>
                                                                    </c:when>
                                                                            <c:otherwise>
                                                                                <c:set var="hasUnassignedSlot" value="${true}"/>
                                                                        <label class="oc-checkin-room-select" for="assign-room-${slot.id}">
                                                                            <span>Chọn phòng</span>
                                                                            <select class="ob-input" id="assign-room-${slot.id}" name="room-${slot.id}" required
                                                                                    data-assigned-room data-auto-room="${operations.checkIn.suggested[slot.id]}">
                                                                                <option value="">Chọn phòng</option>
                                                                                <c:forEach items="${slot.options}" var="roomNumber">
                                                                                    <option value="${roomNumber}" ${slot.provisional and operations.checkIn.suggested[slot.id] == roomNumber ? 'selected' : ''}>Phòng #${roomNumber}</option>
                                                                                </c:forEach>
                                                                            </select>
                                                                        </label>
                                                                    </c:otherwise>
                                                                </c:choose>
                                                                <c:if test="${summary.offline}">
                                                                    <c:set var="stayRoom" value="${operations.offlineRoomGuests[slot.id]}"/>
                                                                    <label>Khách thực tế (gồm trẻ em)
                                                                        <input class="ob-input" type="number" name="guests-${slot.id}" min="1"
                                                                               max="${stayRoom.capacity}" value="${stayRoom.plannedGuests}" required>
                                                                    </label>
                                                                    <label class="oc-check oc-checkin-room-adult">
                                                                        <input type="checkbox" name="adultPresent-${slot.id}" value="yes" required>
                                                                        Đã đối chiếu giấy tờ và xác nhận có người từ đủ 18 tuổi ở phòng này
                                                                    </label>
                                                                </c:if>
                                                                <c:if test="${not summary.offline}">
                                                                    <c:choose>
                                                                        <c:when test="${operations.checkIn.groupedArrivals and slot.bookedInfants ne null}">
                                                                            <fieldset class="arrival-checkin-party">
                                                                                <legend>
                                                                                    <span>Khách đã đến</span>
                                                                                    <span class="guest-capacity">
                                                                                        <span role="status">Sức chứa: <b>${slot.bookedAdults + slot.bookedChildren + slot.bookedInfants}/${slot.totalLimit}</b> khách</span>
                                                                                        <button type="button" class="capacity-info" aria-label="Cách tính sức chứa" aria-describedby="capacity-checkin-${slot.id}">ⓘ</button>
                                                                                        <span role="tooltip" id="capacity-checkin-${slot.id}">Bao gồm cả bé dưới 2 tuổi</span>
                                                                                    </span>
                                                                                </legend>
                                                                                <c:set var="partyId" value="${slot.id}"/>
                                                                                <c:set var="partyPrefix" value="checkin-party"/>
                                                                                <c:set var="partyBooked" value="${{'adults':slot.bookedAdults,'children':slot.bookedChildren,'infants':slot.bookedInfants}}"/>
                                                                                <c:set var="partyActual" value="${partyBooked}"/>
                                                                                <c:remove var="partyMinimum"/>
                                                                                <c:set var="partyEditable" value="${true}"/>
                                                                                <c:set var="partyCheckIn" value="${true}"/>
                                                                                <%@include file="arrival-party-fields.jspf"%>
                                                                            </fieldset>
                                                                        </c:when>
                                                                        <c:otherwise>
                                                                            <label class="oc-checkin-room-arrived" for="checkin-arrived-${slot.id}">Khách đã đến
                                                                                <input class="ob-input" id="checkin-arrived-${slot.id}" type="number"
                                                                                       name="arrived-${slot.id}" min="0" max="${slot.arrivalLimit}"
                                                                                       value="${slot.guests}" step="1" required data-check-in-guests>
                                                                            </label>
                                                                        </c:otherwise>
                                                                    </c:choose>
                                                                </c:if>
                                                            </div>
                                                        </c:forEach>
                                                    </div>
                                                    <c:if test="${hasUnassignedSlot}">
                                                        <button type="button" class="ob-button ob-secondary oc-checkin-auto" data-auto-assign hidden>Tự gán phòng</button>
                                                    </c:if>
                                                    <p class="ob-note oc-assignment-message" role="status" data-assignment-message></p>
                                                </section>
                                            </div>
                                            <div class="oc-checkin-footer">
                                                <c:if test="${not summary.offline}">
                                                    <p class="oc-checkin-total">
                                                        <strong><output data-check-in-total aria-live="polite">${operations.checkIn.guests}</output></strong> khách đến · Đã đặt ${operations.checkIn.guests}
                                                        <c:if test="${fn:length(operations.checkIn.slots) gt 1}"><span>Bỏ chọn phòng chưa nhận.</span></c:if>
                                                    </p>
                                                </c:if>
                                                <button class="ob-button ob-primary" type="submit">Xác nhận nhận phòng</button>
                                            </div>
                                        </form>
                                    </c:when>
                                </c:choose>
                            </section>
                        </c:if>
                        <c:if test="${operations.stayChargesAvailable and not summary.legacyOnline and summary.status eq 'checked_in'}">
                            <c:url var="stayChargeUrl" value="/stay-charges"><c:param name="bookingId" value="${summary.bookingId}"/></c:url>
                            <section class="ob-panel">
                                <h2>Phụ phí lưu trú</h2>
                                <a class="ob-button ob-secondary" href="${stayChargeUrl}">Mở bảng kê phụ phí</a>
                            </section>
                        </c:if>
                        <c:if test="${not operations.stayChargesAvailable and summary.offline and summary.status eq 'checked_in'}">
                            <section class="ob-panel">
                                <h2>Thêm khoản phát sinh</h2>
                                <form method="post" action="${pageContext.request.contextPath}/counter-payment" class="oc-form">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="paymentKey" value="${paymentKey}">
                                    <input type="hidden" name="action" value="charge">
                                    <label><span>Nội dung</span><input class="ob-input" name="description" maxlength="500" required></label>
                                    <label><span>Số tiền (VND)</span><input class="ob-input" name="amount" type="number" min="1" max="1000000000" step="1" required></label>
                                    <button type="submit" class="ob-button ob-primary">Thêm khoản phát sinh</button>
                                </form>
                            </section>
                        </c:if>
                        <c:if test="${summary.offline and (summary.status eq 'pending' or summary.status eq 'confirmed')}"><section class="ob-panel"><h2><span>Hủy / ghi nhận khách không đến</span></h2><p class="ob-note"><span>Trước ngày nhận: hoàn toàn bộ. Từ ngày nhận: giữ lại tối đa tỷ lệ cọc</span> ${summary.depositPercent}%.</p><form method="post" action="${pageContext.request.contextPath}/counter-payment" class="oc-form">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="paymentKey" value="${paymentKey}">
                                    <input type="hidden" name="action" value="cancel">
                                    <label><span>Lý do</span><textarea class="ob-input" name="reason" maxlength="255" required></textarea></label>
                                    <label class="oc-check"><input type="checkbox" required> <span>Đã thông báo chính sách hủy cho khách.</span></label><button type="submit" class="ob-button ob-secondary"><span>Hủy / ghi nhận khách không đến</span></button></form></section></c:if>
                        <c:if test="${not empty operations.refunds}"><section class="ob-panel"><h2><span>Xác nhận đã chi tiền hoàn</span></h2><c:forEach items="${operations.refunds}" var="refund"><p><span>Cần hoàn</span>: <strong><fmt:formatNumber value="${refund.Amount}"/> VND</strong> · <c:out value="${refund.Status}"/></p>
                                    <c:if test="${refund.Status eq 'pending'}"><form method="post" action="${pageContext.request.contextPath}/counter-payment" class="oc-form">
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <input type="hidden" name="paymentKey" value="${paymentKey}">
                                            <input type="hidden" name="action" value="refund">
                                            <label><span>Phương thức</span><select class="ob-input" name="method"><option value="cash"><span>Tiền mặt</span></option><option value="bank_transfer"><span>Chuyển khoản đã đối chiếu</span></option></select></label>
                                            <label><span>Mã giao dịch ngân hàng</span><input class="ob-input" name="reference" maxlength="100" autocomplete="off"></label><p class="ob-note"><span>Bắt buộc với chuyển khoản. Đối chiếu tiền thực nhận; ảnh chuyển khoản chưa phải xác nhận.</span></p><label class="oc-check"><input type="checkbox" required> <span>Khách đã thực sự nhận tiền hoàn.</span></label><button type="submit" class="ob-button ob-primary"><span>Xác nhận đã chi tiền hoàn</span></button></form></c:if></c:forEach></section></c:if>
                        <%@ include file="room-operation-links.jspf" %>
                        <c:if test="${not summary.legacyOnline and summary.status eq 'checked_in' and not empty operations.departureStates}">
                            <section class="ob-panel"><h2>Trả phòng</h2><p class="ob-note">Phòng đang được xử lý theo hồ sơ bàn giao.</p>
                                <c:forEach var="r" items="${operations.rooms}"><c:if test="${not empty operations.departureStates[r.BookingDetailID]}"><a class="ob-button ob-secondary" href="<c:url value='/departure-follow-up'/>#room-departure-${r.BookingDetailID}">Tiếp tục bàn giao phòng #${r.RoomNumber}</a></c:if></c:forEach>
                            </section>
                        </c:if>
                        <c:if test="${not summary.legacyOnline and summary.status eq 'checked_in' and empty operations.departureStates
                                                  and (summary.offline or summary.remaining le 0)}"><section class="ob-panel"><h2><span>Trả phòng</span></h2><p class="ob-note"><span>Thu đủ công nợ trước khi trả phòng. Trả sớm không tự giảm tiền phòng; xác nhận phụ thu ở trễ trước khi trả.</span></p><form method="post" action="${pageContext.request.contextPath}/counter-payment" class="oc-form">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="paymentKey" value="${paymentKey}">
                                    <input type="hidden" name="action" value="check_out">
                                    <c:if test="${operations.earlyCheckout}">
                                        <div class="oc-message">Khách trả phòng trước ngày đã đặt. Tổng tiền phòng giữ nguyên theo chính sách; cần thu đủ các khoản phát sinh trước khi trả.</div>
                                        <label class="oc-check"><input type="checkbox" name="earlyCheckoutAccepted" value="yes" required> Đã thông báo và khách đồng ý chính sách trả sớm không tự giảm hoặc hoàn tiền phòng.</label>
                                        </c:if>
                                    <c:choose>
                                        <c:when test="${not lateCheckout.handedOver and (lateCheckout.overdue or lateCheckout.approved)}">
                                            <p class="ob-note"><a href="#late-checkout">Ghi nhận bàn giao</a> trước khi trả phòng.</p>
                                            <button type="button" class="ob-button ob-primary" disabled>Trả phòng</button>
                                        </c:when>
                                        <c:when test="${lateCheckout.handedOver and summary.remaining gt 0}">
                                            <p class="ob-note"><a href="#counter-balance">Thu đủ công nợ</a> trước khi trả phòng.</p>
                                            <button type="button" class="ob-button ob-primary" disabled>Trả phòng</button>
                                        </c:when>
                                        <c:otherwise><button type="submit" class="ob-button ob-primary">Trả phòng</button></c:otherwise>
                                    </c:choose></form></section></c:if>
                    </div></c:if>
                <%@include file="departure-completion.jspf"%>
                <details class="ob-panel oc-history"><summary><span>Lịch sử thao tác</span></summary>
                    <div class="oc-table"><table><thead><tr><th><span>Thao tác</span></th><th><span>Nội dung</span></th><th><span>Số tiền (VND)</span></th><th><span>Nhân viên</span></th><th>Giờ Việt Nam (UTC+7)</th></tr></thead><tbody>
                                <c:forEach items="${operations.events}" var="event"><tr><td><c:choose>
                                                <c:when test="${event.Action eq 'update_arrived_guests'}">Cập nhật số khách đã đến</c:when>
                                                <c:otherwise><span><c:out value="${counterActions[event.Action]}" default="${event.Action}"/></span></c:otherwise>
                                            </c:choose></td><td><c:out value="${event.Note}"/></td><td><fmt:formatNumber value="${event.Amount}"/></td><td><c:out value="${event.Actor}"/></td><td><c:out value="${event.CreatedAtVietnam}"/></td></tr></c:forEach>
                                </tbody></table></div></details>
                    <details class="ob-panel oc-history"><summary><span>Phiếu thu</span></summary><div class="oc-table"><table><thead><tr><th>Mã</th><th><span>Số tiền (VND)</span></th><th><span>Phương thức</span></th><th><span>Mã giao dịch ngân hàng</span></th><th><span>Trạng thái</span></th><th><span>Đã hoàn</span></th></tr></thead><tbody>
                                <c:forEach items="${operations.payments}" var="payment"><tr><td>${payment.PaymentID}</td><td><fmt:formatNumber value="${payment.Amount}"/></td><td><c:out value="${payment.PaymentMethod}"/></td><td><c:out value="${payment.TransactionCode}"/><br><c:out value="${payment.CounterReference}"/></td><td><c:out value="${payment.PaymentStatus}"/></td><td><fmt:formatNumber value="${payment.RefundedAmount}"/></td></tr></c:forEach>
                                </tbody></table></div></details>
            </main><%@include file="/WEB-INF/include/footer.jsp"%></div>
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/cash-confirm.css?v=1">
        <script defer src="${pageContext.request.contextPath}/assets/js/offline-counter.js?v=static-qr-1"></script>
        <c:if test="${not empty lateCheckout}">
            <script defer src="<c:url value='/assets/js/late-checkout.js?v=workflow-1'/>"></script>
        </c:if>
    <script defer src="<c:url value='/assets/js/booking-workflow.js?v=2'/>"></script>
</body></html>
