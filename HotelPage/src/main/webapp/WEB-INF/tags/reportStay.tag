<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ tag import="java.time.format.DateTimeFormatter" %>
<%@ attribute name="details" required="true" type="java.util.List" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:choose>
    <c:when test="${empty details}">
        <span class="report-stay-muted">Chưa có thông tin phòng</span>
    </c:when>
    <c:otherwise>
        <c:set var="roomCount" value="${fn:length(details)}"/>
        <c:set var="firstRoom" value="${details[0]}"/>
        <c:set var="sameDates" value="${true}"/>
        <c:forEach var="room" items="${details}">
            <c:if test="${room.checkInDate != firstRoom.checkInDate or room.checkOutDate != firstRoom.checkOutDate}">
                <c:set var="sameDates" value="${false}"/>
            </c:if>
        </c:forEach>
        <div class="report-stay-overview">
            <strong>${roomCount} phòng</strong>
        </div>
        <details class="report-stay-details">
            <summary>Chi tiết phòng</summary>
            <c:if test="${sameDates}">
                <div class="report-stay-dates">
                    <strong class="report-stay-label">Ngày lưu trú</strong>
                    <span class="report-stay-period">
                        <time datetime="${firstRoom.checkInDate}">${firstRoom.checkInDate.format(DateTimeFormatter.ofPattern('dd/MM/uuuu'))}</time>
                        <span aria-label="đến">→</span>
                        <time datetime="${firstRoom.checkOutDate}">${firstRoom.checkOutDate.format(DateTimeFormatter.ofPattern('dd/MM/uuuu'))}</time>
                    </span>
                </div>
            </c:if>
            <ul class="report-stay-list">
                <c:forEach var="room" items="${details}">
                    <li>
                        <div class="report-stay-type"><strong class="report-stay-label">Loại:</strong> <c:choose>
                            <c:when test="${not empty room.roomTypeName}"><c:out value="${room.roomTypeName}"/></c:when>
                            <c:otherwise>Chưa lưu hạng phòng</c:otherwise>
                        </c:choose></div>
                        <div class="report-stay-muted">
                            <c:choose>
                                <c:when test="${not empty room.roomNumber}">Phòng ${room.roomNumber}</c:when>
                                <c:otherwise>Chưa xếp phòng</c:otherwise>
                            </c:choose>
                            · ${room.guestCount} khách
                        </div>
                        <c:if test="${not sameDates}">
                            <div class="report-stay-dates">
                                <strong class="report-stay-label">Ngày lưu trú</strong>
                                <span class="report-stay-period">
                                <time datetime="${room.checkInDate}">${room.checkInDate.format(DateTimeFormatter.ofPattern('dd/MM/uuuu'))}</time>
                                <span aria-label="đến">→</span>
                                <time datetime="${room.checkOutDate}">${room.checkOutDate.format(DateTimeFormatter.ofPattern('dd/MM/uuuu'))}</time>
                            </span>
                            </div>
                        </c:if>
                    </li>
                </c:forEach>
            </ul>
        </details>
    </c:otherwise>
</c:choose>
