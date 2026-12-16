<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="type" required="true" type="model.RoomType" %>
<%@ attribute name="hideZero" required="false" type="java.lang.Boolean" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
Tối đa ${type.maxGuestsIncludingInfants} khách · ${type.capacity} người lớn
<c:if test="${not hideZero or type.maxChildren > 0}">
    · ${type.maxChildren} trẻ em (2–11 tuổi, phụ thu 10% mỗi trẻ)
</c:if>
<c:if test="${not hideZero or type.maxInfants > 0}">
    · ${type.maxInfants} bé dưới 2 tuổi miễn phí
</c:if>
