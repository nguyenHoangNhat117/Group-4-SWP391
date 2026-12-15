<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<link rel="stylesheet" href="${ctx}/assets/css/luxe-account-menu.css?v=header-v8">
<link rel="stylesheet" href="${ctx}/assets/css/header-layout.css?v=account-menu">
<header class="luxe-shared-header luxe-header-v4 luxe-header-v5" data-luxe-header data-context-path="${ctx}">
    <nav>
        <span id="nav-heading">
            <a href="${ctx}/" aria-label="Luxe Escape">
                <span class="luxe-brand-full">Luxe Escape</span>
                <span class="luxe-brand-short" aria-hidden="true">Luxe</span>
            </a>
        </span>
        <ul id="navbar" class="luxe-guest-nav">
            <li><a href="${ctx}/#rooms"><span>Phòng</span></a></li>
            <li><a href="${ctx}/booking"><span>Đặt phòng</span></a></li>
            <li><a href="${ctx}/promotions"><span>Ưu đãi</span></a></li>
        </ul>
        <div class="luxe-header-actions">
            <c:if test="${sessionScope.loggedUser.role == 'customer'}">
                <%@ include file="/WEB-INF/include/notification-bell.jspf" %>
            </c:if>
            <button type="button" class="luxe-nav-trigger" data-luxe-nav-toggle
                    aria-controls="navbar" aria-expanded="false" aria-label="Mở/đóng menu">
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 6h16M4 12h16M4 18h16"/></svg>
            </button>
            <div class="auth-nav">
                <c:choose>
                    <c:when test="${empty sessionScope.loggedUser}">
                        <a href="${ctx}/login" id="login" class="luxe-auth-button"><span>Đăng nhập</span></a>
                    </c:when>
                    <c:otherwise>
                        <%
                            model.User account = (model.User) session.getAttribute("loggedUser");
                            model.Customer customer = new dao.CustomerDAO().getCustomerByUserID(account.getId());
                            pageContext.setAttribute("headerCustomer", customer);
                        %>
                        <c:set var="user" value="${sessionScope.loggedUser}"/>
                        <c:set var="name" value="${empty user.displayName ? user.username : user.displayName}"/>
                        <a class="luxe-account-trigger" href="${ctx}/profile" aria-label="Mở trang tài khoản khách hàng" title="Mở trang tài khoản">
                            <span class="luxe-account-avatar" aria-hidden="true">
                                <c:choose>
                                    <c:when test="${not empty headerCustomer.avatar}">
                                        <img src="${ctx}/avatar/image" alt="" onerror="this.onerror=null;this.src='${ctx}/assets/img/avatar.jpg'">
                                    </c:when>
                                    <c:otherwise><c:out value="${fn:substring(name, 0, 1)}"/></c:otherwise>
                                </c:choose>
                            </span>
                            <span class="luxe-account-text"><strong><c:out value="${name}"/></strong><small>Khách hàng</small></span>
                        </a>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </nav>
</header>
<script defer src="${ctx}/assets/js/luxe-account-menu.js?v=header-v5"></script>
