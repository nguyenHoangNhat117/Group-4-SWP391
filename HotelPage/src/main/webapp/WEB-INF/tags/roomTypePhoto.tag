<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ attribute name="picture" required="false" type="java.lang.String" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:url var="roomPhoto" value="/assets/img/${empty picture ? 'roomType/standard-room.jpeg' : picture}"/>
<img class="eq-room-type-photo" src="<c:out value='${roomPhoto}'/>" alt="" loading="lazy" decoding="async">
