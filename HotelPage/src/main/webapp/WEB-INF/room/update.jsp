<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@page contentType="text/html" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html lang="vi" class="room-admin-page room-edit-page">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>${requestScope.i18n['screen.28dd027503c97963']}</title>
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
                    <span aria-hidden="true">&larr;</span> <ui:text key="room.admin.title"/>
                </a>

                <header class="room-edit-heading">
                    <div class="room-edit-heading-copy">
                        <h1><ui:text key="screen.9181744d5adbd775"/></h1>
                        <p class="room-edit-summary">
                            <strong>#${room.roomNumber}</strong>
                            <span><c:out value="${room.roomType.name}"/></span>
                            <span>
                                <c:choose>
                                    <c:when test="${empty room.floorNumber}"><ui:text key="room.admin.floor.unassigned"/></c:when>
                                    <c:otherwise><ui:text key="room.admin.floor"/> ${room.floorNumber}</c:otherwise>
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
                        <c:set var="alertKey" value="${'room.admin.edit.error.'.concat(updateError)}"/>
                    </c:when>
                    <c:when test="${param.error == 'legacy-booking'}">
                        <c:set var="alertKey" value="room.admin.legacyBooking"/>
                    </c:when>
                    <c:when test="${param.error == 'active-booking'}">
                        <c:set var="alertKey" value="room.update.activeBooking"/>
                    </c:when>
                    <c:when test="${param.error == 'missing-params'}">
                        <c:set var="alertKey" value="screen.9eca9b88d5fc8dff"/>
                    </c:when>
                    <c:when test="${param.error == 'room-not-exist'}">
                        <c:set var="alertKey" value="screen.3fdba5bec2f36527"/>
                    </c:when>
                    <c:when test="${param.error == 'number-format'}">
                        <c:set var="alertKey" value="screen.c3aca855791617f8"/>
                    </c:when>
                    <c:when test="${param.error == 'invalid-status'}">
                        <c:set var="alertKey" value="screen.3e84be96fde86c7f"/>
                    </c:when>
                    <c:when test="${param.error == 'invalid-room-type'}">
                        <c:set var="alertKey" value="screen.cb5b07a14e46aec9"/>
                    </c:when>
                    <c:when test="${param.error == 'update-failed'}">
                        <c:set var="alertKey" value="screen.7a6796bf186f2fdc"/>
                    </c:when>
                </c:choose>
                <c:if test="${not empty alertKey}">
                    <div class="alert alert-danger" role="alert">
                        <ui:text key="${alertKey}"/>
                        <c:if test="${alertKey == 'room.update.activeBooking' and not empty param.stayFrom and not empty param.stayTo}">
                            <span class="d-block">
                                <ui:text key="room.inventory.affectedStay"/>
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
                            <h2 id="room-edit-details-title"><ui:text key="room.admin.edit.details"/></h2>

                            <div class="room-edit-fields">
                                <div>
                                    <label for="room-type" class="form-label"><ui:text key="screen.82dea9a01c0033ec"/></label>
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
                                    <label for="status" class="form-label"><ui:text key="screen.920e413c7d411b61"/></label>
                                    <select id="status" name="status" class="form-select booking-select"
                                            data-room-admin-select required>
                                        <option value="available" ${editStatus == 'available' ? 'selected' : ''}>
                                            <ui:text key="room.admin.operationalAvailable"/>
                                        </option>
                                        <option value="maintenance" ${editStatus == 'maintenance' ? 'selected' : ''}>
                                            <ui:text key="screen.17ccfa5b681e3e7b"/>
                                        </option>
                                        <option value="out_of_service" ${editStatus == 'out_of_service' ? 'selected' : ''}>
                                            <ui:text key="screen.3cd4b662003a9db7"/>
                                        </option>
                                    </select>
                                </div>
                            </div>
                        </section>

                        <section class="room-edit-section" aria-labelledby="room-edit-amenities-title">
                            <h2 id="room-edit-amenities-title"><ui:text key="room.admin.amenities"/></h2>
                            <c:choose>
                                <c:when test="${empty roomAmenities}">
                                    <p class="room-edit-note"><ui:text key="room.admin.edit.noAmenities"/></p>
                                </c:when>
                                <c:otherwise>
                                    <p class="room-edit-note" id="room-amenities-help">
                                        <ui:text key="room.admin.amenities.help"/>
                                    </p>
                                    <fieldset class="room-edit-amenities" aria-labelledby="room-edit-amenities-title"
                                              aria-describedby="room-amenities-help">
                                        <c:forEach var="amenity" items="${roomAmenities}">
                                            <label class="room-edit-amenity">
                                                <input class="form-check-input" type="checkbox" name="amenity-id"
                                                       id="room-amenity-${amenity.amenityID}" value="${amenity.amenityID}"
                                                       ${selectedRoomAmenities.contains(amenity.amenityID) ? 'checked' : ''}>
                                                <span><c:out value="${amenity.name}"/></span>
                                            </label>
                                        </c:forEach>
                                    </fieldset>
                                </c:otherwise>
                            </c:choose>
                        </section>
                    </div>

                    <div class="room-edit-actions">
                        <a class="btn room-edit-cancel" href="${roomListUrl}"><ui:text key="common.cancel"/></a>
                        <button type="submit" class="btn room-edit-save"><ui:text key="room.admin.edit.save"/></button>
                    </div>
                </form>
            </main>

            <%@include file="/WEB-INF/include/footer.jsp" %>
        </div>

        <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
    </body>
</html>
