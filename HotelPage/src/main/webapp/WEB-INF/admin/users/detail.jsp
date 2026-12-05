<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%-- 
    Document   : detail
    Created on : Nov 2, 2026, 11:51:57 PM
    Author     : Nguyen Hoang Nhat
--%>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="vi"><head><title>Chi tiết tài khoản | Luxe Escape</title><%@ include file="head.jsp" %></head>
    <body class="ua-page"><%@ include file="/WEB-INF/include/header.jsp" %><main class="ua-main">
            <div class="ua-top"><div><div class="ua-eyebrow"><span>LUXE ESCAPE / TÀI KHOẢN NGƯỜI DÙNG</span></div><h1><c:out value="${account.displayName}"/></h1><p class="ua-muted"><span>Tài khoản #</span>${account.id}</p></div>
                <a href="${pageContext.request.contextPath}/admin/users"><span>← Danh sách tài khoản</span></a></div>
            <div class="ua-card"><dl class="ua-detail">
                    <dt><span>Tên đăng nhập</span></dt><dd><c:out value="${account.username}"/></dd><dt><span>Vai trò</span></dt><dd>${account.role == 'manager' ? 'Quản lý khách sạn' : account.role == 'admin' ? 'Quản trị viên' : account.role == 'staff' ? 'Nhân viên khách sạn' : 'Khách hàng'}</dd>
                    <dt><span>Trạng thái</span></dt><dd><ui:displayLabel value="${account.status}"/></dd><dt><span>Email</span></dt><dd><c:out value="${account.email}" default="Chưa thiết lập"/></dd>
                    <dt><span>Điện thoại</span></dt><dd><c:out value="${account.phone}" default="Chưa thiết lập"/></dd><dt><span>Địa chỉ</span></dt><dd><c:out value="${account.street}"/> / <c:out value="${account.city}"/> / <c:out value="${account.country}"/></dd>
                    <dt><span>Ngày tạo</span></dt><dd><c:out value="${account.createdAt}"/></dd><dt>Mã khách hàng</dt><dd><c:out value="${account.customerId}" default="None"/></dd>
                    <dt><span>Đặt phòng</span></dt><dd>${account.bookingCount}</dd></dl>
                <div class="ua-actions" style="margin-top:24px"><a class="ua-button" href="${pageContext.request.contextPath}/admin/users?view=edit&amp;id=${account.id}"><span>Chỉnh sửa tài khoản</span></a>
                    <c:if test="${account.id != sessionScope.loggedUser.id and account.bookingCount == 0}"><form method="post" action="${pageContext.request.contextPath}/admin/users" onsubmit="return confirm('Xóa vĩnh viễn tài khoản này?');">
                            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>"><input type="hidden" name="action" value="delete">
                            <input type="hidden" name="id" value="${account.id}"><input type="hidden" name="version" value="<c:out value='${account.version}'/>">
                            <button class="ua-danger" type="submit"><span>Xóa tài khoản</span></button></form></c:if></div>
                <c:if test="${account.bookingCount > 0}"><p class="ua-muted"><span>Không thể xóa tài khoản đã có lịch sử sử dụng.</span></p></c:if></div>
                <div class="ua-card"><h2><span>Đặt phòng gần đây</span></h2>
                    <div class="ua-table-wrap"><table><thead><tr><th><span>Đặt phòng</span></th><th><span>Ngày tạo</span></th><th><span>Trạng thái</span></th><th><span>Tổng tiền (VND)</span></th></tr></thead><tbody>
                            <c:forEach items="${bookings}" var="b"><tr><td><a href="${pageContext.request.contextPath}/booking-management?view=detail&amp;id=${b.id}">#${b.id}</a></td><td><c:out value="${b.date}"/></td><td><ui:displayLabel value="${b.status}"/></td><td><c:out value="${b.total}"/></td></tr></c:forEach>
                            <c:if test="${empty bookings}"><tr><td colspan="4"><span>Chưa có đặt phòng.</span></td></tr></c:if></tbody></table></div></div>
        </main></body></html>
