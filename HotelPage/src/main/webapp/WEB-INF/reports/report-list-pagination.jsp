<%-- 
    Document   : report-list-pagination
    Created on : Oct 26, 2026, 9:56:02 PM
    Author     : Nguyen Hoang Nhat
--%>
<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<%-- The calling view supplies pagination URLs with its active filters. --%>

<c:if test="${empty reportError and totalPages > 1}">

    <nav class="report-pagination d-flex justify-content-center flex-wrap w-100 p-0"
         aria-label="<c:out value="${empty paginationLabel ? 'Trang báo cáo' : paginationLabel}" />">

        <c:choose>
            <c:when test="${currentPage > 1}">

                <a href="<c:out value='${firstPageUrl}' />">
                    <span>Đầu</span>
                </a>

                <a href="<c:out value='${previousPageUrl}' />">
                    <span>Trước</span>
                </a>

            </c:when>

            <c:otherwise>

                <span class="disabled" aria-disabled="true">
                    <span>Đầu</span>
                </span>

                <span class="disabled" aria-disabled="true">
                    <span>Trước</span>
                </span>

            </c:otherwise>
        </c:choose>

        <span aria-current="page">
            ${currentPage} / ${totalPages}
        </span>

        <c:choose>
            <c:when test="${currentPage < totalPages}">

                <a href="<c:out value='${nextPageUrl}' />">
                    <span>Tiếp</span>
                </a>

                <a href="<c:out value='${lastPageUrl}' />">
                    <span>Cuối</span>
                </a>

            </c:when>

            <c:otherwise>

                <span class="disabled" aria-disabled="true">
                    <span>Tiếp</span>
                </span>

                <span class="disabled" aria-disabled="true">
                    <span>Cuối</span>
                </span>

            </c:otherwise>
        </c:choose>

    </nav>

</c:if>