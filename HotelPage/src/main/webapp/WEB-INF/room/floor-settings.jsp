<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="vi" class="room-admin-page room-edit-page">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title><c:out value="${requestScope.i18n['room.admin.floor.settings']}"/></title>
        <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
        <link rel="stylesheet" href="<c:url value='/assets/css/room-edit.css'/>">
    </head>
    <body class="management-page bg-light">
        <div class="body-wrapper">
            <%@include file="/WEB-INF/include/header.jsp" %>

            <main class="room-edit">
                <c:url var="roomListUrl" value="/room"/>
                <a class="room-edit-back" href="${roomListUrl}">
                    <span aria-hidden="true">&larr;</span> <ui:text key="room.admin.title"/>
                </a>
                <header class="room-edit-heading">
                    <div class="room-edit-heading-copy">
                        <h1><ui:text key="room.admin.floor.settings"/></h1>
                        <p class="room-edit-summary">
                            <ui:text key="room.admin.capacity.registered"/> <strong>${registeredRoomCount} / ${roomLimit}</strong>
                        </p>
                    </div>
                </header>

                <c:if test="${not empty floorSettingsError}">
                    <p class="alert alert-danger" role="alert">
                        <c:if test="${not empty errorFloor}"><strong><ui:text key="room.admin.floor"/> ${errorFloor}.</strong></c:if>
                        <ui:text key="${'room.admin.floor.settings.error.'.concat(floorSettingsError)}"/>
                    </p>
                </c:if>

                <c:set var="selectedCount" value="${empty submittedFloorCount ? floorCount : submittedFloorCount}"/>
                <form id="floor-settings-form" method="post" action="<c:url value='/room?action=update-floor-settings'/>">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                    <div class="room-edit-grid">
                        <section class="room-edit-section" aria-labelledby="floor-settings-count-title">
                            <h2 id="floor-settings-count-title"><ui:text key="room.admin.floor.settings.hotel"/></h2>
                            <div class="room-edit-fields">
                                <div>
                                    <label for="floor-count" class="form-label"><ui:text key="room.admin.floor.settings.count"/></label>
                                    <select class="form-select" id="floor-count" name="floor-count" required
                                            aria-describedby="floor-count-help">
                                        <c:forEach var="n" begin="1" end="${maxFloors}">
                                            <option value="${n}" ${n eq selectedCount ? 'selected' : ''}>${n}</option>
                                        </c:forEach>
                                    </select>
                                    <p class="form-text" id="floor-count-help"><ui:text key="room.admin.floor.settings.removeHelp"/></p>
                                </div>
                                <p class="mb-0">
                                    <label for="planned-capacity"><ui:text key="room.admin.floor.settings.total"/></label>
                                    <output id="planned-capacity" class="fw-bold ms-1">${roomLimit}</output>
                                </p>
                            </div>
                        </section>
                        <section class="room-edit-section" aria-labelledby="floor-settings-limits-title">
                            <h2 id="floor-settings-limits-title"><ui:text key="room.admin.floor.settings.limits"/></h2>
                            <div class="room-edit-fields room-floor-limits">
                                <c:forEach var="n" begin="1" end="${maxFloors}">
                                    <c:set var="floor" value="${activeFloors[n]}"/>
                                    <c:set var="isSuite" value="${n eq presidentialFloor}"/>
                                    <c:set var="fieldName" value="${'floor-limit-'.concat(n)}"/>
                                    <c:set var="limit" value="${isSuite ? 1 : (not empty floor ? floor.limit : 10)}"/>
                                    <div data-floor-limit-row="${n}" ${n gt selectedCount ? 'hidden' : ''}>
                                        <label class="form-label" for="${fieldName}">
                                            <ui:text key="room.admin.floor"/> ${n}
                                            <c:if test="${isSuite}"> &ndash; Presidential Suite</c:if>
                                        </label>
                                        <input class="form-control" id="${fieldName}" name="${fieldName}" type="number"
                                               min="${not empty floor and floor.registered gt 0 ? floor.registered : 1}"
                                               max="${isSuite ? 1 : maxRoomsPerFloor}" step="1" required
                                               value="<c:out value='${not isSuite and not empty param[fieldName] ? param[fieldName] : limit}'/>"
                                               ${isSuite ? 'readonly' : ''} ${n gt selectedCount ? 'disabled' : ''}>
                                        <p class="form-text">
                                            <ui:text key="room.admin.capacity.registered"/> ${empty floor ? 0 : floor.registered}
                                        </p>
                                    </div>
                                </c:forEach>
                            </div>
                        </section>
                    </div>
                    <div class="room-edit-actions">
                        <a class="btn room-edit-cancel" href="${roomListUrl}"><ui:text key="common.cancel"/></a>
                        <button class="btn room-edit-save" type="submit"><ui:text key="room.admin.edit.save"/></button>
                    </div>
                </form>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>
        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
        <script>
            const settings = document.getElementById('floor-settings-form');
            const floorCount = document.getElementById('floor-count');
            const floorRows = settings.querySelectorAll('[data-floor-limit-row]');
            const total = document.getElementById('planned-capacity');

            function refreshFloorSettings() {
                let capacity = 0;
                for (const row of floorRows) {
                    const enabled = Number(row.dataset.floorLimitRow) <= Number(floorCount.value);
                    row.hidden = !enabled;
                    const input = row.querySelector('input');
                    input.disabled = !enabled;
                    if (enabled) {
                        capacity += Number(input.value);
                    }
                }
                total.value = capacity;
            }

            settings.addEventListener('input', refreshFloorSettings);
            refreshFloorSettings();
        </script>
    </body>
</html>
