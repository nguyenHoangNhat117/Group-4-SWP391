<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Chi tiết voucher | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-admin-suite.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
</head>
<body class="luxe-admin-suite luxe-admin-discounts"><div class="body-wrapper">
<%@ include file="/WEB-INF/include/header.jsp" %>
<main class="container py-5 min-vh-100">
    <a class="btn btn-outline-secondary mb-4" href="<c:url value='/discounts'/>">Quay lại danh sách voucher</a>
    <section class="card p-4"><h1 class="h3 mb-4">Chi tiết voucher <c:out value="${discount.code}"/></h1>
        <dl class="row">
            <dt class="col-sm-4">Nhóm khuyến mãi</dt><dd class="col-sm-8"><c:out value="${discount.campaign.label}"/></dd>
            <dt class="col-sm-4">Số lượt còn lại</dt><dd class="col-sm-8"><c:out value="${discount.quantity}"/></dd>
            <dt class="col-sm-4">Mức giảm</dt><dd class="col-sm-8"><c:out value="${discount.applicableSaleOff}"/>%</dd>
            <dt class="col-sm-4">Thời gian áp dụng</dt><dd class="col-sm-8"><c:out value="${discount.startDate}"/> – <c:out value="${discount.endDate}"/></dd>
            <dt class="col-sm-4">Giá trị đặt phòng tối thiểu</dt><dd class="col-sm-8"><c:choose><c:when test="${not empty discount.minimumAmount}"><ui:money amount="${discount.minimumAmount}"/></c:when><c:otherwise>Không yêu cầu</c:otherwise></c:choose></dd>
            <dt class="col-sm-4">Mức giảm tối đa</dt><dd class="col-sm-8"><c:choose><c:when test="${not empty discount.maximumDiscount}"><ui:money amount="${discount.maximumDiscount}"/></c:when><c:otherwise>Không giới hạn</c:otherwise></c:choose></dd>
            <dt class="col-sm-4">Trạng thái</dt><dd class="col-sm-8"><c:out value="${discount.active ? 'Đang hoạt động' : 'Ngừng hoạt động'}"/></dd>
        </dl>
        <p class="text-muted">Voucher áp dụng cho tiền phòng; phí thuê thiết bị được tính riêng. Hiệu lực và các điều kiện được kiểm tra lại khi áp dụng cho đơn.</p>
        <c:if test="${sessionScope.loggedUser.role eq 'admin'}"><div><a class="btn btn-primary" href="<c:url value='/discounts'/>?view=update&amp;id=${discount.id}">Chỉnh sửa voucher</a></div></c:if>
    </section>
</main><%@ include file="/WEB-INF/include/footer.jsp" %>
</div></body></html>
