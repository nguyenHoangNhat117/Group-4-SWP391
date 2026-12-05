<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <meta charset="UTF-8">
        <title><c:out value="${roomType.name}"/></title>

        <!-- Bootstrap & Icons -->
        <link href="<%= request.getContextPath()%>/assets/css/bootstrap.min.css" rel="stylesheet">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/litepicker/dist/css/litepicker.css">

        <!-- Custom CSS -->
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/general.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-modern.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-shared-shell.css" />
        <link rel="stylesheet" href="<%= request.getContextPath()%>/assets/css/luxe-ui.css" />
        <link rel="stylesheet" href="<c:url value='/assets/css/search-calendar.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-detail-content.css?v=6'/>">

        <style>
            body {
                background-color: #f8f9fa;
            }
            .section-title {
                margin-top: 30px;
                margin-bottom: 15px;
                font-weight: bold;
                font-size: 1.4rem;
            }
            .detail-quote {
                background: #f8f3ec;
                border: 1px solid #e8dfd2;
            }
            .detail-stock {
                background: #f8f3ec;
                color: #76583e;
            }
            .btn-luxe {
                background-color: #b29575;
                color: #fff;
                border: none;
                font-weight: 600;
                transition: all 0.3s ease;
            }
            .btn-luxe:hover:not(:disabled) {
                background-color: #9a7f60;
                color: #fff;
            }
            .btn-luxe:disabled {
                background-color: #ccc;
                color: #666;
                cursor: not-allowed;
            }
        </style>
        <link rel="stylesheet" href="<c:url value='/assets/css/equipment.css?v=6'/>">
    <script type="module" src="<c:url value='/assets/js/equipment-browser.js?v=3'/>"></script>
