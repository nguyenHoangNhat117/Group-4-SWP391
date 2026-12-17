<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ page contentType="text/html" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Quản lý khuyến mãi</title>
    <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
    <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">

    <link href="${pageContext.request.contextPath}/assets/css/luxe-admin-suite.css" rel="stylesheet">
    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
    <link rel="stylesheet" href="<c:url value='/assets/css/management.css?v=discount-dialog-4'/>">
</head>
<body class="luxe-admin-suite luxe-admin-discounts management-page">
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container-fluid px-3 px-lg-4 py-5 min-vh-100">
        <ui:workspaceBanner section="Khuyến mãi" title="Ưu đãi và quà tặng"/>

        <div class="d-flex justify-content-between align-items-center mb-4">
            <h2><span>Quản lý khuyến mãi</span></h2>
            <c:if test="${sessionScope.loggedUser.role eq 'admin'}"><a data-voucher-open aria-haspopup="dialog" href="${pageContext.request.contextPath}/discounts?view=create"
               class="btn btn-primary"><span>Tạo khuyến mãi</span></a></c:if>
        </div>

        <div id="discount-feedback" role="status">
            <c:if test="${param.created == '1'}">
                <div class="alert alert-success" role="status">Đã tạo mã khuyến mãi.</div>
            </c:if>
            <c:if test="${param.updated == '1'}">
                <div class="alert alert-success" role="status">Đã cập nhật mã khuyến mãi.</div>
            </c:if>
            <c:if test="${param['status-updated'] == '1'}">
                <div class="alert alert-success" role="status">Đã cập nhật trạng thái mã khuyến mãi.</div>
            </c:if>
            <c:if test="${param.archived == '1'}">
                <div class="alert alert-success" role="status">Đã ngừng áp dụng và gỡ voucher khỏi danh sách.</div>
            </c:if>
            <c:if test="${param.error == 'duplicate-code'}">
                <div class="alert alert-danger" role="alert">Không thể bật mã vì đã có voucher khác dùng mã này và đang bật.</div>
            </c:if>
        </div>
        <dialog id="voucher-dialog" aria-labelledby="voucher-dialog-title">
            <div class="voucher-dialog-heading">
                <h4 id="voucher-dialog-title">Thông tin khuyến mãi</h4>
                <button type="button" data-voucher-close aria-label="Đóng">×</button>
            </div>
            <div class="voucher-dialog-error alert alert-danger" role="alert" hidden></div>
            <div class="voucher-dialog-content"></div>
        </dialog>
        <div class="table-responsive discount-list">
            <table class="table table-hover table-bordered align-middle">
                <thead class="table-dark">
                <tr>
                    <th scope="col"><span>ID</span></th>
                    <th scope="col"><span>Mã</span></th>
                    <th scope="col"><span>Chương trình</span></th>
                    <th scope="col"><span>Còn lại / Tổng</span></th>
                    <th scope="col"><span>Giảm giá</span></th>
                    <th scope="col"><span>Bắt đầu</span></th>
                    <th scope="col"><span>Kết thúc</span></th>
                    <th scope="col"><span>Tối thiểu</span></th>
                    <th scope="col"><span>Giảm tối đa</span></th>
                    <th scope="col"><span>Trạng thái</span></th>
                    <th scope="col"><span>Thao tác</span></th>
                </tr>
                </thead>
                <tbody>
                <fmt:setLocale value="vi_VN" scope="page"/>
                <c:forEach var="discount" items="${discounts}">
                    <tr data-voucher-id="${discount.id}">
                        <td data-label="ID">${discount.id}</td>
                        <td data-label="Mã"><c:out value="${discount.code}"/></td>
                        <td data-label="Chương trình"><c:out value="${empty discount.programName ? '—' : discount.programName}"/></td>
                        <td data-label="Còn lại / Tổng">${discount.quantity} / ${discount.totalQuantity}</td>
                        <td data-label="Giảm giá">${discount.applicableSaleOff.stripTrailingZeros().toPlainString()}%</td>
                        <td data-label="Bắt đầu" class="text-nowrap">${empty discount.startDate ? '—' : discount.startDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</td>
                        <td data-label="Kết thúc" class="text-nowrap">${empty discount.endDate ? '—' : discount.endDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</td>
                        <td data-label="Tối thiểu"><fmt:formatNumber value="${discount.minimumAmount}" pattern="#,##0"/></td>
                        <td data-label="Giảm tối đa"><fmt:formatNumber value="${discount.maximumDiscount}" pattern="#,##0"/></td>
                        <c:set var="discount" scope="request" value="${discount}"/>
                        <jsp:include page="/WEB-INF/discount/status-cells.jsp"/>
                        <c:remove var="discount" scope="request"/>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>

        <c:if test="${empty discounts}">
            <div class="alert alert-info"><span>Chưa có khuyến mãi.</span></div>
        </c:if>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
<script src="<c:url value='/assets/js/discount-status.js?v=2'/>"></script>
<script src="<c:url value='/assets/js/voucher-update.js?v=3'/>"></script>
<script src="<c:url value='/assets/js/voucher-create.js?v=4'/>"></script>
<script src="<c:url value='/assets/js/voucher-dialog.js?v=3'/>"></script>
</body>
</html>
