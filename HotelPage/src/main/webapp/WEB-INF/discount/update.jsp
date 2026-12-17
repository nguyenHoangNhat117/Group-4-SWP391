<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ page contentType="text/html" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <title>Cập nhật khuyến mãi</title>
    <link href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/assets/css/general.css" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/assets/css/luxe-ui.css" rel="stylesheet">
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
</head>
<body class="bg-light">
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container py-5 min-vh-100">
        <div data-voucher-panel="update" class="mx-auto bg-white p-5 rounded shadow" style="max-width: 760px;">
            <h2 class="mb-4 text-center">Cập nhật khuyến mãi</h2>

            <c:if test="${not empty voucherError}">
                <div class="alert alert-danger" role="alert">
                    <c:choose>
                        <c:when test="${voucherError == 'invalid-total'}">Số lượng không được nhỏ hơn ${requiredQuantity} lượt đã dùng/giữ chỗ.</c:when>
                        <c:when test="${voucherError == 'invalid-name'}">Tên chương trình phải có 5–100 ký tự.</c:when>
                        <c:when test="${voucherError == 'invalid-limit'}">Giới hạn mỗi tài khoản phải là số nguyên từ 1 đến 10.</c:when>
                        <c:when test="${voucherError == 'invalid-number'}">Số lượng phải từ 1 đến 100.000. Phần trăm giảm phải là số nguyên từ 1 đến 100.</c:when>
                        <c:when test="${voucherError == 'invalid-date-range'}">Ngày bắt đầu chưa có hiệu lực phải từ hôm nay. Ngày kết thúc phải từ hôm nay và bằng hoặc sau ngày bắt đầu.</c:when>
                        <c:when test="${voucherError == 'start-locked'}">Voucher đã có hiệu lực, không thể đổi ngày bắt đầu.</c:when>
                        <c:when test="${voucherError == 'invalid-room-types'}">Chọn ít nhất một hạng phòng đang hoạt động và không chọn trùng.</c:when>
                        <c:when test="${voucherError == 'duplicate-code'}">Không thể bật mã vì đã có voucher khác dùng mã này và đang bật.</c:when>
                        <c:when test="${voucherError == 'missing-cap'}">Nhập Giảm tối đa khi phần trăm giảm lớn hơn 20%.</c:when>
                        <c:when test="${voucherError == 'invalid-cap'}">Giảm tối đa phải là số nguyên từ 10.000 đồng.</c:when>
                        <c:when test="${voucherError == 'invalid-minimum'}">Tiền phòng tối thiểu phải là bội số của 1.000 đồng.</c:when>
                        <c:when test="${voucherError == 'confirm-high-rate'}">Xác nhận phần trăm giảm lớn hơn 30% trước khi lưu.</c:when>
                        <c:when test="${voucherError == 'confirm-room-removal'}">Voucher đã có lượt dùng hoặc giữ chỗ. Hãy xác nhận bỏ hạng phòng trước khi lưu.</c:when>
                        <c:when test="${voucherError == 'confirm-deactivation'}">Các đơn đang giữ chỗ vẫn giữ ưu đãi; voucher không áp dụng cho lượt mới. Hãy xác nhận để tắt voucher.</c:when>
                        <c:when test="${voucherError == 'stale-update'}">Voucher đã được thay đổi. Hãy kiểm tra dữ liệu mới nhất bên dưới trước khi lưu lại.</c:when>
                        <c:when test="${voucherError == 'room-types-unavailable'}">Chưa thể tải danh sách hạng phòng. Vui lòng thử lại.</c:when>
                        <c:when test="${voucherError == 'update-failed'}">Chưa thể lưu khuyến mãi. Vui lòng thử lại.</c:when>
                        <c:otherwise>Kiểm tra lại các trường bắt buộc và định dạng số, ngày.</c:otherwise>
                    </c:choose>
                </div>
            </c:if>

            <form id="voucher-update-form" action="${pageContext.request.contextPath}/discounts" method="post"
                  data-time-zone="${voucherTimeZone}" data-start="${discount.startDate}"
                  data-rate="${discount.applicableSaleOff}" data-limit="${discount.perCustomerLimit}"
                  data-used="${discount.usedQuantity}" data-reserved="${discount.reservedQuantity}"
                  data-active="${discount.active}" data-room-count="${editState.roomTypeIds.size()}">
                <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
                <input type="hidden" name="id" value="${discount.id}">
                <input type="hidden" name="version" value="${editState.version}">

                <div class="mb-3">
                    <label class="form-label" for="program-name">Tên chương trình</label>
                    <input type="text" id="program-name" name="program-name" class="form-control" minlength="5" maxlength="100"
                           value="<c:out value='${updateSubmitted ? param["program-name"] : discount.programName}'/>" required>
                </div>
                <div class="mb-3">
                    <label class="form-label" for="voucher-code">Mã khuyến mãi</label>
                    <input type="text" id="voucher-code" class="form-control bg-light text-secondary"
                           value="<c:out value='${discount.code}'/>" readonly>
                </div>

                <div class="row">
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="quantity">Số lượng toàn hệ thống</label>
                        <input type="number" id="quantity" name="quantity" class="form-control" step="1"
                               min="${discount.usedQuantity > 0 ? discount.usedQuantity : 1}" max="100000"
                               value="<c:out value='${updateSubmitted ? param.quantity : discount.totalQuantity}'/>"
                               aria-describedby="quantity-help" required>
                        <div class="form-text" id="quantity-help">${discount.usedQuantity} lượt đã dùng hoặc giữ chỗ.</div>
                    </div>
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="per-customer-limit">Giới hạn mỗi tài khoản</label>
                        <input type="number" id="per-customer-limit" name="per-customer-limit" class="form-control"
                               min="1" max="10" step="1" aria-describedby="limit-warning"
                               value="<c:out value='${updateSubmitted ? param["per-customer-limit"] : (empty discount.perCustomerLimit ? 1 : discount.perCustomerLimit)}'/>" required>
                        <div class="form-text text-warning-emphasis" id="limit-warning" role="status" hidden>Giới hạn mới chỉ áp dụng cho lượt dùng sau. Các lượt đã dùng vẫn được giữ.</div>
                    </div>
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="sale-off">Phần trăm giảm</label>
                        <input type="number" id="sale-off" name="sale-off" class="form-control"
                               min="1" max="100" step="1" aria-describedby="rate-warning"
                                    value="<c:out value='${updateSubmitted ? param["sale-off"] : discount.applicableSaleOff.stripTrailingZeros().toPlainString()}'/>" required>
                        <div class="form-text text-warning-emphasis" id="rate-warning" role="status" hidden>Mức giảm mới chỉ áp dụng cho lượt dùng sau; các đơn đã đặt/giữ chỗ giữ nguyên mức cũ.</div>
                    </div>
                </div>

                <div class="row">
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="start-date">Ngày bắt đầu</label>
                        <div id="start-date-wrapper" ${startLocked ? 'title="Không thể đổi ngày bắt đầu của mã đã có hiệu lực."' : ''}>
                            <input type="date" id="start-date" name="start-date" class="form-control"
                               min="${today}" max="9999-12-31"
                                   value="<c:out value='${updateSubmitted and not startLocked ? param["start-date"] : discount.startDate}'/>"
                                   aria-describedby="start-lock-help voucher-date-help" ${startLocked ? 'disabled' : 'required'}>
                        </div>
                        <div class="form-text" id="start-lock-help" ${startLocked ? '' : 'hidden'}>Không thể đổi ngày bắt đầu của mã đã có hiệu lực.</div>
                    </div>
                    <div class="col-md-4 mb-3">
                        <label class="form-label" for="end-date">Ngày kết thúc</label>
                        <input type="date" id="end-date" name="end-date" class="form-control" min="${today}" max="9999-12-31"
                               value="<c:out value='${updateSubmitted ? param["end-date"] : discount.endDate}'/>"
                               aria-describedby="voucher-date-help" required>
                    </div>
                    <fieldset class="col-md-4 mb-3" aria-describedby="room-type-help room-type-error">
                        <legend class="form-label fs-6">Hạng phòng áp dụng</legend>
                        <details id="room-type-picker" class="position-relative" ${voucherError == 'invalid-room-types' ? 'open' : ''}>
                            <summary class="form-control dropdown-toggle d-flex align-items-center justify-content-between">
                                <span id="room-type-selection">Chọn hạng phòng</span>
                            </summary>
                            <div class="position-absolute z-3 w-100 bg-white border rounded shadow-sm mt-1 p-2 overflow-auto"
                                 style="max-height: 16rem;">
                                <c:forEach var="roomType" items="${roomTypes}">
                                    <label class="d-flex align-items-center gap-2 rounded px-2 py-2">
                                        <input class="form-check-input mt-0 flex-shrink-0" type="checkbox" name="room-type"
                                               value="${roomType.id}" data-original="${editState.roomTypeIds.contains(roomType.id)}"
                                               ${selectedRoomTypes.contains(roomType.id) ? 'checked' : ''}>
                                        <span><c:out value="${roomType.name}"/></span>
                                    </label>
                                </c:forEach>
                                <c:if test="${empty roomTypes}">
                                    <div class="text-body-secondary px-2 py-2">Không có hạng phòng đang hoạt động.</div>
                                </c:if>
                            </div>
                        </details>
                        <div class="form-text" id="room-type-help">Mọi phòng trong đơn phải thuộc các hạng đã chọn.</div>
                        <div class="form-text text-danger" id="room-type-error" role="alert" hidden>Chọn ít nhất một hạng phòng.</div>
                    </fieldset>
                </div>
                <div class="form-text mb-3" id="voucher-date-help">Hiệu lực từ 00:00 ngày bắt đầu đến hết ngày kết thúc (giờ Việt Nam).</div>

                <div class="row">
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="minimum-amount">Tiền phòng tối thiểu (đồng)</label>
                        <input type="text" inputmode="numeric" id="minimum-amount" name="minimum-amount" class="form-control"
                               maxlength="21" aria-describedby="minimum-help"
                               value="<c:out value='${updateSubmitted ? param["minimum-amount"] : (empty discount.minimumAmount ? "" : discount.minimumAmount.stripTrailingZeros().toPlainString())}'/>">
                        <div id="minimum-help" class="form-text">Bội số 1.000 đồng, chỉ tính tiền phòng cơ bản. Để trống hoặc nhập 0 nếu không giới hạn.</div>
                    </div>
                    <div class="col-md-6 mb-3">
                        <label class="form-label" for="maximum-discount">Giảm tối đa (đồng)<span id="cap-required" aria-hidden="true" hidden> *</span></label>
                        <input type="text" inputmode="numeric" id="maximum-discount" name="maximum-discount" class="form-control"
                               maxlength="21" aria-describedby="cap-help cap-warning"
                               value="<c:out value='${updateSubmitted ? param["maximum-discount"] : (empty discount.maximumDiscount ? "" : discount.maximumDiscount.stripTrailingZeros().toPlainString())}'/>">
                        <div class="form-text" id="cap-help">Từ 10.000 đồng. Bắt buộc khi giảm trên 20%.</div>
                        <div class="form-text text-warning-emphasis" id="cap-warning" role="status" hidden>Giảm tối đa lớn hơn tiền phòng tối thiểu.</div>
                    </div>
                </div>

                <div class="form-check form-switch mb-3">
                    <input class="form-check-input" type="checkbox" role="switch" name="active" id="active"
                           ${(updateSubmitted ? not empty param.active : discount.active) ? 'checked' : ''}>
                    <label class="form-check-label" for="active">Đang hoạt động</label>
                </div>

                <div id="voucher-confirmations">
                    <div class="form-check mb-2">
                        <input class="form-check-input" type="checkbox" name="confirm-high-rate" id="confirm-high-rate" value="yes">
                        <label class="form-check-label" for="confirm-high-rate">Xác nhận thay đổi phần trăm giảm lên trên 30%.</label>
                    </div>
                    <div class="form-check mb-2">
                        <input class="form-check-input" type="checkbox" name="confirm-room-removal" id="confirm-room-removal" value="yes">
                        <label class="form-check-label" for="confirm-room-removal">Xác nhận bỏ hạng phòng khỏi voucher đã có lượt dùng hoặc giữ chỗ.</label>
                    </div>
                    <div class="form-check mb-3">
                        <input class="form-check-input" type="checkbox" name="confirm-deactivation" id="confirm-deactivation" value="yes">
                        <label class="form-check-label" for="confirm-deactivation">Xác nhận tắt voucher. Các đơn đang giữ chỗ vẫn giữ ưu đãi; voucher không áp dụng cho lượt mới.</label>
                    </div>
                </div>

                <div class="d-flex flex-wrap justify-content-end gap-2">
                    <button type="submit" name="action" value="update" class="btn btn-primary" ${empty roomTypes ? 'disabled' : ''}>Cập nhật</button>
                    <a data-voucher-close href="${pageContext.request.contextPath}/discounts" class="btn btn-secondary">Hủy</a>
                </div>
            </form>
        </div>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
<script src="${pageContext.request.contextPath}/assets/js/voucher-update.js?v=3" defer></script>
</body>
</html>
