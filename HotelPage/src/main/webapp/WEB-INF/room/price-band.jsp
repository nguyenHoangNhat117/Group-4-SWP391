<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<label for="price-band" class="${param.searchStyle == 'booking' ? '' : 'form-label small fw-bold text-uppercase text-muted mb-1'}">
    <span>Giá mỗi đêm</span>
</label>
<div class="price-band-field">
<i class="bi bi-tag" aria-hidden="true"></i>
<select id="price-band" name="price-band" class="form-select${param.searchStyle == 'booking' ? '' : ' bg-light border-0'}">
    <c:set var="priceLabels" value="${{
        'ALL': 'Tất cả mức giá',
        'UNDER_1M': 'Dưới 1 triệu ₫',
        'FROM_1M': 'Từ 1 đến dưới 5 triệu ₫',
        'FROM_5M': 'Từ 5 đến 15 triệu ₫',
        'ABOVE_15M': 'Trên 15 triệu ₫'
    }}"/>
    <c:forEach var="band" items="ALL,UNDER_1M,FROM_1M,FROM_5M,ABOVE_15M">
        <option value="${band}" ${sessionScope.searchPriceBand == band ? 'selected' : ''}
               ><c:out value="${priceLabels[band]}"/></option>
    </c:forEach>
</select>
</div>
