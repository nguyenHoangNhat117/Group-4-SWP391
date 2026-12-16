<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="extensionUrl" value="/booking-management"/>
<c:set var="q" value="${stayExtensionQuote}"/>
<div class="ext-summary">
    <h3>${q.nights} đêm · <span>${q.fromLabel} → ${q.toLabel}</span></h3>
    <c:if test="${q.past gt 0}"><small>${q.past} đêm quá hạn · ${q.future} đêm mới</small></c:if>
    <c:set var="extSettled" value="${q.total le q.paid and q.total ge q.paid}"/>
    <c:set var="extMultiple" value="${q.lines.size() gt 1}"/>
    <article class="ext-slip" aria-labelledby="ext-slip-title">
        <div class="ext-slip-head">
            <h4 id="ext-slip-title">
                <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" stroke-linecap="round" aria-hidden="true">
                    <path d="M4 3h16v18l-4-2-4 2-4-2-4 2zM8 8h8M8 12h5"/>
                </svg>
                Phiếu tạm tính gia hạn
            </h4>
            <span>Đơn #${extensionBookingId}</span>
        </div>
        <div class="ext-slip-body">
            <c:forEach var="item" items="${q.lines}">
                <div class="ext-slip-row">
                    <strong>Phòng #${item.Room} · ${item.Adults} người lớn<c:if test="${item.Children gt 0}"> · ${item.Children} trẻ em</c:if><c:if test="${item.Infants gt 0}"> · ${item.Infants} em bé</c:if></strong>
                    <c:if test="${extMultiple or not extSettled}">
                        <b>+ <ui:money amount="${item.Cost}"/></b>
                    </c:if>
                </div>
                <c:if test="${q.nights gt 1 or item.Child gt 0}">
                    <small>${q.nights} đêm × <ui:money amount="${item.Base}"/>/đêm<c:if test="${item.Child gt 0}"> · Phụ thu khách <ui:money amount="${item.Child}"/>/đêm</c:if></small>
                </c:if>
            </c:forEach>
            <c:set var="extWaitingOnly" value="${q.balance lt 0 and q.waitingLeft gt 0 and q.waitingLeft le (0 - q.balance) and q.waitingLeft ge (0 - q.balance)}"/>
            <dl>
                <c:if test="${extMultiple and not extSettled}">
                    <div><dt>Tiền gia hạn</dt><dd><ui:money amount="${q.amount}"/></dd></div>
                </c:if>
                <c:choose>
                    <c:when test="${q.applied gt 0}">
                        <div><dt>Tiền dư dùng để gia hạn</dt><dd>− <ui:money amount="${q.applied}"/></dd></div>
                        <c:if test="${q.waitingLeft gt 0 and not extWaitingOnly}">
                            <div><dt>Còn chờ duyệt hoàn</dt><dd><ui:money amount="${q.waitingLeft}"/></dd></div>
                        </c:if>
                    </c:when>
                    <c:otherwise>
                        <div><dt>Tổng trước gia hạn<c:if test="${extSettled}"> · Đã thu đủ</c:if></dt><dd><ui:money amount="${q.total}"/></dd></div>
                        <c:if test="${not extSettled}">
                            <div><dt>Đã thu ròng</dt><dd><ui:money amount="${q.paid}"/></dd></div>
                        </c:if>
                        <div><dt>Tổng sau gia hạn</dt><dd><ui:money amount="${q.after}"/></dd></div>
                    </c:otherwise>
                </c:choose>
            </dl>
            <c:if test="${q.applied gt 0}">
                <details class="ext-breakdown">
                    <summary>Chi tiết thanh toán</summary>
                    <dl>
                        <div><dt>Tổng trước gia hạn</dt><dd><ui:money amount="${q.total}"/></dd></div>
                        <div><dt>Đã thu ròng</dt><dd><ui:money amount="${q.paid}"/></dd></div>
                        <div><dt>Tiền dư hiện có</dt><dd><ui:money amount="${q.surplus}"/></dd></div>
                        <c:if test="${q.waiting gt 0}">
                            <div><dt>Trong đó chờ duyệt hoàn</dt><dd><ui:money amount="${q.waiting}"/></dd></div>
                        </c:if>
                        <div><dt>Tổng sau gia hạn</dt><dd><ui:money amount="${q.after}"/></dd></div>
                    </dl>
                </details>
            </c:if>
        </div>
        <div class="ext-slip-due">
            <span>${extSettled ? 'Tiền gia hạn cần thu' : (extWaitingOnly ? 'Còn chờ duyệt hoàn' : q.balance lt 0 ? 'Tiền dư sau gia hạn' : 'Còn phải thu')}</span>
            <strong><ui:money amount="${q.balance lt 0 ? -q.balance : q.balance}"/></strong>
        </div>
    </article>
</div>
<form class="ext-confirm" action="${extensionUrl}" method="post">
    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
    <input type="hidden" name="booking-id" value="${extensionBookingId}">
    <input type="hidden" name="request-key" value="${q.key}">
    <c:if test="${q.late}"><label>Lý do gia hạn quá giờ<input name="reason" class="form-control" maxlength="180" required></label></c:if>
    <label class="ext-notice">
        <input type="checkbox" name="accepted" value="${q.applied gt 0 ? 'with-offset' : 'yes'}" required>
        <c:choose>
            <c:when test="${q.applied gt 0}">
                Khách đồng ý gia hạn và dùng <ui:money amount="${q.applied}"/> tiền dư chưa hoàn.
            </c:when>
            <c:otherwise>Khách đồng ý thời gian và giá gia hạn.</c:otherwise>
        </c:choose>
    </label>
    <div class="ext-controls">
        <button class="btn btn-outline-secondary" type="submit" name="action" value="stay-extension-edit" formnovalidate>Chọn lại</button>
        <button class="btn btn-primary" type="submit" name="action" value="stay-extension-confirm">Xác nhận gia hạn</button>
    </div>
</form>
