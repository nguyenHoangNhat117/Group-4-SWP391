<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<td data-label="Trạng thái">
    <c:choose>
        <c:when test="${discount.active}">
            <span class="badge bg-success"><span>Đang hoạt động</span></span>
        </c:when>
        <c:otherwise>
            <span class="badge bg-secondary"><span>Ngừng hoạt động</span></span>
        </c:otherwise>
    </c:choose>
</td>
<td data-label="Thao tác">
    <div class="row-actions">
        <a data-voucher-open aria-haspopup="dialog" href="${pageContext.request.contextPath}/discounts?view=detail&amp;id=${discount.id}"
           class="row-action inspect" aria-label="Xem chi tiết khuyến mãi" title="Xem chi tiết khuyến mãi"><ui:actionIcon name="eye"/></a>
        <c:if test="${sessionScope.loggedUser.role eq 'admin'}">
            <a data-voucher-open aria-haspopup="dialog" href="${pageContext.request.contextPath}/discounts?view=update&amp;id=${discount.id}"
               class="row-action" aria-label="Chỉnh sửa khuyến mãi" title="Chỉnh sửa khuyến mãi"><ui:actionIcon name="edit"/></a>
            <form data-discount-toggle class="m-0" method="post" action="${pageContext.request.contextPath}/discounts">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <input type="hidden" name="action" value="set-active">
                <input type="hidden" name="id" value="${discount.id}">
                <input type="hidden" name="target-active" value="${not discount.active}">
                <button type="submit" class="row-action" aria-label="${discount.active ? 'Tắt khuyến mãi' : 'Bật khuyến mãi'}" title="${discount.active ? 'Tắt khuyến mãi' : 'Bật khuyến mãi'}"><ui:actionIcon name="power"/></button>
            </form>
            <a data-voucher-open aria-haspopup="dialog" href="${pageContext.request.contextPath}/discounts?view=delete&amp;id=${discount.id}"
               class="row-action danger" aria-label="Ngừng áp dụng và gỡ khuyến mãi" title="Ngừng áp dụng và gỡ khuyến mãi"><ui:actionIcon name="trash"/></a>
        </c:if>
    </div>
</td>
