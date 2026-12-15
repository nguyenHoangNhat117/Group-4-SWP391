<%@ page pageEncoding="UTF-8" import="util.AuthSupport" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="user" value="${sessionScope.loggedUser}"/>
<c:set var="displayName" value="${empty user.displayName ? user.username : user.displayName}"/>
<c:choose>
    <c:when test="${dashboardSection eq '/wallet/top-up'}">
        <c:set var="dashboardSection" scope="request" value="/wallet"/>
    </c:when>
    <c:when test="${dashboardSection eq '/history/cancel-booking' or dashboardSection eq '/review'}">
        <c:set var="dashboardSection" scope="request" value="/history"/>
    </c:when>
</c:choose>
<aside class="dashboard-sidebar customer-sidebar" aria-label="Tài khoản khách hàng">
    <div class="dashboard-brand-row">
        <a class="dashboard-brand" href="<c:url value='/'/>">Luxe Escape</a>
        <button type="button" class="dashboard-menu-toggle" aria-expanded="false"
                aria-controls="dashboard-navigation" hidden>Menu</button>
    </div>
    <div id="dashboard-navigation">
        <div class="dashboard-identity">
            <span aria-hidden="true"><c:out value="${fn:substring(displayName, 0, 1)}"/></span>
            <span class="dashboard-identity-text">
                <strong><c:out value="${displayName}"/></strong>
                <small>@<c:out value="${user.username}"/></small>
            </span>
        </div>
        <nav class="dashboard-links" aria-label="Quản lý tài khoản">
            <ui:dashboardLink path="/profile" label="Hồ sơ"/>
            <ui:dashboardLink path="/history" query="?view=bookings" label="Lịch sử đặt phòng"/>
            <ui:dashboardLink path="/history" query="?view=payments" label="Lịch sử thanh toán"/>
            <ui:dashboardLink path="/wallet" label="Ví của tôi"/>
            <ui:dashboardLink path="/notifications" label="Thông báo"/>
            <ui:dashboardLink path="/change-password" label="Đổi mật khẩu"/>
        </nav>
        <div class="dashboard-session-actions">
            <form method="post" action="<c:url value='/logout'/>" class="dashboard-logout">
                <input type="hidden" name="csrfToken" value="<%= AuthSupport.token(session) %>">
                <button type="submit">
                    <svg viewBox="0 0 24 24" width="18" height="18" stroke="currentColor" fill="none" stroke-width="1.7" aria-hidden="true">
                        <path d="M9 4H4v16h5m5-12 4 4-4 4m-6-4h13"/>
                    </svg>
                    Đăng xuất
                </button>
            </form>
        </div>
    </div>
</aside>
<script defer src="<c:url value='/assets/js/dashboard-menu.js?v=2'/>"></script>
