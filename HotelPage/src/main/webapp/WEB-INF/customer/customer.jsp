<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="customerListUrl" value="/customers"><c:param name="view" value="list"/></c:url>
<!DOCTYPE html>
<html lang="vi" class="cm-html">
<head>
    <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Quản lý khách hàng | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-modern.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/customer-management.css?v=5'/>">
</head>
<body class="cm-body"><div class="body-wrapper">
<%@ include file="/WEB-INF/include/header.jsp" %>
<main class="cm-page" aria-labelledby="cm-title">
    <ui:workspaceBanner section="Chăm sóc khách hàng" title="Quản lý khách hàng" headingId="cm-title"/>
    <c:choose><c:when test="${param.message eq 'invalid-data'}"><div class="cm-notice cm-notice-error" role="alert">Thông tin khách hàng không hợp lệ.</div></c:when><c:when test="${param.message eq 'customer-not-found'}"><div class="cm-notice cm-notice-error" role="alert">Không tìm thấy khách hàng.</div></c:when></c:choose>
    <form class="cm-filters" action="<c:url value='/customers'/>" method="get" role="search" aria-label="Tìm khách hàng">
        <input type="hidden" name="view" value="list">
        <div class="cm-field cm-search-field"><label for="keyword">Tìm khách hàng</label><input id="keyword" name="keyword" type="search" value="<c:out value='${keyword}'/>" placeholder="Mã, tên, email, điện thoại hoặc tên đăng nhập"></div>
        <div class="cm-field cm-status-filter"><label for="status">Trạng thái tài khoản</label><select id="status" name="status"><option value="">Tất cả trạng thái</option><option value="active" ${selectedStatus eq 'active' ? 'selected' : ''}>Đang hoạt động</option><option value="locked" ${selectedStatus eq 'locked' ? 'selected' : ''}>Đã khóa</option><option value="inactive" ${selectedStatus eq 'inactive' ? 'selected' : ''}>Ngừng hoạt động</option></select></div>
        <div class="cm-filter-actions"><button class="cm-button" type="submit">Tìm kiếm</button><c:if test="${not empty keyword or not empty selectedStatus}"><a class="cm-button cm-button-outline" href="<c:out value='${customerListUrl}'/>">Xóa bộ lọc</a></c:if></div>
    </form>
    <c:choose>
        <c:when test="${not empty customers}">
            <div class="cm-table-wrap"><table class="cm-table"><thead><tr><th scope="col">Mã</th><th scope="col">Khách hàng</th><th scope="col">Email</th><th scope="col">Điện thoại</th><th scope="col">Tên đăng nhập</th><th scope="col" class="cm-status-column">Trạng thái</th><th scope="col" class="cm-actions-column">Thao tác</th></tr></thead><tbody>
                <c:forEach var="customer" items="${customers}">
                    <c:url var="customerDetailUrl" value="/customers"><c:param name="view" value="detail"/><c:param name="id" value="${customer.customerID}"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/><c:param name="page-index" value="${currentPage}"/></c:url>
                    <tr><td class="cm-id">#<c:out value="${customer.customerID}"/></td>
                        <td class="cm-name-cell"><c:choose><c:when test="${not empty customer.firstName or not empty customer.lastName}"><strong><c:out value="${customer.lastName} ${customer.firstName}"/></strong></c:when><c:otherwise><span class="cm-muted">Chưa cung cấp</span></c:otherwise></c:choose><c:if test="${not empty customer.user.displayName}"><small><c:out value="${customer.user.displayName}"/></small></c:if></td>
                        <td class="cm-email-cell"><c:choose><c:when test="${not empty customer.email}"><c:out value="${customer.email}"/></c:when><c:otherwise>—</c:otherwise></c:choose></td>
                        <td class="cm-nowrap"><c:choose><c:when test="${not empty customer.phone}"><c:out value="${customer.phone}"/></c:when><c:otherwise>—</c:otherwise></c:choose></td>
                        <td><c:choose><c:when test="${customer.user.id gt 0}"><c:out value="${customer.user.username}"/></c:when><c:otherwise><span class="cm-muted">Chưa có tài khoản</span></c:otherwise></c:choose></td>
                        <td class="cm-status-column"><c:choose><c:when test="${customer.user.id le 0}"><span class="cm-status cm-status-none">Chưa có tài khoản</span></c:when><c:when test="${customer.user.accountStatus eq 'active'}"><span class="cm-status cm-status-active">Đang hoạt động</span></c:when><c:when test="${customer.user.accountStatus eq 'locked'}"><span class="cm-status cm-status-locked">Đã khóa</span></c:when><c:when test="${customer.user.accountStatus eq 'inactive'}"><span class="cm-status cm-status-inactive">Ngừng hoạt động</span></c:when><c:otherwise><span class="cm-status cm-status-none">Chưa xác định</span></c:otherwise></c:choose></td>
                        <td class="cm-actions-column"><a href="<c:out value='${customerDetailUrl}'/>" class="row-action inspect" aria-label="Xem chi tiết khách hàng" title="Xem chi tiết khách hàng"><ui:actionIcon name="eye"/></a></td>
                    </tr>
                </c:forEach>
            </tbody></table></div>
            <c:if test="${totalPages gt 1}"><nav class="cm-pagination" aria-label="Phân trang khách hàng">
                <c:choose><c:when test="${currentPage gt 1}"><c:url var="previousCustomerPage" value="/customers"><c:param name="view" value="list"/><c:param name="page-index" value="${currentPage - 1}"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/></c:url><a href="<c:out value='${previousCustomerPage}'/>">Trước</a></c:when><c:otherwise><span aria-disabled="true">Trước</span></c:otherwise></c:choose>
                <c:set var="firstCustomerPage" value="${currentPage gt 2 ? currentPage - 2 : 1}"/><c:set var="lastCustomerPage" value="${currentPage + 2 lt totalPages ? currentPage + 2 : totalPages}"/>
                <c:if test="${firstCustomerPage gt 1}"><c:url var="firstCustomerPageUrl" value="/customers"><c:param name="view" value="list"/><c:param name="page-index" value="1"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/></c:url><a href="<c:out value='${firstCustomerPageUrl}'/>">1</a><c:if test="${firstCustomerPage gt 2}"><span class="cm-page-ellipsis" aria-hidden="true">…</span></c:if></c:if>
                <c:forEach var="customerPage" begin="${firstCustomerPage}" end="${lastCustomerPage}"><c:choose><c:when test="${customerPage eq currentPage}"><span class="cm-current-page" aria-current="page"><c:out value="${customerPage}"/></span></c:when><c:otherwise><c:url var="customerPageUrl" value="/customers"><c:param name="view" value="list"/><c:param name="page-index" value="${customerPage}"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/></c:url><a href="<c:out value='${customerPageUrl}'/>"><c:out value="${customerPage}"/></a></c:otherwise></c:choose></c:forEach>
                <c:if test="${lastCustomerPage lt totalPages}"><c:if test="${lastCustomerPage + 1 lt totalPages}"><span class="cm-page-ellipsis" aria-hidden="true">…</span></c:if><c:url var="lastCustomerPageUrl" value="/customers"><c:param name="view" value="list"/><c:param name="page-index" value="${totalPages}"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/></c:url><a href="<c:out value='${lastCustomerPageUrl}'/>"><c:out value="${totalPages}"/></a></c:if>
                <c:choose><c:when test="${currentPage lt totalPages}"><c:url var="nextCustomerPage" value="/customers"><c:param name="view" value="list"/><c:param name="page-index" value="${currentPage + 1}"/><c:param name="keyword" value="${keyword}"/><c:param name="status" value="${selectedStatus}"/></c:url><a href="<c:out value='${nextCustomerPage}'/>">Tiếp</a></c:when><c:otherwise><span aria-disabled="true">Tiếp</span></c:otherwise></c:choose>
            </nav></c:if>
        </c:when>
        <c:otherwise><div class="cm-empty" role="status"><h2>Không tìm thấy khách hàng</h2><p>Thử thay đổi từ khóa hoặc trạng thái tài khoản.</p></div></c:otherwise>
    </c:choose>
</main><%@ include file="/WEB-INF/include/footer.jsp" %>
</div><script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
</body></html>