</head>
    <body class="room-details-page">
        <div class="body-wrapper">
            <%@include file="../include/header.jsp" %>

            <main class="container py-4 mb-5">
                <!-- Back Navigation & Header -->
                <div class="mb-3">
                    <a href="${pageContext.request.contextPath}/room?page-index=1" class="text-decoration-none text-secondary">
                        <i class="bi bi-arrow-left me-1"></i> <span>Quay lại kết quả tìm kiếm</span>
                    </a>
                </div>

                <!-- Review Submission Feedback Messages -->

                <c:if test="${param.error == 'invalid-star'}">
                    <div class="alert alert-danger alert-dismissible fade show"
                         role="alert">

                        Số sao không hợp lệ. Vui lòng chọn từ 1 đến 5 sao, theo bước 0,5 sao.

                        <button type="button"
                                class="btn-close"
                                data-bs-dismiss="alert"
                                aria-label="Đóng">
                        </button>
                    </div>
                </c:if>

                <c:if test="${param.error == 'review-failed'}">
                    <div class="alert alert-danger alert-dismissible fade show"
                         role="alert">

                        Không thể gửi đánh giá. Vui lòng kiểm tra đơn đặt phòng và thử lại.

                        <button type="button"
                                class="btn-close"
                                data-bs-dismiss="alert"
                                aria-label="Đóng">
                        </button>
                    </div>
                </c:if>


                <c:if test="${param.error == 'invalid-comment'}">
                    <div class="alert alert-danger alert-dismissible fade show"
                         role="alert">
                        Vui lòng nhập nhận xét trước khi gửi.
                        <button type="button"
                                class="btn-close"
                                data-bs-dismiss="alert"
                                aria-label="Đóng"></button>
                    </div>
                </c:if>

                <c:if test="${param.error == 'comment-too-long'}">
                    <div class="alert alert-danger alert-dismissible fade show"
                         role="alert">
                        Nhận xét không được vượt quá 1000 ký tự.
                        <button type="button"
                                class="btn-close"
                                data-bs-dismiss="alert"
                                aria-label="Đóng"></button>
                    </div>
                </c:if>

                <c:if test="${param.error == 'review-pending'}">
                    <div class="alert alert-success alert-dismissible fade show" role="alert">
                        <span>Đã gửi đánh giá và đang chờ quản trị viên duyệt.</span>
                        <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                    </div>
                </c:if>
                <c:if test="${param.error == 'already-review'}">
                    <div class="alert alert-warning alert-dismissible fade show" role="alert">
                        <span>Bạn đã đánh giá đặt phòng này.</span>
                        <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                    </div>
                </c:if>
                <c:if test="${param.error == 'not-book-yet'}">
                    <div class="alert alert-danger alert-dismissible fade show" role="alert">
                        <span>Chỉ khách đã hoàn tất lưu trú tại phòng này mới được đánh giá.</span>
                        <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
                    </div>
                </c:if>

                <div class="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
                    <div>
                        <h1 class="fw-bold mb-2"><c:if test="${not empty room}"><span>Phòng</span> ${room.roomNumber} &mdash; </c:if><c:out value="${roomType.name}"/></h1>
                            <div class="d-flex flex-wrap align-items-center text-muted gap-3">
                            <c:if test="${not empty room}">
                                <span>
                                    <c:choose>
                                        <c:when test="${empty reviews}">
                                            <i class="bi bi-star text-muted me-1"></i><span>Chưa có đánh giá được duyệt</span>
                                        </c:when>
                                        <c:otherwise>
                                            <i class="bi bi-star-fill text-warning me-1"></i>
                                            <strong class="text-dark">${averageStar}</strong> / 5
                                            <span class="ms-1">(${reviews.size()} <span>đánh giá đã duyệt)</span></span>
                                        </c:otherwise>
                                    </c:choose>
                                </span>
                                <span>&middot;</span>
                            </c:if>
                            <span><i class="bi bi-moon-stars me-1"></i>${roomType.beds} <span>Giường</span></span>
                            <span>&middot;</span>
                            <span class="badge rounded-pill detail-stock fs-6"><i class="bi bi-people me-1" aria-hidden="true"></i>${roomType.capacity} <span>khách tối đa mỗi phòng</span></span>
                        </div>
                    </div>

                </div>

                <!-- Main Row: Image Gallery + Specifications (Left) & Availability/Booking Widget (Right) -->
                <div class="row g-4 mt-1 align-items-start">
                    <!-- Left Column: Image, description and equipment -->
                    <div class="col-lg-7">
                        <%@ include file="room-detail-info.jspf" %>
                    </div>

                    <!-- Right Column: Availability Widget, Price Calculation & Reviews -->
                    <div class="col-lg-5">
                        <!-- Availability & Booking Widget (Normal Flow Step 4, Alternative Flow 4a & 4b, Exception 4c) -->
                        <div class="availability-card p-4 mb-4">
                            <div class="d-flex justify-content-between align-items-baseline border-bottom pb-3 mb-3">
                                <div>
                                    <span class="fs-2 fw-bold detail-price"><ui:money amount="${roomType.pricePerNight}"/></span>
                                    <span class="text-muted"><span>/ đêm</span></span>
                                </div>
                            </div>
                            <form action="<c:url value='/details'/>" method="post" id="details-stay-form"
                                  data-endpoint="<c:url value='/details'/>" data-capacity="${roomType.capacity}">
                                <input type="hidden" name="action" value="review">
                                <input type="hidden" name="roomTypeId" value="${roomType.id}">
                                <div class="row g-3 mb-3">
                                    <div class="col-12">
                                        <label for="detailBookingDates" class="form-label fw-semibold"><span>Ngày nhận và trả phòng</span></label>
                                        <input class="form-control bg-light" id="detailBookingDates" type="text" readonly
                                               value="${dateRange}" data-calendar-url="<c:url value='/room'/>"
                                               aria-describedby="detail-calendar-status">
                                        <input type="hidden" name="checkIn" value="${checkInDate}">
                                        <input type="hidden" name="checkOut" value="${checkOutDate}">
                                        <small id="detail-calendar-status" class="visually-hidden" aria-live="polite"
                                               data-loading="Đang kiểm tra ngày còn phòng…"
                                               data-error="Chưa kiểm tra được phòng trống. Hãy đổi một lựa chọn hoặc tải lại trang để thử lại."
                                               data-unavailable="Ngày gạch chéo không thể chọn với bộ lọc hiện tại."></small>
                                    </div>
                                    <div class="col-6">
                                        <label for="detailQuantity" class="form-label"><span>Số phòng</span></label>
                                        <input class="form-control" id="detailQuantity" type="number" name="quantity"
                                               min="1" max="${maxRooms > 0 ? maxRooms : 1}" value="${quantity}" required
                                               ${maxRooms == 0 ? 'readonly' : ''}
                                               aria-describedby="detailRoomLimit">
                                        <small id="detailRoomLimit" class="text-muted"><span>Tối đa</span> <span id="detailMaxRooms">${maxRooms}</span></small>
                                    </div>
                                    <div class="col-6">
                                        <label for="detailGuests" class="form-label"><span>Tổng số khách</span></label>
                                        <input class="form-control" id="detailGuests" type="number" name="guests"
                                               min="${quantity}" max="${maxGuests}" value="${guestCount}" required
                                               ${maxRooms == 0 ? 'readonly' : ''}
                                               aria-describedby="detailGuestLimit">
                                        <small id="detailGuestLimit" class="text-muted"><span>Tối đa</span> <span id="detailMaxGuests">${maxGuests}</span></small>
                                    </div>
                                </div>

                                <div class="detail-quote rounded-3 p-3 mb-3" aria-live="polite" id="detailQuote"
                                     ${stayError == 'room.details.dates.error' ? 'hidden' : ''}>
                                    <div class="d-flex flex-wrap gap-2 justify-content-between fw-semibold text-dark mb-2">
                                        <span><strong id="detailNights">${nights}</strong> <span>đêm</span></span>
                                        <span><strong id="detailAvailable">${available}</strong> <span>phòng còn trống</span></span>
                                    </div>
                                    <div class="d-flex flex-wrap gap-2 justify-content-between align-items-center border-top pt-2">
                                        <span class="fw-bold text-dark"><span>Tổng tiền dự kiến</span></span>
                                        <span class="fs-4 fw-bold detail-total" id="detailTotal">
                                            <c:choose>
                                                <c:when test="${stayError == 'room.quantity.error'}">&mdash;</c:when>
                                                <c:when test="${stayError == 'room.details.stock.error'}">&mdash;</c:when>
                                                <c:otherwise><ui:money amount="${totalStayPrice}"/></c:otherwise>
                                            </c:choose>
                                        </span>
                                    </div>
                                </div>
                                <div id="detailStatus" class="mb-3 text-secondary" aria-live="polite">
                                    <c:set var="stayMessages" value="${{
                                        'room.details.dates.error': 'Chọn ngày nhận phòng từ hôm nay và ngày trả phòng sau ngày nhận, trong vòng 365 ngày tới.',
                                        'room.quantity.error': 'Mỗi phòng cần ít nhất một khách. Kiểm tra số phòng và sức chứa trước khi tiếp tục.',
                                        'room.details.stock.error': 'Không đủ phòng trống cho kỳ lưu trú này. Hãy đổi ngày hoặc số lượng phòng.',
                                        'room.availability.error': 'Số phòng còn trống hoặc giá đã thay đổi. Vui lòng xem lại thông tin đặt phòng.',
                                        'room.calendar.loading': 'Đang kiểm tra ngày còn phòng…',
                                        'room.details.load.error': 'Chưa kiểm tra được phòng trống. Hãy đổi một lựa chọn hoặc tải lại trang để thử lại.'
                                    }}"/>
                                    <c:forEach var="message" items="${['room.details.dates.error', 'room.quantity.error',
                                                                      'room.details.stock.error', 'room.availability.error', 'room.calendar.loading', 'room.details.load.error']}">
                                               <div class="${message == 'room.calendar.loading' ? '' : 'text-danger'}"
                                                    data-message="${message}" ${stayError == message ? '' : 'hidden'}><span><c:out value="${stayMessages[message]}"/></span></div>
                                    </c:forEach>
                                </div>

                                <c:choose>
                                    <c:when test="${empty sessionScope.loggedUser || sessionScope.loggedUser.role == 'customer'}">
                                        <button type="submit" id="detailReserve" class="btn btn-luxe btn-lg w-100 rounded-pill py-2"
                                                ${canBook ? '' : 'disabled'}>
                                            <i class="bi bi-calendar-check me-1" aria-hidden="true"></i> <span>Đặt ngay</span>
                                        </button>
                                    </c:when>
                                    <c:when test="${sessionScope.loggedUser.role == 'staff' && staffRoomAvailable}">
                                        <a href="<c:url value='/booking-management'/>" class="btn btn-luxe btn-lg w-100 rounded-pill py-2">
                                            <i class="bi bi-person-plus me-1" aria-hidden="true"></i> <span>Tạo đặt phòng tại quầy</span>
                                        </a>
                                    </c:when>
                                </c:choose>
                            </form>
                        </div>


                        <!-- Approved Customer Reviews Section  -->
                        <%@ include file="room-detail-reviews.jspf" %>

                    </div>
                </div>
            </main>

            <%@include file="../include/footer.jsp" %>
        </div>

        <!-- JS Scripts -->
        <script src="<%= request.getContextPath()%>/assets/js/bootstrap.bundle.min.js"></script>
        <script src="https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js" defer></script>
        <script src="<c:url value='/assets/js/search-calendar.js'/>" defer></script>
        <script src="${pageContext.request.contextPath}/assets/js/room-details.js" defer></script>
    </body>
</html>
