<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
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
        <title>${requestScope.i18n['screen.382994189a1da441']}</title>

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
                        <h1><ui:text key="screen.de2cc64dab0cb0fe"/></h1>
                        <p><ui:text key="screen.f1cff0317824840a"/></p>
                    </div>
                </section>

                <!-- Thanh Tìm kiếm ngang (Horizontal Search Bar - UC06) -->
                <section class="search-container container">
                    <div class="search-bar">
                        <c:if test="${param.error == 'missing-dates' || param.error == 'invalid-dates'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-3" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <ui:text key="screen.0fd3e982eaee6db5"/>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="${requestScope.i18n['screen.7d9eb7acb13e2462']}"></button>
                            </div>
                        </c:if>

                        <c:if test="${param.error == 'invalid-guests'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-3" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <ui:text key="room.search.party.invalid"/>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="${requestScope.i18n['screen.7d9eb7acb13e2462']}"></button>
                            </div>
                        </c:if>

                        <c:if test="${param.error == 'room-unavailable'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-3" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <ui:text key="screen.fd750fe8304a0f1d"/>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="${requestScope.i18n['screen.7d9eb7acb13e2462']}"></button>
                            </div>
                        </c:if>

                        <form class="room-search-form" method="post" action="${pageContext.request.contextPath}/room?action=search">
                            <input type="hidden" name="source" value="search">
                            <div class="room-search-form__dates">
                                <label for="floatingBookingDate"><ui:text key="screen.c832b0d0d927dcff"/> <span class="text-danger">*</span></label>
                                <div class="room-search-form__date-control">
                                    <i class="bi bi-calendar3" aria-hidden="true"></i>
                                    <input type="text"
                                           class="form-control ${param.error == 'missing-dates' || param.error == 'invalid-dates' ? 'is-invalid border-danger' : ''}"
                                           id="floatingBookingDate"
                                           placeholder="${requestScope.i18n['screen.d54be811186bb99f']}"
                                           name="booking-dates"
                                           value="<c:out value='${sessionScope.dates}'/>"
                                           aria-describedby="search-calendar-status"
                                           readonly required>
                                    <small id="search-calendar-status" class="visually-hidden" aria-live="polite"
                                       data-loading="${requestScope.i18n['room.calendar.loading']}"
                                       data-error="${requestScope.i18n['room.calendar.error']}"
                                       data-unavailable="${requestScope.i18n['room.calendar.unavailable']}"
                                       data-changed="${requestScope.i18n['room.calendar.changed']}"></small>
                                </div>
                            </div>

                            <%@ include file="search-guests.jspf" %>

                            <button class="btn room-search-form__submit" type="submit" id="find-rooms-button">
                                <i class="bi bi-search me-1" aria-hidden="true"></i> <ui:text key="screen.49c266baaaa70981"/>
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
                                    <h5 class="fw-bold"><ui:text key="screen.8813f171b5ea0660"/></h5>
                                    <p class="text-muted"><ui:text key="screen.66cc6ed54b73e556"/></p>
                                </div>
                            </div>
                            <div class="col-md-4">
                                <div class="benefit-card">
                                    <i class="bi bi-tag benefit-icon"></i>
                                    <h5 class="fw-bold"><ui:text key="screen.d3f409fe8a6f84a8"/></h5>
                                    <p class="text-muted"><ui:text key="screen.250a8d8c0f91e0d7"/></p>
                                </div>
                            </div>
                            <div class="col-md-4">
                                <div class="benefit-card">
                                    <i class="bi bi-cup-hot benefit-icon"></i>
                                    <h5 class="fw-bold"><ui:text key="screen.cedd20c7becc26f7"/></h5>
                                    <p class="text-muted"><ui:text key="screen.ae3afbff9216bb81"/></p>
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
