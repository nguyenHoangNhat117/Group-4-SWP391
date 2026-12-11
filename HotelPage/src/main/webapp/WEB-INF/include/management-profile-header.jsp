<%@ page pageEncoding="UTF-8" import="util.AuthSupport" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="dashboardUrl" value="${AuthSupport.homeForRole(sessionScope.loggedUser.role)}"/>
<header class="management-profile-header" data-management-role="${sessionScope.loggedUser.role}">
    <a class="management-profile-brand" href="${dashboardUrl}">Luxe Escape</a>
    <a class="profile-dashboard-link" href="${dashboardUrl}">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true">
            <path d="M20 12H4m7-7-7 7 7 7"/>
        </svg>
        Quay lại dashboard
    </a>
</header>
