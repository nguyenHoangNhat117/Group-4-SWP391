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
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/landing-page.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css?v=home-intro" />
        <link rel="stylesheet"
              href="${pageContext.request.contextPath}/assets/css/luxe-home-motion.css?v=lobby-parallax">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-detail-content.css?v=6'/>">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/equipment.css?v=6">
        <script type="module" src="<c:url value='/assets/js/equipment-browser.js?v=3'/>"></script>
        <style>
            body.luxe-home.modal-open .lx-top,
            body.luxe-home.modal-open header.luxe-shared-header {
                visibility: hidden;
            }
            body.luxe-home #room-container .room-card {
                cursor: pointer;
            }
            #room-preview .btn-close:focus,
            #room-preview .btn-close:focus-visible {
                box-shadow: none;
                outline: none;
            }
        </style>
    </head>
    <body class="luxe-home ${cookie.animation.value == 'disable' ? 'disable-animation' : ''}">
        <%@include file="/WEB-INF/include/header.jsp" %>
        <main>
            <div class="main-wrapper">
                <section id="hero">
                    <div class="hero-wrapper">
                        <h1 id="hero-heading">
                            <span class="hero-brand text right ${cookie.animation.value == "enable" ? "hidden" : ""}">Luxe Escape</span>
                        </h1>
                        <div id="hero-content" class="text left ${cookie.animation.value == "enable" ? "hidden" : ""}">
                            <div id="hero-text">
                                <p class="mb-0"><span>Chào mừng đến Luxe Escape, nơi bạn có thể thư giãn bên dòng sông Hậu.</span></p>
                            </div>
                            <a href="./booking" class="cta-button" id="hero-cta"><span>Đặt ngay</span></a>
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
                        <h2 id="rooms-heading" class="text left"><span>KHÁM PHÁ PHÒNG NGHỈ</span></h2>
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
                                    <c:url var="pictureUrl" value="/assets/img/${empty roomType.picture ? 'avatar.jpg' : roomType.picture}"/>
                                    <c:url var="previewUrl" value="/details">
                                        <c:param name="action" value="preview"/>
                                        <c:param name="roomTypeId" value="${roomType.id}"/>
                                    </c:url>
                                    <div class="room-card card">
                                        <div class="room-img-wrap">
                                            <img src="<c:out value='${pictureUrl}'/>" class="zoom-in-hover"
                                                 alt="<c:out value='${roomType.name}'/>" loading="lazy">
                                        </div>
                                        <div class="room-description">
                                            <p class="room-name"><c:out value="${roomType.name}"/></p>
                                            <p class="room-short-desc"><span><c:out value="${roomType.description}"/></span></p>
                                            <button type="button"
                                                    class="view-room border-0 bg-transparent p-0"
                                                    data-preview-open
                                                    data-room-type="${roomType.id}"
                                                    data-room-name="<c:out value='${roomType.name}'/>"
                                                    data-preview-url="<c:out value='${previewUrl}'/>"
                                                    aria-haspopup="dialog"
                                                    aria-controls="room-preview">
                                                <img src="${pageContext.request.contextPath}/assets/icons/arrow-up-right.svg"
                                                     width="30" height="30"
                                                     alt="Xem chi tiết"
                                                     class="arrow-up-right"
                                                    />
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
                    <div id="restaurant-leap"></div>
                    <div class="restaurant-grid">
                        <div class="restaurant-wrap card">
                            <div class="restaurant-content">
                                <h2 id="restaurant-heading"><span>NHÀ HÀNG KHÁCH SẠN</span></h2>
                                <p>
                                    <span>Các đầu bếp phục vụ món ăn địa phương và quốc tế từ nguyên liệu tươi ngon. Tận hưởng ẩm thực, âm nhạc và không gian ấm cúng tại nhà hàng.</span>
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
                <h2 class="text left"><span>TẬN HƯỞNG KỲ NGHỈ — ĐẶT PHÒNG NGAY</span></h2>
                <!-- <img
                    src="assets/img/cta-background.jpg"
                    class="img-fluid"
                    alt="Quầy lễ tân khách sạn"
                  /> -->
                <a href="./booking" class="cta-button text bottom" id="cta-button"
                   ><span>Đặt ngay</span></a
                >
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
                src="${pageContext.request.contextPath}/script/index.js?v=room-preview-2">
        </script>
    </body>
</html>
