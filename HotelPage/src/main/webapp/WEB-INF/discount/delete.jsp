<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="confirmationTitle" value="${temporaryDeactivation ? 'Tắt voucher' : 'Ngừng áp dụng voucher'}" />
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>${confirmationTitle}</title>
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link href="<%= request.getContextPath()%>/assets/css/general.css" rel="stylesheet">
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
</head>
    <body class="bg-light">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>
            <main class="min-vh-50 d-flex justify-content-center align-items-center px-3 py-5">
                <section data-voucher-panel="delete" class="bg-white shadow rounded-4 p-4 p-sm-5 w-100" style="max-width: 560px;"
                         aria-labelledby="voucher-confirmation-title">
                    <div class="mb-4 text-center">
                        <h1 class="h2 mb-2 text-dark" id="voucher-confirmation-title">${confirmationTitle}</h1>
                        <p class="mb-0 text-break"><strong><c:out value="${discount.code}"/></strong></p>
                        <c:if test="${not empty discount.programName}">
                            <p class="small text-muted text-break mb-0"><c:out value="${discount.programName}"/></p>
                        </c:if>
                    </div>
                    <c:choose>
                        <c:when test="${discount.archived}">
                            <p class="text-center" role="status">Voucher đã được gỡ khỏi danh sách.</p>
                            <div class="d-flex justify-content-center">
                                <a data-voucher-close href="${pageContext.request.contextPath}/discounts" class="btn btn-outline-secondary">Về danh sách</a>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <form action="${pageContext.request.contextPath}/discounts" method="post">
                                <c:choose>
                                    <c:when test="${voucherError == 'stale-deactivation'}">
                                        <p class="alert alert-warning" role="alert">Thông tin voucher hoặc tình trạng giữ chỗ đã thay đổi. Vui lòng kiểm tra và xác nhận lại.</p>
                                    </c:when>
                                    <c:when test="${voucherError == 'confirm-deactivation'}">
                                        <p class="alert alert-warning" role="alert">Vui lòng xác nhận để tiếp tục.</p>
                                    </c:when>
                                </c:choose>
                                <div class="bg-light border rounded-3 p-3 mb-4">
                                    <c:choose>
                                        <c:when test="${temporaryDeactivation}">
                                            <p class="mb-0">Voucher sẽ tạm dừng cho lượt đặt mới. Bạn có thể bật lại từ danh sách.</p>
                                        </c:when>
                                        <c:otherwise>
                                            <p class="mb-0">Voucher sẽ bị gỡ khỏi danh sách và ngừng áp dụng cho lượt đặt mới. Lịch sử thanh toán được giữ lại.</p>
                                        </c:otherwise>
                                    </c:choose>
                                    <c:if test="${discount.reservedQuantity > 0}">
                                        <p class="mt-2 mb-0 fw-semibold">Các đơn đang giữ chỗ vẫn giữ ưu đãi.</p>
                                    </c:if>
                                </div>

                                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                <input type="hidden" name="action" value="${temporaryDeactivation ? 'set-active' : 'delete'}">
                                <input type="hidden" name="id" value="${discount.id}">
                                <c:choose>
                                    <c:when test="${temporaryDeactivation}">
                                        <input type="hidden" name="target-active" value="false">
                                    </c:when>
                                    <c:otherwise>
                                        <input type="hidden" name="version" value="${deactivationVersion}">
                                    </c:otherwise>
                                </c:choose>
                                <div class="form-check mb-4">
                                    <input class="form-check-input" type="checkbox" id="confirm-deactivation"
                                           name="confirm-deactivation" value="yes" required>
                                    <label class="form-check-label" for="confirm-deactivation">
                                        ${temporaryDeactivation ? 'Tôi xác nhận tắt voucher này.' : 'Tôi xác nhận gỡ voucher khỏi danh sách.'}
                                    </label>
                                </div>

                                <div class="d-grid d-sm-flex justify-content-sm-end gap-2 border-top pt-3">
                                    <a data-voucher-close href="${pageContext.request.contextPath}/discounts" class="btn btn-outline-secondary px-4">Hủy</a>
                                    <button type="submit" class="btn btn-danger px-4">${temporaryDeactivation ? 'Tắt voucher' : 'Ngừng áp dụng'}</button>
                                </div>
                            </form>
                        </c:otherwise>
                    </c:choose>
                </section>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>
        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
    </body>
</html>
