<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%-- 
    Document   : report-list-toolbar
    Created on : Oct 26, 2026, 9:53:07 PM
    Author     : Nguyen Hoang Nhat
--%>
<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<%-- Shared heading, navigation and date filter for report pages. --%>

<div class="report-heading ${reportView == 'bookings' ? 'management-hero' : ''}">
    <div>
        <p class="report-eyebrow eyebrow"><span>Luxe Escape / Báo cáo</span></p>

        <h1>
            <c:choose>
                <c:when test="${reportView == 'bookings'}">
                    <span>Báo cáo đặt phòng</span>
                </c:when>

                <c:when test="${reportView == 'reviews'}"><span>Báo cáo đánh giá</span></c:when>
                <c:otherwise>
                    <span>Báo cáo thanh toán</span>
                </c:otherwise>
            </c:choose>
        </h1>

        <p class="report-description">
            <c:choose>
                <c:when test="${reportView == 'bookings'}">
                    <span>Lọc đặt phòng theo ngày tạo.</span>
                </c:when>

                <c:when test="${reportView == 'reviews'}"><span>Lọc đánh giá theo ngày gửi.</span></c:when>
                <c:otherwise>
                    <span>Lọc giao dịch theo ngày thanh toán.</span>
                </c:otherwise>
            </c:choose>
        </p>
    </div>

    <a class="report-button"
       href="<c:out value='${dashboardUrl}' />">
        <span>Về tổng quan ↗</span>
    </a>
</div>

<div class="report-tabs" aria-label="Menu báo cáo">

    <a href="<c:out value='${bookingsUrl}' />"
       aria-current="${reportView == 'bookings' ? 'page' : 'false'}">
        <span>Đặt phòng</span>
    </a>

    <a href="<c:out value='${paymentsUrl}' />"
       aria-current="${reportView == 'payments' ? 'page' : 'false'}">
        <span>Thanh toán</span>
    </a>

    <a href="<c:out value='${reviewsUrl}' />" aria-current="${reportView == 'reviews' ? 'page' : 'false'}">
        <span>Đánh giá</span>
    </a>

    <a href="<c:out value='${revenueUrl}' />">
        <span>Doanh thu</span>
    </a>

</div>

<form class="report-date-filter"
      action="${pageContext.request.contextPath}/reports"
      method="get">

    <input type="hidden"
           name="view"
           value="${reportView}">

    <input type="hidden"
           name="page-index"
           value="1">

    <div>
        <label for="fromDate"><span>Ngày bắt đầu</span></label>

        <input type="date"
               id="fromDate"
               name="fromDate"
               min="0001-01-01"
               max="9998-12-31"
               value="${fromDate}">
    </div>

    <div>
        <label for="toDate"><span>Ngày kết thúc</span></label>

        <input type="date"
               id="toDate"
               name="toDate"
               min="0001-01-01"
               max="9998-12-31"
               value="${toDate}">
    </div>

    <div>
        <label for="reportStatus"><span>Trạng thái</span></label>
        <select id="reportStatus" name="status">
            <option value="">Tất cả trạng thái</option>
            <c:forEach var="option" items="${filter.statuses}">
                <option value="${option}" ${filter.status == option ? 'selected' : ''}>
                    <ui:displayLabel value="${option}"/>
                </option>
            </c:forEach>
        </select>
    </div>
    <c:if test="${reportView == 'payments'}">
        <div>
            <label for="reportMethod"><span>Phương thức</span></label>
            <select id="reportMethod" name="method">
                <option value="">Tất cả phương thức</option>
                <c:forEach var="option" items="${filter.methods}">
                    <option value="${option}" ${filter.method == option ? 'selected' : ''}>
                        <ui:displayLabel value="${option}"/>
                    </option>
                </c:forEach>
            </select>
        </div>
    </c:if>
    <div>
        <label for="reportBookingId"><span>Mã đặt phòng</span></label>
        <input id="reportBookingId" type="number" min="1" max="2147483647" name="bookingId" value="${filter.bookingId}" placeholder="Tất cả đặt phòng">
    </div>
    <div>
        <label for="reportPageSize"><span>Số dòng</span></label>
        <select id="reportPageSize" name="pageSize">
            <c:forEach var="size" items="${[10,25,50]}">
                <option value="${size}" ${filter.pageSize == size ? 'selected' : ''}>${size}</option>
            </c:forEach>
        </select>
    </div>

    <button type="submit"
            class="report-button primary">
        <span>Áp dụng bộ lọc</span>
    </button>

    <a class="report-button"
       href="<c:out value='${resetUrl}' />">
        <span>Hiện tất cả</span>
    </a>

</form>

<c:choose>
    <c:when test="${not empty reportError}">
        <div class="report-note" role="alert">
            <strong>
                <c:out value="${reportError}" />
            </strong>
        </div>
    </c:when>

    <c:otherwise>
        <div class="report-note">

            <c:choose>
                <c:when test="${filterActive}">
                    <span>Kỳ đã chọn:</span>
                    <strong>${fromDate} → ${toDate}</strong><span>. Bao gồm cả ngày đầu và ngày cuối.</span>
                </c:when>

                <c:otherwise>
                    <span>Đang hiển thị mọi kỳ báo cáo.</span>
                </c:otherwise>
            </c:choose>

            <c:if test="${reportView == 'payments'}">
                <span>Chỉ giao dịch đã thanh toán được tính vào doanh thu. Giao dịch chưa có ngày thanh toán chỉ xuất hiện khi xem mọi thời kỳ.</span>
            </c:if>

            <c:if test="${reportView == 'bookings'}">
                <span>Tổng tiền đặt phòng là giá trị đơn đặt, không phải số tiền đã thu.</span>
            </c:if>

        </div>
    </c:otherwise>
</c:choose>