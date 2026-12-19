<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ attribute name="path" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="query" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="paymentHistory" value="${path eq '/history' and query eq '?view=payments'}"/>
<c:set var="active" value="${dashboardSection eq path and (path ne '/history' or paymentHistory eq (param.view eq 'payments'))}"/>
<a href="<c:url value='${path}${query}'/>" ${active ? 'aria-current="page"' : ''}>
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <c:choose>
                <c:when test="${path == '/'}"><path d="m3 10 9-7 9 7v11h-7v-7h-4v7H3z"/></c:when>
                <c:when test="${path == '/profile'}"><circle cx="12" cy="7" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/></c:when>
                <c:when test="${paymentHistory}"><rect x="2" y="4" width="20" height="16" rx="3"/><path d="M2 9h20M6 15h4"/></c:when>
                <c:when test="${path == '/change-password'}"><circle cx="8" cy="15" r="5"/><path d="m12 11 8-8m-3 3 3 3m-6 0 3 3"/></c:when>
                <c:when test="${path == '/booking'}"><path d="M3 5h18v16H3z M7 3v5m10-5v5M3 11h18M12 13v6m-3-3h6"/></c:when>
                <c:when test="${path == '/dashboard'}"><path d="M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z"/></c:when>
                <c:when test="${path == '/users' or path == '/customers'}"><path d="M15 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0 M3 21v-2a6 5 0 0 1 6-5h4a6 5 0 0 1 6 5v2 M18 5q5 3 0 6"/></c:when>
                <c:when test="${path == '/room'}"><path d="M2 20V6m20 14v-7H2m0 4h20M5 13V9h5v4m2 0V7h7q3 0 3 3v3"/></c:when>
                <c:when test="${path == '/equipment'}"><path d="M3 4h18v13H3z M12 17v4m-5 0h10"/></c:when>
                <c:when test="${path == '/room-operations'}"><rect x="4" y="4" width="16" height="17" rx="2"/><path d="M8 2v5m8-5v5M4 9h16m-12 6 3 3 5-6"/></c:when>
                <c:when test="${path == '/room-supplies'}"><path d="M3 8h18v13H3z M2 4h20v4H2z M9 12h6"/></c:when>
                <c:when test="${path == '/stay-charges'}"><path d="M5 3h14v19l-4-2-3 2-3-2-4 2z M9 8h6M9 12h6m-6 4h3"/></c:when>
                <c:when test="${path == '/departure-follow-up'}"><path d="M8 5H4v16h16V5h-4M8 3h8v4H8z M8 14l3 3 5-6"/></c:when>
                <c:when test="${path == '/reports'}"><path d="M3 3v18h18M8 16v-5m5 5V5m5 11V8"/></c:when>
                <c:when test="${path == '/discounts' or path == '/promotions'}"><path d="M3 3h10l9 9-10 10-9-9z M9 8a1 1 0 1 1-2 0 1 1 0 1 1 2 0"/></c:when>
                <c:when test="${path == '/hotel-wallet' or path == '/wallet'}"><path d="M3 7l16-4v4M3 7h18v14H3z M21 12h-6v4h6"/></c:when>
                <c:when test="${path == '/wallet-management'}"><path d="M3 7h17l-4-4m5 14H4l4 4"/></c:when>
                <c:when test="${path == '/booking-management' or path == '/history'}"><path d="M3 5h18v16H3z M7 3v5m10-5v5M3 11h18M7 16h3m4 0h3"/></c:when>
                <c:when test="${path == '/staff/reviews'}"><path d="m12 2 3 6.5 7 1-5 5 1.2 7L12 18l-6.2 3.5 1.2-7-5-5 7-1z"/></c:when>
                <c:when test="${path == '/staff/notifications' or path == '/notifications'}"><path d="M5 10a7 7 0 0 1 14 0v4l2 3H3l2-3z M10 20q2 3 4 0"/></c:when>
            </c:choose>
        </svg>
    <c:out value="${label}"/>
    <c:if test="${path eq '/notifications' and requestScope.notificationUnreadCount gt 0}">
        <span class="customer-unread" aria-label="${notificationUnreadCount} chưa đọc"><c:out value="${notificationUnreadCount}"/></span>
    </c:if>
</a>
