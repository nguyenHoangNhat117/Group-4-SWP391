<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ attribute name="slot" type="java.lang.Integer" required="true" %>
<%@ attribute name="uploadId" type="java.lang.Integer" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose>
    <c:when test="${uploadId gt 0}">
        <c:url var="photoUrl" value="/equipment-photo"><c:param name="id" value="${uploadId}"/></c:url>
        <img class="equipment-photo equipment-photo-uploaded" src="${photoUrl}" alt="" loading="lazy">
    </c:when>
    <c:when test="${slot ge 0}">
        <c:set var="tile" value="${slot mod 24}"/>
        <span class="equipment-photo ${slot ge 24 ? 'equipment-photo-more' : ''}" aria-hidden="true"
              style="--photo-x:${(tile mod 6) * 20}%;--photo-y:${(tile - (tile mod 6)) * 100 div 18}%"></span>
    </c:when>
    <c:otherwise><span class="equipment-photo equipment-photo-placeholder" aria-hidden="true"></span></c:otherwise>
</c:choose>
