<%-- 
    Document   : error
    Created on : Nov 2, 2026, 11:52:33 PM
    Author     : Nguyen Hoang Nhat
--%>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="vi"><head><meta charset="UTF-8"><title>Tài khoản người dùng</title></head>
    <body><h1><span>Không thể tải tài khoản</span></h1><p><c:out value="${error}"/></p>
        <a href="${pageContext.request.contextPath}/admin/users"><span>Thử lại</span></a></body></html>
