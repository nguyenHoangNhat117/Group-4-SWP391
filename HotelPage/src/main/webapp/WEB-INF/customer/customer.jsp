<%@ taglib prefix="c"
           uri="jakarta.tags.core" %>

<%@page contentType="text/html"
        pageEncoding="UTF-8"%>

<!DOCTYPE html>

<html lang="vi">

<head>

    <meta
        http-equiv="Content-Type"
        content="text/html; charset=UTF-8">

    <title>Quản lý khách hàng</title>

    <link
        href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css"
        rel="stylesheet">

    <link
        href="<%= request.getContextPath()%>/assets/css/general.css"
        rel="stylesheet">


    <link href="${pageContext.request.contextPath}/assets/css/luxe-admin-suite.css" rel="stylesheet">
    <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css?v=customer-filters">
</head>

<body class="management-page luxe-admin-suite luxe-admin-customers">

<div class="body-wrapper">

    <%@include file="/WEB-INF/include/header.jsp" %>


    <main><div class="container py-5">
        <div class="luxe-admin-banner" aria-label="Quản lý khách hàng">
          <span class="luxe-admin-banner-eyebrow">LUXE ESCAPE <span aria-hidden="true">/</span> <span>CHĂM SÓC KHÁCH HÀNG</span></span>
          <span class="luxe-admin-banner-title"><span>Quản lý khách hàng</span></span>
          <span class="luxe-admin-banner-art" aria-hidden="true"></span>
        </div>








            <!-- ========================================= -->
            <!-- MESSAGES                                  -->
            <!-- ========================================= -->

            <c:if test="${param.message == 'invalid-data'}">

                <div class="alert alert-danger text-center">

                    <span>Thông tin khách hàng không hợp lệ.</span>

                </div>

            </c:if>


            <c:if test="${param.message == 'customer-not-found'}">

                <div class="alert alert-danger text-center">

                    <span>Không tìm thấy khách hàng.</span>

                </div>

            </c:if>


            <!-- ========================================= -->
            <!-- SEARCH / FILTER                           -->
            <!-- ========================================= -->

            <form
                action="${pageContext.request.contextPath}/customers"
                method="get"
                class="row g-3 mb-4 customer-list-filters">


                <input
                    type="hidden"
                    name="view"
                    value="list">


                <!-- Search -->

                <div class="col-md-7">

                    <label
                        for="keyword"
                        class="form-label fw-semibold">

                        <span>Tìm khách hàng</span>

                    </label>


                    <input
                        type="text"
                        id="keyword"
                        name="keyword"
                        class="form-control"
                        value="${keyword}"
                        placeholder="Mã, tên, email, điện thoại hoặc tên đăng nhập">

                </div>


                <!-- Status -->

                <div class="col-md-3">

                    <label
                        for="status"
                        class="form-label fw-semibold">

                        <span>Trạng thái tài khoản</span>

                    </label>


                    <select
                        id="status"
                        name="status"
                        class="form-select">


                        <option value="">
                            Tất cả trạng thái
                        </option>


                        <option
                            value="active"
                            ${selectedStatus == 'active'
                              ? 'selected'
                              : ''}>

                            Đang hoạt động

                        </option>


                        <option
                            value="locked"
                            ${selectedStatus == 'locked'
                              ? 'selected'
                              : ''}>

                            Đã khóa

                        </option>


                        <option
                            value="inactive"
                            ${selectedStatus == 'inactive'
                              ? 'selected'
                              : ''}>

                            Ngừng hoạt động

                        </option>


                    </select>

                </div>


                <div
                    class="col-md-2
                           d-flex
                           align-items-end">


                    <button
                        type="submit"
                        class="btn btn-primary w-100">

                        <span>Tìm kiếm</span>

                    </button>


                </div>


            </form>


            <div
                class="d-flex
                       justify-content-between
                       align-items-center
                       mb-3">


                <span class="text-muted">

                    <span>Tổng cộng:</span>
                    ${totalCustomers}
                    <span>khách hàng</span>

                </span>


                <c:if test="${not empty keyword
                              || not empty selectedStatus}">

                    <a
                        href="${pageContext.request.contextPath}/customers"
                        class="btn btn-outline-secondary btn-sm">

                        <span>Xóa bộ lọc</span>

                    </a>

                </c:if>


            </div>


            <!-- ========================================= -->
            <!-- CUSTOMER LIST                             -->
            <!-- ========================================= -->

            <c:choose>


                <c:when test="${not empty customers}">


                    <div class="table-responsive">


                        <table
                            class="table
                                   table-hover
                                   table-bordered
                                   align-middle">


                            <thead class="table-dark">


                                <tr>

                                    <th class="text-center">
                                        <span>Mã</span>
                                    </th>

                                    <th>
                                        <span>Khách hàng</span>
                                    </th>

                                    <th>
                                        <span>Email</span>
                                    </th>

                                    <th>
                                        <span>Điện thoại</span>
                                    </th>

                                    <th>
                                        <span>Tên đăng nhập</span>
                                    </th>

                                    <th>
                                        <span>Trạng thái</span>
                                    </th>

                                    <th class="text-center">
                                        <span>Thao tác</span>
                                    </th>

                                </tr>


                            </thead>


                            <tbody>


                                <c:forEach
                                    var="customer"
                                    items="${customers}">


                                    <tr>


                                        <td class="text-center">

                                            ${customer.customerID}

                                        </td>


                                        <td>


                                            <c:choose>

                                                <c:when test="${not empty customer.firstName
                                                                || not empty customer.lastName}">

                                                    ${customer.firstName}
                                                    ${customer.lastName}

                                                </c:when>


                                                <c:otherwise>

                                                    <span class="text-muted">

                                                        <span>Chưa cung cấp</span>

                                                    </span>

                                                </c:otherwise>

                                            </c:choose>


                                            <c:if test="${not empty customer.user.displayName}">

                                                <br>

                                                <small class="text-muted">

                                                    ${customer.user.displayName}

                                                </small>

                                            </c:if>


                                        </td>


                                        <td>

                                            ${customer.email}

                                        </td>


                                        <td>

                                            <c:choose>

                                                <c:when test="${not empty customer.phone}">

                                                    ${customer.phone}

                                                </c:when>

                                                <c:otherwise>

                                                    -

                                                </c:otherwise>

                                            </c:choose>

                                        </td>


                                        <td>

                                            ${customer.user.username}

                                        </td>


                                        <!-- Account Status -->

                                        <td>


                                            <c:choose>


                                                <c:when test="${customer.user.accountStatus == 'active'}">

                                                    <span
                                                        class="badge bg-success">

                                                        <span>Đang hoạt động</span>

                                                    </span>

                                                </c:when>


                                                <c:when test="${customer.user.accountStatus == 'locked'}">

                                                    <span
                                                        class="badge bg-danger">

                                                        <span>Đã khóa</span>

                                                    </span>

                                                </c:when>


                                                <c:when test="${customer.user.accountStatus == 'inactive'}">

                                                    <span
                                                        class="badge bg-secondary">

                                                        <span>Ngừng hoạt động</span>

                                                    </span>

                                                </c:when>


                                            </c:choose>


                                        </td>


                                        <!-- Actions -->

                                        <td class="text-center">


                                            <div
                                                class="d-flex
                                                       flex-wrap
                                                       justify-content-center
                                                       gap-2">


                                                <!-- Details -->

                                                <a
                                                    href="${pageContext.request.contextPath}/customers?view=detail&id=${customer.customerID}"
                                                    class="btn
                                                           btn-outline-primary
                                                           btn-sm">

                                                    <span>Chi tiết</span>

                                                </a>


                                                <!-- Booking History -->

                                                <a
                                                    href="${pageContext.request.contextPath}/history?id=${customer.customerID}&view=bookings"
                                                    class="btn
                                                           btn-outline-success
                                                           btn-sm">

                                                    <span>Đặt phòng</span>

                                                </a>


                                                <!-- Payment History -->

                                                <a
                                                    href="${pageContext.request.contextPath}/history?id=${customer.customerID}&view=payments"
                                                    class="btn
                                                           btn-outline-secondary
                                                           btn-sm">

                                                    <span>Thanh toán</span>

                                                </a>


                                            </div>


                                        </td>


                                    </tr>


                                </c:forEach>


                            </tbody>


                        </table>


                    </div>


                    <!-- ================================= -->
                    <!-- PAGINATION                        -->
                    <!-- ================================= -->

                    <c:if test="${totalPages > 1}">


                        <nav
                            aria-label="Phân trang khách hàng"
                            class="d-flex
                                   justify-content-center
                                   mt-4">


                            <ul class="pagination">


                                <li
                                    class="page-item
                                           ${currentPage == 1
                                             ? 'disabled'
                                             : ''}">


                                    <a
                                        class="page-link"
                                        href="${pageContext.request.contextPath}/customers?view=list&page-index=${currentPage - 1}&keyword=${keyword}&status=${selectedStatus}">

                                        <span>Trước</span>

                                    </a>


                                </li>


                                <c:forEach
                                    var="i"
                                    begin="1"
                                    end="${totalPages}">


                                    <li
                                        class="page-item
                                               ${currentPage == i
                                                 ? 'active'
                                                 : ''}">


                                        <a
                                            class="page-link"
                                            href="${pageContext.request.contextPath}/customers?view=list&page-index=${i}&keyword=${keyword}&status=${selectedStatus}">

                                            ${i}

                                        </a>


                                    </li>


                                </c:forEach>


                                <li
                                    class="page-item
                                           ${currentPage == totalPages
                                             ? 'disabled'
                                             : ''}">


                                    <a
                                        class="page-link"
                                        href="${pageContext.request.contextPath}/customers?view=list&page-index=${currentPage + 1}&keyword=${keyword}&status=${selectedStatus}">

                                        <span>Tiếp</span>

                                    </a>


                                </li>


                            </ul>


                        </nav>


                    </c:if>


                </c:when>


                <c:otherwise>


                    <div
                        class="alert
                               alert-info
                               text-center">


                        <span>Không tìm thấy khách hàng.</span>

                    </div>


                </c:otherwise>


            </c:choose>


        </div>


    </main>


    <%@include file="/WEB-INF/include/footer.jsp" %>


</div>


<script
    src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js">
</script>


<script src="${pageContext.request.contextPath}/assets/js/management.js"></script>
</body>

</html>