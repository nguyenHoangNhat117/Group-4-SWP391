<%@ taglib prefix="c" uri="jakarta.tags.core" %>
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
              href="${pageContext.request.contextPath}/assets/css/luxe-home-motion.css?v=lobby-parallax">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-detail-content.css?v=6'/>">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/equipment.css?v=6">
        <c:if test="${empty sessionScope.loggedUser or sessionScope.loggedUser.role == 'customer'}">
            <link rel="stylesheet" href="<c:url value='/assets/css/customer-room-preview.css?v=1'/>">
        </c:if>
        <script type="module" src="<c:url value='/assets/js/equipment-browser.js?v=3'/>"></script>
        <link rel="stylesheet" href="<c:url value='/assets/css/landing-page.css?v=home-brand-5'/>">
    </head>
    <body class="luxe-home ${cookie.animation.value == 'disable' ? 'disable-animation' : ''}">
        <%@include file="/WEB-INF/include/header.jsp" %>
        <main>
            <div class="main-wrapper">
                <section id="hero">
                    <div class="hero-wrapper">
                        <p class="home-location">Cần Thơ · Việt Nam</p>
                        <h1 id="hero-heading">
                            <span class="hero-brand text right ${cookie.animation.value == "enable" ? "hidden" : ""}">Luxe Escape</span>
                        </h1>
                        <div id="hero-content" class="text left ${cookie.animation.value == "enable" ? "hidden" : ""}">
                            <div id="hero-text">
                                <p class="mb-0"><span>Giữa lòng Cần Thơ, một khoảng riêng cho bạn.</span></p>
                            </div>
                            <div class="home-actions">
                                <a href="./booking" class="home-book" id="hero-cta">Đặt phòng ngay <span aria-hidden="true">→</span></a>
                            </div>
                        </div>
                    </div>
                    <div id="hero-img" class="card">
                        <img
                            src="${pageContext.request.contextPath}/assets/img/lobby.jpg"
                            class="lobby-photo"
                            alt="sảnh khách sạn"
                           />
                    </div>
                </section>
                <section id="rooms">
                    <div class="rooms-header">
                        <h2 id="rooms-heading" class="text left"><span>Các hạng phòng</span></h2>
                        <c:if test="${not empty roomTypes}">
                            <div class="rooms-navigation" hidden>
                                <button type="button" data-room-prev aria-controls="room-container" aria-disabled="true">
                                    <span aria-hidden="true">&larr;</span>
                                    <span>Trước</span>
                                </button>
                                <button type="button" data-room-next aria-controls="room-container">
                                    <span>Tiếp</span>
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
                                    <c:set var="missingPhoto" value="${empty roomType.picture or roomType.picture eq 'avatar.jpg'}"/>
                                    <c:if test="${not missingPhoto}">
                                        <c:url var="pictureUrl" value="/assets/img/${roomType.picture}"/>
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
                                                <span>${roomType.beds} giường</span>
                                                <c:if test="${roomType.maxTotalGuests gt 0}">
                                                    <span>Tối đa ${roomType.maxTotalGuests} khách</span>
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
                                                Xem chi tiết <span aria-hidden="true">→</span>
                                                <span class="visually-hidden"><c:out value="${roomType.name}"/></span>
                                            </button>
                                        </div>
                                    </div>
                                </c:forEach>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
                <section id="restaurant">

                    <div class="restaurant-grid">
                        <div class="restaurant-wrap card">
                            <div class="restaurant-content">
                                <h2 id="restaurant-heading"><span>Nhà hàng Luxe&nbsp;Escape</span></h2>
                                <p>
                                    <span>Thưởng thức hương vị miền Tây cùng các món ăn quốc tế trong không gian ấm cúng của nhà hàng.</span>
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
            <section id="call-to-action">
                <h2 class="text left">Kỳ nghỉ của bạn bắt đầu từ đây</h2>
                <a href="./booking" class="home-book" id="home-reserve">Đặt phòng ngay <span aria-hidden="true">→</span></a>
            </section>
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
                src="${pageContext.request.contextPath}/script/index.js?v=room-preview-3">
        </script>
    </body>
</html>
