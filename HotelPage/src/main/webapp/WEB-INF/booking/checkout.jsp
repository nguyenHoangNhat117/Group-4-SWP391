<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!DOCTYPE html>
<html class="stay-page" lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Xác nhận đặt phòng</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/general.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/room-checkout.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=2'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/booking-journey.css?v=2'/>">
</head>
<body class="body-wrapper booking-journey">
    <%@ include file="../include/header.jsp" %>
    <main class="stay-content">
      <div class="container stay-shell">
        <c:url var="stayUrl" value="/details">
            <c:param name="roomTypeId" value="${roomType.id}"/>
            <c:param name="checkIn" value="${checkIn}"/>
            <c:param name="checkOut" value="${checkOut}"/>
            <c:param name="quantity" value="${quantity}"/>
            <c:param name="guests" value="${guests}"/>
        </c:url>
        <a href="${stayUrl}" class="stay-back"><i class="bi bi-arrow-left" aria-hidden="true"></i> <span>Quay lại chi tiết hạng phòng</span></a>
        <header class="booking-page-header">
            <h1 class="booking-page-title">Xác nhận đặt phòng</h1>
            <c:set var="bookingStep" value="confirm"/>
            <%@ include file="booking-progress.jspf" %>
        </header>
        <div class="row g-4">
            <aside class="col-lg-5 order-lg-2">
                <div class="stay-panel stay-summary p-3 p-md-4">
                    <h2 class="h4 fw-bold mb-3"><c:out value="${roomType.name}"/></h2>
                    <p class="checkout-stay-meta mb-2">
                        <span><i class="bi bi-door-open" aria-hidden="true"></i> <span>Số phòng</span> <strong>${quantity}</strong></span>
                        <span><i class="bi bi-people" aria-hidden="true"></i> <span>Tổng số khách</span> <strong>${guests}</strong></span>
                    </p>
                    <p class="stay-dates flex-wrap"><i class="bi bi-calendar3" aria-hidden="true"></i>
                        <ui:stayDateTime date="${checkIn}" arrival="${true}"/>
                        <span aria-hidden="true">&rarr;</span>
                        <ui:stayDateTime date="${checkOut}" arrival="${false}"/>
                    </p>
                    <dl class="mb-0" aria-live="polite">
                        <div><dt><span>Tổng chi phí lưu trú</span></dt>
                            <dd><ui:money amount="${total}"/></dd></div>
                        <div class="checkout-due-row"><dt><span>Số tiền thanh toán ngay</span></dt>
                            <dd id="checkout-due"><ui:money amount="${initialDue}"/></dd></div>
                        <div><dt><span>Còn lại, thanh toán trực tiếp tại khách sạn</span></dt>
                            <dd id="checkout-balance"><ui:money amount="${initialBalance}"/></dd></div>
                    </dl>
                </div>
            </aside>
            <div class="col-lg-7">
                <c:if test="${paymentChoiceError}"><p class="alert alert-warning" role="alert"><span>Phương thức hoặc voucher vừa chọn không khả dụng. Vui lòng chọn lại.</span></p></c:if>
                <c:if test="${not empty paymentError}">
                    <p class="alert alert-warning" role="alert">
                        <c:choose>
                            <c:when test="${paymentError == 'online-not-configured'}"><span>Thanh toán QR chưa được cấu hình. Vui lòng thử lại sau.</span></c:when>
                            <c:when test="${paymentError == 'invalid-discount'}"><span>Phương thức hoặc voucher vừa chọn không khả dụng. Vui lòng chọn lại.</span></c:when>
                            <c:otherwise><span>Chưa mở được trang thanh toán QR. Bạn có thể thử lại với đơn này.</span></c:otherwise>
                        </c:choose>
                    </p>
                </c:if>
                <c:if test="${paymentSubmitted}">
                    <div class="alert alert-info" role="status">
                        <p class="mb-2"><span>Yêu cầu thanh toán đã được gửi. Xem trạng thái hiện tại trong lịch sử đặt phòng.</span></p>
                        <a href="<c:url value='/history?view=bookings'/>"><span>Xem lịch sử đặt phòng</span></a>
                    </div>
                </c:if>
                <c:if test="${!paymentSubmitted}">
                <form id="checkout-form" class="stay-panel p-3 p-md-4" action="<c:url value='/checkout'/>" method="post" data-total="${total}">
                    <input type="hidden" name="action" value="confirm">
                    <input type="hidden" name="draft" value="${draftToken}">
                    <input type="hidden" name="csrfToken" value="${checkoutCsrfToken}">
                    <c:if test="${contactError}"><p class="alert alert-warning" role="alert"><span>Vui lòng nhập đầy đủ họ tên, số điện thoại hợp lệ, email và quốc gia của người đại diện.</span></p></c:if>
                    <fieldset class="mb-4">
                        <legend class="h5 stay-form-heading"><span>Người đại diện</span></legend>
                        <%@ include file="booking-contact-fields.jspf" %>
                    </fieldset>
                    <fieldset class="border-top pt-4">
                        <legend class="h5 stay-form-heading"><i class="bi bi-credit-card me-2" aria-hidden="true"></i><span>Thông tin thanh toán</span></legend>
                        <div class="mb-3">
                            <label for="payment-plan" class="form-label booking-select-label"><span>Phương thức thanh toán</span></label>
                            <select id="payment-plan" name="payment-plan" class="form-select booking-select" required
                                    aria-describedby="${canDeposit ? '' : 'deposit-note'}">
                                <option value="deposit" ${canDeposit ? '' : 'disabled'}>Đặt cọc bằng ví (50%)</option>
                                <option value="transfer" ${!canDeposit || selectedPlan == 'transfer' ? 'selected' : ''}>Thanh toán bằng ví (100%)</option>
                            </select>
                            <div id="deposit-note" class="form-text" ${canDeposit ? 'hidden' : ''}><span>Số tiền hiện tại không đủ điều kiện chia thành hai lần thanh toán. Bạn có thể thanh toán toàn bộ hoặc đổi voucher.</span></div>
                        </div>
                        <div class="mb-4">
                            <label for="discount-code" class="form-label booking-select-label"><span>Mã giảm giá</span></label>
                            <select id="discount-code" name="discount-code" class="form-select booking-select">
                                <option value="">Không áp dụng voucher</option>
                                <c:forEach var="voucher" items="${voucherTotals}">
                                    <option value="<c:out value='${voucher.key}'/>" data-total="${voucher.value}"
                                            ${selectedVoucher == voucher.key ? 'selected' : ''}>
                                        <c:out value="${voucher.key}"/> · <ui:money amount="${total - voucher.value}"/>
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                    </fieldset>
                    <%@ include file="booking-consent.jspf" %>
                    <button class="btn booking-primary w-100" type="submit"><span>Xác nhận thanh toán</span></button>
                </form>
                </c:if>
                <div class="stay-panel stay-policy p-3 p-md-4 mt-4">
                    <h2 class="h5"><span>Chính sách đặt cọc và hoàn hủy</span></h2>
                    <c:set var="policyCheckIn" value="${checkIn}"/>
                    <c:set var="policyCheckOut" value="${checkOut}"/>
                    <ul class="mb-0">
                        <%@ include file="booking-policy-items.jspf" %>
                    </ul>
                </div>
            </div>
        </div>
      </div>
    </main>
    <%@ include file="../include/footer.jsp" %>
    <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
    <script src="<c:url value='/assets/js/room-checkout.js?v=4'/>" defer></script>
</body>
</html>
