<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ tag import="java.time.format.DateTimeFormatter" %>
<%@ attribute name="value" required="true" type="java.time.LocalDateTime" %>
<%@ attribute name="emptyLabel" required="false" type="java.lang.String" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:choose>
    <c:when test="${not empty value}">
        <time class="report-timestamp" datetime="${value}">
            <span>Vào lúc: ${value.format(DateTimeFormatter.ofPattern('HH:mm:ss'))}</span>
            <span>Ngày: ${value.format(DateTimeFormatter.ofPattern('dd/MM/yyyy'))}</span>
        </time>
    </c:when>
    <c:otherwise><c:out value="${empty emptyLabel ? '—' : emptyLabel}"/></c:otherwise>
</c:choose>
