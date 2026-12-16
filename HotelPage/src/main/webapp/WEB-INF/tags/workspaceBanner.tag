<%@ tag pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>
<%@ attribute name="section" required="true" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="headingId" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="workspace-banner">
    <div>
        <c:if test="${not empty section}">
            <span class="workspace-section">Luxe Escape <span aria-hidden="true">/</span> <c:out value="${section}"/></span>
        </c:if>
        <h1 id="${empty headingId ? 'workspace-title' : headingId}"><c:out value="${title}"/></h1>
    </div>
    <jsp:doBody/>
</div>
