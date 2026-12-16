<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<!DOCTYPE html>
<html lang="vi"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Phụ thu khách lưu trú · Luxe Escape</title>
<link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
<link rel="stylesheet" href="<c:url value='/assets/css/guest-stay.css'/>">
</head><body class="guest-preview">
<main>
<header><span>Luxe Escape</span><h1>Phiếu tạm tính phụ thu</h1></header>
<div class="guest-lines"><c:out value="${feeText}"/></div>
<form method="post" action="<c:url value='/counter-payment'/>">
<c:forEach var="entry" items="${paramValues}">
    <c:if test="${entry.key ne 'guestApproval' and entry.key ne 'guestConsent'}">
        <c:forEach var="value" items="${entry.value}">
            <input type="hidden" name="<c:out value='${entry.key}'/>" value="<c:out value='${value}'/>">
        </c:forEach>
    </c:if>
</c:forEach>
<input type="hidden" name="guestApproval" value="${feeSignature}">
<label><input type="checkbox" required name="guestConsent" value="yes"> Khách đồng ý với số khách, phụ thu và khoản bù trừ trên phiếu (nếu có).</label>
<footer><a href="<c:out value='${feeBack}'/>">Chọn lại</a>
<button type="submit">${param.action eq 'check_in' ? 'Xác nhận nhận phòng' : 'Xác nhận cập nhật'}</button></footer>
</form></main></body></html>