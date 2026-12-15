<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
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
    <link rel="stylesheet" href="<c:url value='/assets/css/management.css'/>">
</head>
<body class="luxe-admin-suite luxe-admin-discounts management-page">
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container-fluid px-5 py-5 min-vh-100">
        <ui:workspaceBanner section="Khuyến mãi" title="Ưu đãi và quà tặng"/>

        <div class="d-flex justify-content-between align-items-center mb-4">
            <h2><span>Quản lý khuyến mãi</span></h2>
            <c:if test="${sessionScope.loggedUser.role eq 'admin'}"><a href="${pageContext.request.contextPath}/discounts?view=create"
               class="btn btn-primary"><span>Tạo khuyến mãi</span></a></c:if>
        </div>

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

        <div class="table-responsive">
            <table class="table table-hover table-bordered align-middle">
                <thead class="table-dark">
                <tr>
                    <th><span>ID</span></th>
                    <th><span>Mã</span></th>
                    <th><span>Chương trình</span></th>
                    <th><span>Còn lại / Tổng</span></th>
                    <th><span>Giảm giá</span></th>
                    <th><span>Bắt đầu</span></th>
                    <th><span>Kết thúc</span></th>
                    <th><span>Tối thiểu</span></th>
                    <th><span>Giảm tối đa</span></th>
                    <th><span>Trạng thái</span></th>
                    <th><span>Thao tác</span></th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="discount" items="${discounts}">
                    <tr>
                        <td>${discount.id}</td>
                        <td><c:out value="${discount.code}"/></td>
                        <td><c:out value="${empty discount.programName ? '—' : discount.programName}"/></td>
                        <td>${discount.quantity} / ${discount.totalQuantity}</td>
                        <td>${discount.applicableSaleOff}%</td>
                        <td class="text-nowrap">${empty discount.startDate ? '—' : discount.startDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</td>
                        <td class="text-nowrap">${empty discount.endDate ? '—' : discount.endDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</td>
                        <td>${discount.minimumAmount}</td>
                        <td>${discount.maximumDiscount}</td>
                        <td>
                            <c:choose>
                                <c:when test="${discount.active}">
                                    <span class="badge bg-success"><span>Đang hoạt động</span></span>
                                </c:when>
                                <c:otherwise>
                                    <span class="badge bg-secondary"><span>Ngừng hoạt động</span></span>
                                </c:otherwise>
                            </c:choose>
                        </td>
                        <td>
                            <div class="row-actions">
                                <a href="${pageContext.request.contextPath}/discounts?view=detail&amp;id=${discount.id}"
                                   class="row-action inspect" aria-label="Xem chi tiết khuyến mãi" title="Xem chi tiết khuyến mãi"><ui:actionIcon name="eye"/></a>
                                <c:if test="${sessionScope.loggedUser.role eq 'admin'}">
                                    <a href="${pageContext.request.contextPath}/discounts?view=update&amp;id=${discount.id}"
                                       class="row-action" aria-label="Chỉnh sửa khuyến mãi" title="Chỉnh sửa khuyến mãi"><ui:actionIcon name="edit"/></a>
                                    <form class="m-0" method="post" action="${pageContext.request.contextPath}/discounts">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="set-active">
                                        <input type="hidden" name="id" value="${discount.id}">
                                        <input type="hidden" name="target-active" value="${not discount.active}">
                                        <button type="submit" class="row-action" aria-label="${discount.active ? 'Tắt khuyến mãi' : 'Bật khuyến mãi'}" title="${discount.active ? 'Tắt khuyến mãi' : 'Bật khuyến mãi'}"><ui:actionIcon name="power"/></button>
                                    </form>
                                    <a href="${pageContext.request.contextPath}/discounts?view=delete&amp;id=${discount.id}"
                                       class="row-action danger" aria-label="Ngừng áp dụng và gỡ khuyến mãi" title="Ngừng áp dụng và gỡ khuyến mãi"><ui:actionIcon name="trash"/></a>
                                </c:if>
                            </div>
                        </td>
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
</body>
</html>
