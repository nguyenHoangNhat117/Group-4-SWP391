<%@ page pageEncoding="UTF-8" import="util.AuthSupport" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="showGuestNav" value="${not requestScope.homePage and sessionScope.loggedUser.role ne 'customer'}"/>
<link rel="stylesheet" href="${ctx}/assets/css/luxe-account-menu.css?v=header-v9">
<link rel="stylesheet" href="${ctx}/assets/css/header-layout.css?v=account-menu">
<header class="luxe-shared-header luxe-header-v4 luxe-header-v5" data-luxe-header data-context-path="${ctx}">
    <nav>
        <span id="nav-heading">
            <a href="${ctx}/" aria-label="Luxe Escape">
                <span class="luxe-brand-full">Luxe Escape</span>
                <span class="luxe-brand-short" aria-hidden="true">Luxe</span>
            </a>
        </span>
        <c:if test="${showGuestNav}">
            <ul id="navbar" class="luxe-guest-nav">
                <li><a href="${ctx}/#rooms"><span>Phòng</span></a></li>
                <li><a href="${ctx}/booking"><span>Đặt phòng</span></a></li>
                <li><a href="${ctx}/promotions"><span>Ưu đãi</span></a></li>
            </ul>
        </c:if>
        <div class="luxe-header-actions">
            <c:if test="${sessionScope.loggedUser.role == 'customer'}">
                <%@ include file="/WEB-INF/include/notification-bell.jspf" %>
            </c:if>
            <c:if test="${showGuestNav}">
                <button type="button" class="luxe-nav-trigger" data-luxe-nav-toggle
                        aria-controls="navbar" aria-expanded="false" aria-label="Mở/đóng menu">
                    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 6h16M4 12h16M4 18h16"/></svg>
                </button>
            </c:if>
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
                        <details class="luxe-account-details" data-luxe-account>
                            <summary class="luxe-account-trigger" aria-label="Tùy chọn tài khoản khách hàng">
                                <span class="luxe-account-avatar" aria-hidden="true">
                                    <c:choose>
                                        <c:when test="${not empty headerCustomer.avatar}">
                                            <img src="${ctx}/avatar/image" alt="" onerror="this.onerror=null;this.src='${ctx}/assets/img/avatar.jpg'">
                                        </c:when>
                                        <c:otherwise><c:out value="${fn:substring(name, 0, 1)}"/></c:otherwise>
                                    </c:choose>
                                </span>
                                <span class="luxe-account-text"><strong><c:out value="${name}"/></strong><small>Khách hàng</small></span>
                                <svg class="luxe-account-chevron" viewBox="0 0 24 24" aria-hidden="true"><path d="m7 10 5 5 5-5"/></svg>
                            </summary>
                            <div class="luxe-account-panel" role="group" aria-label="Thao tác tài khoản">
                                <div class="luxe-account-panel-heading">
                                    <strong><c:out value="${name}"/></strong>
                                    <span>@<c:out value="${user.username}"/></span>
                                </div>
                                <a class="luxe-account-item" href="${ctx}/profile">
                                    <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="8" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/></svg> Hồ sơ
                                </a>
                                <a class="luxe-account-item" href="${ctx}/history?view=bookings">
                                    <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="4" y="5" width="16" height="16" rx="2"/><path d="M8 3v4m8-4v4M4 11h16"/></svg> Lịch sử đặt phòng
                                </a>
                                <a class="luxe-account-item" href="${ctx}/history?view=payments">
                                    <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="2" y="5" width="20" height="14" rx="2"/><path d="M2 10h20M6 15h3"/></svg> Lịch sử thanh toán
                                </a>
                                <a class="luxe-account-item" href="${ctx}/wallet">
                                    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 8V5H5a2 2 0 0 0 0 4h15v11H5a2 2 0 0 1-2-2V7M20 12h-5v4h5"/></svg> Ví của tôi
                                </a>
                                <a class="luxe-account-item" href="${ctx}/change-password">
                                    <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="8" cy="15" r="5"/><path d="m12 11 8-8m-3 3 3 3m-6 0 3 3"/></svg> Đổi mật khẩu
                                </a>
                                <div class="luxe-account-separator" aria-hidden="true"></div>
                                <form method="post" action="${ctx}/logout" class="luxe-account-form">
                                    <input type="hidden" name="csrfToken" value="<%= AuthSupport.token(session) %>">
                                    <button type="submit" class="luxe-account-item luxe-account-logout">
                                        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 4H4v16h5m5-12 4 4-4 4m-6-4h13"/></svg> Đăng xuất
                                    </button>
                                </form>
                            </div>
                        </details>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </nav>
</header>
<script defer src="${ctx}/assets/js/luxe-account-menu.js?v=header-v5"></script>
