<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="type" required="true" type="model.RoomType" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
${type.capacity} <span>người lớn</span>,
${type.maxChildren} <span>trẻ em</span>,
${type.maxInfants} <span>bé dưới 2 tuổi</span>
<c:if test="${type.maxTotalGuests < type.capacity + type.maxChildren}">
    &middot; <span>Tối đa</span> ${type.maxTotalGuests} <span>khách từ 2 tuổi trở lên</span>
</c:if>
