<%-- 
    Document   : booking (Search Rooms)
    Created on : Oct 19, 2026, 8:42:03 PM
    Author     : Lương Thành Đạt
--%>

<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
        <title>Khám phá phòng nghỉ - Luxe Hotel</title>

        <!-- CSS Dependencies -->
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/litepicker/dist/css/litepicker.css" />

        <!-- Custom Styles -->
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/general.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />

        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/search-calendar.css">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-search-form.css?v=4'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/booking-journey.css?v=6'/>">
        <script src="<c:url value='/assets/js/search-calendar.js?v=3'/>" defer></script>
        <script src="<c:url value='/assets/js/room-guest-picker.js?v=1'/>" defer></script>
    </head>

    <body class="booking-search-page booking-journey">
        <div class="body-wrapper">    
            <%@include file="../include/header.jsp" %>

            <main class="booking-shell">
                <div class="booking-page-header">
                    <c:set var="bookingStep" value="rooms"/>
                    <%@ include file="booking-progress.jspf" %>
                </div>
                <section class="booking-search-hero" aria-labelledby="booking-search-title">
                    <div class="booking-search-intro">
                        <h1 class="booking-page-title" id="booking-search-title">Tìm phòng cho kỳ nghỉ của bạn</h1>
                        <p>Chọn ngày lưu trú và số khách để xem các hạng phòng còn trống.</p>
                    </div>
                    <div class="booking-search-photo" aria-hidden="true"></div>
                </section>

                <section class="booking-search-panel" aria-label="Thông tin tìm phòng">
                        <c:if test="${param.error == 'missing-dates' || param.error == 'invalid-dates'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-3" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <span>Ngày trả phòng phải sau ngày nhận phòng; ngày nhận phòng không được trong quá khứ.</span>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                            </div>
                        </c:if>

                        <c:if test="${param.error == 'invalid-guests'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-3" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <span>Mỗi phòng cần ít nhất một khách từ 12 tuổi. Vui lòng nhập số khách hợp lệ.</span>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                            </div>
                        </c:if>

                        <c:if test="${param.error == 'room-unavailable'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-3" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <span>Phòng bạn chọn hiện không còn trống.</span>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                            </div>
                        </c:if>

                        <form class="room-search-form" method="post" action="${pageContext.request.contextPath}/room?action=search">
                            <input type="hidden" name="source" value="search">
                            <%@ include file="/WEB-INF/booking/room-search-fields.jspf" %>
                        </form>
                </section>
            </main>

            <%@include file="../include/footer.jsp" %>
        </div>

        <!-- Scripts -->
        <script src="https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js"></script>
        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>


    </body>
</html>
