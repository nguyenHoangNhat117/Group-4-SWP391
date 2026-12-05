<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%-- 
    Document   : list
    Created on : Nov 2, 2026, 11:53:08 PM
    Author     : Nguyen Hoang Nhat
--%>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="vi"><head><title>Tài khoản người dùng | Luxe Escape</title><%@ include file="head.jsp" %></head>
    <body class="ua-page"><%@ include file="/WEB-INF/include/header.jsp" %>
        <main class="ua-main">
            <div class="ua-top"><div><div class="ua-eyebrow"><span>LUXE ESCAPE / QUẢN TRỊ</span></div><h1><span>Tài khoản người dùng</span></h1>
                </div>
                <a class="ua-button" href="${pageContext.request.contextPath}/admin/users?view=create"><span>+ Tạo tài khoản</span></a></div>
            <c:if test="${not empty message}"><div class="ua-notice" role="status"><c:out value="${message}"/></div></c:if>
            <div class="ua-card"><form method="get" action="${pageContext.request.contextPath}/admin/users" class="ua-filters">
                    <div><label for="keyword"><span>Tìm tài khoản</span></label><input id="keyword" name="keyword" maxlength="100" value="<c:out value='${keyword}'/>" placeholder="Tên đăng nhập, email hoặc họ tên"></div>
                    <div><label for="role"><span>Vai trò</span></label><select id="role" name="role"><option value="">Tất cả vai trò</option>
                            <c:forTokens items="customer,staff,manager,admin" delims="," var="r"><option value="${r}" ${role == r ? 'selected' : ''}>${r == 'manager' ? 'Quản lý khách sạn' : r == 'admin' ? 'Quản trị viên' : r == 'staff' ? 'Nhân viên khách sạn' : 'Khách hàng'}</option></c:forTokens></select></div>
                        <div><label for="status"><span>Trạng thái</span></label><select id="status" name="status"><option value="">Tất cả trạng thái</option>
                            <c:forTokens items="active,locked,inactive" delims="," var="s"><option value="${s}" ${status == s ? 'selected' : ''}><ui:displayLabel value="${s}"/></option></c:forTokens></select></div>
                        <button type="submit"><span>Tìm kiếm</span></button></form></div>
                <div class="ua-card"><p><strong>${result.total}</strong> <span>tài khoản</span></p><div class="ua-table-wrap"><table>
                        <thead><tr><th><span>Tài khoản</span></th><th><span>Liên hệ</span></th><th><span>Vai trò</span></th><th><span>Trạng thái</span></th><th><span>Thao tác</span></th></tr></thead><tbody>
                            <c:forEach items="${result.accounts}" var="a"><tr>
                                    <td><strong><c:out value="${a.displayName}"/></strong><small><c:out value="${a.username}"/> #${a.id}<c:if test="${a.id == sessionScope.loggedUser.id}"> <span>· Bạn</span></c:if></small></td>
                                    <td><c:out value="${a.email}" default="Chưa có email"/><small><c:out value="${a.phone}"/></small></td>
                                    <td><span class="ua-badge">${a.role == 'manager' ? 'Quản lý khách sạn' : a.role == 'admin' ? 'Quản trị viên' : a.role == 'staff' ? 'Nhân viên khách sạn' : 'Khách hàng'}</span></td><td><ui:displayLabel value="${a.status}"/></td>
                                    <td><div class="ua-actions"><a href="${pageContext.request.contextPath}/admin/users?view=detail&amp;id=${a.id}"><span>Chi tiết</span></a>
                                            <a href="${pageContext.request.contextPath}/admin/users?view=edit&amp;id=${a.id}"><span>Chỉnh sửa</span></a></div></td></tr></c:forEach>
                            <c:if test="${empty result.accounts}"><tr><td colspan="5"><span>Không tìm thấy tài khoản.</span></td></tr></c:if>
                            </tbody></table></div>
                    <div class="ua-pagination">
                        <div><c:if test="${result.number > 1}"><c:url var="prev" value="/admin/users"><c:param name="keyword" value="${keyword}"/><c:param name="role" value="${role}"/><c:param name="status" value="${status}"/><c:param name="page" value="${result.number - 1}"/></c:url><a href="<c:out value='${prev}'/>"><span>← Trước</span></a></c:if></div>
                    <span><span>Trang</span> ${result.number} / ${result.pages}</span>
                    <div><c:if test="${result.number < result.pages}"><c:url var="next" value="/admin/users"><c:param name="keyword" value="${keyword}"/><c:param name="role" value="${role}"/><c:param name="status" value="${status}"/><c:param name="page" value="${result.number + 1}"/></c:url><a href="<c:out value='${next}'/>"><span>Tiếp →</span></a></c:if></div>
                </div></div></main></body></html>
