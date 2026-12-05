<%@page import="util.AuthSupport"%>
<%-- 
    Document   : enter_otp
    Created on : Oct 14, 2026, 6:16:24 PM
    Author     : Nguyễn Hoàng Nhật
--%>

<%@page import="util.AuthSupport"%>
<%@page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%-- Updated by Nguyen Hoang Nhat --%>
<%
    String contextPath = request.getContextPath();

    String error = (String) request.getAttribute("error");
    String message = (String) request.getAttribute("message");

    boolean otpAvailable = Boolean.TRUE.equals(
            request.getAttribute("otpAvailable")
    );

    Object remaining = request.getAttribute("remainingAttempts");
    String recoveryEmail = (String) session.getAttribute("email");
%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport"
              content="width=device-width, initial-scale=1.0">

        <title>Xác minh OTP | Luxe Escape</title>

        <link href="<%= contextPath%>/assets/css/bootstrap.min.css"
              rel="stylesheet">
        <link href="<%= contextPath%>/assets/css/login.css"
              rel="stylesheet">
        <link href="<%= contextPath%>/assets/css/luxe-auth.css"
              rel="stylesheet">
        <link href="<%= contextPath%>/assets/img/favicon.png"
              rel="icon" type="image/png">
    </head>

    <body class="page-login">
        <header>
            <span>
                <a href="<%= contextPath%>/">Luxe Escape</a>
            </span>
        </header>

        <main class="form-signin wrapper show">
            <div class="form-box">
                <h1 class="text-center"><span>Xác minh OTP</span></h1>

                <% if (error != null) {%>
                <div class="alert alert-danger mt-3" role="alert">
                    <c:out value="<%= error %>"/>
                </div>
                <% } %>

                <% if (message != null) {%>
                <div class="alert alert-success mt-3" role="status">
                    <c:out value="<%= message %>"/>
                </div>
                <% } %>

                <% if (otpAvailable) {%>
                <p class="mt-3" style="color: white;">
                    <span>Nhập mã 6 chữ số trong email. Số lần thử còn lại:</span>
                    <strong><%= AuthSupport.html(remaining)%></strong>.
                </p>

                <form method="post"
                      action="<%= contextPath%>/verify-otp">

                    <input type="hidden"
                           name="csrfToken"
                           value="<%= AuthSupport.token(session)%>">

                    <div class="input-box">
                        <input type="text"
                               id="otp"
                               name="otp"
                               inputmode="numeric"
                               pattern="[0-9]{6}"
                               minlength="6"
                               maxlength="6"
                               autocomplete="one-time-code"
                               placeholder=" "
                               required>
                        <label for="otp"><span>Mã OTP</span></label>
                    </div>

                    <button class="btn" type="submit">
                        <span>Xác minh</span>
                    </button>
                </form>

                <% } else { %>
                <p class="mt-3" style="color: white;">
                    <span>Mã này không còn hiệu lực. Vui lòng yêu cầu mã mới.</span>
                </p>
                <% }%>

                <%-- Resend uses POST and the email stored in this session. --%>
                <form method="post"
                      class="mt-3"
                      action="<%= contextPath%>/forgot-password">

                    <input type="hidden"
                           name="csrfToken"
                           value="<%= AuthSupport.token(session)%>">

                    <input type="hidden"
                           name="email"
                           value="<%= AuthSupport.html(recoveryEmail)%>">

                    <button class="btn" type="submit">
                        <span>Gửi lại OTP</span>
                    </button>
                </form>

                <div class="login-register mt-3">
                    <a href="<%= contextPath%>/forgot-password">
                        <span>Dùng email khác</span>
                    </a>
                    <br>
                    <a href="<%= contextPath%>/login">
                        <span>Quay lại đăng nhập</span>
                    </a>
                </div>
            </div>
        </main>

        <footer>
            <span>© 2026 Đại học FPT SE2001 Nhóm 4. Bảo lưu mọi quyền.</span>
        </footer>
    </body>
</html>