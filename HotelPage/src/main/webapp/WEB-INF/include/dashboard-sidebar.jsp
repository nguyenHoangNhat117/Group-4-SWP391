<%@ page pageEncoding="UTF-8" import="util.AuthSupport" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="user" value="${sessionScope.loggedUser}"/>
<c:set var="name" value="${empty user.displayName ? user.username : user.displayName}"/>
<c:set var="roleLabel" value="${user.role == 'admin' ? 'Quản trị viên' : 'Nhân viên khách sạn'}"/>
<c:set var="section" value="${requestScope.dashboardSection}"/>
<c:choose>
    <c:when test="${section == '/room-type'}"><c:set var="dashboardSection" scope="request" value="/room"/></c:when>
    <c:when test="${section == '/staff/dashboard' or section == '/counter-payment' or section == '/offline-booking'}"><c:set var="dashboardSection" scope="request" value="/booking-management"/></c:when>
</c:choose>
<aside class="dashboard-sidebar" data-management-role="${user.role}" aria-label="Menu ${roleLabel}">
    <div class="dashboard-brand-row">
        <a class="dashboard-brand" href="<c:url value='/'/>"><span>Luxe Escape</span></a>
        <button type="button" class="dashboard-menu-toggle" aria-expanded="false" aria-controls="dashboard-navigation" hidden>Menu</button>
    </div>
    <div id="dashboard-navigation">
        <a class="dashboard-identity" href="<c:url value='/profile'/>" title="Mở hồ sơ cá nhân">
            <span aria-hidden="true"><c:out value="${fn:substring(name, 0, 1)}"/></span>
            <span class="dashboard-identity-text"><strong><c:out value="${name}"/></strong><small>${roleLabel}</small></span>
        </a>
        <nav class="dashboard-links" aria-label="Điều hướng ${roleLabel}">
            <c:choose>
                <c:when test="${user.role == 'admin'}">
                    <span class="nav-section">Điều hành</span>
                    <ui:dashboardLink path="/dashboard" label="Tổng quan"/>
                    <ui:dashboardLink path="/users" label="Tài khoản"/>
                    <span class="nav-section">Vận hành khách sạn</span>
                    <ui:dashboardLink path="/room" label="Quản lý phòng"/>
                    <ui:dashboardLink path="/equipment" label="Trang thiết bị"/>
                    <ui:dashboardLink path="/stay-charges" label="Phụ phí lưu trú"/>
                    <ui:dashboardLink path="/departure-follow-up" label="Duyệt phụ phí"/>
                    <span class="nav-section">Kinh doanh &amp; tài chính</span>
                    <ui:dashboardLink path="/reports" query="?view=bookings" label="Báo cáo"/>
                    <ui:dashboardLink path="/discounts" label="Khuyến mãi"/>
                    <ui:dashboardLink path="/hotel-wallet" label="Ví khách sạn"/>
                    <ui:dashboardLink path="/wallet-management" label="Quản lý ví"/>
                </c:when>
                <c:when test="${user.role == 'staff'}">
                    <span class="nav-section">Lễ tân</span>
                    <ui:dashboardLink path="/booking-management" label="Đơn đặt phòng"/>
                    <ui:dashboardLink path="/customers" label="Khách hàng"/>
                    <ui:dashboardLink path="/departure-follow-up" label="Quá hạn chưa bàn giao"/>
                    <span class="nav-section">Dịch vụ</span>
                    <ui:dashboardLink path="/equipment" label="Trang thiết bị"/>
                    <ui:dashboardLink path="/staff/reviews" label="Đánh giá"/>
                    <ui:dashboardLink path="/discounts" label="Tra cứu voucher"/>
                    <span class="nav-section">Thông tin</span>
                    <ui:dashboardLink path="/staff/notifications" label="Thông báo"/>
                </c:when>
            </c:choose>
        </nav>
        <form method="post" action="<c:url value='/logout'/>" class="dashboard-logout">
            <input type="hidden" name="csrfToken" value="<%= AuthSupport.token(session) %>">
            <button type="submit">Đăng xuất</button>
        </form>
    </div>
</aside>
<script defer src="<c:url value='/assets/js/dashboard-menu.js'/>"></script>
