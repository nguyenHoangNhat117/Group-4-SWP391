<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ page contentType="text/html" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <title>Quản lý khuyến mãi</title>
    <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
    <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">

    <link href="${pageContext.request.contextPath}/assets/css/luxe-admin-suite.css" rel="stylesheet">
    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
</head>
<body class="luxe-admin-suite luxe-admin-discounts">
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container-fluid px-5 py-5 min-vh-100">
        <div class="luxe-admin-banner" aria-label="Ưu đãi và quà tặng">
          <span class="luxe-admin-banner-eyebrow">LUXE ESCAPE <span aria-hidden="true">/</span> <span>KHUYẾN MÃI</span></span>
          <span class="luxe-admin-banner-title"><span>Ưu đãi và quà tặng</span></span>
          <span class="luxe-admin-banner-art" aria-hidden="true"></span>
        </div>

        <div class="d-flex justify-content-between align-items-center mb-4">
            <h2><span>Quản lý khuyến mãi</span></h2>
            <c:if test="${sessionScope.loggedUser.role eq 'admin'}"><a href="${pageContext.request.contextPath}/discounts?view=create"
               class="btn btn-primary"><span>Tạo khuyến mãi</span></a></c:if>
        </div>

        <div class="table-responsive">
            <table class="table table-hover table-bordered align-middle">
                <thead class="table-dark">
                <tr>
                    <th><span>ID</span></th>
                    <th><span>Mã</span></th>
                    <th><span>Nhóm khuyến mãi</span></th>
                    <th><span>Số lượng</span></th>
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
                        <td>${discount.campaign.label}</td>
                        <td>${discount.quantity}</td>
                        <td>${discount.applicableSaleOff}%</td>
                        <td>${discount.startDate}</td>
                        <td>${discount.endDate}</td>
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
                        <td class="text-nowrap">
                            <a href="${pageContext.request.contextPath}/discounts?view=detail&amp;id=${discount.id}" class="btn btn-outline-primary btn-sm">Chi tiết</a>
                            <c:if test="${sessionScope.loggedUser.role eq 'admin'}">
                            <a href="${pageContext.request.contextPath}/discounts?view=update&id=${discount.id}"
                               class="btn btn-primary btn-sm"><span>Chỉnh sửa</span></a>
                            <a href="${pageContext.request.contextPath}/discounts?view=delete&id=${discount.id}"
                               class="btn btn-danger btn-sm"><span>Ngừng áp dụng</span></a>
                            </c:if>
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
