<%@page import="util.AuthSupport"%>
<%@page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%-- Updated by Nguyen Hoang Nhat --%>
<%
    String contextPath = request.getContextPath();

    String error = (String) request.getAttribute("error");
    String message = (String) request.getAttribute("message");
    String enteredUsername
            = (String) request.getAttribute("enteredUsername");

    boolean rememberChecked = Boolean.TRUE.equals(
            request.getAttribute("rememberChecked")
    );
%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport"
              content="width=device-width, initial-scale=1.0">

        <title>Đăng nhập | Luxe Escape</title>

        <link href="<%= contextPath%>/assets/css/bootstrap.min.css"
              rel="stylesheet">
        <link href="<%= contextPath%>/assets/css/login.css"
              rel="stylesheet">
        <link href="<%= contextPath%>/assets/css/luxe-auth.css"
              rel="stylesheet">
        <link href="<%= contextPath%>/assets/img/favicon.png"
              rel="icon" type="image/png">

        <%@include file="/WEB-INF/include/auth-password-toggle.jsp"%>
    </head>

    <body class="page-login">
        <header>
            <span>
                <a href="<%= contextPath%>/">Luxe Escape</a>
            </span>

            <nav class="navigation">
                <a href="<%= contextPath%>/#rooms"><span>Phòng</span></a>
                <a href="<%= contextPath%>/#restaurant-leap">
                    <span>Nhà hàng</span>
                </a>
                <a href="<%= contextPath%>/booking"><span>Đặt phòng</span></a>
            </nav>
        </header>

        <main class="form-signin wrapper show">
            <div class="form-box">
                <form method="post"
                      accept-charset="UTF-8"
                      action="<%= contextPath%>/login">

                    <input type="hidden"
                           name="csrfToken"
                           value="<%= AuthSupport.token(session)%>">

                    <h1 class="text-center"><span>Đăng nhập</span></h1>

                    <% if (error != null) {%>
                    <div class="alert alert-danger mt-3 auth-message"
                         role="alert">
                        <c:out value="<%= error %>"/>
                    </div>
                    <% } %>

                    <% if (message != null) {%>
                    <div class="alert alert-success mt-3 auth-message"
                         role="status">
                        <c:out value="<%= message %>"/>
                    </div>
                    <% }%>

                    <div class="input-box">
                        <input type="text"
                               id="username"
                               name="username"
                               maxlength="100"
                               autocomplete="username"
                               autocapitalize="none"
                               spellcheck="false"
                               value="<%= AuthSupport.html(enteredUsername)%>"
                               placeholder=" "
                               required>
                        <label for="username"><span>Tên đăng nhập hoặc email</span></label>
                    </div>

                    <div class="input-box">
                        <%-- Never restore the submitted password. --%>
                        <input type="password"
                               id="password"
                               name="password"
                               maxlength="128"
                               autocomplete="current-password"
                               placeholder=" "
                               required>
                        <label for="password"><span>Mật khẩu</span></label>
                    </div>

                    <div class="remember-me">
                        <label for="remember">
                            <input class="form-check-input"
                                   type="checkbox"
                                   name="remember"
                                   id="remember"
                                   value="on"
                                   <%= rememberChecked ? "checked" : ""%>>
                            <span>Ghi nhớ tên đăng nhập</span>
                        </label>

                        <a href="<%= contextPath%>/forgot-password">
                            <span>Quên mật khẩu?</span>
                        </a>
                    </div>

                    <button class="btn" type="submit">
                        <span>Đăng nhập</span>
                    </button>

                    <div class="mt-3 login-register">
                        <span>
                            <span>Bạn chưa có tài khoản?</span>
                            <a href="<%= contextPath%>/register">
                                <span>Đăng ký</span>
                            </a>
                        </span>
                    </div>
                </form>
            </div>
        </main>

        <footer>
            <span>© 2026 Đại học FPT SE2001 Nhóm 4. Bảo lưu mọi quyền.</span>
        </footer>

        <script src="<%= contextPath%>/assets/js/bootstrap.bundle.min.js">
        </script>
    </body>
</html>
