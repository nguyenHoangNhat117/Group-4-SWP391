<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%-- 
    Document   : form
    Created on : Nov 2, 2026, 11:52:44 PM
    Author     : Nguyen Hoang Nhat
--%>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="vi"><head><title>${creating ? 'Tạo mới' : 'Chỉnh sửa'} Tài khoản | Luxe Escape</title><%@ include file="head.jsp" %><%@ include file="/WEB-INF/include/auth-password-toggle.jsp" %></head>
    <body class="ua-page"><%@ include file="/WEB-INF/include/header.jsp" %><main class="ua-main">
            <div class="ua-top"><div><div class="ua-eyebrow"><span>LUXE ESCAPE / TÀI KHOẢN NGƯỜI DÙNG</span></div><h1>${creating ? 'Tạo tài khoản' : 'Chỉnh sửa tài khoản'}</h1></div>
                <a href="${pageContext.request.contextPath}/admin/users"><span>← Danh sách tài khoản</span></a></div>
            <c:if test="${not empty error}"><div class="ua-notice ua-error" role="alert"><c:out value="${error}"/> <c:if test="${not creating}"><a href="${pageContext.request.contextPath}/admin/users?view=edit&amp;id=${account.id}"><span>Tải lại</span></a></c:if></div></c:if>
            <c:if test="${not empty errors}"><div class="ua-notice ua-error" role="alert"><span>Vui lòng kiểm tra các trường được đánh dấu.</span></div></c:if>
            <form class="ua-card" method="post" action="${pageContext.request.contextPath}/admin/users" autocomplete="off">
                <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
                <input type="hidden" name="action" value="${creating ? 'create' : 'update'}">
                <c:if test="${not creating}"><input type="hidden" name="id" value="${account.id}"><input type="hidden" name="version" value="<c:out value='${account.version}'/>"></c:if>
                    <div class="ua-grid">
                        <div><label for="username"><span>Tên đăng nhập *</span></label><input id="username" name="username" type="text" maxlength="50" value="<c:out value='${account.username}'/>" ${creating ? '' : 'readonly'} required>
                        <c:if test="${not empty errors.username}"><p class="ua-field-error"><c:out value="${errors.username}"/></p></c:if></div>
                    <div><label for="firstName"><span>Tên *</span></label><input id="firstName" name="firstName" type="text" maxlength="50" value="<c:out value='${account.firstName}'/>"  required>
                        <c:if test="${not empty errors.firstName}"><p class="ua-field-error"><c:out value="${errors.firstName}"/></p></c:if></div>
                    <div><label for="lastName"><span>Họ</span></label><input id="lastName" name="lastName" type="text" maxlength="50" value="<c:out value='${account.lastName}'/>"  >
                        <c:if test="${not empty errors.lastName}"><p class="ua-field-error"><c:out value="${errors.lastName}"/></p></c:if></div>
                    <div><label for="email"><span>Email *</span></label><input id="email" name="email" type="email" maxlength="100" value="<c:out value='${account.email}'/>"  required>
                        <c:if test="${not empty errors.email}"><p class="ua-field-error"><c:out value="${errors.email}"/></p></c:if></div>
                    <div><label for="phone"><span>Điện thoại *</span></label><input id="phone" name="phone" type="tel" maxlength="11" value="<c:out value='${account.phone}'/>"  required>
                        <c:if test="${not empty errors.phone}"><p class="ua-field-error"><c:out value="${errors.phone}"/></p></c:if></div>
                    <div><label for="country"><span>Quốc gia</span></label><input id="country" name="country" type="text" maxlength="50" value="<c:out value='${account.country}'/>"  >
                        <c:if test="${not empty errors.country}"><p class="ua-field-error"><c:out value="${errors.country}"/></p></c:if></div>
                    <div><label for="city"><span>Thành phố</span></label><input id="city" name="city" type="text" maxlength="50" value="<c:out value='${account.city}'/>"  >
                        <c:if test="${not empty errors.city}"><p class="ua-field-error"><c:out value="${errors.city}"/></p></c:if></div>
                    <div><label for="street"><span>Địa chỉ</span></label><input id="street" name="street" type="text" maxlength="100" value="<c:out value='${account.street}'/>"  >
                        <c:if test="${not empty errors.street}"><p class="ua-field-error"><c:out value="${errors.street}"/></p></c:if></div>
                    <div><label for="account-role"><span>Vai trò *</span></label><select name="role" id="account-role" ${not creating and account.id == sessionScope.loggedUser.id ? 'disabled' : ''}>
                            <c:forTokens items="customer,staff,manager,admin" delims="," var="r"><option value="${r}" ${account.role == r ? 'selected' : ''}>${r == 'manager' ? 'Quản lý khách sạn' : r == 'admin' ? 'Quản trị viên' : r == 'staff' ? 'Nhân viên khách sạn' : 'Khách hàng'}</option></c:forTokens></select><p class="ua-field-error"><c:out value="${errors.role}"/></p></div>
                    <div><label for="account-status"><span>Trạng thái *</span></label><select name="status" id="account-status" ${not creating and account.id == sessionScope.loggedUser.id ? 'disabled' : ''}>
                            <c:forTokens items="active,locked,inactive" delims="," var="s"><option value="${s}" ${account.status == s ? 'selected' : ''}><ui:displayLabel value="${s}"/></option></c:forTokens></select><p class="ua-field-error"><c:out value="${errors.status}"/></p></div>
                    <c:if test="${not creating and account.id == sessionScope.loggedUser.id}"><input type="hidden" name="role" value="admin"><input type="hidden" name="status" value="active"><p class="ua-wide ua-muted"><span>Bạn không thể đổi vai trò và trạng thái của chính mình tại đây.</span></p></c:if>
                    <c:if test="${creating}"><div class="ua-wide"><label for="password"><span>Mật khẩu ban đầu *</span></label><div class="ua-password">
                                <input id="password" name="password" type="password" minlength="8" maxlength="128" autocomplete="new-password" required aria-describedby="password-help">
                                <button type="button" class="ua-secondary" id="generate-password"><span>Tạo tự động</span></button><button type="button" class="ua-secondary" id="toggle-password" data-password-toggle><span>Hiện mật khẩu</span></button></div>
                            <p class="ua-muted" id="password-help"><span>8–128 ký tự gồm chữ hoa, chữ thường, số và ký tự đặc biệt; không có khoảng trắng.</span></p>
                            <p class="ua-field-error"><c:out value="${errors.password}"/></p></div></c:if>
                </div><div class="ua-actions" style="margin-top:24px"><button type="submit">${creating ? 'Tạo tài khoản' : 'Lưu thay đổi'}</button>
                    <a href="${pageContext.request.contextPath}/admin/users"><span>Hủy</span></a></div></form></main>
        <c:if test="${creating}"><script src="${pageContext.request.contextPath}/assets/js/admin-users.js"></script></c:if>
    </body></html>
