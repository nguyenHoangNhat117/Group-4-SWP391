<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ attribute name="rentals" required="true" type="java.util.List" %>
<%@ attribute name="roomKey" required="true" type="java.lang.String" %>
<%@ attribute name="begin" required="true" type="java.lang.Integer" %>
<%@ attribute name="end" required="true" type="java.lang.Integer" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ul class="confirmation-equipment-list" role="list">
    <c:forEach var="rental" items="${rentals}" begin="${begin}" end="${end}">
        <li>
            <span class="confirmation-equipment-name"><c:out value="${rental.name}"/></span>
            <span class="confirmation-equipment-quantity"><span aria-hidden="true">&times;</span>${rental.quantity}<span class="visually-hidden"> <ui:text key="equipment.booking.quantityUnit"/></span></span>
            <strong><ui:money amount="${rental.total}"/></strong>
            <button type="submit" class="confirmation-remove-equipment" name="remove-equipment" value="${roomKey}-${rental.equipmentId}" formnovalidate
                    aria-label="<c:out value='${requestScope.i18n["equipment.booking.remove"]} ${rental.name}'/>">
                <ui:text key="equipment.booking.remove"/>
            </button>
        </li>
    </c:forEach>
</ul>
