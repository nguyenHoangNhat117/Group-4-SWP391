<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="type" required="true" type="model.RoomType" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
${type.capacity} <ui:text key="room.selection.adultUnit"/>,
${type.maxChildren} <ui:text key="room.selection.childUnit"/>,
${type.maxInfants} <ui:text key="room.details.infantLabel"/>
<c:if test="${type.maxTotalGuests < type.capacity + type.maxChildren}">
    &middot; <ui:text key="room.details.max"/> ${type.maxTotalGuests} <ui:text key="room.details.totalGuests"/>
</c:if>
