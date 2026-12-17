<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib uri="jakarta.tags.functions" prefix="fn" %>

<!DOCTYPE html>
<html lang="vi" class="${sessionScope.loggedUser.role == 'admin' ? 'room-admin-page' : 'room-selection-page'}">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Quản lý phòng và tình trạng phòng - Luxe Hotel</title>

        <!-- CSS Dependencies -->
        <link href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css" rel="stylesheet">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/litepicker/dist/css/litepicker.css">
        <script src="https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js"></script>

        <link href="${pageContext.request.contextPath}/assets/css/general.css" rel="stylesheet">

        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
        <link rel="stylesheet" href="<c:url value='/assets/css/room-detail-content.css?v=12'/>">

        <style>
            html.room-admin-page,
            html.room-selection-page {
                scroll-snap-type: none;
                scroll-behavior: auto;
            }
            /* ==== CUSTOMER STYLES ==== */
            .room-card {
                border: none;
                border-radius: 16px;
                overflow: hidden;
                transition: box-shadow 0.3s ease;
                box-shadow: 0 5px 15px rgba(0,0,0,0.08);
            }
            .room-card:hover {
                box-shadow: 0 15px 30px rgba(0,0,0,0.15);
            }
            .room-card-specs {
                display: flex;
                flex-wrap: wrap;
                align-items: baseline;
                justify-content: space-between;
                gap: .375rem 1rem;
            }
            .room-card-specs > span {
                white-space: nowrap;
            }
            .room-img-wrap {
                position: relative;
                height: 240px;
                overflow: hidden;
            }
            .room-img-wrap img {
                width: 100%;
                height: 100%;
                object-fit: cover;
                transition: transform 0.5s ease;
            }
            .room-card:hover .room-img-wrap img {
                transform: scale(1.05);
            }
            .room-badge {
                position: absolute;
                top: 15px;
                right: 15px;
                background: rgba(255, 255, 255, 0.9);
                color: #212529;
                padding: 5px 12px;
                border-radius: 30px;
                font-weight: 600;
                font-size: 0.85rem;
                box-shadow: 0 2px 10px rgba(0,0,0,0.1);
            }
            .room-price {
                font-size: 1.4rem;
                font-weight: 700;
                color: #b29575;
            }
            .room-selection-layout {
                display: grid;
                grid-template-columns: minmax(0, 1fr) clamp(372px, 33%, 408px);
                gap: 24px;
                align-items: start;
            }
            .room-cart {
                --cart-top: 104px;
                position: sticky;
                top: var(--cart-top);
                max-height: calc(100vh - var(--cart-top) - 24px);
                overflow-y: auto;
                border-radius: 16px;
            }
            @media (max-width: 991.98px) {
                .room-selection-layout {
                    grid-template-columns: minmax(0, 1fr);
                }
                .room-cart {
                    position: static;
                    max-height: none;
                }
            }
            .room-selection-page .room-action-link {
                --bs-btn-color: #67472d;
                --bs-btn-hover-color: #38281b;
                --bs-btn-active-color: #38281b;
                text-underline-offset: .2em;
            }
            html.room-selection-page body.modal-open .lx-top {
                visibility: hidden;
            }

            .room-title-hover {
                transition: color 0.3s ease;
            }
            .room-title-hover:hover {
                color: #b29575 !important;
            }
        </style>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/search-calendar.css">
        <script src="<c:url value='/assets/js/search-calendar.js?v=3'/>" defer></script>
        <script src="<c:url value='/assets/js/room-guest-picker.js?v=1'/>" defer></script>
        <c:choose>
            <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                <script type="module" src="<c:url value='/assets/js/admin-room-controls.js?v=16'/>"></script>
                <script type="module" src="<c:url value='/assets/js/admin-room-lifecycle.js?v=13'/>"></script>
            </c:when>
            <c:otherwise>
                <script type="module" src="<c:url value='/assets/js/room-selection.js?v=17'/>"></script>
            </c:otherwise>
        </c:choose>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=4'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-search-form.css?v=4'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/booking-journey.css?v=13'/>">
    <c:if test="${sessionScope.loggedUser.role == 'admin'}">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-admin.css?v=10'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-select.css?v=1'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-workspace.css?v=17'/>">
    </c:if>
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=6'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/customer-room-preview.css?v=2'/>">
</head>

    <body class="management-page ${sessionScope.loggedUser.role == 'admin' ? 'bg-light' : 'disable-animation booking-journey'}">
        <div class="body-wrapper">
            <%@include file="../include/header.jsp" %>

            <c:choose>
                <%-- ==========================================
                     ADMIN VIEW: BẢNG QUẢN LÝ PHÒNG (DASHBOARD)
                     ========================================== --%>
                <c:when test="${sessionScope.loggedUser.role == 'admin'}">
                    <%@include file="admin-workspace.jspf" %>
                </c:when>

                <%-- ==========================================
                     CUSTOMER / GUEST / STAFF VIEW: DANH SÁCH THẺ PHÒNG (UC06)
                     ========================================== --%>
                <c:otherwise>
                    <main class="booking-shell booking-journey">
                        <header class="booking-page-header">
                            <h1 class="booking-page-title">Chọn phòng</h1>
                            <c:set var="bookingStep" value="rooms"/>
                            <%@ include file="../booking/booking-progress.jspf" %>
                        </header>

                        <!-- Validation Alerts (Exception 4a & 4b) -->
                        <c:if test="${param.error == 'missing-dates' || param.error == 'invalid-dates'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-4" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <span>Ngày trả phòng phải sau ngày nhận phòng; ngày nhận phòng không được trong quá khứ.</span>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                            </div>
                        </c:if>

                        <c:if test="${param.error == 'invalid-filter' || param.error == 'invalid-guests'}">
                            <div class="alert alert-danger alert-dismissible fade show mb-4" role="alert">
                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <span><c:out value="${param.error == 'invalid-guests' ? 'Mỗi phòng cần ít nhất một khách từ 12 tuổi. Vui lòng nhập số khách hợp lệ.' : 'Vui lòng nhập bộ lọc hợp lệ: số khách lớn hơn 0 và giá thấp nhất không vượt giá cao nhất.'}"/></span>
                                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                            </div>
                        </c:if>

                        <c:if test="${not empty param.cartError}">
                            <div class="alert alert-warning" role="alert">
                                <c:choose>
                                    <c:when test="${param.cartError == 'dates'}"><span>Các phòng trong giỏ phải dùng chung ngày lưu trú. Hãy xác nhận đổi ngày để tìm phòng theo khoảng ngày mới.</span></c:when>
                                    <c:when test="${param.cartError == 'stock'}"><span>Số phòng còn trống đã thay đổi. Vui lòng kiểm tra lại giỏ.</span></c:when>
                                    <c:when test="${param.cartError == 'capacity'}"><span>Số khách vượt sức chứa. Vui lòng kiểm tra phòng và số khách trong giỏ.</span></c:when>
                                    <c:otherwise><span>Giỏ hoặc tiêu chí tìm phòng đã thay đổi. Vui lòng thử lại.</span></c:otherwise>
                                </c:choose>
                            </div>
                        </c:if>

                        <div class="booking-search-filter">
                            <form class="room-search-form" method="post" action="${pageContext.request.contextPath}/room?action=search">
                                <input type="hidden" name="source" value="room">
                                <c:if test="${not empty cart}">
                                    <input type="hidden" name="csrfToken" value="${selectionCsrfToken}">
                                    <input type="hidden" name="confirmResetCart" value="false"
                                           data-cart-dates="<c:out value='${sessionScope.dates}'/>">
                                </c:if>

                                <%@ include file="/WEB-INF/booking/room-search-fields.jspf" %>
                            </form>
                        </div>

                        <div id="room-selection" class="room-selection-layout mb-5">
                            <section class="row g-4" data-room-catalog aria-label="Danh sách hạng phòng">
                            <c:forEach var="result" items="${availableTypes}">
                                <c:set var="type" value="${result.type}"/>
                                <c:url var="pictureUrl" value="/assets/img/${empty type.displayPicture ? 'avatar.jpg' : type.displayPicture}"/>
                                <c:url var="previewUrl" value="/details">
                                    <c:param name="action" value="preview"/>
                                    <c:param name="roomTypeId" value="${type.id}"/>
                                    <c:param name="source" value="search"/>
                                </c:url>
                                <div class="col-12 col-md-6" data-room-type="${type.id}" data-available="${result.available}"
                                     data-preview-url="${previewUrl}">
                                    <article class="card room-card h-100">
                                        <button type="button" class="room-img-wrap d-block w-100 p-0 border-0"
                                                data-preview-open aria-haspopup="dialog"
                                                aria-label="<c:out value="${'Xem chi tiết phòng'} ${type.name}"/>">
                                            <img src="<c:out value='${pictureUrl}'/>" alt="<c:out value='${type.name}'/>" loading="lazy" decoding="async">
                                            <span class="room-badge" data-room-badge>
                                                <c:choose>
                                                    <c:when test="${result.available > 0}">${result.available} <span>phòng còn trống</span></c:when>
                                                    <c:otherwise><span>Hết phòng</span></c:otherwise>
                                                </c:choose>
                                            </span>
                                        </button>
                                        <div class="card-body p-3 p-sm-4">
                                            <h2 class="booking-room-title">
                                                <button type="button" class="btn btn-link room-action-link p-0 text-start text-decoration-none fw-bold"
                                                        data-room-name data-preview-open aria-haspopup="dialog"><c:out value="${type.name}"/></button>
                                            </h2>
                                            <div class="small mb-2">
                                                <c:choose>
                                                    <c:when test="${result.reviewCount > 0}">
                                                        <i class="bi bi-star-fill text-warning" aria-hidden="true"></i>
                                                        ${result.rating} <span class="text-muted">(${result.reviewCount} <span>đánh giá</span>)</span>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <i class="bi bi-star text-muted" aria-hidden="true"></i>
                                                        0.0 <span class="text-muted">(<span>chưa có đánh giá</span>)</span>
                                                    </c:otherwise>
                                                </c:choose>
                                            </div>
                                            <p class="room-card-description text-muted small"><c:out value="${type.description}"/></p>
                                            <div class="room-card-specs text-muted small mb-3">
                                                <span><i class="bi bi-moon-stars me-1" aria-hidden="true"></i>${type.beds} giường</span>
                                                <span class="text-wrap"><i class="bi bi-people me-1" aria-hidden="true"></i>
                                                    Tối đa ${type.capacity} người lớn<c:if test="${type.maxChildren > 0}"> và ${type.maxChildren} trẻ em</c:if>
                                                </span>
                                                <c:if test="${type.maxInfants > 0}">
                                                    <span class="text-wrap">Miễn phí thêm ${type.maxInfants} bé dưới 2 tuổi</span>
                                                </c:if>
                                            </div>
                                            <p class="room-card-policy small text-muted">
                                                <c:choose>
                                                    <c:when test="${nightlyPrices[type.id] > type.pricePerNight}">
                                                        Đã gồm phụ thu trẻ em (2–11 tuổi):
                                                        <ui:money amount="${nightlyPrices[type.id] - type.pricePerNight}"/> / đêm.
                                                    </c:when>
                                                    <c:when test="${type.maxChildren > 0}">
                                                        Phụ thu mỗi trẻ em (2–11 tuổi):
                                                        <ui:money amount="${type.childSurchargePerNight}"/> / trẻ / đêm.
                                                    </c:when>
                                                    <c:otherwise>Không nhận trẻ em từ 2 đến 11 tuổi.</c:otherwise>
                                                </c:choose>
                                            </p>
                                            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 border-top pt-3">
                                                <span><strong class="room-price"><ui:money amount="${nightlyPrices[type.id]}"/></strong> <span>/đêm</span></span>
                                                <form method="post" action="<c:url value='/room?action=cart'/>">
                                                    <input type="hidden" name="csrfToken" value="${selectionCsrfToken}">
                                                    <input type="hidden" name="operation" value="add">
                                                    <input type="hidden" name="roomTypeId" value="${type.id}">
                                                    <input type="hidden" name="cartVersion" value="${cart.token}">
                                                    <input type="hidden" name="criteria" value="<c:out value='${searchCriteria}'/>">
                                                    <button type="submit" class="btn booking-primary" data-add-room
                                                            ${result.available <= 0 or cartQuantities[type.id] >= result.available ? 'disabled' : ''}>
                                                        <span>Thêm vào giỏ</span>
                                                    </button>
                                                </form>
                                            </div>
                                            <button type="button" class="btn btn-link room-action-link align-self-start p-0 mt-3"
                                                    data-preview-open aria-haspopup="dialog"><span>Xem chi tiết phòng</span></button>
                                        </div>
                                    </article>
                                </div>
                            </c:forEach>

                            <!-- Exception 6b: No Available Rooms Found -->
                            <c:if test="${empty availableTypes}">
                                <div class="col-12 text-center py-5">
                                    <div class="booking-room-empty">
                                        <h2 class="h5">Không tìm thấy phòng trống</h2>
                                        <p class="mb-0">Thử đổi ngày lưu trú hoặc chia khách thành nhiều phòng.</p>
                                    </div>
                                </div>
                            </c:if>
                            </section>

                            <%@ include file="customer-room-cart.jspf" %>
                        </div>
                        <c:if test="${not empty cart}">
                            <dialog class="booking-dialog" id="change-stay-dialog"
                                    aria-labelledby="change-stay-title" aria-describedby="change-stay-message">
                                <div class="booking-dialog-body">
                                    <h2 id="change-stay-title" class="booking-dialog-title">Đổi ngày lưu trú?</h2>
                                    <p id="change-stay-message">Các phòng đã chọn sẽ được xóa khỏi giỏ khi bạn tìm theo ngày mới.</p>
                                    <dl class="booking-dialog-summary">
                                        <dt>Ngày lưu trú mới</dt>
                                        <dd data-new-stay-dates></dd>
                                    </dl>
                                </div>
                                <form class="booking-dialog-actions" method="dialog">
                                    <button type="submit" value="keep" autofocus>Giữ giỏ phòng</button>
                                    <button type="submit" value="continue">Đổi ngày và tìm</button>
                                </form>
                            </dialog>
                        </c:if>
                    </main>
                </c:otherwise>
            </c:choose>

            <%@include file="../include/footer.jsp" %>
        </div>

        <c:if test="${sessionScope.loggedUser.role == 'admin' or not empty availableTypes}">
            <div class="modal fade" id="room-preview" tabindex="-1" aria-labelledby="room-preview-title" aria-hidden="true"
                 data-loading="Đang tải chi tiết phòng…"
                 data-failed="Chưa tải được chi tiết phòng. Hãy đóng và mở lại để thử lại.">
                <div class="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
                    <div class="modal-content">
                        <div class="modal-header">
                            <h2 id="room-preview-title" class="modal-title visually-hidden"></h2>
                            <button type="button" class="btn-close m-0" data-bs-dismiss="modal"
                                    aria-label="Đóng"></button>
                        </div>
                        <div class="modal-body">
                            <p class="mb-0" role="status" data-preview-status></p>
                            <div data-preview-content></div>
                        </div>
                    </div>
                </div>
            </div>
        </c:if>

        <c:if test="${sessionScope.loggedUser.role == 'admin'}">
            <%@include file="room-lifecycle.jspf" %>
            <div id="rm-toast" hidden>
                <span role="status" aria-live="polite"></span>
                <button type="button" data-retry hidden>Cập nhật danh sách</button>
                <button type="button" data-close aria-label="Đóng thông báo">×</button>
            </div>
            <dialog id="type-delete-blocked" class="management-confirm" aria-labelledby="type-delete-title"
                    aria-describedby="type-delete-reason">
                <h2 id="type-delete-title">Không thể xóa hạng phòng</h2>
                <div id="type-delete-reason"></div>
                <form method="dialog" class="confirm-actions">
                    <button type="submit" class="btn btn-outline-secondary" autofocus>Đóng</button>
                </form>
            </dialog>
            <dialog id="sale-unavailable" class="management-confirm" aria-labelledby="sale-unavailable-title"
                    aria-describedby="sale-unavailable-message">
                <h2 id="sale-unavailable-title">Không thể mở bán</h2>
                <p id="sale-unavailable-message">Hạng phòng phải có ít nhất một phòng đang hoạt động để mở bán.</p>
                <form method="dialog" class="confirm-actions">
                    <button type="submit" class="btn btn-outline-secondary" autofocus>Đóng</button>
                </form>
            </dialog>
            <script>
                if (${param.error == 'no-operating-room'}) {
                    document.getElementById('sale-unavailable').showModal();
                    const currentUrl = new URL(window.location.href);
                    currentUrl.searchParams.delete('error');
                    history.replaceState(history.state, '', currentUrl);
                }
            </script>
        </c:if>
        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
    <script src="${pageContext.request.contextPath}/assets/js/management.js"></script>
</body>
</html>
