<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<fmt:setLocale value="vi_VN" />

<c:set var="ctx" value="${pageContext.request.contextPath}" />

<%-- Calculate display totals from the aggregated report rows. --%>
<c:set var="reportTotalRevenue" value="${0}" />
<c:set var="reportMaximumRevenue" value="${0}" />

<c:forEach var="item" items="${reportData}">
    <c:set var="reportTotalRevenue"
           value="${reportTotalRevenue + item.totalRevenue}" />

    <c:if test="${item.totalRevenue > reportMaximumRevenue}">
        <c:set var="reportMaximumRevenue"
               value="${item.totalRevenue}" />
    </c:if>
</c:forEach>

<%-- HTML meter requires a maximum greater than its minimum. --%>
<c:set var="reportMeterMaximum"
       value="${reportMaximumRevenue > 0 ? reportMaximumRevenue : 1}" />

<!DOCTYPE html>
<html lang="vi" class="hotel-reports-page">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">

        <title>Báo cáo doanh thu | Luxe Escape</title>

        <link rel="stylesheet" href="${ctx}/assets/css/bootstrap.min.css">
        <link rel="stylesheet" href="${ctx}/assets/css/general.css">
        <link rel="stylesheet" href="${ctx}/assets/css/luxe-modern.css">
        <link rel="stylesheet" href="${ctx}/assets/css/luxe-shared-shell.css">
        <link rel="stylesheet" href="${ctx}/assets/css/luxe-ui.css">
        <link rel="stylesheet" href="${ctx}/assets/css/hotel-reports.css">
    </head>

    <body class="hotel-reports-body ${cookie.animation.value == 'disable' ? 'disable-animation' : ''}">

        <%@ include file="/WEB-INF/include/header.jsp" %>

        <main class="hotel-reports">

            <div class="report-heading">
                <div>
                    <p class="report-eyebrow"><span>Luxe Escape / Báo cáo tài chính</span></p>
                    <h1><span>Báo cáo doanh thu</span></h1>

                    <p class="report-description">
                        <span>Các khoản thanh toán thành công được tổng hợp trong phạm vi báo cáo đã chọn.</span>
                    </p>
                </div>

                <a class="report-button" href="<c:out value='${dashboardUrl}' />">
                    <span>Về tổng quan ↗</span>
                </a>
            </div>

            <div class="report-tabs" aria-label="Menu báo cáo">
                <a href="${ctx}/reports?view=bookings&amp;page-index=1">
                    <span>Đặt phòng</span>
                </a>

                <a href="${ctx}/reports?view=payments&amp;page-index=1">
                    <span>Thanh toán</span>
                </a>

                <a href="${ctx}/reports?view=reviews"><span>Đánh giá</span></a>

                <a href="${ctx}/reports?view=month"
                   aria-current="page"><span>Doanh thu</span></a>
            </div>

            <div class="report-toolbar">

                <c:if test="${view == 'period'}">
                    <strong class="report-period-label">${fromDate} → ${toDate}</strong>
                </c:if>
                <a class="report-button ${view == 'month' ? 'primary' : ''}"
                   href="${ctx}/reports?view=month&amp;year=${selectedYear}">
                    <span>Doanh thu theo tháng</span>
                </a>

                <a class="report-button ${view == 'year' ? 'primary' : ''}"
                   href="${ctx}/reports?view=year">
                    <span>Doanh thu theo năm</span>
                </a>

                <c:if test="${view == 'month'}">
                    <form action="${ctx}/reports" method="get">
                        <input type="hidden" name="view" value="month">

                        <label for="reportYear"><span>Năm báo cáo</span></label>

                        <select id="reportYear" name="year">
                            <%-- Preserve the selected year even when it has no paid records. --%>
                            <option value="${selectedYear}" selected>
                                ${selectedYear}
                            </option>

                            <c:forEach var="year" items="${availableYears}">
                                <c:if test="${year != selectedYear}">
                                    <option value="${year}">${year}</option>
                                </c:if>
                            </c:forEach>
                        </select>

                        <button type="submit" class="report-button">
                            <span>Áp dụng</span>
                        </button>
                    </form>
                </c:if>
            </div>

            <div class="report-total">
                <span>
                    <c:choose>
                        <c:when test="${view == 'period'}"><span>Tiền đã thu ·</span> ${fromDate} → ${toDate}</c:when>
                        <c:when test="${view == 'month'}">
                            <span>Tổng doanh thu đã thu ·</span> ${selectedYear}
                        </c:when>

                        <c:otherwise>
                            <span>Tổng doanh thu đã thu · Các năm báo cáo</span>
                        </c:otherwise>
                    </c:choose>
                </span>

                <strong>
                    <fmt:formatNumber
                        value="${reportTotalRevenue}"
                        pattern="#,##0.##" />
                    ₫
                </strong>

                <small>
                    <span>Bao gồm tiền cọc và thanh toán phần còn lại thành công.</span>
                </small>
            </div>

            <c:if test="${reportTotalRevenue == 0}">
                <div class="report-note">
                    <span>Chưa ghi nhận doanh thu đã thu cho lựa chọn này.</span>
                </div>
            </c:if>

            <section class="report-panel">

                <div class="report-panel-heading">
                    <h2>
                        <c:choose>
                            <c:when test="${view == 'period'}"><span>Chi tiết kỳ đã chọn</span></c:when>
                            <c:when test="${view == 'month'}">
                                <span>Chi tiết theo tháng ·</span> ${selectedYear}
                            </c:when>

                            <c:otherwise>
                                <span>Chi tiết theo năm</span>
                            </c:otherwise>
                        </c:choose>
                    </h2>

                    <span class="report-meta"><span>Đơn vị tiền: VND</span></span>
                </div>

                <c:choose>
                    <c:when test="${not empty reportData}">
                        <div class="report-table-scroll">
                            <table class="report-table">
                                <thead>
                                    <tr>
                                        <th scope="col">
                                            <c:choose>
                                                <c:when test="${view == 'month'}">
                                                    <span>Tháng</span>
                                                </c:when>

                                                <c:when test="${view == 'period'}"><span>Kỳ</span></c:when>
                                                <c:otherwise><span>Năm</span></c:otherwise>
                                            </c:choose>
                                        </th>

                                        <th scope="col" class="numeric">
                                            <span>Doanh thu đã thu</span>
                                        </th>

                                        <th scope="col">
                                            <span>Tỷ lệ tương đối</span>
                                        </th>
                                    </tr>
                                </thead>

                                <tbody>
                                    <c:forEach var="item" items="${reportData}">
                                        <tr>
                                            <td class="report-nowrap">
                                                <strong>
                                                    <c:if test="${view == 'month'}">
                                                        <span>Tháng</span>
                                                    </c:if>

                                                    <c:out value="${item.timeUnit}" />
                                                </strong>
                                            </td>

                                            <td class="numeric">
                                                <fmt:formatNumber
                                                    value="${item.totalRevenue}"
                                                    pattern="#,##0.##" />
                                                ₫
                                            </td>

                                            <td class="report-chart-cell">
                                                <meter class="report-meter"
                                                       min="0"
                                                       max="${reportMeterMaximum}"
                                                       value="${item.totalRevenue}"
                                                       aria-label="Doanh thu đã thu trong kỳ ${item.timeUnit}">
                                                    <c:out value="${item.totalRevenue}" />
                                                </meter>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:when>

                    <c:otherwise>
                        <div class="report-empty">
                            <span>Không tìm thấy dữ liệu doanh thu.</span>
                        </div>
                    </c:otherwise>
                </c:choose>

            </section>

            <div class="report-note">
                <span>Độ dài thanh so sánh doanh thu với mức cao nhất trong báo cáo. Doanh thu tính theo ngày thanh toán, bao gồm tiền cọc và số dư đã thu thành công; loại giao dịch chờ, thất bại và đã hoàn. Đây không phải báo cáo dòng tiền sau hoàn tiền.</span>
            </div>

        </main>

        <%@ include file="/WEB-INF/include/footer.jsp" %>

        <script src="${ctx}/assets/js/bootstrap.bundle.min.js"></script>

    </body>
</html>