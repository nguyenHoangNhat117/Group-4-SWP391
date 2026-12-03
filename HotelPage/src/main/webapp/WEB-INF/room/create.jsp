<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html lang="vi" class="room-admin-page room-edit-page">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>${requestScope.i18n['screen.3f855ba1babcbd8a']}</title>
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
                    <span aria-hidden="true">&larr;</span> <ui:text key="room.admin.title"/>
                </a>

                <header class="room-edit-heading">
                    <div class="room-edit-heading-copy">
                        <h1><ui:text key="screen.4494068281a6d314"/></h1>
                        <p class="room-edit-summary">
                            <span><ui:text key="room.admin.capacity.registered"/> <strong>${registeredRoomCount} / ${roomLimit}</strong></span>
                            <span><ui:text key="room.admin.capacity.remaining"/> <strong>${remainingRoomSlots}</strong></span>
                        </p>
                    </div>
                    <img class="room-edit-picture" src="<c:url value='/assets/img/roomType/premium-ocean-view.jpeg'/>"
                         alt="" width="244" height="112">
                </header>

                <c:if test="${not empty createError}">
                    <p class="alert alert-danger" role="alert"><ui:text key="${'room.admin.edit.error.'.concat(createError)}"/></p>
                </c:if>
                <c:if test="${remainingRoomSlots eq 0}">
                    <p class="alert alert-warning" role="status"><ui:text key="room.admin.capacity.full"/></p>
                </c:if>

                <form id="create-rooms-form" data-at-capacity="${remainingRoomSlots eq 0}"
                      action="<c:url value='/room?action=create'/>" method="post">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">

                    <div class="room-create-grid">
                        <section class="room-edit-section" aria-labelledby="room-create-details-title">
                            <h2 id="room-create-details-title"><ui:text key="room.admin.edit.details"/></h2>

                            <div class="room-edit-fields room-create-fields">
                                <div>
                                    <label for="room-type" class="form-label"><ui:text key="screen.82dea9a01c0033ec"/></label>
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
                                    <label for="status" class="form-label"><ui:text key="screen.920e413c7d411b61"/></label>
                                    <select id="status" name="status" class="form-select booking-select"
                                            data-room-admin-select required>
                                        <option value="available" ${param.status == 'available' ? 'selected' : ''}>
                                            <ui:text key="room.admin.operationalAvailable"/>
                                        </option>
                                        <option value="maintenance" ${param.status == 'maintenance' ? 'selected' : ''}>
                                            <ui:text key="screen.17ccfa5b681e3e7b"/>
                                        </option>
                                        <option value="out_of_service" ${param.status == 'out_of_service' ? 'selected' : ''}>
                                            <ui:text key="screen.3cd4b662003a9db7"/>
                                        </option>
                                    </select>
                                </div>
                            </div>
                        </section>

                        <aside class="room-edit-section" aria-labelledby="room-create-capacity-title">
                            <h2 id="room-create-capacity-title"><ui:text key="room.admin.floor.overview"/></h2>
                            <ul class="room-create-capacity">
                                <c:forEach var="floor" items="${floors}">
                                    <li class="${floor.registered ge floor.limit ? 'is-full' : ''}">
                                        <div class="room-create-floor">
                                            <strong><ui:text key="room.admin.floor"/> ${floor.number}</strong>
                                            <c:if test="${not empty floor.requiredRoomTypeId}"><small>Presidential Suite</small></c:if>
                                        </div>
                                        <span class="room-create-floor-count"><strong>${floor.registered}</strong> / ${floor.limit}</span>
                                        <meter min="0" max="${floor.limit}" value="${floor.registered}" aria-hidden="true"></meter>
                                    </li>
                                </c:forEach>
                            </ul>
                        </aside>
                    </div>

                    <div class="room-edit-actions">
                        <a class="btn room-edit-cancel" href="${roomListUrl}"><ui:text key="common.cancel"/></a>
                        <button id="create-rooms-submit" type="submit" class="btn room-edit-save"
                                ${remainingRoomSlots eq 0 ? 'disabled' : ''}>
                            <span id="create-rooms-submit-label"><ui:text key="screen.4759498ac2a719c6"/></span>
                            <span id="create-rooms-pending-label" hidden><ui:text key="room.admin.creating"/></span>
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
