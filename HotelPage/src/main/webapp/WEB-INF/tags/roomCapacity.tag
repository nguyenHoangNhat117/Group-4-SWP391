<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="type" required="true" type="model.RoomType" %>
<%@ attribute name="hideZero" required="false" type="java.lang.Boolean" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<ul class="room-preview-guests">
    <li>${type.capacity} người lớn</li>
    <c:if test="${not hideZero or type.maxChildren > 0}">
        <li><span>${type.maxChildren} trẻ em (2–11 tuổi)</span> <span>Phụ thu 10% mỗi trẻ</span></li>
    </c:if>
    <c:if test="${not hideZero or type.maxInfants > 0}">
        <li><span>${type.maxInfants} bé dưới 2 tuổi</span> <span>Miễn phí</span></li>
    </c:if>
</ul>
