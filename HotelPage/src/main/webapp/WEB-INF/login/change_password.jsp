<%-- 
    Document   : change_password
    Created on : Nov 2, 2026, 8:19:27 PM
    Author     : Nguyen Hoang Nhat
--%>

<%@page import="util.AuthSupport"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%-- Updated by Nguyen Hoang Nhat --%>
<%
    String contextPath = request.getContextPath();
    String error = (String) request.getAttribute("error");
%>
<c:set var="customerPassword" value="${sessionScope.loggedUser.role eq 'customer'}"/>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport"
              content="width=device-width, initial-scale=1.0">

        <title>Đổi mật khẩu | Luxe Escape</title>

        <link href="<%= contextPath%>/assets/css/bootstrap.min.css"
              rel="stylesheet">
        <c:choose>
            <c:when test="${customerPassword}">
                <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
            </c:when>
            <c:otherwise>
                <link rel="stylesheet" href="<c:url value='/assets/css/login.css'/>">
                <link rel="stylesheet" href="<c:url value='/assets/css/luxe-auth.css'/>">
            </c:otherwise>
        </c:choose>
        <link href="<%= contextPath%>/assets/img/favicon.png"
              rel="icon" type="image/png">

        <%@include file="/WEB-INF/include/auth-password-toggle.jsp"%>
    </head>

    <body class="${customerPassword ? 'customer-password' : 'page-login password-change-page'}">
        <c:if test="${customerPassword}"><jsp:include page="/WEB-INF/include/header.jsp"/></c:if>
        <c:if test="${not customerPassword}">
        <header>
            <span>
                <a href="<%= contextPath%>/">Luxe Escape</a>
            </span>
            <c:if test="${sessionScope.loggedUser.role == 'admin' or sessionScope.loggedUser.role == 'staff'}">
                <a class="password-dashboard-link" href="<c:url value='${AuthSupport.homeForRole(sessionScope.loggedUser.role)}'/>">← Quay lại dashboard</a>
            </c:if>
        </header>
        </c:if>

        <main class="form-signin wrapper show">
            <div class="form-box">
                <form method="post"
                      accept-charset="UTF-8"
                      action="<%= contextPath%>/change-password">

                    <%-- UserID is determined by the authenticated session. --%>
                    <input type="hidden"
                           name="csrfToken"
                           value="<%= AuthSupport.token(session)%>">

                    <h1 class="text-center"><span>Đổi mật khẩu</span></h1>

                    <% if (error != null) {%>
                    <div class="alert alert-danger mt-3 auth-message"
                         role="alert">
                        <c:out value="<%= error %>"/>
                    </div>
                    <% }%>

                    <div class="input-box">
                        <input type="password"
                               id="currentPassword"
                               name="currentPassword"
                               maxlength="128"
                               autocomplete="current-password"
                               placeholder=" "
                               required>
                        <label for="currentPassword">
                            <span>Mật khẩu hiện tại</span>
                        </label>
                    </div>

                    <div class="input-box">
                        <input type="password"
                               id="newPassword"
                               name="newPassword"
                               minlength="8"
                               maxlength="128"
                               autocomplete="new-password"
                               placeholder=" "
                               required>
                        <label for="newPassword">
                            <span>Mật khẩu mới</span>
                        </label>
                    </div>

                    <div class="input-box">
                        <input type="password"
                               id="confirmPassword"
                               name="confirmPassword"
                               minlength="8"
                               maxlength="128"
                               autocomplete="new-password"
                               placeholder=" "
                               required>
                        <label for="confirmPassword">
                            <span>Xác nhận mật khẩu</span>
                        </label>
                    </div>

                    <button class="btn" type="submit">
                        <span>Lưu mật khẩu</span>
                    </button>

                    <div class="login-register mt-3">
                        <a href="<c:url value='${customerPassword ? "/profile" : AuthSupport.homeForRole(sessionScope.loggedUser.role)}'/>">
                            <span>Hủy</span>
                        </a>
                    </div>
                </form>
            </div>
        </main>

        <c:if test="${not customerPassword}"><footer>
            <span>© 2026 Đại học FPT SE2001 Nhóm 4. Bảo lưu mọi quyền.</span>
        </footer></c:if>
    </body>
</html>
