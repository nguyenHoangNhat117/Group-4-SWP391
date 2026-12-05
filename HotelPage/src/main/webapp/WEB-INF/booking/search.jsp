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

        <style>
            /* Hero Section Styles */
            .hero-section {
                position: relative;
                min-height: clamp(320px, 50vh, 540px);
                padding: 3rem 1rem 5rem;
                background: linear-gradient(rgba(0, 0, 0, 0.4), rgba(0, 0, 0, 0.5)),
                    url('<%= request.getContextPath()%>/assets/img/lobby.jpg') center/cover no-repeat;
                background-color: #2c3e50; /* Fallback color */
                display: flex;
                align-items: center;
                justify-content: center;
                text-align: center;
            }

            .hero-content h1 {
                font-family: 'Playfair Display', serif;
                font-size: clamp(2rem, 4.5vw, 3.5rem);
                font-weight: 700;
                color: #ffffff;
                text-shadow: 2px 2px 4px rgba(0,0,0,0.5);
                margin-bottom: 1rem;
            }

            .hero-content p {
                color: #f8f9fa;
                font-size: 1.2rem;
                margin-bottom: 2rem;
            }

            /* Search Bar Styles */
            .search-container {
                position: relative;
                margin-top: -60px; /* Pull up over the hero section */
                z-index: 10;
                padding: 0 15px;
            }

            .search-bar {
                background: #ffffff;
                border-radius: 12px;
                box-shadow: 0 15px 35px rgba(0, 0, 0, 0.1);
                margin-inline: auto;
                max-width: 1200px;
            }

            /* Extra Info Section */
            .benefits-section {
                padding: 80px 0 60px;
                background-color: #fdfbf9;
            }

            .benefit-card {
                text-align: center;
                padding: 20px;
            }

            .benefit-icon {
                font-size: 2.5rem;
                color: #b29575;
                margin-bottom: 15px;
            }
        </style>
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/search-calendar.css">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-search-form.css?v=2'/>">
        <script src="<c:url value='/assets/js/search-calendar.js?v=2'/>" defer></script>
        <script src="<c:url value='/assets/js/room-guest-picker.js?v=1'/>" defer></script>
    </head>

    <body class="booking-search-page">
        <div class="body-wrapper">    
            <%@include file="../include/header.jsp" %>

            <main>
                <!-- Hero Section (Bức ảnh lớn và Câu chào) -->
                <section class="hero-section">
                    <div class="container hero-content">
                        <h1><span>Trải nghiệm sang trọng và thoải mái</span></h1>
                        <p><span>Tìm phòng phù hợp cho kỳ nghỉ đáng nhớ của bạn.</span></p>
                    </div>
                </section>

                <!-- Thanh Tìm kiếm ngang (Horizontal Search Bar - UC06) -->
                <section class="search-container container">
                    <div class="search-bar">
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
                            <div class="room-search-form__dates">
                                <label for="floatingBookingDate"><span>Ngày nhận và trả phòng</span> <span class="text-danger">*</span></label>
                                <div class="room-search-form__date-control">
                                    <i class="bi bi-calendar3" aria-hidden="true"></i>
                                    <input type="text"
                                           class="form-control ${param.error == 'missing-dates' || param.error == 'invalid-dates' ? 'is-invalid border-danger' : ''}"
                                           id="floatingBookingDate"
                                           placeholder="Chọn ngày"
                                           name="booking-dates"
                                           value="<c:out value='${sessionScope.dates}'/>"
                                           aria-describedby="search-calendar-status"
                                           readonly required>
                                    <small id="search-calendar-status" class="visually-hidden" aria-live="polite"
                                       data-loading="Đang kiểm tra ngày còn phòng…"
                                       data-error="Chưa tải được lịch phòng trống. Bạn vẫn có thể tìm theo ngày."
                                       data-unavailable="Ngày gạch chéo không thể chọn với bộ lọc hiện tại."
                                       data-changed="Khoảng ngày vừa chọn đã hết phòng phù hợp. Vui lòng chọn ngày khác."></small>
                                </div>
                            </div>

                            <%@ include file="search-guests.jspf" %>

                            <button class="btn room-search-form__submit" type="submit" id="find-rooms-button">
                                <i class="bi bi-search me-1" aria-hidden="true"></i> <span>Tìm kiếm</span>
                            </button>
                        </form>
                    </div>
                </section>

                <!-- Section: Lợi ích khi đặt phòng (Tạo cảm giác chân thực) -->
                <section class="benefits-section">
                    <div class="container">
                        <div class="row">
                            <div class="col-md-4">
                                <div class="benefit-card">
                                    <i class="bi bi-shield-check benefit-icon"></i>
                                    <h5 class="fw-bold"><span>Đặt phòng an toàn</span></h5>
                                    <p class="text-muted"><span>Thông tin đặt phòng được bảo vệ bằng mã hóa 256-bit.</span></p>
                                </div>
                            </div>
                            <div class="col-md-4">
                                <div class="benefit-card">
                                    <i class="bi bi-tag benefit-icon"></i>
                                    <h5 class="fw-bold"><span>Cam kết giá tốt</span></h5>
                                    <p class="text-muted"><span>Tận hưởng mức giá ưu đãi cho kỳ nghỉ của bạn.</span></p>
                                </div>
                            </div>
                            <div class="col-md-4">
                                <div class="benefit-card">
                                    <i class="bi bi-cup-hot benefit-icon"></i>
                                    <h5 class="fw-bold"><span>Tiện nghi cao cấp</span></h5>
                                    <p class="text-muted"><span>Tận hưởng Wi-Fi miễn phí, bữa sáng và hồ bơi.</span></p>
                                </div>
                            </div>
                        </div>
                    </div>
                </section>

            </main>

            <%@include file="../include/footer.jsp" %>
        </div>

        <!-- Scripts -->
        <script src="https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js"></script>
        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>


    </body>
</html>
