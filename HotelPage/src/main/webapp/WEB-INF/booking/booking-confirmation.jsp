<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html class="confirmation-page" lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Xác nhận đặt phòng</title>
        <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=4'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-confirmation.css?v=13'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-journey.css?v=2'/>">
    </head>
    <body class="body-wrapper">
        <%@ include file="../include/header.jsp" %>
        <main class="confirmation-content booking-journey">
            <div class="confirmation-shell container">
                <header class="booking-page-header">
                    <h1 class="booking-page-title">Xác nhận đặt phòng</h1>
                    <c:set var="bookingStep" value="confirm"/>
                    <%@ include file="booking-progress.jspf" %>
                </header>
                <c:if test="${not empty pendingBookingId}">
                    <c:url var="pendingPaymentUrl" value="/payment"><c:param name="bookingId" value="${pendingBookingId}"/></c:url>
                    <c:url var="pendingCancellationUrl" value="/history/cancel-booking">
                        <c:param name="id" value="${pendingBookingId}"/>
                        <c:param name="returnDraft" value="${confirmationDraft.token}"/>
                    </c:url>
                    <div class="alert alert-warning" role="alert">
                        Đơn #${pendingBookingId} đang chờ thanh toán. Vui lòng thanh toán hoặc hủy đơn này trước khi đặt thêm.
                        <a class="alert-link ms-2" href="<c:out value='${pendingPaymentUrl}'/>">Quay lại thanh toán</a>
                        <a class="alert-link ms-2" href="<c:out value='${pendingCancellationUrl}'/>">Hủy đơn đang chờ</a>
                    </div>
                </c:if>
                <c:if test="${reviewQuote}">
                    <div class="alert alert-warning" role="alert">
                        <strong>Vui lòng kiểm tra lại giá trước khi thanh toán.</strong>
                        <c:choose>
                            <c:when test="${not empty previousTotal}">
                                <div>Tổng tiền trước đó <ui:money amount="${previousTotal}"/> · Tổng mới <ui:money amount="${payableTotal}"/></div>
                                <div>Trả ngay trước đó <ui:money amount="${previousDue}"/> · Trả ngay theo giá mới <ui:money amount="${paymentDue}"/></div>
                            </c:when>
                            <c:otherwise>Thông tin trên trang trước đã cũ hoặc chưa khớp với lựa chọn của bạn.</c:otherwise>
                        </c:choose>
                        <c:if test="${voucherError}"><div>Mã giảm giá không còn áp dụng được. Tổng mới chưa trừ voucher.</div></c:if>
                        <div>Chưa trừ tiền ví. Hãy kiểm tra lựa chọn bên dưới và xác nhận lại.</div>
                    </div>
                </c:if>
                <c:if test="${not empty selectionConflict}">
                    <div class="alert alert-warning" role="alert">
                        <c:choose>
                            <c:when test="${selectionConflict.reason == 'stock'}">
                                <c:out value="${selectionConflict.roomName}"/> <span>vừa có người giữ chỗ, hiện còn</span>
                                <strong>${selectionConflict.available}</strong> <span>phòng</span>.
                            </c:when>
                            <c:when test="${selectionConflict.reason == 'price'}"><span>Giá phòng đã thay đổi. Quay lại chọn phòng để kiểm tra giá mới.</span></c:when>
                            <c:when test="${selectionConflict.reason == 'capacity'}"><span>Số khách hoặc nhóm tuổi không phù hợp với sức chứa của phòng. Hãy chọn thêm phòng hoặc đổi hạng phòng.</span></c:when>
                            <c:when test="${selectionConflict.reason == 'children'}"><span>Số trẻ em vượt giới hạn của các phòng đã chọn. Hãy chọn thêm phòng hoặc đổi hạng phòng.</span></c:when>
                            <c:otherwise><span>Vui lòng kiểm tra số phòng và sức chứa.</span></c:otherwise>
                        </c:choose>
                        <a class="alert-link ms-2" href="<c:url value='/room'/>"><span>Quay lại chọn phòng</span></a>
                    </div>
                </c:if>
                <c:if test="${confirmationUnavailable}">
                    <div class="alert alert-warning" role="alert"><span>Chưa thể xác nhận đặt phòng. Thông tin bạn đã nhập vẫn còn trên trang. Vui lòng thử lại.</span></div>
                </c:if>

                <dl class="confirmation-stay" aria-label="Thông tin kỳ lưu trú">
                    <div>
                        <dt><span>Nhận phòng</span></dt>
                        <dd>
                            <c:choose>
                                <c:when test="${sameDayAfterCheckIn}">
                                    <time datetime="${confirmationDraft.checkIn}T${HotelStayHours.checkInLabel()}">
                                        ${confirmationDraft.checkIn.format(DateTimeFormatter.ofPattern('dd/MM/uuuu'))}
                                        &middot; Từ ${HotelStayHours.checkInLabel()}
                                    </time>
                                </c:when>
                                <c:otherwise><ui:stayDateTime date="${confirmationDraft.checkIn}" arrival="${true}"/></c:otherwise>
                            </c:choose>
                        </dd>
                    </div>
                    <div>
                        <dt><span>Trả phòng</span></dt>
                        <dd><ui:stayDateTime date="${confirmationDraft.checkOut}" arrival="${false}"/></dd>
                    </div>
                    <div>
                        <dt><span>Số đêm</span></dt>
                        <dd>${confirmationDraft.nights} <span>đêm</span></dd>
                    </div>
                    <div class="confirmation-stay-guests">
                        <dt><span>Tổng khách</span></dt>
                        <dd>
                            <span>${confirmationDraft.adults} <span>người lớn</span></span>
                            <span>${confirmationDraft.children} <span>trẻ em</span></span>
                            <span>${confirmationDraft.infants} <span>bé dưới 2 tuổi</span></span>
                        </dd>
                    </div>
                </dl>

                <form class="confirmation-layout" id="booking-confirmation-form" method="post" action="<c:url value='/booking-confirmation'/>"
                      data-total="${confirmationDraft.total}" data-conflict="${not empty selectionConflict}">
                    <%-- Enter in contact fields must never trigger the first removal. --%>
                    <button type="submit" hidden disabled></button>
                    <input type="hidden" name="draft" value="${confirmationDraft.token}">
                    <input type="hidden" name="quoteId" value="${quoteId}">
                    <input type="hidden" name="quotedDue" value="${quotedDue}">
                    <input type="hidden" name="csrfToken" value="${confirmationCsrfToken}">
                    <input type="hidden" name="action" value="confirm">
                    <div class="confirmation-main">
                        <fieldset class="confirmation-card confirmation-contact" aria-labelledby="confirmation-contact-title">
                            <legend class="confirmation-section-title" id="confirmation-contact-title">
                                <i class="bi bi-person" aria-hidden="true"></i><span>Thông tin người đại diện</span>
                            </legend>
                            <c:if test="${contactError}">
                                <p class="alert alert-warning" role="alert"><span>Vui lòng nhập đầy đủ họ tên, số điện thoại hợp lệ và email của người đại diện.</span></p>
                            </c:if>
                            <c:set var="showConfirmationRequiredMarks" value="${true}"/>
                            <%@ include file="booking-contact-fields.jspf" %>
                        </fieldset>

                        <section class="confirmation-card" aria-labelledby="confirmation-rooms-title">
                            <h2 class="confirmation-section-title" id="confirmation-rooms-title">
                                <i class="bi bi-door-open" aria-hidden="true"></i><span>Phòng đã chọn</span>
                            </h2>
                            <ul class="confirmation-rooms list-unstyled mb-0" role="list">
                                <c:forEach var="line" items="${confirmationDraft.rooms}">
                                    <li class="confirmation-room">
                                        <div class="confirmation-room-heading">
                                            <h3><c:out value="${line.name}"/></h3>
                                            <span>${line.quantity} <span>phòng</span></span>
                                            <div class="confirmation-room-subtotal">
                                                <span><span>Thành tiền</span></span>
                                                <strong><ui:money amount="${line.nightlyTotal * confirmationDraft.nights}"/></strong>
                                            </div>
                                        </div>
                                        <c:if test="${not empty includedEquipment[line.typeId]}">
                                            <details class="confirmation-included-equipment">
                                                <summary class="confirmation-disclosure">
                                                    <span><i class="bi bi-check2-circle" aria-hidden="true"></i><span>Thiết bị có sẵn trong mỗi phòng (${fn:length(includedEquipment[line.typeId])})</span></span>
                                                </summary>
                                                <ul class="confirmation-included-list list-unstyled mb-0">
                                                    <c:forEach var="device" items="${includedEquipment[line.typeId]}">
                                                        <li>
                                                            <span class="confirmation-equipment-name"><c:out value="${device.Name}"/></span>
                                                            <span class="confirmation-equipment-quantity">&times;${device.Quantity}</span>
                                                        </li>
                                                    </c:forEach>
                                                </ul>
                                            </details>
                                        </c:if>
                                        <ul class="confirmation-parties list-unstyled mb-0" role="list">
                                            <c:forEach var="party" items="${line.parties}" varStatus="roomIndex">
                                                <li class="confirmation-party">
                                                    <div>
                                                        <strong><span>Phòng</span> ${roomIndex.count}</strong>
                                                        <p>${party.adults} <span>người lớn</span> &middot;
                                                            ${party.children} <span>trẻ em</span> &middot;
                                                            ${party.infants} <span>bé dưới 2 tuổi</span></p>
                                                        <c:if test="${line.surcharge(party) > 0}">
                                                            <p>Phụ thu khách / đêm: <ui:money amount="${line.surcharge(party)}"/></p>
                                                        </c:if>
                                                    </div>
                                                    <span class="confirmation-nightly">
                                                        <strong><ui:money amount="${line.nightly(party)}"/></strong> / <span>đêm</span>
                                                        <button type="submit" class="confirmation-remove" name="remove-room"
                                                                value="${line.typeId}:${roomIndex.count}" formnovalidate
                                                                aria-label="Bỏ phòng ${roomIndex.count} – <c:out value='${line.name}'/>">Bỏ phòng</button>
                                                    </span>
                                                </li>
                                            </c:forEach>
                                        </ul>
                                    </li>
                                </c:forEach>
                            </ul>
                        </section>
                    </div>

                    <section class="confirmation-card confirmation-payment" aria-labelledby="confirmation-payment-title">
                        <h2 class="confirmation-section-title" id="confirmation-payment-title">
                            <i class="bi bi-credit-card" aria-hidden="true"></i><span>Thông tin thanh toán</span>
                        </h2>
                        <div class="confirmation-payment-fields">
                            <div>
                                <label class="form-label booking-select-label" for="payment-plan"><span>Phương thức thanh toán</span></label>
                                <select id="payment-plan" name="payment-plan" class="form-select booking-select"
                                        aria-invalid="${paymentChoiceError eq true}" required>
                                    <option value="deposit" ${canDeposit ? '' : 'disabled'} ${selectedPlan == 'deposit' ? 'selected' : ''}>Đặt cọc 50% (qua ví)</option>
                                    <option value="transfer" ${selectedPlan == 'transfer' ? 'selected' : ''}>Thanh toán toàn bộ 100% (qua ví)</option>
                                </select>
                                <c:if test="${paymentChoiceError}"><p class="confirmation-field-note text-danger" role="alert"><span>Phương thức hoặc voucher vừa chọn không khả dụng. Vui lòng chọn lại.</span></p></c:if>
                            </div>
                            <div>
                                <label class="form-label booking-select-label" for="discount-code"><span>Mã giảm giá</span></label>
                                <select id="discount-code" name="discount-code" class="form-select booking-select" aria-invalid="${voucherError eq true}">
                                    <option value=""><span>Không áp dụng voucher</span></option>
                                    <c:forEach var="voucher" items="${voucherTotals}">
                                        <option value="<c:out value='${voucher.key}'/>" data-total="${voucher.value}"
                                                ${selectedVoucher == voucher.key ? 'selected' : ''}>
                                            <c:out value="${voucher.key}"/> &middot; <span>Trừ</span>
                                            <ui:money amount="${confirmationDraft.total - voucher.value}"/>
                                        </option>
                                    </c:forEach>
                                </select>
                                <c:if test="${empty voucherTotals}"><p class="confirmation-field-note"><span>Hiện không có mã giảm giá phù hợp với đơn này.</span></p></c:if>
                                <c:if test="${voucherError}"><p class="confirmation-field-note text-danger" role="alert"><span>Mã giảm giá đã hết lượt hoặc thay đổi. Vui lòng kiểm tra lại số tiền và chọn mã khác.</span></p></c:if>
                            </div>
                        </div>
                        <dl class="confirmation-totals">
                            <div><dt><span>Tiền phòng</span></dt><dd><ui:money amount="${confirmationDraft.roomTotal}"/></dd></div>
                            <div id="confirmation-discount-row" class="confirmation-discount" ${discountAmount == 0 ? 'hidden' : ''}>
                                <dt>Mã giảm giá: <span id="confirmation-voucher-code"><c:out value="${selectedVoucher}"/></span></dt>
                                <dd id="confirmation-discount">&minus;<ui:money amount="${discountAmount}"/></dd>
                            </div>
                            <div class="confirmation-total">
                                <dt><span>Tổng tiền đơn</span></dt>
                                <dd id="confirmation-total" aria-live="polite"><ui:money amount="${payableTotal}"/></dd>
                            </div>
                            <div class="confirmation-due">
                                <dt><span>Số tiền thanh toán ngay</span></dt>
                                <dd id="confirmation-due" aria-live="polite"><ui:money amount="${paymentDue}"/></dd>
                            </div>
                        </dl>
                        <p id="confirmation-deposit-rounding" class="confirmation-field-note"
                           ${selectedPlan == 'deposit' and payableTotal % 2 != 0 ? '' : 'hidden'}>
                            <span>Tiền cọc được làm tròn lên đến 1 đồng. Phần còn lại bằng tổng tiền đơn trừ số tiền đã cọc.</span>
                        </p>
                        <c:choose>
                            <c:when test="${not empty confirmationWalletBalance}">
                                <div id="confirmation-wallet" class="confirmation-wallet"
                                     data-balance="${confirmationWalletBalance}" data-minimum-top-up="${confirmationMinimumTopUp}">
                                    <dl class="confirmation-wallet-balance">
                                        <dt><span>Số dư ví hiện tại</span></dt>
                                        <dd><ui:money amount="${confirmationWalletBalance}"/></dd>
                                    </dl>
                                    <div role="status" aria-atomic="true">
                                        <p class="confirmation-wallet-ready" data-wallet-ready ${confirmationWalletShortfall > 0 ? 'hidden' : ''}>
                                            <i class="bi bi-check-circle" aria-hidden="true"></i>
                                            <span>Số dư đủ để thanh toán.</span>
                                        </p>
                                        <div class="confirmation-wallet-warning" data-wallet-warning ${confirmationWalletShortfall == 0 ? 'hidden' : ''}>
                                            <p><i class="bi bi-exclamation-triangle" aria-hidden="true"></i>
                                                <span>Số tiền còn thiếu</span>
                                                <strong data-wallet-shortfall><ui:money amount="${confirmationWalletShortfall}"/></strong>
                                            </p>
                                            <p data-wallet-minimum ${confirmationWalletShortfall lt confirmationMinimumTopUp ? '' : 'hidden'}>
                                                <span>Số tiền cần nạp tối thiểu</span>
                                                <strong><ui:money amount="${confirmationMinimumTopUp}"/></strong>
                                            </p>
                                            <p><span>Xác nhận đặt phòng bên dưới để tạo mã QR nạp số tiền còn thiếu.</span></p>
                                        </div>
                                    </div>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <p class="confirmation-field-note"><span>Chưa xem được số dư ví. Hệ thống sẽ kiểm tra lại khi bạn xác nhận.</span></p>
                            </c:otherwise>
                        </c:choose>
                        <details class="confirmation-policy">
                            <summary class="confirmation-disclosure"><span>Điều khoản đặt và hủy phòng</span></summary>
                            <c:set var="policyCheckIn" value="${confirmationDraft.checkIn}"/>
                            <c:set var="policyCheckOut" value="${confirmationDraft.checkOut}"/>
                            <div class="policy-body">
                                <ul class="policy-stay">
                                    <%@ include file="booking-policy-items.jspf" %>
                                </ul>
                                <div class="policy-fees">
                                    <strong>Phụ thu khách lưu trú</strong>
                                    <ul>
                                        <li>Trẻ dưới 2 tuổi được miễn phí.</li>
                                        <li>Trẻ từ 2 đến 11 tuổi phụ thu <strong>10%</strong> giá phòng gốc mỗi đêm, kể cả khi đặt trước.</li>
                                        <li>Mỗi người lớn đăng ký thêm sau khi nhận phòng phụ thu <strong>20%</strong> mỗi đêm.</li>
                                        <li>Khách đã đăng ký đến sau không mất thêm phí.</li>
                                    </ul>
                                </div>
                            </div>
                        </details>
                        <div class="confirmation-consent">
                            <%@ include file="booking-consent.jspf" %>
                        </div>
                        <button class="btn booking-primary w-100" id="confirm-booking" type="submit" ${not empty selectionConflict ? 'disabled' : ''}>
                            <span data-confirm-label>
                                <c:choose>
                                    <c:when test="${confirmationWalletShortfall > 0}">Xác nhận &amp; tạo mã QR</c:when>
                                    <c:otherwise>Xác nhận &amp; Thanh toán</c:otherwise>
                                </c:choose>
                            </span><i class="bi bi-arrow-right" aria-hidden="true"></i>
                        </button>
                        <button class="btn confirmation-back" type="submit" name="back-to-rooms" value="yes" formnovalidate>
                            <i class="bi bi-arrow-left" aria-hidden="true"></i><span>Quay lại chọn phòng</span>
                        </button>
                    </section>
                </form>
            </div>
        </main>
        <%@ include file="../include/footer.jsp" %>
        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
        <script type="module" src="<c:url value='/assets/js/booking-confirmation.js?v=15'/>"></script>
    </body>
</html>
