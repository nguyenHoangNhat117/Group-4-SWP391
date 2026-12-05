<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html class="confirmation-page" lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title><c:out value="${requestScope.i18n['room.booking.checkout.title']}"/></title>
        <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=4'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-confirmation.css?v=6'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=5'/>">
    </head>
    <body class="body-wrapper">
        <%@ include file="../include/header.jsp" %>
        <main class="confirmation-content">
            <div class="confirmation-shell container">
                <h1 class="confirmation-title"><ui:text key="room.booking.checkout.title"/></h1>
                <c:if test="${not empty selectionConflict}">
                    <div class="alert alert-warning" role="alert">
                        <c:choose>
                            <c:when test="${selectionConflict.reason == 'stock'}">
                                <c:out value="${selectionConflict.roomName}"/> <ui:text key="room.booking.confirm.stock"/>
                                <strong>${selectionConflict.available}</strong> <ui:text key="room.selection.roomUnit"/>.
                            </c:when>
                            <c:when test="${selectionConflict.reason == 'price'}"><ui:text key="room.booking.confirm.priceChanged"/></c:when>
                            <c:when test="${selectionConflict.reason == 'capacity'}"><ui:text key="room.selection.shortGuests"/></c:when>
                            <c:when test="${selectionConflict.reason == 'children'}"><ui:text key="room.selection.shortChildren"/></c:when>
                            <c:otherwise><ui:text key="room.selection.invalid"/></c:otherwise>
                        </c:choose>
                        <a class="alert-link ms-2" href="<c:url value='/room'/>"><ui:text key="room.booking.confirm.back"/></a>
                    </div>
                </c:if>
                <c:if test="${confirmationUnavailable}">
                    <div class="alert alert-warning" role="alert"><ui:text key="room.confirm.unavailable"/></div>
                </c:if>

                <dl class="confirmation-stay" aria-label="${requestScope.i18n['room.booking.confirm.stay']}">
                    <div>
                        <dt><ui:text key="history.bookings.detail.checkIn"/></dt>
                        <dd><ui:stayDateTime date="${confirmationDraft.checkIn}" arrival="${true}"/></dd>
                    </div>
                    <div>
                        <dt><ui:text key="history.bookings.detail.checkOut"/></dt>
                        <dd><ui:stayDateTime date="${confirmationDraft.checkOut}" arrival="${false}"/></dd>
                    </div>
                    <div>
                        <dt><ui:text key="history.bookings.detail.nights"/></dt>
                        <dd>${confirmationDraft.nights} <ui:text key="room.search.party.nights"/></dd>
                    </div>
                    <div class="confirmation-stay-guests">
                        <dt><ui:text key="room.selection.partyTotal"/></dt>
                        <dd>
                            <span>${confirmationDraft.adults} <ui:text key="room.selection.adultUnit"/></span>
                            <span>${confirmationDraft.children} <ui:text key="room.selection.childUnit"/></span>
                            <span>${confirmationDraft.infants} <ui:text key="room.selection.infantUnit"/></span>
                        </dd>
                    </div>
                </dl>

                <form class="confirmation-layout" id="booking-confirmation-form" method="post" action="<c:url value='/booking-confirmation'/>"
                      data-total="${confirmationDraft.total}" data-rental-days="${confirmationDraft.nights}" data-conflict="${not empty selectionConflict}">
                    <input type="hidden" name="draft" value="${confirmationDraft.token}">
                    <input type="hidden" name="csrfToken" value="${confirmationCsrfToken}">
                    <input type="hidden" name="action" value="confirm">
                    <%-- Keep Enter in a field from activating the first room's remove button. --%>
                    <button type="submit" hidden disabled></button>
                    <div class="confirmation-main">
                        <fieldset class="confirmation-card confirmation-contact" aria-labelledby="confirmation-contact-title">
                            <legend class="confirmation-section-title" id="confirmation-contact-title">
                                <i class="bi bi-person" aria-hidden="true"></i><ui:text key="room.confirm.contactTitle"/>
                            </legend>
                            <c:if test="${contactError}">
                                <p class="alert alert-warning" role="alert"><ui:text key="room.booking.contact.error"/></p>
                            </c:if>
                            <c:set var="showConfirmationRequiredMarks" value="${true}"/>
                            <%@ include file="booking-contact-fields.jspf" %>
                        </fieldset>

                        <section class="confirmation-card" aria-labelledby="confirmation-rooms-title">
                            <h2 class="confirmation-section-title" id="confirmation-rooms-title">
                                <i class="bi bi-door-open" aria-hidden="true"></i><ui:text key="room.confirm.roomsTitle"/>
                            </h2>
                            <ul class="confirmation-rooms list-unstyled mb-0" role="list">
                                <c:forEach var="line" items="${confirmationDraft.rooms}">
                                    <li class="confirmation-room">
                                        <div class="confirmation-room-heading">
                                            <h3><c:out value="${line.name}"/></h3>
                                            <span>${line.quantity} <ui:text key="room.selection.roomUnit"/></span>
                                            <div class="confirmation-room-subtotal">
                                                <span><ui:text key="room.confirm.lineTotal"/></span>
                                                <strong><ui:money amount="${line.nightlyTotal * confirmationDraft.nights}"/></strong>
                                            </div>
                                        </div>
                                        <ul class="confirmation-parties list-unstyled mb-0" role="list">
                                            <c:forEach var="party" items="${line.parties}" varStatus="roomIndex">
                                                <li class="confirmation-party">
                                                    <div>
                                                        <strong><ui:text key="room.confirm.roomOrdinal"/> ${roomIndex.count}</strong>
                                                        <p>${party.adults} <ui:text key="room.selection.adultUnit"/> &middot;
                                                            ${party.children} <ui:text key="room.selection.childUnit"/> &middot;
                                                            ${party.infants} <ui:text key="room.selection.infantUnit"/></p>
                                                        <c:if test="${line.extraChildren(party) > 0}">
                                                            <p><ui:text key="room.cart.childSurcharge"/> <ui:money amount="${line.surcharge(party)}"/></p>
                                                        </c:if>
                                                    </div>
                                                    <span class="confirmation-nightly">
                                                        <strong><ui:money amount="${line.nightly(party)}"/></strong> / <ui:text key="room.search.party.nights"/>
                                                    </span>
                                                    <c:set var="roomKey" value="${line.typeId}-${roomIndex.index}"/>
                                                    <c:set var="selectedEquipment" value="${confirmationDraft.equipmentByRoom[roomKey]}"/>
                                                    <c:if test="${not empty selectedEquipment}">
                                                        <c:set var="equipmentCount" value="${fn:length(selectedEquipment)}"/>
                                                        <div class="confirmation-room-equipment">
                                                            <h4><ui:text key="equipment.booking.selected"/></h4>
                                                            <ui:roomEquipmentList rentals="${selectedEquipment}" roomKey="${roomKey}" begin="${0}" end="${2}"/>
                                                            <c:if test="${equipmentCount > 3}">
                                                                <details class="confirmation-equipment-more">
                                                                    <summary class="confirmation-disclosure">
                                                                        <span class="equipment-more-label"><ui:text key="equipment.booking.showMore"/> (${equipmentCount - 3})</span>
                                                                        <span class="equipment-less-label"><ui:text key="equipment.booking.showLess"/></span>
                                                                    </summary>
                                                                    <ui:roomEquipmentList rentals="${selectedEquipment}" roomKey="${roomKey}" begin="${3}" end="${equipmentCount - 1}"/>
                                                                </details>
                                                            </c:if>
                                                        </div>
                                                    </c:if>
                                                </li>
                                            </c:forEach>
                                        </ul>
                                    </li>
                                </c:forEach>
                            </ul>
                        </section>
                        <%@ include file="rental-equipment.jspf" %>
                    </div>

                    <section class="confirmation-card confirmation-payment" aria-labelledby="confirmation-payment-title">
                        <h2 class="confirmation-section-title" id="confirmation-payment-title">
                            <i class="bi bi-credit-card" aria-hidden="true"></i><ui:text key="room.booking.payment.title"/>
                        </h2>
                        <div class="confirmation-payment-fields">
                            <div>
                                <label class="form-label booking-select-label" for="payment-plan"><ui:text key="room.checkout.method"/></label>
                                <select id="payment-plan" name="payment-plan" class="form-select booking-select"
                                        aria-invalid="${paymentChoiceError eq true}" required>
                                    <option value="deposit" ${canDeposit ? '' : 'disabled'} ${selectedPlan == 'deposit' ? 'selected' : ''}><ui:text key="room.checkout.deposit"/></option>
                                    <option value="transfer" ${selectedPlan == 'transfer' ? 'selected' : ''}><ui:text key="room.checkout.transfer"/></option>
                                </select>
                                <c:if test="${paymentChoiceError}"><p class="confirmation-field-note text-danger" role="alert"><ui:text key="room.checkout.choice.error"/></p></c:if>
                            </div>
                            <div>
                                <label class="form-label booking-select-label" for="discount-code"><ui:text key="room.checkout.discount"/></label>
                                <select id="discount-code" name="discount-code" class="form-select booking-select" aria-invalid="${voucherError eq true}">
                                    <option value=""><ui:text key="room.checkout.no.voucher"/></option>
                                    <c:forEach var="voucher" items="${voucherTotals}">
                                        <option value="<c:out value='${voucher.key}'/>" data-total="${voucher.value}"
                                                ${selectedVoucher == voucher.key ? 'selected' : ''}>
                                            <c:out value="${voucher.key}"/> &middot; <ui:text key="room.confirm.voucher.subtract"/>
                                            <ui:money amount="${confirmationDraft.total - voucher.value}"/>
                                        </option>
                                    </c:forEach>
                                </select>
                                <c:if test="${empty voucherTotals}"><p class="confirmation-field-note"><ui:text key="room.confirm.voucher.empty"/></p></c:if>
                                <c:if test="${voucherError}"><p class="confirmation-field-note text-danger" role="alert"><ui:text key="room.confirm.voucher.changed"/></p></c:if>
                            </div>
                        </div>
                        <dl class="confirmation-totals">
                            <div><dt><ui:text key="history.bookings.detail.roomTotal"/></dt><dd><ui:money amount="${confirmationDraft.roomTotal}"/></dd></div>
                            <c:if test="${not empty confirmationDraft.equipmentByRoom}">
                                <div><dt><ui:text key="equipment.booking.total"/></dt><dd><ui:money amount="${confirmationDraft.equipmentTotal}"/></dd></div>
                            </c:if>
                            <div id="confirmation-discount-row" class="confirmation-discount" ${discountAmount == 0 ? 'hidden' : ''}>
                                <dt><ui:text key="room.confirm.voucher.amount"/> <span id="confirmation-voucher-code"><c:out value="${selectedVoucher}"/></span></dt>
                                <dd id="confirmation-discount">&minus;<ui:money amount="${discountAmount}"/></dd>
                            </div>
                            <div class="confirmation-total">
                                <dt><ui:text key="room.confirm.orderTotal"/></dt>
                                <dd id="confirmation-total" aria-live="polite"><ui:money amount="${payableTotal}"/></dd>
                            </div>
                            <div class="confirmation-due">
                                <dt><ui:text key="room.checkout.due"/></dt>
                                <dd id="confirmation-due" aria-live="polite"><ui:money amount="${paymentDue}"/></dd>
                            </div>
                        </dl>
                        <p id="confirmation-deposit-rounding" class="confirmation-field-note"
                           ${selectedPlan == 'deposit' and payableTotal % 2 != 0 ? '' : 'hidden'}>
                            <ui:text key="room.checkout.deposit.rounding"/>
                        </p>
                        <c:choose>
                            <c:when test="${not empty confirmationWalletBalance}">
                                <div id="confirmation-wallet" class="confirmation-wallet"
                                     data-balance="${confirmationWalletBalance}" data-minimum-top-up="${confirmationMinimumTopUp}">
                                    <dl class="confirmation-wallet-balance">
                                        <dt><ui:text key="room.confirm.wallet.balance"/></dt>
                                        <dd><ui:money amount="${confirmationWalletBalance}"/></dd>
                                    </dl>
                                    <div role="status" aria-atomic="true">
                                        <p class="confirmation-wallet-ready" data-wallet-ready ${confirmationWalletShortfall > 0 ? 'hidden' : ''}>
                                            <i class="bi bi-check-circle" aria-hidden="true"></i>
                                            <ui:text key="room.confirm.wallet.enough"/>
                                        </p>
                                        <div class="confirmation-wallet-warning" data-wallet-warning ${confirmationWalletShortfall == 0 ? 'hidden' : ''}>
                                            <p><i class="bi bi-exclamation-triangle" aria-hidden="true"></i>
                                                <ui:text key="room.confirm.wallet.shortfall"/>
                                                <strong data-wallet-shortfall><ui:money amount="${confirmationWalletShortfall}"/></strong>
                                            </p>
                                            <p data-wallet-minimum ${confirmationWalletShortfall lt confirmationMinimumTopUp ? '' : 'hidden'}>
                                                <ui:text key="room.confirm.wallet.minimum"/>
                                                <strong><ui:money amount="${confirmationMinimumTopUp}"/></strong>
                                            </p>
                                            <p><ui:text key="room.confirm.wallet.qr"/></p>
                                        </div>
                                    </div>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <p class="confirmation-field-note"><ui:text key="room.confirm.wallet.unavailable"/></p>
                            </c:otherwise>
                        </c:choose>
                        <details class="confirmation-policy">
                            <summary class="confirmation-disclosure"><ui:text key="room.booking.consent.terms"/></summary>
                            <c:set var="policyCheckIn" value="${confirmationDraft.checkIn}"/>
                            <c:set var="policyCheckOut" value="${confirmationDraft.checkOut}"/>
                            <ul>
                                <%@ include file="booking-policy-items.jspf" %>
                            </ul>
                        </details>
                        <div class="confirmation-consent">
                            <%@ include file="booking-consent.jspf" %>
                        </div>
                        <button class="btn confirmation-submit w-100" id="confirm-booking" type="submit" ${not empty selectionConflict ? 'disabled' : ''}>
                            <ui:text key="room.confirm.pay"/><i class="bi bi-arrow-right" aria-hidden="true"></i>
                        </button>
                        <button class="btn confirmation-back" type="submit" name="back-to-rooms" value="yes" formnovalidate>
                            <i class="bi bi-arrow-left" aria-hidden="true"></i><ui:text key="room.booking.confirm.back"/>
                        </button>
                    </section>
                </form>
            </div>
        </main>
        <%@ include file="../include/footer.jsp" %>
        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
        <script type="module" src="<c:url value='/assets/js/booking-confirmation.js?v=10'/>"></script>
    </body>
</html>
