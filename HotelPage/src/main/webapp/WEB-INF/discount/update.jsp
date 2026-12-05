<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ page contentType="text/html" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <title>Cập nhật khuyến mãi</title>
    <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
    <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">
    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
</head>
<body class="bg-light">
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container py-5 min-vh-100">
        <div class="mx-auto bg-white p-5 rounded shadow" style="max-width: 760px;">
            <h2 class="mb-4 text-center"><span>Cập nhật khuyến mãi</span></h2>

            <c:if test="${not empty param.error}">
                <div class="alert alert-danger">
                    <span>Dữ liệu khuyến mãi không hợp lệ. Kiểm tra mã, số liệu và khoảng ngày.</span>
                </div>
            </c:if>

            <form action="${pageContext.request.contextPath}/discounts" method="post">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <input type="hidden" name="id" value="${discount.id}">
                <input type="hidden" name="quantity-when-loaded" value="${discount.quantity}">

                <div class="mb-3">
                    <label class="form-label"><span>Mã khuyến mãi</span></label>
                    <input type="text" name="code" value="<c:out value='${discount.code}'/>"
                           class="form-control" maxlength="50" required>
                </div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label"><span>Số lượng</span></label>
                        <input type="number" name="quantity" value="${discount.quantity}"
                               class="form-control" min="0" required>
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label"><span>Phần trăm giảm</span></label>
                        <input type="number" name="sale-off" value="${discount.saleOff}"
                               class="form-control" min="0" max="100" step="0.01" required>
                    </div>
                </div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label"><span>Ngày bắt đầu</span></label>
                        <input type="date" name="start-date" value="${discount.startDate}"
                               class="form-control">
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label"><span>Ngày kết thúc</span></label>
                        <input type="date" name="end-date" value="${discount.endDate}"
                               class="form-control">
                    </div>
                </div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label"><span>Giá trị đặt phòng tối thiểu</span></label>
                        <input type="number" name="minimum-amount" value="${discount.minimumAmount}"
                               class="form-control" min="0" step="1">
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label"><span>Mức giảm tối đa</span></label>
                        <input type="number" name="maximum-discount" value="${discount.maximumDiscount}"
                               class="form-control" min="0" step="1">
                    </div>
                </div>

                <div class="form-check mb-4">
                    <input class="form-check-input" type="checkbox" name="active"
                           id="active" ${discount.active ? 'checked' : ''}>
                    <label class="form-check-label" for="active"><span>Đang hoạt động</span></label>
                </div>

                <input type="hidden" name="action" value="update">
                <div class="text-end">
                    <button type="submit" class="btn btn-primary"><span>Cập nhật</span></button>
                    <a href="${pageContext.request.contextPath}/discounts"
                       class="btn btn-secondary"><span>Hủy</span></a>
                </div>
            </form>
        </div>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
</body>
</html>
