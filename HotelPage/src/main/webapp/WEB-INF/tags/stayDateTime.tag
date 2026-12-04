<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ tag import="java.time.format.DateTimeFormatter,util.HotelStayHours" %>
<%@ attribute name="date" required="true" type="java.time.LocalDate" %>
<%@ attribute name="arrival" required="true" type="java.lang.Boolean" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="stayHour" value="${arrival ? HotelStayHours.checkInLabel() : HotelStayHours.checkOutLabel()}"/>
<time datetime="${date}T${stayHour}">${date.format(DateTimeFormatter.ofPattern('dd/MM/uuuu'))} <span class="text-nowrap">&middot; ${stayHour}</span></time>
