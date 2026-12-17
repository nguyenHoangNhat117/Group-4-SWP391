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
        <div data-voucher-panel="create" class="mx-auto bg-white p-5 rounded shadow" style="max-width: 760px;">
            <h2 class="mb-4 text-center"><span>Tạo khuyến mãi</span></h2>

            <c:if test="${not empty voucherError}">
                <div class="alert alert-danger" role="alert">
                    <c:choose>
                        <c:when test="${voucherError == 'duplicate-code'}">Mã này đang được dùng bởi voucher đang bật. Vui lòng chọn mã khác.</c:when>
                        <c:when test="${voucherError == 'invalid-code'}">Mã phải có 4–20 ký tự, chỉ gồm chữ A–Z và số 0–9.</c:when>
                        <c:when test="${voucherError == 'invalid-name'}">Tên chương trình phải có 5–100 ký tự.</c:when>
                        <c:when test="${voucherError == 'invalid-limit'}">Giới hạn mỗi tài khoản từ 1 đến 10 và không vượt quá số lượng toàn hệ thống.</c:when>
                        <c:when test="${voucherError == 'invalid-date-range'}">Chọn ngày bắt đầu từ hôm nay theo giờ Việt Nam. Ngày kết thúc phải bằng hoặc sau ngày bắt đầu và thời điểm hết hạn phải sau hiện tại.</c:when>
                        <c:when test="${voucherError == 'invalid-number'}">Số lượng phải từ 1 đến 100.000. Phần trăm giảm phải là số nguyên từ 1 đến 100.</c:when>
                        <c:when test="${voucherError == 'invalid-minimum'}">Tiền phòng tối thiểu phải là bội số của 1.000 đồng.</c:when>
                        <c:when test="${voucherError == 'invalid-cap'}">Mức giảm tối đa phải là số nguyên từ 10.000 đồng.</c:when>
                        <c:when test="${voucherError == 'missing-cap'}">Nhập mức giảm tối đa khi tỷ lệ giảm lớn hơn 20%.</c:when>
                        <c:when test="${voucherError == 'confirm-high-rate'}">Xác nhận tỷ lệ giảm lớn hơn 30% trước khi tạo mã.</c:when>
                        <c:when test="${voucherError == 'invalid-room-types'}">Chọn ít nhất một hạng phòng đang hoạt động.</c:when>
                        <c:when test="${voucherError == 'room-types-unavailable'}">Chưa thể tải danh sách hạng phòng. Vui lòng thử lại.</c:when>
                        <c:when test="${voucherError == 'create-failed'}">Chưa thể lưu khuyến mãi. Vui lòng thử lại.</c:when>
                        <c:otherwise>Kiểm tra các trường bắt buộc và định dạng số, ngày.</c:otherwise>
                    </c:choose>
                </div>
            </c:if>

            <form id="voucher-form" action="${pageContext.request.contextPath}/discounts" method="post" data-time-zone="${voucherTimeZone}">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <div class="mb-3">
                    <label class="form-label" for="program-name">Tên chương trình</label>
                    <input type="text" id="program-name" name="program-name" class="form-control" minlength="5" maxlength="100"
                           value="<c:out value='${param["program-name"]}'/>" required>
                </div>
                <div class="mb-3">
                    <label class="form-label" for="voucher-code">Mã khuyến mãi</label>
                    <input type="text" id="voucher-code" name="code" class="form-control"
                           minlength="4" maxlength="20" pattern="[A-Za-z0-9]{4,20}"
                           value="<c:out value='${param.code}'/>" required>
                </div>

                <div class="row">
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="quantity">Số lượng toàn hệ thống</label>
                        <input type="number" id="quantity" name="quantity" class="form-control" min="1" max="100000"
                               value="<c:out value='${param.quantity}'/>" required>
                    </div>
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="per-customer-limit">Lượt mỗi tài khoản</label>
                        <input type="number" id="per-customer-limit" name="per-customer-limit" class="form-control" min="1" max="10"
                               value="<c:out value='${empty param.action ? "1" : param["per-customer-limit"]}'/>" required>
                    </div>
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="sale-off">Phần trăm giảm</label>
                        <input type="number" id="sale-off" name="sale-off" class="form-control"
                               min="1" max="100" step="1" value="<c:out value='${param["sale-off"]}'/>" required>
                    </div>
                </div>
                <div class="form-check mb-3" id="high-rate-confirmation">
                    <input class="form-check-input" type="checkbox" id="confirm-high-rate" name="confirm-high-rate"
                           value="yes" ${param["confirm-high-rate"] == 'yes' ? 'checked' : ''}>
                    <label class="form-check-label" for="confirm-high-rate">Xác nhận tạo mã có tỷ lệ giảm lớn hơn 30%</label>
                </div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="start-date">Ngày bắt đầu</label>
                        <input type="date" id="start-date" name="start-date" class="form-control" min="${today}" max="9999-12-31"
                               value="<c:out value='${param["start-date"]}'/>" required>
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="end-date">Ngày kết thúc</label>
                        <input type="date" id="end-date" name="end-date" class="form-control" min="${today}" max="9999-12-31"
                               data-after-date="start-date" data-allow-same-date
                               value="<c:out value='${param["end-date"]}'/>" required>
                    </div>
                </div>
                <div class="form-text mb-3">Có hiệu lực từ 00:00:00 ngày bắt đầu đến hết 23:59:59 ngày kết thúc theo giờ Việt Nam.</div>

                <fieldset class="mb-3" aria-describedby="room-type-help room-type-error">
                    <legend class="form-label fs-6">Hạng phòng áp dụng</legend>
                    <details id="room-type-picker" class="position-relative"
                             ${voucherError == 'invalid-room-types' ? 'open' : ''}>
                        <summary class="form-control dropdown-toggle d-flex align-items-center justify-content-between user-select-none"
                                 aria-describedby="room-type-help room-type-error">
                            <span id="room-type-selection">Chọn hạng phòng</span>
                        </summary>
                        <div class="position-absolute z-3 w-100 bg-white border rounded shadow-sm mt-1 p-2 overflow-auto"
                             style="max-height: 16rem;">
                            <c:forEach var="roomType" items="${roomTypes}">
                                <label class="d-flex align-items-center gap-2 rounded px-2 py-2 user-select-none">
                                    <input class="form-check-input mt-0 flex-shrink-0" type="checkbox"
                                           name="room-type" value="${roomType.id}"
                                           ${not empty selectedRoomTypes and selectedRoomTypes.contains(roomType.id) ? 'checked' : ''}>
                                    <span><c:out value="${roomType.name}"/></span>
                                </label>
                            </c:forEach>
                            <c:if test="${empty roomTypes}">
                                <div class="text-body-secondary px-2 py-2">Không có hạng phòng đang hoạt động.</div>
                            </c:if>
                        </div>
                    </details>
                    <div class="form-text" id="room-type-help">Có thể chọn nhiều hạng. Voucher áp dụng khi mọi hạng phòng trong đơn đều được chọn.</div>
                    <div class="form-text text-danger" id="room-type-error" role="alert" hidden>Chọn ít nhất một hạng phòng.</div>
                </fieldset>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="minimum-amount">Tiền phòng tối thiểu (đồng)</label>
                        <input type="text" inputmode="numeric" id="minimum-amount" name="minimum-amount" class="form-control"
                               maxlength="21" aria-describedby="minimum-help" value="<c:out value='${param["minimum-amount"]}'/>">
                        <div id="minimum-help" class="form-text">Bội số của 1.000 đồng, chỉ tính giá phòng cơ bản. Để trống hoặc nhập 0 nếu không giới hạn.</div>
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="maximum-discount">Giảm tối đa (đồng)</label>
                        <input type="text" inputmode="numeric" id="maximum-discount" name="maximum-discount" class="form-control"
                               maxlength="21" value="<c:out value='${param["maximum-discount"]}'/>">
                        <div class="form-text">Từ 10.000 đồng. Bắt buộc khi giảm trên 20%.</div>
                        <div class="form-text text-warning-emphasis" id="cap-warning" role="status" hidden>Mức giảm tối đa lớn hơn tiền phòng tối thiểu.</div>
                    </div>
                </div>

                <div class="form-check mb-4">
                    <input class="form-check-input" type="checkbox" name="active"
                           id="active" ${pageContext.request.method == 'GET' or not empty param.active ? 'checked' : ''}>
                    <label class="form-check-label" for="active"><span>Đang hoạt động</span></label>
                </div>

                <input type="hidden" name="action" value="create">
                <div class="text-end">
                    <button type="submit" class="btn btn-primary" ${empty roomTypes ? 'disabled' : ''}><span>Tạo mới</span></button>
                    <a data-voucher-close href="${pageContext.request.contextPath}/discounts"
                       class="btn btn-secondary"><span>Hủy</span></a>
                </div>
            </form>
        </div>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
<script src="${pageContext.request.contextPath}/assets/js/voucher-create.js?v=4" defer></script>
</body>
</html>
