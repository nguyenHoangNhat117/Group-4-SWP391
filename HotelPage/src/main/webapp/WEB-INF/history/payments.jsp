<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<fmt:setLocale value="vi_VN" scope="page"/>
<c:url var="paymentHistoryUrl" value="/history">
    <c:param name="view" value="payments"/>
    <c:if test="${not ownHistory}">
        <c:param name="id" value="${historyCustomerId}"/>
    </c:if>
</c:url>
<c:set var="clearPaymentSearchUrl" value="${paymentHistoryUrl}"/>
<c:if test="${hasPaymentFilters}">
    <c:url var="paymentHistoryUrl" value="/history">
        <c:param name="view" value="payments"/>
        <c:if test="${not ownHistory}">
            <c:param name="id" value="${historyCustomerId}"/>
        </c:if>
        <c:if test="${not empty paymentSearch}"><c:param name="q" value="${paymentSearch}"/></c:if>
        <c:if test="${not empty paymentMethodFilter}"><c:param name="method" value="${paymentMethodFilter}"/></c:if>
        <c:if test="${not empty paymentStatusFilter}"><c:param name="status" value="${paymentStatusFilter}"/></c:if>
        <c:if test="${not empty paymentDateFilter}"><c:param name="date" value="${paymentDateFilter}"/></c:if>
    </c:url>
</c:if>
<c:url var="bookingHistoryUrl" value="/history">
    <c:param name="view" value="bookings"/>
    <c:if test="${not ownHistory}">
        <c:param name="id" value="${historyCustomerId}"/>
    </c:if>
