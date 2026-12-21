<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html>
<html lang="vi" class="departure-follow-up">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${review ? 'Duyệt ngoại lệ phụ phí' : 'Theo dõi bàn giao phòng'}</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
    <link rel="stylesheet" href="<c:url value='/assets/css/departure-follow-up.css?v=5'/>">
    <script defer src="<c:url value='/assets/js/departure-follow-up.js?v=1'/>"></script>
<link rel="stylesheet" href="<c:url value='/assets/css/booking-immediate.css?v=1'/>">
</head>
<body class="booking-immediate disable-animation">
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container departure-page py-4 py-lg-5">
        <ui:workspaceBanner section="Lưu trú" title="Theo dõi bàn giao phòng">
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/booking-management">← Đơn đặt phòng</a>
        </ui:workspaceBanner>
        <c:if test="${not empty message}"><p role="${departureError ? 'alert' : 'status'}" class="alert ${departureError ? 'alert-danger' : 'alert-info'}"><c:out value="${message}"/></p></c:if>
        <%@ include file="departure-cases.jspf" %>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
</body>
</html>
