<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="type" required="true" type="model.RoomType" %>
<%@ attribute name="hideZero" required="false" type="java.lang.Boolean" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
Giá gồm ${type.includedAdults} khách · Tối đa ${type.maxTotalGuests} khách từ 2 tuổi (tối đa ${type.capacity} người lớn)
<c:if test="${not hideZero or type.maxChildren > 0}">
    · ${type.maxChildren} trẻ em bổ sung (2–11 tuổi)
</c:if>
<c:if test="${not hideZero or type.maxInfants > 0}">
    · ${type.maxInfants} bé dưới 2 tuổi miễn phí
</c:if>
