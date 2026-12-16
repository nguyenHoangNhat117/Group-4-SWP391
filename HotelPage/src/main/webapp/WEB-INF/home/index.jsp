<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Luxe Escape</title>
        <meta http-equiv="Content-Type" content="text/html; charset=UTF-8" />
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/general.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css?v=shared-footer" />
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-home-motion.css?v=home-showcase-1">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-detail-content.css?v=6'/>">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/equipment.css?v=6">
        <c:if test="${empty sessionScope.loggedUser or sessionScope.loggedUser.role == 'customer'}">
            <link rel="stylesheet" href="<c:url value='/assets/css/customer-room-preview.css?v=1'/>">
        </c:if>
        <link rel="stylesheet" href="<c:url value='/assets/css/landing-page.css?v=home-showcase-8'/>">
    </head>
    <body class="luxe-home ${cookie.animation.value == 'disable' ? 'disable-animation' : ''}">
        <c:set var="homePage" scope="request" value="true"/>
        <%@include file="/WEB-INF/include/header.jsp" %>
        <main>
            <div class="main-wrapper">
                <section id="hero" class="home-showcase" aria-label="Khám phá Luxe Escape">
                    <h1 class="visually-hidden">Luxe Escape</h1>
                    <div class="room-banner">
                        <a class="home-tile featured-rooms" href="${pageContext.request.contextPath}/room" aria-label="Tìm phòng">
                            <c:forEach var="type" items="${roomTypes}" varStatus="slide">
                                <c:url var="cover" value="/assets/img/${empty type.displayPicture or type.displayPicture eq 'avatar.jpg' ? 'lobby.jpg' : type.displayPicture}"/>
                                <span class="featured-room${slide.first ? ' is-current' : ''}" aria-hidden="true">
                                    <img src="<c:out value='${cover}'/>" alt="" decoding="async">
                                    <span class="home-caption">
                                        <span class="home-kicker">Hạng phòng</span>
                                        <strong><c:out value="${type.name}"/></strong>
                                    </span>
                                </span>
                            </c:forEach>
                            <c:if test="${empty roomTypes}">
                                <span class="home-caption"><strong>Tìm phòng</strong></span>
                            </c:if>
                        </a>
                        <a class="home-book" href="<c:url value='/booking'/>">Đặt phòng ngay <span aria-hidden="true">→</span></a>
                    </div>
                    <a class="home-tile home-offer" href="${pageContext.request.contextPath}/promotions">
                        <span class="home-kicker">Ưu đãi</span>
                        <c:choose>
                            <c:when test="${not empty featuredOffer}">
                                <strong>Giảm <span><fmt:formatNumber value="${featuredOffer.applicableSaleOff}" maxFractionDigits="2"/>%</span></strong>
                                <span class="offer-rooms" title="<c:out value='${featuredOffer.applicableRoomNames}'/>">
                                    <c:out value="${featuredOffer.applicableRoomNames}" default="Tất cả hạng phòng"/>
                                </span>
                            </c:when>
                            <c:otherwise><strong>Ưu đãi nghỉ dưỡng</strong></c:otherwise>
                        </c:choose>
                    </a>
                    <div class="home-tile home-dining">
                        <strong>Ẩm thực Luxe Escape</strong>
                    </div>
                </section>
                <section id="rooms">
                    <div class="rooms-header">
                        <h2 id="rooms-heading" class="text left"><span>Các hạng phòng</span></h2>
                        <c:if test="${not empty roomTypes}">
                            <div class="rooms-navigation" hidden>
                                <button type="button" data-room-prev aria-controls="room-container" aria-disabled="true">
                                    <span aria-hidden="true">&larr;</span>
                                    <span class="visually-hidden">Trước</span>
                                </button>
                                <button type="button" data-room-next aria-controls="room-container">
                                    <span class="visually-hidden">Tiếp</span>
                                    <span aria-hidden="true">&rarr;</span>
                                </button>
                            </div>
                        </c:if>
                    </div>

                    <c:choose>
                        <c:when test="${empty roomTypes}">
                            <p><span>Hiện chưa có hạng phòng nào trong danh mục.</span></p>
                        </c:when>
                        <c:otherwise>
                            <div id="room-container" class="rooms-carousel" role="region" aria-labelledby="rooms-heading" tabindex="0">
                                <c:forEach var="roomType" items="${roomTypes}">
                                    <c:set var="missingPhoto" value="${empty roomType.displayPicture or roomType.displayPicture eq 'avatar.jpg'}"/>
                                    <c:if test="${not missingPhoto}">
                                        <c:url var="pictureUrl" value="/assets/img/${roomType.displayPicture}"/>
                                    </c:if>
                                    <c:url var="previewUrl" value="/details">
                                        <c:param name="action" value="preview"/>
                                        <c:param name="roomTypeId" value="${roomType.id}"/>
                                    </c:url>
                                    <div class="room-card card">
                                        <div class="room-img-wrap${roomType.name eq 'Standard' ? ' standard-photo' : ''}">
                                            <c:if test="${not missingPhoto}">
                                                <img src="<c:out value='${pictureUrl}'/>" alt="" loading="lazy">
                                            </c:if>
                                        </div>
                                        <div class="room-description">
                                            <p class="room-name"><c:out value="${roomType.name}"/></p>
                                            <p class="room-specs">
                                                <span><svg width="16" height="16" viewBox="0 0 24 24" stroke="currentColor" fill="none" stroke-width="1.6" aria-hidden="true"><path d="M3 12V6a1 1 0 0 1 1-1h16a1 1 0 0 1 1 1v6M2 20v-6a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v6M2 17h20M12 5v7"/></svg> ${roomType.beds} giường</span>
                                                <c:if test="${roomType.maxGuestsIncludingInfants gt 0}">
                                                    <span><svg width="16" height="16" viewBox="0 0 24 24" stroke="currentColor" fill="none" stroke-width="1.6" aria-hidden="true"><circle cx="9" cy="8" r="3.5"/><path d="M2 20a7 6 0 0 1 14 0M15 5a3.5 3.5 0 0 1 0 7m2 2a6 6 0 0 1 5 6"/></svg> Tối đa ${roomType.maxTotalGuests} khách từ 2 tuổi</span>
                                                </c:if>
                                            </p>
                                            <button type="button"
                                                    class="view-room border-0 bg-transparent p-0"
                                                    data-preview-open
                                                    data-room-type="${roomType.id}"
                                                    data-room-name="<c:out value='${roomType.name}'/>"
                                                    data-preview-url="<c:out value='${previewUrl}'/>"
                                                    aria-haspopup="dialog"
                                                    aria-controls="room-preview">
                                                <span class="visually-hidden">Xem chi tiết <c:out value="${roomType.name}"/></span>
                                            </button>
                                        </div>
                                    </div>
                                </c:forEach>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
                <section id="restaurant" aria-labelledby="restaurant-heading">
                    <h2 id="restaurant-heading" class="text left"><span>Nhà hàng Luxe&nbsp;Escape</span></h2>
                    <div class="restaurant-grid">
                        <div class="restaurant-wrap card">
                            <div class="restaurant-content">
                                <div class="dining-ornament" aria-hidden="true">
                                    <svg width="48" height="48" viewBox="0 0 48 48" fill="none"
                                         stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                                        <circle cx="24" cy="10" r="2.5"/>
                                        <path d="M7 31a17 17 0 0 1 34 0M13 25a12 12 0 0 1 7-6M3 31h42l-4 5H7zM15 40h18"/>
                                    </svg>
                                </div>
                                <h3>Quây quần bên bàn ăn</h3>
                                <p>
                                    <span>Cùng người thân và bạn bè thưởng thức đặc sản miền Tây và các món ăn quốc tế trong không gian ấm cúng của nhà hàng.</span>
                                </p>
                            </div>
                        </div>
                        <div class="img-wrapper card">
                            <img
                                src="assets/img/restaurant-2.jpg"
                                class="img-fluid"
                                alt="bàn ăn tại nhà hàng"
                               />
                        </div>
                    </div>
                </section>
            </div>
        </main>


        <%@include file="/WEB-INF/include/footer.jsp" %>
        <c:if test="${not empty roomTypes}">
            <div class="modal fade" id="room-preview" tabindex="-1" aria-labelledby="room-preview-title" aria-hidden="true"
                 data-loading="Đang tải chi tiết phòng…"
                 data-failed="Chưa tải được chi tiết phòng. Hãy đóng và mở lại để thử lại.">
                <div class="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
                    <div class="modal-content">
                        <div class="modal-header">
                            <div class="room-preview-heading">
                                <h2 id="room-preview-title" class="modal-title h4"></h2>
                            </div>
                            <div class="d-flex align-items-center gap-3 ms-auto">
                                <a href="<c:url value='/booking'/>" class="btn btn-dark rounded-pill px-3"><span>Đặt phòng ngay</span></a>
                                <button type="button" class="btn-close m-0" data-bs-dismiss="modal"
                                        aria-label="Đóng"></button>
                            </div>
                        </div>
                        <div class="modal-body">
                            <p class="mb-0" role="status" data-preview-status></p>
                            <div data-preview-content></div>
                        </div>
                    </div>
                </div>
            </div>
        </c:if>
        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
        <script type="module"
                src="${pageContext.request.contextPath}/script/index.js?v=home-showcase-1">
        </script>
    </body>
</html>
