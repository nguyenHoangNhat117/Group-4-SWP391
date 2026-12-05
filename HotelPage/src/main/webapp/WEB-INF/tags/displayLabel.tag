<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ attribute name="value" required="true" type="java.lang.Object" %>
<%@ tag import="util.DisplayLabels" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% jspContext.setAttribute("displayLabel", DisplayLabels.text(value)); %>
<c:out value="${displayLabel}"/>
