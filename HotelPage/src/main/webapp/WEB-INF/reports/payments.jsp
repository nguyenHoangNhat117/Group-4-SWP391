<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<fmt:setLocale value="vi_VN" />

<c:set var="ctx" value="${pageContext.request.contextPath}" />

<!DOCTYPE html>
<html lang="vi" class="hotel-reports-page">

<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">

    <title>Báo cáo thanh toán | Luxe Escape</title>

    <link rel="stylesheet" href="${ctx}/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/assets/css/general.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-modern.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-shared-shell.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-ui.css">
    <link rel="stylesheet" href="${ctx}/assets/css/hotel-reports.css">
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
</head>

<body class="hotel-reports-body ${cookie.animation.value == 'disable' ? 'disable-animation' : ''}">

<%@ include file="/WEB-INF/include/header.jsp" %>

<main class="hotel-reports">

    <%-- Shared heading, navigation and date filter. --%>
    <%@ include file="report-list-toolbar.jsp" %>

    <%-- Hide the results panel when loading or validation fails. --%>
    <c:if test="${empty reportError}">

        <section class="report-panel">

            <div class="report-panel-heading">
                <h2><span>Danh sách giao dịch</span></h2>

                <span class="report-meta">
                    ${totalRecords} <span>giao dịch phù hợp ·</span> ${fn:length(payments)} <span>trên trang này</span>
                </span>
            </div>

            <c:choose>

                <c:when test="${not empty payments}">

                    <div class="report-table-scroll">

                        <table class="report-table">

                            <thead>
                            <tr>
                                <th scope="col"><span>Thanh toán</span></th>
                                <th scope="col"><span>Khách hàng</span></th>
                                <th scope="col"><span>Đặt phòng</span></th>
                                <th scope="col"><span>Phòng / Lưu trú</span></th>

                                <th scope="col" class="numeric">
                                    <span>Tổng tiền đặt phòng</span>
                                </th>

                                <th scope="col" class="numeric">
                                    <span>Số tiền giao dịch</span>
                                </th>

                                <th scope="col"><span>Phương thức</span></th>
                                <th scope="col"><span>Trạng thái</span></th>
                                <th scope="col"><span>Khuyến mãi</span></th>
                                <th scope="col"><span>Mã giao dịch</span></th>
                                <th scope="col"><span>Ngày thanh toán</span></th>
                            </tr>
                            </thead>

                            <tbody>

                            <c:forEach var="payment" items="${payments}">

                                <tr>

                                    <td>
                                        <strong>#${payment.id}</strong>
                                    </td>

                                    <td>
                                        <c:choose>

                                            <c:when test="${not empty payment.booking.customer.firstName
                                                            or not empty payment.booking.customer.lastName}">
                                                <c:out value="${payment.booking.customer.firstName}" />
                                                <c:out value="${payment.booking.customer.lastName}" />
                                            </c:when>

                                            <c:otherwise>
                                                <span>Khách hàng #</span>${payment.booking.customer.customerID}
                                            </c:otherwise>

                                        </c:choose>
                                    </td>

                                    <td class="report-nowrap">

                                        <strong>#${payment.booking.id}</strong>

                                        <span class="report-muted">
                                            <ui:displayLabel value="${fn:replace(payment.booking.status, '_', ' ')}"/>
                                        </span>

                                    </td>

                                    <td>
                                        <c:choose>

                                            <c:when test="${not empty payment.booking.details}">

                                                <c:forEach var="detail"
                                                           items="${payment.booking.details}">

                                                    <div class="report-room">

                                                        <strong>
                                                            <c:choose>
                                                                <c:when test="${empty detail.roomNumber}">Chưa xếp phòng</c:when>
                                                                <c:otherwise><a href="${ctx}/details?roomNumber=${detail.roomNumber}">
                                                                    <span>Phòng #</span>${detail.roomNumber}
                                                                    </a></c:otherwise>
                                                            </c:choose>
                                                            <c:if test="${not empty detail.roomTypeName}"> · <c:out value="${detail.roomTypeName}"/></c:if>
                                                        </strong>

                                                        <span class="report-muted">
                                                            ${detail.checkInDate}
                                                            → ${detail.checkOutDate}
                                                        </span>

                                                        <span class="report-muted">
                                                            ${detail.guestCount} <span>khách</span>
                                                        </span>

                                                    </div>

                                                </c:forEach>

                                            </c:when>

                                            <c:otherwise>
                                                <span class="report-muted">
                                                    <span>Chưa có thông tin phòng</span>
                                                </span>
                                            </c:otherwise>

                                        </c:choose>
                                    </td>

                                    <td class="numeric">
                                        <fmt:formatNumber
                                                value="${payment.booking.totalPrice}"
                                                pattern="#,##0.##" />
                                        ₫
                                    </td>

                                    <td class="numeric">
                                        <strong>
                                            <fmt:formatNumber
                                                    value="${payment.amount}"
                                                    pattern="#,##0.##" />
                                            ₫
                                        </strong>
                                    </td>

                                    <td class="report-nowrap">
                                        <c:choose>

                                            <c:when test="${payment.paymentMethod == 'cash'}">
                                                <span>Tiền mặt</span>
                                            </c:when>

                                            <c:when test="${payment.paymentMethod == 'bank_transfer'}">
                                                <span>Chuyển khoản</span>
                                            </c:when>

                                            <c:when test="${payment.paymentMethod == 'credit_card'}">
                                                <span>Thẻ tín dụng</span>
                                            </c:when>

                                            <c:when test="${payment.paymentMethod == 'e_wallet'}">
                                                <span>Ví điện tử</span>
                                            </c:when>

                                            <c:otherwise>
                                                <c:out value="${payment.paymentMethod}" />
                                            </c:otherwise>

                                        </c:choose>
                                    </td>

                                    <td>
                                        <span class="report-status <c:out value='${payment.paymentStatus}' />">
                                            <ui:displayLabel value="${payment.paymentStatus}"/>
                                        </span>
                                    </td>

                                    <td>
                                        <c:choose>

                                            <c:when test="${not empty payment.discount}">

                                                <strong>
                                                    <c:out value="${payment.discount.code}" />
                                                </strong>

                                                <span class="report-muted">
                                                    <fmt:formatNumber
                                                            value="${payment.discount.saleOff}"
                                                            pattern="0.##" />%
                                                </span>

                                            </c:when>

                                            <c:otherwise>
                                                <span>Không có</span>
                                            </c:otherwise>

                                        </c:choose>
                                    </td>

                                    <td>
                                        <span class="report-transaction">
                                            <c:out
                                                    value="${payment.transactionCode}"
                                                    default="—" />
                                        </span>
                                    </td>

                                    <td class="report-nowrap">
                                        <c:choose>

                                            <c:when test="${not empty payment.paymentDate}">
                                                <c:out value="${fn:replace(payment.paymentDate, 'T', ' ')}" />
                                            </c:when>

                                            <c:otherwise>
                                                <span class="report-muted">
                                                    <span>Chưa ghi nhận</span>
                                                </span>
                                            </c:otherwise>

                                        </c:choose>
                                    </td>

                                </tr>

                            </c:forEach>

                            </tbody>

                        </table>

                    </div>

                </c:when>

                <c:otherwise>
                    <div class="report-empty">
                        <span>Không có giao dịch thanh toán trong kỳ đã chọn.</span>
                    </div>
                </c:otherwise>

            </c:choose>

        </section>

    </c:if>

    <%-- The shared pagination retains the selected reporting period. --%>
    <%@ include file="report-list-pagination.jsp" %>

</main>

<%@ include file="/WEB-INF/include/footer.jsp" %>

<script src="${ctx}/assets/js/bootstrap.bundle.min.js"></script>

</body>
</html>