</c:url>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Lịch sử thanh toán</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-modern.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/litepicker/dist/css/litepicker.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/payment-history.css?v=7'/>">
</head>
<body>
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>

    <main class="payment-history container" aria-labelledby="payment-history-title">
        <c:if test="${customerWorkspace}">
            <div class="guest-cover guest-panel"><h1 id="payment-history-title">Lịch sử thanh toán</h1></div>
        </c:if>
        <div class="payment-history-nav">
            <a class="payment-history-back" href="<c:url value='/'/>">
                <span aria-hidden="true">←</span> Về trang chủ
            </a>
            <div class="${customerWorkspace ? 'payment-history-shortcut' : 'payment-history-heading'}">
                <c:if test="${not customerWorkspace}">
                    <h1 id="payment-history-title"><span>Lịch sử thanh toán</span></h1>
                </c:if>
                <a class="payment-history-bookings-link" href="<c:out value='${bookingHistoryUrl}'/>">
                    <span>Lịch sử đặt phòng</span>
                    <span aria-hidden="true">→</span>
                </a>
            </div>
        </div>

        <form class="payment-history-search" method="get" action="<c:out value='${pageContext.request.contextPath}'/>/history" role="search"
              aria-labelledby="payment-search-label">
            <input type="hidden" name="view" value="payments">
            <c:if test="${not ownHistory}">
                <input type="hidden" name="id" value="${historyCustomerId}">
            </c:if>
            <div class="payment-history-search-field">
                <label id="payment-search-label" for="payment-search"><span>Tìm trong lịch sử thanh toán</span></label>
                <input class="form-control" id="payment-search" name="q" type="search" maxlength="100"
                       value="<c:out value='${paymentSearch}'/>"
                       placeholder="Mã đặt phòng, mã giao dịch hoặc mã giảm giá">
            </div>
            <div class="payment-history-filter">
                <label for="payment-method"><span>Phương thức</span></label>
                <select class="form-select" id="payment-method" name="method">
                    <option value="">Tất cả</option>
                    <c:forEach var="method" items="${paymentMethods}">
                        <option value="${method}" ${method == paymentMethodFilter ? 'selected' : ''}><c:out value="${paymentLabels[method]}"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="payment-history-filter">
                <label for="payment-status"><span>Trạng thái</span></label>
                <select class="form-select" id="payment-status" name="status">
                    <option value="">Tất cả</option>
                    <c:forEach var="status" items="${paymentStatuses}">
                        <option value="${status}" ${status == paymentStatusFilter ? 'selected' : ''}><c:out value="${paymentLabels[status]}"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="payment-history-filter">
                <label for="payment-date"><span>Ngày thanh toán</span></label>
                <input class="form-control" id="payment-date" name="date" type="date"
                       value="<c:out value='${paymentDateFilter}'/>" min="0001-01-01" max="9999-12-30">
            </div>
            <div class="payment-history-search-actions">
                <button class="btn payment-history-search-submit" type="submit"><span>Tìm kiếm</span></button>
                <c:if test="${hasPaymentFilters}">
                    <a class="payment-history-back payment-history-clear" href="<c:out value='${clearPaymentSearchUrl}'/>">
                        <span>Xóa tìm kiếm</span>
                    </a>
                </c:if>
            </div>
        </form>

        <c:choose>
            <c:when test="${paymentHistoryUnavailable}">
                <div class="payment-history-state" role="alert">
                    <p><span>Không tải được lịch sử thanh toán.</span></p>
                    <a class="btn btn-outline-secondary"
                       href="<c:out value='${paymentHistoryUrl}'/>&amp;page=${currentPage}">
                        <span>Thử lại</span>
                    </a>
                </div>
            </c:when>
            <c:when test="${empty payments}">
                <div class="payment-history-state">
                    <p class="mb-0">
                        <c:choose>
                            <c:when test="${hasPaymentFilters}"><span>Không tìm thấy giao dịch phù hợp.</span></c:when>
                            <c:otherwise><span>Chưa có giao dịch thanh toán.</span></c:otherwise>
                        </c:choose>
                    </p>
                </div>
            </c:when>
            <c:otherwise>
                <div class="payment-history-columns payment-history-grid" aria-hidden="true">
                    <span>Mã đặt phòng</span>
                    <span>Số tiền giao dịch</span>
                    <span>Trạng thái</span>
                    <span>Phương thức</span>
                    <span>Ngày thanh toán</span>
                </div>
                <ul class="payment-history-list" role="list">
                    <c:forEach var="payment" items="${payments}">
                        <li class="payment-history-card">
                            <dl class="payment-history-grid payment-history-overview">
                                <div>
                                    <dt><span>Mã đặt phòng</span></dt>
                                    <dd class="payment-history-booking">#${payment.booking.id}</dd>
                                </div>
                                <div>
                                    <dt><span>Số tiền giao dịch</span></dt>
                                    <dd class="payment-history-amount">
                                        <span><fmt:formatNumber value="${payment.amount}" maxFractionDigits="2"/></span>&nbsp;VND
                                    </dd>
                                </div>
                                <div>
                                    <dt><span>Trạng thái</span></dt>
                                    <dd>
                                        <c:choose>
                                            <c:when test="${payment.historyStatus == 'refunded'}">
                                                <span class="payment-history-status status-refunded"><span>Đã hoàn tiền</span></span>
                                            </c:when>
                                            <c:when test="${payment.historyStatus == 'partially_refunded'}">
                                                <span class="payment-history-status status-refunded"><span>Hoàn tiền một phần</span></span>
                                            </c:when>
                                            <c:when test="${payment.historyStatus == 'partial'}">
                                                <span class="payment-history-status status-partial"><span>Đã thanh toán một phần</span></span>
                                            </c:when>
                                            <c:when test="${payment.historyStatus == 'paid'}">
                                                <span class="payment-history-status status-paid"><span>Đã thanh toán</span></span>
                                            </c:when>
                                            <c:when test="${payment.paymentStatus == 'pending'}">
                                                <span class="payment-history-status status-pending"><span>Chờ xử lý</span></span>
                                            </c:when>
                                            <c:when test="${payment.paymentStatus == 'failed'}">
                                                <span class="payment-history-status status-failed"><span>Thất bại</span></span>
                                            </c:when>
                                            <c:otherwise>
                                                <span class="payment-history-status"><ui:displayLabel value="${payment.paymentStatus}"/></span>
                                            </c:otherwise>
                                        </c:choose>
                                    </dd>
                                </div>
                                <div>
                                    <dt><span>Phương thức</span></dt>
                                    <dd>
                                        <c:choose>
                                            <c:when test="${payment.paymentMethod == 'cash'}"><span>Tiền mặt</span></c:when>
                                            <c:when test="${payment.paymentMethod == 'bank_transfer'}"><span>Chuyển khoản</span></c:when>
                                            <c:when test="${payment.paymentMethod == 'credit_card'}"><span>Thẻ tín dụng</span></c:when>
                                            <c:when test="${payment.paymentMethod == 'e_wallet'}"><span>Ví điện tử</span></c:when>
                                            <c:otherwise><c:out value="${payment.paymentMethod}" default="—"/></c:otherwise>
                                        </c:choose>
                                    </dd>
                                </div>
                                <div>
                                    <dt><span>Ngày thanh toán</span></dt>
                                    <dd>
                                        <c:choose>
                                            <c:when test="${payment.paymentDate != null}">
                                                <time datetime="${payment.paymentDate}">
                                                    <c:out value="${payment.paymentDate.format(paymentDateFormat)}"/>
                                                </time>
                                            </c:when>
                                            <c:otherwise>—</c:otherwise>
                                        </c:choose>
                                    </dd>
                                </div>
                            </dl>

                            <details class="payment-history-details">
                                <summary>
                                    <span class="payment-history-show"><span>Xem chi tiết</span></span>
                                    <span class="payment-history-hide"><c:out
                                        value="${'Thu gọn'}"
                                        default="Thu gọn"/></span>
                                    <span class="payment-history-chevron" aria-hidden="true"></span>
                                </summary>
                                <div class="payment-history-expanded">
                                    <section class="payment-history-panel">
                                        <h2><span>Chi tiết thanh toán</span></h2>
                                        <dl class="payment-history-totals">
                                            <div>
                                                <dt><span>Tổng đơn hiện tại</span></dt>
                                                <dd>
                                                    <span><fmt:formatNumber value="${payment.booking.totalPrice}" maxFractionDigits="2"/></span>&nbsp;VND
                                                </dd>
                                            </div>
                                            <c:if test="${payment.historyRemainingAmount > 0 and (payment.historyStatus == 'partial' or payment.historyStatus == 'partially_refunded')}">
                                                <div class="payment-history-balance">
                                                    <dt><span>Số tiền còn lại của đơn</span></dt>
                                                    <dd><span><fmt:formatNumber value="${payment.historyRemainingAmount}" maxFractionDigits="2"/></span>&nbsp;VND</dd>
                                                </div>
                                            </c:if>
                                        </dl>
                                        <dl class="payment-history-meta">
                                            <div>
                                                <dt><span>Mã thanh toán</span></dt>
                                                <dd>#${payment.id}</dd>
                                            </div>
                                            <div class="payment-history-reference">
                                                <dt><span>Mã giao dịch</span></dt>
                                                <dd><code><c:out value="${empty payment.transactionCode ? '—' : payment.transactionCode}"/></code></dd>
                                            </div>
                                            <c:if test="${payment.discount != null or payment.discountAmount > 0}">
                                                <div>
                                                    <dt><span>Giảm giá</span></dt>
                                                    <dd class="payment-history-discount">
                                                        <c:if test="${not empty payment.discount.code}">
                                                            <span class="payment-history-discount-code"><c:out value="${payment.discount.code}"/></span>
                                                        </c:if>
                                                        <c:if test="${payment.discountAmount != null}">
                                                            <span><span><fmt:formatNumber value="${payment.discountAmount}" maxFractionDigits="2"/></span>&nbsp;VND</span>
                                                        </c:if>
                                                    </dd>
                                                </div>
                                            </c:if>
                                            <c:if test="${payment.refundedAmount > 0}">
                                                <div class="payment-history-refund">
                                                    <dt><span>Số tiền đã hoàn</span></dt>
                                                    <dd>
                                                        <span><fmt:formatNumber value="${payment.refundedAmount}" maxFractionDigits="2"/></span>&nbsp;VND
                                                    </dd>
                                                </div>
                                            </c:if>
                                        </dl>
                                    </section>
                                    <section class="payment-history-panel">
                                        <h2><span>Phòng / Lưu trú</span></h2>
                                        <dl class="payment-history-stay-status">
                                            <dt><span>Trạng thái đặt phòng</span></dt>
                                            <dd><ui:displayLabel value="${payment.booking.status}"/></dd>
                                        </dl>
                                        <c:if test="${not empty payment.booking.details}">
                                            <ul class="payment-history-stays" role="list">
                                                <c:forEach var="detail" items="${payment.booking.details}">
                                                    <li>
                                                        <div class="payment-history-room">
                                                            <strong><c:choose>
                                                                        <c:when test="${empty detail.roomNumber}">Phòng sẽ được xếp khi nhận phòng</c:when>
                                                                        <c:otherwise><span>Phòng #</span>${detail.roomNumber}</c:otherwise>
                                                                    </c:choose>
                                                                    <c:if test="${not empty detail.roomTypeName}"> · <c:out value="${detail.roomTypeName}"/></c:if></strong>
                                                            <span><span>Số khách:</span> ${detail.guestCount}</span>
                                                        </div>
                                                        <dl class="payment-history-breakdown">
                                                            <div>
                                                                <dt><span>Nhận phòng</span></dt>
                                                                <dd><time datetime="${detail.checkInDate}"><c:out value="${detail.checkInDate.format(stayDateFormat)}"/></time></dd>
                                                            </div>
                                                            <div>
                                                                <dt><span>Trả phòng</span></dt>
                                                                <dd><time datetime="${detail.checkOutDate}"><c:out value="${detail.checkOutDate.format(stayDateFormat)}"/></time></dd>
                                                            </div>
                                                        </dl>
                                                    </li>
                                                </c:forEach>
                                            </ul>
                                        </c:if>
                                    </section>
                                </div>
                            </details>
                        </li>
                    </c:forEach>
                </ul>

                <c:if test="${totalPages > 1}">
                    <nav class="payment-history-pages"
                         aria-label="Phân trang lịch sử thanh toán">
                        <c:if test="${currentPage > 1}">
                            <a href="<c:out value='${paymentHistoryUrl}'/>&amp;page=${currentPage - 1}"><span>Trước</span></a>
                        </c:if>
                        <c:if test="${firstPageLink > 1}">
                            <a href="<c:out value='${paymentHistoryUrl}'/>&amp;page=1">1</a>
                            <c:if test="${firstPageLink > 2}"><span aria-hidden="true">…</span></c:if>
                        </c:if>
                        <c:forEach var="pageNumber" begin="${firstPageLink}" end="${lastPageLink}">
                            <c:choose>
                                <c:when test="${pageNumber == currentPage}">
                                    <span aria-current="page">${pageNumber}</span>
                                </c:when>
                                <c:otherwise>
                                    <a href="<c:out value='${paymentHistoryUrl}'/>&amp;page=${pageNumber}">${pageNumber}</a>
                                </c:otherwise>
                            </c:choose>
                        </c:forEach>
                        <c:if test="${lastPageLink < totalPages}">
                            <c:if test="${lastPageLink < totalPages - 1}"><span aria-hidden="true">…</span></c:if>
                            <a href="<c:out value='${paymentHistoryUrl}'/>&amp;page=${totalPages}">${totalPages}</a>
                        </c:if>
                        <c:if test="${currentPage < totalPages}">
                            <a href="<c:out value='${paymentHistoryUrl}'/>&amp;page=${currentPage + 1}"><span>Tiếp</span></a>
                        </c:if>
                    </nav>
                </c:if>
            </c:otherwise>
        </c:choose>
    </main>

    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
<script defer src="https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js"></script>
<script defer src="<c:url value='/assets/js/payment-history.js?v=3'/>"></script>
</body>
</html>
