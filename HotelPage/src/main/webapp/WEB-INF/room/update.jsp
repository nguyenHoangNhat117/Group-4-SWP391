<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html lang="vi" class="room-admin-page room-edit-page">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Cập nhật phòng</title>
        <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=4'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-edit.css'/>">
        <script type="module" src="<c:url value='/assets/js/admin-room-controls.js?v=4'/>"></script>
    </head>
    <body class="management-page bg-light">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>

            <main class="room-edit">
                <c:url var="roomListUrl" value="/room"/>
                <a class="room-edit-back" href="${roomListUrl}">
                    <span aria-hidden="true">&larr;</span> <span>Quản lý phòng</span>
                </a>

                <header class="room-edit-heading">
                    <div class="room-edit-heading-copy">
                        <h1><span>Cập nhật phòng</span></h1>
                        <p class="room-edit-summary">
                            <strong>#${room.roomNumber}</strong>
                            <span><c:out value="${room.roomType.name}"/></span>
                            <span>
                                <c:choose>
                                    <c:when test="${empty room.floorNumber}"><span>Chưa gán tầng</span></c:when>
                                    <c:otherwise><span>Tầng</span> ${room.floorNumber}</c:otherwise>
                                </c:choose>
                            </span>
                        </p>
                    </div>
                    <c:if test="${not empty room.roomType.picture}">
                        <c:url var="roomPicture" value="/assets/img/${room.roomType.picture}"/>
                        <img class="room-edit-picture" src="<c:out value='${roomPicture}'/>" alt="" width="244" height="112">
                    </c:if>
                </header>

                <c:choose>
                    <c:when test="${not empty updateError}">
                        <c:set var="alertText" value="${updateError}"/>
                    </c:when>
                    <c:when test="${param.error == 'legacy-booking'}">
                        <c:set var="alertText" value="${'Không thể chuyển loại vì một đơn đặt phòng cũ dùng phòng này để xác định loại phòng.'}"/>
                    </c:when>
                    <c:when test="${param.error == 'active-booking'}">
                        <c:set var="alertText" value="${'Không thể thay đổi phòng vì sẽ ảnh hưởng đến đơn đặt phòng đang hiệu lực.'}"/>
                    </c:when>
                    <c:when test="${param.error == 'missing-params'}">
                        <c:set var="alertText" value="${'Biểu mẫu thiếu dữ liệu. Vui lòng thử lại.'}"/>
                    </c:when>
                    <c:when test="${param.error == 'room-not-exist'}">
                        <c:set var="alertText" value="${'Phòng đã chọn không tồn tại. Vui lòng thử lại.'}"/>
                    </c:when>
                    <c:when test="${param.error == 'number-format'}">
                        <c:set var="alertText" value="${'Số phòng không hợp lệ. Vui lòng thử lại.'}"/>
                    </c:when>
                    <c:when test="${param.error == 'invalid-status'}">
                        <c:set var="alertText" value="${'Trạng thái phòng không hợp lệ. Vui lòng thử lại.'}"/>
                    </c:when>
                    <c:when test="${param.error == 'invalid-room-type'}">
                        <c:set var="alertText" value="${'Loại phòng không hợp lệ. Vui lòng thử lại.'}"/>
                    </c:when>
                    <c:when test="${param.error == 'update-failed'}">
                        <c:set var="alertText" value="${'Không thể cập nhật phòng. Vui lòng thử lại.'}"/>
                    </c:when>
                </c:choose>
                <c:if test="${not empty alertText}">
                    <div class="alert alert-danger" role="alert">
                        <span><c:out value="${alertText}"/></span>
                        <c:if test="${empty updateError and param.error == 'active-booking' and not empty param.stayFrom and not empty param.stayTo}">
                            <span class="d-block">
                                <span>Kỳ lưu trú bị ảnh hưởng</span>
                                <c:out value="${param.stayFrom}"/> &rarr; <c:out value="${param.stayTo}"/>
                            </span>
                        </c:if>
                    </div>
                </c:if>

                <c:set var="editStatus" value="${empty updateError ? room.status : param.status}"/>
                <c:set var="editType" value="${empty updateError ? room.roomType.id : submittedRoomTypeId}"/>
                <c:set var="selectedFloor" value="${empty updateError ? room.floorNumber : submittedFloor}"/>
                <c:set var="editingRoom" value="${true}"/>
                <c:set var="selectedRoomNumber" value="${empty updateError ? room.roomNumber : submittedRoomNumber}"/>

                <form action="<c:url value='/room?action=update'/>" method="post">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                    <input type="hidden" name="room-number" value="${room.roomNumber}">

                    <div class="room-edit-grid">
                        <section class="room-edit-section room-edit-details" aria-labelledby="room-edit-details-title">
                            <h2 id="room-edit-details-title"><span>Thông tin phòng</span></h2>

                            <div class="room-edit-fields">
                                <div>
                                    <label for="room-type" class="form-label"><span>Loại phòng</span></label>
                                    <select id="room-type" name="room-type-id" class="form-select booking-select"
                                            data-room-admin-select required>
                                        <c:forEach var="roomType" items="${roomTypes}">
                                            <option value="${roomType.id}" ${editType == roomType.id ? 'selected' : ''}>
                                                <c:out value="${roomType.name}"/>
                                            </option>
                                        </c:forEach>
                                    </select>
                                </div>

                                <%@include file="floor-select.jspf" %>
                                <%@include file="room-number-select.jspf" %>

                                <div>
                                    <label for="status" class="form-label"><span>Trạng thái</span></label>
                                    <select id="status" name="status" class="form-select booking-select"
                                            data-room-admin-select required>
                                        <option value="available" ${editStatus == 'available' ? 'selected' : ''}>
                                            <span>Đang hoạt động</span>
                                        </option>
                                        <option value="maintenance" ${editStatus == 'maintenance' ? 'selected' : ''}>
                                            <span>Đang bảo trì</span>
                                        </option>
                                        <option value="out_of_service" ${editStatus == 'out_of_service' ? 'selected' : ''}>
                                            <span>Ngừng phục vụ</span>
                                        </option>
                                    </select>
                                </div>
                            </div>
                        </section>

                    </div>

                    <div class="room-edit-actions">
                        <a class="btn room-edit-cancel" href="${roomListUrl}"><span>Hủy</span></a>
                        <button type="submit" class="btn room-edit-save"><span>Lưu thay đổi</span></button>
                    </div>
                </form>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>

        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
    </body>
</html>
