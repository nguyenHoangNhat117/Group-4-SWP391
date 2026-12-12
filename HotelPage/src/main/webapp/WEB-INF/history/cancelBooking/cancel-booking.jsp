<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:url var="bookingHistoryUrl" value="/history">
    <c:param name="view" value="bookings"/>
</c:url>

<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Hủy đặt phòng</title>
    <link rel="stylesheet" href="${ctx}/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/assets/css/general.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-modern.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-shared-shell.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-ui.css">
    <link rel="stylesheet" href="${ctx}/assets/css/management.css">
    <link rel="stylesheet" href="${ctx}/assets/css/booking-journey.css?v=2">
    <link rel="stylesheet" href="${ctx}/assets/css/customer-bookings.css?v=20">
</head>
<body class="customer-bookings-page booking-journey">
<div class="body-wrapper">
    <%@include file="/WEB-INF/include/header.jsp" %>

    <main class="booking-shell">
        <header class="booking-page-header">
            <h1 class="booking-page-title">Hủy đặt phòng #${booking.id}</h1>
            <a class="btn btn-light" href="<c:out value='${bookingHistoryUrl}'/>">
                <span>Quay lại lịch sử đặt phòng</span>
            </a>
        </header>

        <div class="booking-cancel-grid">
            <section class="booking-cancel-panel" aria-labelledby="booking-cancel-summary">
                <h2 id="booking-cancel-summary"><span>Thông tin đặt phòng</span></h2>
                <dl class="booking-cancel-facts">
                    <div>
                        <dt><span>Trạng thái:</span></dt>
                        <dd><%@ include file="../booking-status.jspf" %></dd>
                    </div>
                    <div>
                        <dt><span>Tổng cộng</span></dt>
                        <dd><ui:money amount="${booking.totalPrice}"/></dd>
                    </div>
                </dl>

                <c:if test="${not empty booking.details}">
                    <div class="booking-cancel-rooms">
                        <c:forEach var="detail" items="${booking.details}">
                            <article class="booking-cancel-room">
                                <h3><c:choose>
                                        <c:when test="${empty detail.roomNumber}">Phòng sẽ được xếp khi nhận phòng</c:when>
                                        <c:otherwise><span>Phòng</span> #${detail.roomNumber}</c:otherwise>
                                    </c:choose>
                                    <c:if test="${not empty detail.roomTypeName}"> · <c:out value="${detail.roomTypeName}"/></c:if></h3>
                                <dl class="booking-cancel-facts">
                                    <div>
                                        <dt><span>Nhận phòng:</span></dt>
                                        <dd><time datetime="${detail.checkInDate}">${fn:substring(detail.checkInDate, 8, 10)}/${fn:substring(detail.checkInDate, 5, 7)}/${fn:substring(detail.checkInDate, 0, 4)}</time></dd>
                                    </div>
                                    <div>
                                        <dt><span>Trả phòng:</span></dt>
                                        <dd><time datetime="${detail.checkOutDate}">${fn:substring(detail.checkOutDate, 8, 10)}/${fn:substring(detail.checkOutDate, 5, 7)}/${fn:substring(detail.checkOutDate, 0, 4)}</time></dd>
                                    </div>
                                    <div class="cancel-party">
                                        <dt>Số khách</dt>
                                        <dd>
                                            <c:choose>
                                                <c:when test="${detail.bookedAdults ne null and detail.bookedChildren ne null}">
                                                    <span>${detail.bookedAdults} người lớn,</span>
                                                    <span>${detail.bookedChildren} trẻ em</span><c:if test="${detail.bookedInfants ne null}">, <span>${detail.bookedInfants} bé dưới 2 tuổi</span></c:if>
                                                </c:when>
                                                <c:otherwise>${detail.guestCount} khách</c:otherwise>
                                            </c:choose>
                                        </dd>
                                    </div>
                                </dl>
                            </article>
                        </c:forEach>
                    </div>
                </c:if>
            </section>

            <section class="booking-cancel-panel" aria-labelledby="booking-cancel-confirm">
                <h2 id="booking-cancel-confirm"><span>Xác nhận hủy</span></h2>
                <c:if test="${fn:length(booking.details) > 1}">
                    <p class="alert alert-warning">Thao tác này sẽ hủy toàn bộ ${fn:length(booking.details)} phòng trong đơn.</p>
                </c:if>
                <div class="booking-cancel-refund ${refundAmount > 0 ? 'has-refund' : ''}">
                    <c:choose>
                        <c:when test="${refundAmount > 0}">
                            <span><span>Số tiền dự kiến hoàn vào ví nội bộ</span></span>
                            <strong><ui:money amount="${refundAmount}"/></strong>
                        </c:when>
                        <c:otherwise>
                            <span><span>Đơn này không có khoản tiền được hoàn.</span></span>
                        </c:otherwise>
                    </c:choose>
                </div>

                <form action="${ctx}/history/cancel-booking" method="post">
                    <input type="hidden" name="id" value="${booking.id}">
                    <c:if test="${not empty returnDraft}">
                        <input type="hidden" name="returnDraft" value="<c:out value='${returnDraft}'/>">
                    </c:if>
                    <label for="reason" class="form-label fw-semibold">
                        <span>Lý do hủy</span>
                        <span class="text-muted fw-normal"><span>(không bắt buộc)</span></span>
                    </label>
                    <textarea id="reason" name="reason" class="form-control" rows="4" maxlength="255"
                              aria-describedby="cancel-reason-help"
                              placeholder="Vui lòng cho biết lý do bạn muốn hủy…"></textarea>
                    <p id="cancel-reason-help" class="small text-muted mt-2"><span>Tối đa 255 ký tự.</span></p>

                    <div class="booking-cancel-actions">
                        <a class="btn btn-outline-secondary" href="<c:out value='${bookingHistoryUrl}'/>">
                            <span>Giữ đặt phòng</span>
                        </a>
                        <button type="submit" class="btn btn-danger"><span>Xác nhận hủy</span></button>
                    </div>
                </form>
            </section>
        </div>
    </main>

    <%@include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="${ctx}/assets/js/bootstrap.bundle.min.js"></script>
</body>
</html>
