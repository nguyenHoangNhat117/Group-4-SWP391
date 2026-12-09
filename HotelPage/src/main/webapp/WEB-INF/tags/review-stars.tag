<%@ tag pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ attribute name="field" required="true" %>
<%@ attribute name="selected" type="java.lang.Integer" required="false" %>
<%@ attribute name="mandatory" type="java.lang.Boolean" required="false" %>
<div class="review-star-picker">
    <c:forEach var="score" begin="1" end="5">
        <label class="review-star-option" title="${score} sao">
            <input type="radio" class="visually-hidden" name="${field}" value="${score}"
                   ${selected == score ? 'checked' : ''} ${mandatory ? 'required' : ''}>
            <span class="review-star-icon" aria-hidden="true"></span>
            <span class="visually-hidden">${score} sao</span>
        </label>
    </c:forEach>
</div>
