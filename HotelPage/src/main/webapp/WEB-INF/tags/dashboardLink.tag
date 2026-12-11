<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ attribute name="path" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="query" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<a href="<c:url value='${path}${query}'/>" ${dashboardSection == path ? 'aria-current="page"' : ''}><c:out value="${label}"/></a>
