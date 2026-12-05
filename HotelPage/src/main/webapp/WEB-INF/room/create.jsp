<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html lang="vi" class="room-admin-page room-edit-page">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Tạo phòng</title>
        <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/online-booking-select.css?v=4'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-edit.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-create.css'/>">
        <script type="module" src="<c:url value='/assets/js/admin-room-controls.js?v=4'/>"></script>
    </head>
    <body class="management-page bg-light">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>

            <main class="room-edit room-create">
                <c:url var="roomListUrl" value="/room"/>
                <a class="room-edit-back" href="${roomListUrl}">
                    <span aria-hidden="true">&larr;</span> <span>Quản lý phòng</span>
                </a>

                <header class="room-edit-heading">
                    <div class="room-edit-heading-copy">
                        <h1><span>Tạo phòng</span></h1>
                        <p class="room-edit-summary">
                            <span><span>Phòng đã khai báo</span> <strong>${registeredRoomCount} / ${roomLimit}</strong></span>
                            <span><span>Còn có thể thêm</span> <strong>${remainingRoomSlots}</strong></span>
                        </p>
                    </div>
                    <img class="room-edit-picture" src="<c:url value='/assets/img/roomType/premium-ocean-view.jpeg'/>"
                         alt="" width="244" height="112">
                </header>

                <c:if test="${not empty createError}">
                    <p class="alert alert-danger" role="alert"><span><c:out value="${createError}"/></span></p>
                </c:if>
                <c:if test="${remainingRoomSlots eq 0}">
                    <p class="alert alert-warning" role="status"><span>Khách sạn đã khai báo đủ số phòng theo giới hạn cài đặt.</span></p>
                </c:if>

                <form id="create-rooms-form" data-at-capacity="${remainingRoomSlots eq 0}"
                      action="<c:url value='/room?action=create'/>" method="post">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">

                    <div class="room-create-grid">
                        <section class="room-edit-section" aria-labelledby="room-create-details-title">
                            <h2 id="room-create-details-title"><span>Thông tin phòng</span></h2>

                            <div class="room-edit-fields room-create-fields">
                                <div>
                                    <label for="room-type" class="form-label"><span>Loại phòng</span></label>
                                    <select id="room-type" name="room-type-id" class="form-select booking-select"
                                            data-room-admin-select required>
                                        <c:forEach var="category" items="${roomTypes}">
                                            <option value="${category.id}" ${category.id == selectedRoomTypeId ? 'selected' : ''}>
                                                <c:out value="${category.name}"/>
                                            </option>
                                        </c:forEach>
                                    </select>
                                </div>

                                <c:set var="selectedFloor" value="${submittedFloor}"/>
                                <%@include file="floor-select.jspf" %>
                                <%@include file="room-number-select.jspf" %>

                                <div>
                                    <label for="status" class="form-label"><span>Trạng thái</span></label>
                                    <select id="status" name="status" class="form-select booking-select"
                                            data-room-admin-select required>
                                        <option value="available" ${param.status == 'available' ? 'selected' : ''}>
                                            <span>Đang hoạt động</span>
                                        </option>
                                        <option value="maintenance" ${param.status == 'maintenance' ? 'selected' : ''}>
                                            <span>Đang bảo trì</span>
                                        </option>
                                        <option value="out_of_service" ${param.status == 'out_of_service' ? 'selected' : ''}>
                                            <span>Ngừng phục vụ</span>
                                        </option>
                                    </select>
                                </div>
                            </div>
                        </section>

                        <aside class="room-edit-section" aria-labelledby="room-create-capacity-title">
                            <h2 id="room-create-capacity-title"><span>Sức chứa theo tầng</span></h2>
                            <ul class="room-create-capacity">
                                <c:forEach var="floor" items="${floors}">
                                    <li class="${floor.registered ge floor.limit ? 'is-full' : ''}">
                                        <div class="room-create-floor">
                                            <strong><span>Tầng</span> ${floor.number}</strong>
                                        </div>
                                        <span class="room-create-floor-count"><strong>${floor.registered}</strong> / ${floor.limit}</span>
                                        <meter min="0" max="${floor.limit}" value="${floor.registered}" aria-hidden="true"></meter>
                                    </li>
                                </c:forEach>
                            </ul>
                        </aside>
                    </div>

                    <div class="room-edit-actions">
                        <a class="btn room-edit-cancel" href="${roomListUrl}"><span>Hủy</span></a>
                        <button id="create-rooms-submit" type="submit" class="btn room-edit-save"
                                ${remainingRoomSlots eq 0 ? 'disabled' : ''}>
                            <span id="create-rooms-submit-label"><span>Tạo mới</span></span>
                            <span id="create-rooms-pending-label" hidden><span>Đang thêm phòng…</span></span>
                        </button>
                    </div>
                </form>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>

        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
        <script>
            const createRoomsForm = document.getElementById('create-rooms-form');
            const createRoomsButton = document.getElementById('create-rooms-submit');
            const createRoomsLabel = document.getElementById('create-rooms-submit-label');
            const createRoomsPendingLabel = document.getElementById('create-rooms-pending-label');

            createRoomsForm.addEventListener('submit', (event) => {
                if (createRoomsButton.disabled) {
                    event.preventDefault();
                    return;
                }
                createRoomsButton.disabled = true;
                createRoomsLabel.hidden = true;
                createRoomsPendingLabel.hidden = false;
            });

            window.addEventListener('pageshow', () => {
                createRoomsButton.disabled = createRoomsForm.dataset.atCapacity === 'true';
                createRoomsLabel.hidden = false;
                createRoomsPendingLabel.hidden = true;
            });
        </script>
    </body>
</html>
