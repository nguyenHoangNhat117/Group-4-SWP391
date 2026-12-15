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
    <c:when test="${section == '/staff/dashboard' or section == '/counter-payment'}"><c:set var="dashboardSection" scope="request" value="/booking-management"/></c:when>
    <c:when test="${section == '/wallet-management'}"><c:set var="dashboardSection" scope="request" value="/hotel-wallet"/></c:when>
</c:choose>
<svg class="action-symbols" width="0" height="0" aria-hidden="true" xmlns="http://www.w3.org/2000/svg">
    <symbol id="action-eye" viewBox="0 0 24 24"><path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></symbol>
    <symbol id="action-edit" viewBox="0 0 24 24"><path d="m16 3 5 5-12 12-6 1 1-6Zm-2 2 5 5"/></symbol>
    <symbol id="action-lock" viewBox="0 0 24 24"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0v4m-4 4v3"/></symbol>
    <symbol id="action-unlock" viewBox="0 0 24 24"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V6a4 4 0 0 1 8 0m-4 8v3"/></symbol>
    <symbol id="action-trash" viewBox="0 0 24 24"><path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/></symbol>
    <symbol id="action-check" viewBox="0 0 24 24"><path d="m4 12 5 5L20 6"/></symbol>
    <symbol id="action-close" viewBox="0 0 24 24"><path d="M6 6l12 12M6 18 18 6"/></symbol>
    <symbol id="action-more" viewBox="0 0 24 24"><path stroke-width="4" d="M5 12h.01M12 12h.01M19 12h.01"/></symbol>
    <symbol id="action-power" viewBox="0 0 24 24"><path d="M12 2v10M6 5a9 9 0 1 0 12 0"/></symbol>
</svg>
<aside class="dashboard-sidebar" data-management-role="${user.role}" aria-label="Menu ${roleLabel}">
    <div class="dashboard-brand-row">
        <a class="dashboard-brand" href="<c:url value='/'/>"><span>Luxe Escape</span></a>
        <button type="button" class="dashboard-menu-toggle" aria-expanded="false" aria-controls="dashboard-navigation" hidden>Menu</button>
    </div>
    <div id="dashboard-navigation">
        <div class="dashboard-identity">
            <span aria-hidden="true"><c:out value="${fn:substring(name, 0, 1)}"/></span>
            <span class="dashboard-identity-text"><strong><c:out value="${name}"/></strong><small>${roleLabel}</small></span>
        </div>
        <nav class="dashboard-links" aria-label="Điều hướng ${roleLabel}">
            <c:choose>
                <c:when test="${user.role == 'admin'}">
                    <ui:dashboardLink path="/dashboard" label="Tổng quan"/>
                    <ui:dashboardLink path="/room" label="Quản lý phòng"/>
                    <ui:dashboardLink path="/equipment" label="Trang thiết bị"/>
                    <ui:dashboardLink path="/stay-charges" label="Phụ phí lưu trú"/>
                    <ui:dashboardLink path="/hotel-wallet" label="Quản lý ví"/>
                    <ui:dashboardLink path="/discounts" label="Khuyến mãi"/>
                    <ui:dashboardLink path="/users" label="Tài khoản"/>
                </c:when>
                <c:when test="${user.role == 'staff'}">
                    <ui:dashboardLink path="/booking-management" label="Đơn đặt phòng"/>
                    <ui:dashboardLink path="/departure-follow-up" label="Quá hạn chưa bàn giao"/>
                    <ui:dashboardLink path="/customers" label="Khách hàng"/>
                    <ui:dashboardLink path="/equipment" label="Trang thiết bị"/>
                    <ui:dashboardLink path="/discounts" label="Tra cứu voucher"/>
                    <ui:dashboardLink path="/staff/reviews" label="Đánh giá"/>
                    <ui:dashboardLink path="/staff/notifications" label="Thông báo"/>
                </c:when>
            </c:choose>
        </nav>
        <div class="dashboard-session-actions">
            <a class="dashboard-change-password" href="<c:url value='/change-password'/>">Đổi mật khẩu</a>
            <form method="post" action="<c:url value='/logout'/>" class="dashboard-logout">
                <input type="hidden" name="csrfToken" value="<%= AuthSupport.token(session) %>">
                <button type="submit">Đăng xuất</button>
            </form>    
        </div>
    </div>
</aside>
<script defer src="<c:url value='/assets/js/dashboard-menu.js?v=2'/>"></script>
