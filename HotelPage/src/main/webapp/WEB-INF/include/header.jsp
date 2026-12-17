<%@ page pageEncoding="UTF-8" %>
<%@ page import="util.AuthSupport" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="headerPath" value="${requestScope['jakarta.servlet.forward.servlet_path']}"/>
<c:set var="headerRole" value="${sessionScope.loggedUser.role}"/>
<c:set var="managementUser" value="${headerRole == 'admin' or headerRole == 'staff'}"/>
<c:set var="customerWorkspace" value="${headerRole eq 'customer' and (
        headerPath eq '/profile' or headerPath eq '/history' or headerPath eq '/history/cancel-booking'
        or headerPath eq '/wallet' or headerPath eq '/wallet/top-up' or headerPath eq '/notifications'
        or headerPath eq '/review')}"/>
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/form-controls.css">
<c:if test="${managementUser or customerWorkspace}">
    <link rel="stylesheet" href="<c:url value='/assets/css/dashboard-layout.css?v=role-menu-8'/>">
    <%@ include file="action-symbols.jspf" %>
</c:if>
<c:if test="${managementUser}">
    <link rel="stylesheet" href="<c:url value='/assets/css/ivory-background.css?v=1'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/admin-workspace.css?v=11'/>">
</c:if>
<c:choose>
    <c:when test="${managementUser and headerPath == '/profile'}">
        <jsp:include page="/WEB-INF/include/management-profile-header.jsp"/>
    </c:when>
    <c:when test="${managementUser}">
        <c:set var="dashboardSection" scope="request" value="${headerPath}"/>
        <jsp:include page="/WEB-INF/include/dashboard-sidebar.jsp"/>
    </c:when>
    <c:when test="${customerWorkspace}">
        <link rel="stylesheet" href="<c:url value='/assets/css/customer-dashboard.css?v=customer-covers-2'/>">
        <c:set var="dashboardSection" scope="request" value="${headerPath}"/>
        <jsp:include page="/WEB-INF/include/customer-sidebar.jsp"/>
    </c:when>
   <c:otherwise>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/ivory-background.css?v=1">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/customer-background.css?v=6">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/customer-header.css?v=1">
    <jsp:include page="/WEB-INF/include/public-header.jsp"/>
</c:otherwise>
</c:choose>
<script type="module" src="https://unpkg.com/ionicons@5.5.2/dist/ionicons/ionicons.esm.js"></script>
<script nomodule src="https://unpkg.com/ionicons@5.5.2/dist/ionicons/ionicons.js"></script>
