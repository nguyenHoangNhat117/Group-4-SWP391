<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ page contentType="text/html" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <title>Tạo khuyến mãi</title>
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
            <h2 class="mb-4 text-center"><span>Tạo khuyến mãi</span></h2>

            <c:if test="${not empty voucherError}">
                <div class="alert alert-danger" role="alert">
                    <c:choose>
                        <c:when test="${voucherError == 'duplicate-code'}">Mã khuyến mãi đã tồn tại. Vui lòng chọn mã khác.</c:when>
                        <c:when test="${voucherError == 'invalid-code'}">Mã chỉ được chứa chữ Latin, chữ số, dấu gạch ngang và gạch dưới, tối đa 50 ký tự.</c:when>
                        <c:when test="${voucherError == 'invalid-date-range'}">Chọn ngày bắt đầu từ hôm nay và ngày kết thúc bằng hoặc sau ngày bắt đầu.</c:when>
                        <c:when test="${voucherError == 'invalid-campaign'}">Vui lòng chọn nhóm khuyến mãi hợp lệ.</c:when>
                        <c:when test="${voucherError == 'invalid-number'}">Số lượng phải lớn hơn 0. Tỷ lệ giảm từ 0,01% đến ${maxVoucherRate}%. Mức giảm tối đa, nếu nhập, phải từ 1 đồng.</c:when>
                        <c:when test="${voucherError == 'create-failed'}">Chưa thể lưu khuyến mãi. Vui lòng thử lại.</c:when>
                        <c:otherwise>Kiểm tra các trường bắt buộc và định dạng số, ngày.</c:otherwise>
                    </c:choose>
                </div>
            </c:if>

            <form action="${pageContext.request.contextPath}/discounts" method="post">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <div class="mb-3">
                    <label class="form-label" for="voucher-code">Mã khuyến mãi</label>
                    <input type="text" id="voucher-code" name="code" class="form-control" maxlength="50"
                           value="<c:out value='${param.code}'/>" required>
                </div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="quantity">Số lượng</label>
                        <input type="number" id="quantity" name="quantity" class="form-control" min="1" max="2147483647"
                               value="<c:out value='${param.quantity}'/>" required>
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="sale-off">Phần trăm giảm</label>
                        <input type="number" id="sale-off" name="sale-off" class="form-control"
                               min="0.01" max="${maxVoucherRate}" step="0.01"
                               value="<c:out value='${param["sale-off"]}'/>" aria-describedby="room-discount-help" required>
                        <div class="form-text" id="room-discount-help">Giảm tối đa ${maxVoucherRate}% tiền phòng của từng hạng. Tiền thuê thiết bị tính nguyên giá.</div>
                    </div>
                </div>

                <div class="mb-3">
                    <label for="campaign" class="form-label">Nhóm khuyến mãi</label>
                    <select id="campaign" name="campaign" class="form-select" required>
                        <c:forEach var="campaign" items="${campaigns}">
                            <option value="${campaign.name()}" ${param.campaign == campaign.name() ? 'selected' : ''}>${campaign.label}</option>
                        </c:forEach>
                    </select>
                </div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="start-date">Ngày bắt đầu</label>
                        <input type="date" id="start-date" name="start-date" class="form-control" min="${today}"
                               value="<c:out value='${param["start-date"]}'/>" required>
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="end-date">Ngày kết thúc</label>
                        <input type="date" id="end-date" name="end-date" class="form-control" min="${today}"
                               data-after-date="start-date" data-allow-same-date
                               value="<c:out value='${param["end-date"]}'/>" required>
                    </div>
                </div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="minimum-amount">Tiền phòng tối thiểu (đồng)</label>
                        <input type="number" id="minimum-amount" name="minimum-amount" class="form-control"
                               min="0" step="1" value="<c:out value='${param["minimum-amount"]}'/>">
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="maximum-discount">Tiền giảm tối đa mỗi đơn (đồng)</label>
                        <input type="number" id="maximum-discount" name="maximum-discount" class="form-control"
                               min="1" step="1" value="<c:out value='${param["maximum-discount"]}'/>">
                    </div>
                </div>

                <div class="form-check mb-4">
                    <input class="form-check-input" type="checkbox" name="active"
                           id="active" ${empty param.action or not empty param.active ? 'checked' : ''}>
                    <label class="form-check-label" for="active"><span>Đang hoạt động</span></label>
                </div>

                <input type="hidden" name="action" value="create">
                <div class="text-end">
                    <button type="submit" class="btn btn-primary"><span>Tạo mới</span></button>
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
