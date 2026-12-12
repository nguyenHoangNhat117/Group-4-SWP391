<%@ page pageEncoding="UTF-8" %>
<%@ page import="util.AuthSupport" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="headerPath" value="${requestScope['jakarta.servlet.forward.servlet_path']}"/>
<c:set var="headerRole" value="${sessionScope.loggedUser.role}"/>
<c:set var="managementUser" value="${headerRole == 'admin' or headerRole == 'staff'}"/>
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/form-controls.css">
<<<<<<< Updated upstream
<c:if test="${managementUser}">
    <link rel="stylesheet" href="<c:url value='/assets/css/dashboard-layout.css?v=role-menu-3'/>">
</c:if>
<c:choose>
    <c:when test="${managementUser and headerPath == '/profile'}">
        <jsp:include page="/WEB-INF/include/management-profile-header.jsp"/>
    </c:when>
    <c:when test="${managementUser}">
        <c:set var="dashboardSection" scope="request" value="${headerPath}"/>
        <jsp:include page="/WEB-INF/include/dashboard-sidebar.jsp"/>
    </c:when>
    <c:otherwise>
        <jsp:include page="/WEB-INF/include/public-header.jsp"/>
    </c:otherwise>
</c:choose>
<script type="module" src="https://unpkg.com/ionicons@5.5.2/dist/ionicons/ionicons.esm.js"></script>
<script nomodule src="https://unpkg.com/ionicons@5.5.2/dist/ionicons/ionicons.js"></script>
=======
<c:if test="${empty sessionScope.loggedUser or sessionScope.loggedUser.role == 'customer'}">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/customer-background.css?v=5">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/customer-header.css?v=1">
</c:if>
<header class="luxe-shared-header luxe-header-v4 luxe-header-v5"
        data-luxe-header
        data-context-path="${pageContext.request.contextPath}">

    <nav>
        <span id="nav-heading">
            <a href="${pageContext.request.contextPath}/"
               aria-label="Luxe Escape">

                <span class="luxe-brand-full">
                    Luxe Escape
                </span>

                <span class="luxe-brand-short"
                      aria-hidden="true">
                    Luxe
                </span>
            </a>
        </span>

        <ul id="navbar" class="${empty sessionScope.loggedUser or sessionScope.loggedUser.role == 'customer' ? 'luxe-guest-nav' : ''}">
            <c:choose>
                <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                    <li>
                        <a href="${pageContext.request.contextPath}/users">
                            <span>Tài khoản</span>
                        </a>
                    </li>

                    <li>
                        <a href="${pageContext.request.contextPath}/room">
                            <span>Quản lý phòng</span>
                        </a>
                    </li>
                    <li><a href="<c:url value='/equipment'/>"><span>Trang thiết bị</span></a></li>
                    <li><a href="<c:url value='/stay-charges'/>"><span>Phụ phí lưu trú</span></a></li>

                    <li>
                        <a href="${pageContext.request.contextPath}/dashboard">
                            <span>Tổng quan</span>
                        </a>
                    </li>
                    <li><a href="<c:url value='/departure-follow-up'/>"><span>Duyệt phụ phí</span></a></li>

                    <li>
                        <a href="${pageContext.request.contextPath}/reports?view=bookings&amp;page-index=1">
                            <span>Báo cáo</span>
                        </a>
                    </li>

                    <li>
                        <a href="${pageContext.request.contextPath}/discounts">
                            <span>Khuyến mãi</span>
                        </a>
                    </li>

                    <li>
                        <a href="${pageContext.request.contextPath}/hotel-wallet">
                            <span>Ví khách sạn</span>
                        </a>
                    </li>
                </c:when>

                <c:when test="${sessionScope.loggedUser.role == 'staff'}">
                    <li><a href="<c:url value='/staff/reviews'/>"><span>Đánh giá</span></a></li>
                    <li><a href="<c:url value='/discounts'/>"><span>Tra cứu voucher</span></a></li>
                    <li><a href="<c:url value='/staff/notifications'/>"><span>Thông báo</span></a></li>
                    <li>
                        <a href="${pageContext.request.contextPath}/booking-management">
                            <span>Đơn đặt phòng</span>
                        </a>
                    </li>

                    <li>
                        <a href="${pageContext.request.contextPath}/customers">
                            <span>Khách hàng</span>
                        </a>
                    </li>
                    <li><a href="<c:url value='/equipment'/>"><span>Trang thiết bị</span></a></li>



                </c:when>

                <c:otherwise>
                    <li>
                        <a href="${pageContext.request.contextPath}/#rooms">
                            <span>Phòng</span>
                        </a>
                    </li>

                    <li>
                        <a href="${pageContext.request.contextPath}/booking">
                            <span>Đặt phòng</span>
                        </a>
                    </li>

                    <li>
                        <a href="${pageContext.request.contextPath}/promotions">
                            <span>Ưu đãi</span>
                        </a>
                    </li>

                </c:otherwise>
            </c:choose>
        </ul>

        <%-- Nhóm nút mở điều hướng và tài khoản. --%>
        <div class="luxe-header-actions">

            <c:if test="${sessionScope.loggedUser.role == 'customer'}">
                <%@ include file="/WEB-INF/include/notification-bell.jspf" %>
            </c:if>

            <button type="button"
                    class="luxe-nav-trigger"
                    data-luxe-nav-toggle
                    aria-controls="navbar"
                    aria-expanded="false"
                    aria-label="Mở/đóng menu">

                <svg viewBox="0 0 24 24"
                     aria-hidden="true">
                <path d="M4 6h16M4 12h16M4 18h16"/>
                </svg>
            </button>

            <c:choose>
                <c:when test="${empty sessionScope.loggedUser}">
                    <div class="auth-nav">
                        <a href="${pageContext.request.contextPath}/login"
                           id="login"
                           class="luxe-auth-button">

                            <span>Đăng nhập</span>
                        </a>
                    </div>
                </c:when>

                <c:otherwise>
                    <c:set var="luxeHeaderName"
                           value="${not empty sessionScope.loggedUser.displayName
                                    ? sessionScope.loggedUser.displayName
                                    : sessionScope.loggedUser.username}"/>

                    <c:choose>
                        <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                            <c:set var="luxeRoleLabel"
                                   value="${'Quản trị viên'}"/>
                        </c:when>

                        <c:when test="${sessionScope.loggedUser.role == 'staff'}">
                            <c:set var="luxeRoleLabel"
                                   value="${'Nhân viên khách sạn'}"/>
                        </c:when>

                        <c:when test="${sessionScope.loggedUser.role == 'customer'}">
                            <c:set var="luxeRoleLabel"
                                   value="${'Khách hàng'}"/>
                        </c:when>

                        <c:otherwise>
                            <c:set var="luxeRoleLabel"
                                   value="${'Tài khoản'}"/>
                        </c:otherwise>
                    </c:choose>

                    <%-- The same account component is used for all roles. --%>
                    <div class="auth-nav luxe-unified-auth">
                        <details class="luxe-account-details"
                                 data-luxe-account>

                            <summary class="luxe-account-trigger"
                                     aria-label="Tùy chọn tài khoản">



                                <span class="luxe-account-avatar"
                                      aria-hidden="true"
                                      style="
                                      width: 44px !important;
                                      height: 44px !important;
                                      min-width: 44px !important;
                                      min-height: 44px !important;
                                      flex: 0 0 44px !important;
                                      display: inline-flex !important;
                                      align-items: center !important;
                                      justify-content: center !important;
                                      overflow: hidden !important;
                                      border-radius: 50% !important;
                                      padding: 0 !important;
                                      box-sizing: border-box !important;
                                      ">

                                    <% if (headerHasAvatar) {%>
                                    <img
                                        src="<%= request.getContextPath()%>/avatar/image"
                                        onerror="this.onerror=null;this.src='<%= request.getContextPath()%>/assets/img/avatar.jpg';"
                                        alt="Ảnh đại diện tài khoản"
                                        width="44"
                                        height="44"
                                        width: 44px !important;
                                        height: 44px !important;
                                        min-width: 44px !important;
                                        min-height: 44px !important;
                                        max-width: 44px !important;
                                        max-height: 44px !important;
                                        object-fit: cover !important;
                                        border-radius: 50% !important;
                                        display: block !important;
                                        position: static !important;
                                        margin: 0 !important;
                                        padding: 0 !important;
                                        "
                                        >
                                    <% } else { %>
                                    <c:out value="${fn:substring(luxeHeaderName, 0, 1)}"/>
                                    <% }%>
                                </span>



                                <span class="luxe-account-text">
                                    <strong>
                                        <c:out value="${luxeHeaderName}"/>
                                    </strong>

                                    <small>
                                        <span><c:out value="${luxeRoleLabel}"/></span>
                                    </small>
                                </span>

                                <svg class="luxe-account-chevron"
                                     viewBox="0 0 24 24"
                                     aria-hidden="true">

                                <path d="m7 10 5 5 5-5"/>
                                </svg>
                            </summary>

                            <div class="luxe-account-panel"
                                 role="group"
                                 aria-label="Thao tác tài khoản">

                                <div class="luxe-account-panel-heading">
                                    <strong>
                                        <c:out value="${luxeHeaderName}"/>
                                    </strong>

                                    <span>
                                        @<c:out value="${sessionScope.loggedUser.username}"/>
                                    </span>
                                </div>

                                    <a class="luxe-account-item"
                                       href="${pageContext.request.contextPath}/profile">

                                        <svg viewBox="0 0 24 24"
                                             aria-hidden="true">

                                        <circle cx="12" cy="8" r="4"/>
                                        <path d="M4 21v-2a8 8 0 0 1 16 0v2"/>
                                        </svg>

                                        <span>Hồ sơ</span>
                                    </a>

                                <c:if test="${sessionScope.loggedUser.role == 'customer'}">
                                    <a class="luxe-account-item"
                                       href="${pageContext.request.contextPath}/history?view=bookings">




                                        <svg viewBox="0 0 24 24"
                                             aria-hidden="true">

                                        <rect x="4" y="5" width="16"
                                              height="16" rx="2"/>

                                        <path d="M8 3v4m8-4v4M4 11h16"/>
                                        </svg>

                                        <span>Lịch sử đặt phòng</span>
                                    </a>


                                    <a class="luxe-account-item"
                                       href="${pageContext.request.contextPath}/wallet">

                                        <svg viewBox="0 0 24 24"
                                             aria-hidden="true">

                                        <path d="M20 8V5H5a2 2 0 0 0 0 4h15v11H5a2 2 0 0 1-2-2V7"/>
                                        <path d="M20 12h-5v4h5"/>
                                        </svg>

                                        <span>Ví của tôi</span>
                                    </a>
                                </c:if>

                                <a class="luxe-account-item"
                                   href="${pageContext.request.contextPath}/change-password">

                                    <svg viewBox="0 0 24 24"
                                         aria-hidden="true">

                                    <circle cx="8" cy="15" r="5"/>
                                    <path d="m12 11 8-8m-3 3 3 3m-6 0 3 3"/>
                                    </svg>

                                    <span>Đổi mật khẩu</span>
                                </a>

                                <c:if test="${sessionScope.loggedUser.role == 'admin'}">
                                    <a class="luxe-account-item"
                                       href="${pageContext.request.contextPath}/wallet-management">

                                        <svg viewBox="0 0 24 24"
                                             aria-hidden="true">
                                        <path d="M20 8V5H5a2 2 0 0 0 0 4h15v11H5a2 2 0 0 1-2-2V7"/>
                                        <path d="M20 12h-5v4h5"/>
                                        </svg>

                                        <span>Quản lý ví</span>
                                    </a>
                                </c:if>

                                <div class="luxe-account-separator"
                                     aria-hidden="true"></div>

                                <form method="post"
                                      action="${pageContext.request.contextPath}/logout"
                                      class="luxe-account-form">

                                    <input type="hidden"
                                           name="csrfToken"
                                           value="<%= AuthSupport.token(session)%>">

                                    <button type="submit"
                                            class="luxe-account-item luxe-account-logout">

                                        <svg viewBox="0 0 24 24"
                                             aria-hidden="true">

                                        <path d="M9 4H4v16h5m5-12 4 4-4 4m-6-4h13"/>
                                        </svg>

                                        <span>Đăng xuất</span>
                                    </button>
                                </form>
                            </div>
                        </details>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </nav>
</header>

<script type="module"
        src="https://unpkg.com/ionicons@5.5.2/dist/ionicons/ionicons.esm.js">
</script>

<script nomodule
        src="https://unpkg.com/ionicons@5.5.2/dist/ionicons/ionicons.js">
</script>

<script defer
        src="${pageContext.request.contextPath}/assets/js/luxe-account-menu.js?v=header-v5">
</script>
>>>>>>> Stashed changes
