<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c"
           uri="jakarta.tags.core" %>

<%@page contentType="text/html"
        pageEncoding="UTF-8"%>

<!DOCTYPE html>

<html lang="vi" class="customer-detail-page">

    <head>

        <meta
            http-equiv="Content-Type"
            content="text/html; charset=UTF-8">

        <title>Chi tiết khách hàng</title>

        <link
            href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css"
            rel="stylesheet">

        <link
            href="<%= request.getContextPath()%>/assets/css/general.css?v=uc49-scroll"
            rel="stylesheet">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
    </head>

    <body class="bg-light">

        <div class="body-wrapper">

            <%@include file="/WEB-INF/include/header.jsp" %>


            <main class="container py-5">


                <!-- ========================================= -->
                <!-- MESSAGES                                  -->
                <!-- ========================================= -->

                <c:if test="${param.message == 'info-updated'}">
                    <div class="alert alert-success text-center">
                        <span>Đã cập nhật thông tin khách hàng.</span>
                    </div>
                </c:if>

                <c:if test="${param.message == 'info-update-failed'}">
                    <div class="alert alert-danger text-center">
                        <span>Không thể cập nhật thông tin. Email có thể đã được sử dụng.</span>
                    </div>
                </c:if>

                <c:if test="${param.message == 'invalid-data'}">
                    <div class="alert alert-danger text-center">
                        <span>Thông tin khách hàng không hợp lệ.</span>
                    </div>
                </c:if>

                <div
                    class="card
                    border-0
                    shadow
                    rounded-4">


                    <div class="card-body p-5">


                        <div
                            class="d-flex
                            justify-content-between
                            align-items-center
                            mb-4">


                            <h2 class="mb-0">

                                <span>Chi tiết khách hàng</span>

                            </h2>


                            <a
                                href="${pageContext.request.contextPath}/customers"
                                class="btn btn-outline-secondary">

                                <span>Quay lại</span>

                            </a>


                        </div>


                        <!-- ================================= -->
                        <!-- PROFILE                           -->
                        <!-- ================================= -->

                        <div class="row g-4">


                            <div class="col-md-6">


                                <p>

                                    <strong>
                                        <span>Mã khách hàng:</span>
                                    </strong>

                                    ${customerDetail.customerID}

                                </p>


                                <p>

                                    <strong>
                                        <span>Tên:</span>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.firstName}">
                                            ${customerDetail.firstName}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <span>Họ:</span>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.lastName}">
                                            ${customerDetail.lastName}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <span>Email:</span>
                                    </strong>

                                    ${customerDetail.email}

                                </p>


                                <p>

                                    <strong>
                                        <span>Điện thoại:</span>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.phone}">
                                            ${customerDetail.phone}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                            </div>


                            <div class="col-md-6">


                                <p>

                                    <strong>
                                        <span>Tên đăng nhập:</span>
                                    </strong>

                                    ${customerDetail.user.username}

                                </p>


                                <p>

                                    <strong>
                                        <span>Tên hiển thị:</span>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.user.displayName}">

                                            ${customerDetail.user.displayName}

                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <span>Quốc gia:</span>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.country}">
                                            ${customerDetail.country}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <span>Thành phố:</span>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.city}">
                                            ${customerDetail.city}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                                <p>

                                    <strong>
                                        <span>Đường:</span>
                                    </strong>

                                    <c:choose>

                                        <c:when test="${not empty customerDetail.street}">
                                            ${customerDetail.street}
                                        </c:when>

                                        <c:otherwise>
                                            -
                                        </c:otherwise>

                                    </c:choose>

                                </p>


                            </div>


                        </div>


                        <hr class="my-4">


                        <h4 class="mb-3"><span>Quản lý thông tin khách hàng</span></h4>

                        <form action="${pageContext.request.contextPath}/customers" method="post" class="row g-3 mb-4">
                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                            <input type="hidden" name="action" value="update-info">
                            <input type="hidden" name="customer-id" value="${customerDetail.customerID}">

                            <div class="col-md-6">
                                <label class="form-label"><span>Tên</span></label>
                                <input class="form-control" name="first-name" maxlength="50" value="<c:out value='${customerDetail.firstName}'/>">
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><span>Họ</span></label>
                                <input class="form-control" name="last-name" maxlength="50" value="<c:out value='${customerDetail.lastName}'/>">
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><span>Email</span></label>
                                <input type="email" class="form-control" name="email" maxlength="100" ${customerDetail.user.id gt 0 ? 'required' : ''} value="<c:out value='${customerDetail.email}'/>">
                            </div>
                            <div class="col-md-6">
                                <label class="form-label"><span>Điện thoại</span></label>
                                <input class="form-control" name="phone" maxlength="20" value="<c:out value='${customerDetail.phone}'/>">
                            </div>
                            <div class="col-md-4">
                                <label class="form-label"><span>Quốc gia</span></label>
                                <input class="form-control" name="country" maxlength="50" value="<c:out value='${customerDetail.country}'/>">
                            </div>
                            <div class="col-md-4">
                                <label class="form-label"><span>Thành phố</span></label>
                                <input class="form-control" name="city" maxlength="50" value="<c:out value='${customerDetail.city}'/>">
                            </div>
                            <div class="col-md-4">
                                <label class="form-label"><span>Đường</span></label>
                                <input class="form-control" name="street" maxlength="100" value="<c:out value='${customerDetail.street}'/>">
                            </div>
                            <div class="col-12 text-end">
                                <button type="submit" class="btn btn-primary" onclick="return confirm('Cập nhật thông tin khách hàng này?');">
                                    <span>Cập nhật thông tin</span>
                                </button>
                            </div>
                        </form>

                        <hr class="my-4">

                        <!-- ================================= -->
                        <!-- ACCOUNT INFORMATION               -->
                        <!-- ================================= -->

                        <h4 class="mb-3">

                            <span>Thông tin tài khoản</span>

                        </h4>


                        <div class="row">


                            <div class="col-md-6">


                                <p>

                                    <strong>
                                        <span>Vai trò:</span>
                                    </strong>

                                    <ui:displayLabel value="${customerDetail.user.role}"/>

                                </p>


                                <p>

                                    <strong>
                                        <span>Ngày tạo:</span>
                                    </strong>

                                    ${customerDetail.user.createdAt}

                                </p>


                            </div>


                        </div>

                        <section id="account-status" aria-labelledby="account-status-title" class="border rounded-3 p-3 p-md-4 mt-3">
                            <h4 id="account-status-title"><span>Trạng thái tài khoản</span></h4>
                            <c:choose>
                                <c:when test="${customerDetail.user.id eq 0}">
                                    <span class="badge bg-secondary"><span>Hồ sơ khách chưa có tài khoản website</span></span>
                                </c:when>
                                <c:otherwise>
                                    <c:set var="currentStatus" value="${customerDetail.user.accountStatus}"/>
                                    <p><span>Trạng thái hiện tại</span>
                                        <span class="badge ${currentStatus eq 'active' ? 'bg-success' : currentStatus eq 'locked' ? 'bg-danger' : 'bg-secondary'}">
                                            <span><ui:displayLabel value="${currentStatus}"/></span>
                                        </span>
                                    </p>
                                    <c:choose>
                                        <c:when test="${param.message eq 'status-updated'}">
                                            <p class="alert alert-success" role="status"><span>Đã cập nhật trạng thái tài khoản.</span>
                                                <span><ui:displayLabel value="${param.from}"/></span> → <span><ui:displayLabel value="${param.to}"/></span>
                                            </p>
                                        </c:when>
                                        <c:when test="${param.message eq 'status-conflict'}">
                                            <p class="alert alert-warning" role="alert"><span>Trạng thái tài khoản vừa thay đổi. Vui lòng kiểm tra lại và thử lại.</span></p>
                                        </c:when>
                                        <c:when test="${param.message eq 'status-unchanged'}">
                                            <p class="alert alert-info" role="status"><span>Trạng thái tài khoản giữ nguyên.</span></p>
                                        </c:when>
                                        <c:when test="${param.message eq 'update-failed'}">
                                            <p class="alert alert-danger" role="alert"><span>Không thể cập nhật trạng thái tài khoản.</span></p>
                                        </c:when>
                                    </c:choose>
                                    <form id="status-form" action="<c:url value='/customers'/>" method="post"
                                          class="row g-2 align-items-end" data-current="${currentStatus}">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="update-status">
                                        <input type="hidden" name="customer-id" value="${customerDetail.customerID}">
                                        <input type="hidden" name="account-version" value="${customerDetail.accountVersion}">
                                        <div class="col-md-7">
                                            <label for="status-selection" class="form-label"><span>Trạng thái mới</span></label>
                                            <c:set var="accountStatusActions" value="${{
                                                'active': 'Kích hoạt tài khoản',
                                                'locked': 'Khóa tài khoản',
                                                'inactive': 'Ngừng hoạt động tài khoản'
                                            }}"/>
                                            <c:set var="accountStatusHints" value="${{
                                                'active': 'Khách hàng có thể đăng nhập lại vào tài khoản.',
                                                'locked': 'Khách hàng sẽ không thể đăng nhập khi tài khoản bị khóa.',
                                                'inactive': 'Khách hàng sẽ không thể đăng nhập khi tài khoản ngừng hoạt động.'
                                            }}"/>
                                            <select id="status-selection" name="account-status" class="form-select" required>
                                                <c:forTokens var="status" items="active,locked,inactive" delims=",">
                                                    <option value="${status}" ${status eq currentStatus ? 'selected' : ''}
                                                            data-action="<c:out value="${accountStatusActions[status]}"/>"
                                                            data-hint="<c:out value="${accountStatusHints[status]}"/>"><ui:displayLabel value="${status}"/></option>
                                                </c:forTokens>
                                            </select>
                                        </div>
                                        <div class="col-md-auto">
                                            <button id="status-save" class="btn btn-primary" type="submit"><span>Lưu trạng thái</span></button>
                                        </div>
                                    </form>
                                    <dialog id="status-confirm" aria-labelledby="status-confirm-title" class="m-auto border-0 rounded-3 shadow p-4">
                                        <h5 id="status-confirm-title"><span>Xác nhận thay đổi trạng thái</span></h5>
                                        <p><span>Tài khoản</span> <strong><c:out value="${customerDetail.user.username}"/></strong>
                                            · <c:out value="${customerDetail.lastName} ${customerDetail.firstName}"/></p>
                                        <p><span><ui:displayLabel value="${currentStatus}"/></span> → <strong id="status-target"></strong></p>
                                        <p id="status-effect"></p>
                                        <div class="d-flex justify-content-end gap-2">
                                            <button type="button" autofocus class="btn btn-outline-secondary" id="status-cancel"><span>Quay lại</span></button>
                                            <button type="submit" form="status-form" class="btn btn-primary" id="status-apply"></button>
                                        </div>
                                    </dialog>
                                </c:otherwise>
                            </c:choose>
                        </section>

                        <hr class="my-4">


                        <!-- ================================= -->
                        <!-- HISTORY                           -->
                        <!-- ================================= -->

                        <h4 class="mb-3">

                            <span>Lịch sử khách hàng</span>

                        </h4>


                        <div
                            class="d-flex
                            flex-wrap
                            gap-3">


                            <a
                                href="${pageContext.request.contextPath}/history?id=${customerDetail.customerID}&view=bookings"
                                class="btn btn-outline-primary">

                                <span>Xem lịch sử đặt phòng</span>

                            </a>


                            <a
                                href="${pageContext.request.contextPath}/history?id=${customerDetail.customerID}&view=payments"
                                class="btn btn-outline-success">

                                <span>Xem lịch sử thanh toán</span>

                            </a>


                        </div>


                    </div>


                </div>


            </main>


            <%@include file="/WEB-INF/include/footer.jsp" %>


        </div>


        <script
            src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js">
        </script>


        <script src="<c:url value='/assets/js/customer-account-status.js'/>" defer></script>
    </body>

</html>
