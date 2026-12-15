<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="type" required="true" type="model.RoomType" %>
<%@ attribute name="hideZero" required="false" type="java.lang.Boolean" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
${type.capacity} <span>người lớn</span><c:if test="${not hideZero or type.maxChildren > 0}">,
${type.maxChildren} <span>trẻ em</span></c:if><c:if test="${not hideZero or type.maxInfants > 0}">,
${type.maxInfants} <span>bé dưới 2 tuổi</span></c:if>
<c:if test="${type.maxTotalGuests < type.capacity + type.maxChildren}">
    &middot; <span>Tối đa</span> ${type.maxTotalGuests} <span>khách từ 2 tuổi trở lên</span>
</c:if>
