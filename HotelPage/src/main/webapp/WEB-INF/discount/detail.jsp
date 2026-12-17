<%@ page import="java.time.format.DateTimeFormatter" %>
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
    <section data-voucher-panel="detail" class="card p-4"><h1 class="h3 mb-4">Chi tiết voucher <c:out value="${discount.code}"/></h1>
        <dl class="row">
            <dt class="col-sm-4">Số lượt tối đa mỗi tài khoản</dt>
            <dd class="col-sm-8">
                <c:choose>
                    <c:when test="${discount.perCustomerLimit gt 0}">${discount.perCustomerLimit} lượt</c:when>
                    <c:when test="${empty discount.programName}">Không giới hạn</c:when>
                    <c:otherwise>Chưa thiết lập</c:otherwise>
                </c:choose>
            </dd>
            <dt class="col-sm-4">Số lượt còn lại</dt><dd class="col-sm-8"><c:out value="${discount.quantity}"/></dd>
                            <dt class="col-sm-4">Mức giảm</dt><dd class="col-sm-8"><c:out value="${discount.applicableSaleOff.stripTrailingZeros().toPlainString()}"/>%</dd>
            <dt class="col-sm-4">Thời gian áp dụng</dt>
            <dd class="col-sm-8 d-flex flex-wrap align-items-center gap-2">
                <c:if test="${not empty discount.startDate}">
                    <span class="rounded px-2 py-1 bg-light text-nowrap">Từ <time class="fw-semibold text-success-emphasis" datetime="${discount.startDate}">${discount.startDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</time></span>
                </c:if>
                <c:if test="${not empty discount.endDate}">
                    <span class="rounded px-2 py-1 bg-light text-nowrap">Đến <time class="fw-semibold text-success-emphasis" datetime="${discount.endDate}">${discount.endDate.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</time></span>
                </c:if>
                <c:if test="${empty discount.startDate and empty discount.endDate}">Không giới hạn</c:if>
            </dd>
            <dt class="col-sm-4">Giá trị đặt phòng tối thiểu</dt><dd class="col-sm-8"><c:choose><c:when test="${not empty discount.minimumAmount}"><ui:money amount="${discount.minimumAmount}"/></c:when><c:otherwise>Không yêu cầu</c:otherwise></c:choose></dd>
            <dt class="col-sm-4">Mức giảm tối đa</dt><dd class="col-sm-8"><c:choose><c:when test="${not empty discount.maximumDiscount}"><ui:money amount="${discount.maximumDiscount}"/></c:when><c:otherwise>Không giới hạn</c:otherwise></c:choose></dd>
            <dt class="col-sm-4">Trạng thái</dt><dd class="col-sm-8"><c:out value="${discount.active ? 'Đang hoạt động' : 'Ngừng hoạt động'}"/></dd>
        </dl>
        <p class="text-muted">Voucher áp dụng cho tiền phòng; phí thuê thiết bị được tính riêng. Hiệu lực và các điều kiện được kiểm tra lại khi áp dụng cho đơn.</p>
        <c:if test="${sessionScope.loggedUser.role eq 'admin'}"><div><a data-voucher-open class="btn btn-primary" href="<c:url value='/discounts'/>?view=update&amp;id=${discount.id}">Chỉnh sửa voucher</a></div></c:if>
    </section>
</main><%@ include file="/WEB-INF/include/footer.jsp" %>
</div></body></html>
