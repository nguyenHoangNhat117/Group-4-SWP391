<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="ui" tagdir="/WEB-INF/tags"%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!doctype html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${empty existingReview ? 'Viết đánh giá' : 'Đánh giá của bạn'}</title>
    <link href="${ctx}/assets/css/bootstrap.min.css" rel="stylesheet">
    <link href="${ctx}/assets/css/general.css" rel="stylesheet">
    <link href="${ctx}/assets/css/luxe-modern.css" rel="stylesheet">
    <link href="${ctx}/assets/css/luxe-ui.css" rel="stylesheet">
    <link href="${ctx}/assets/css/reviews.css" rel="stylesheet">
    <script src="${ctx}/assets/js/review-form.js" defer></script>
</head>
<body class="customer-review-page">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="customer-review-main">
        <a class="review-history-link" href="<c:out value='${historyUrl}'/>">← Về lịch sử đặt phòng</a>
        <article class="customer-review-card">
            <aside class="review-stay" aria-label="Thông tin lưu trú">
                <div class="review-stay-info">
                    <span>Đặt phòng #${bookingId}</span>
                    <c:if test="${not empty roomName}">
                        <strong><c:out value="${roomName}"/></strong>
                    </c:if>
                    <c:if test="${otherRoomCount > 0}">
                        <span>Và ${otherRoomCount} phòng khác</span>
                    </c:if>
                    <c:if test="${not empty stayDates}">
                        <time><c:out value="${stayDates}"/></time>
                    </c:if>
                </div>
            </aside>
            <section class="review-content">
                <h1>${empty existingReview ? 'Viết đánh giá' : 'Đánh giá của bạn'}</h1>
                <c:choose>
                    <c:when test="${not empty existingReview}">
                        <c:if test="${param.submitted == '1'}">
                            <p class="alert alert-success" role="status">Đã gửi đánh giá của bạn.</p>
                        </c:if>
                        <c:choose>
                            <c:when test="${existingReview.reviewStatus == 'approved'}">
                                <span class="review-status approved">Đã duyệt</span>
                            </c:when>
                            <c:when test="${existingReview.reviewStatus == 'rejected'}">
                                <span class="review-status rejected">Đã từ chối</span>
                            </c:when>
                            <c:otherwise><span class="review-status pending">Chờ nhân viên duyệt</span></c:otherwise>
                        </c:choose>
                        <div class="review-result-score">
                            <span class="review-display-stars" aria-hidden="true">★★★★★<span style="width:${existingReview.star * 20}%">★★★★★</span></span>
                            <strong><fmt:formatNumber value="${existingReview.star}" maxFractionDigits="1"/> / 5 sao</strong>
                        </div>
                        <div class="review-written-comment"><c:out value="${existingReview.comment}"/></div>
                    </c:when>
                    <c:otherwise>
                        <c:if test="${not empty reviewError}">
                            <p class="alert alert-danger" role="alert"><c:out value="${reviewError}"/></p>
                        </c:if>
                        <form action="${ctx}/review" method="post" class="review-form">
                            <input type="hidden" name="booking-id" value="${bookingId}">
                            <input type="hidden" name="page" value="${historyPage}">
                            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
                            <fieldset class="review-score-field">
                                <legend>Trải nghiệm của bạn được mấy sao?</legend>
                                <ui:review-stars field="star" selected="${selectedRating}" mandatory="true"/>
                            </fieldset>
                            <div class="review-comment-field">
                                <label for="review-comment">Viết đánh giá của bạn</label>
                                <textarea id="review-comment" name="comment" maxlength="${maxCommentLength}" rows="4"
                                          aria-describedby="review-comment-count" required><c:out value="${reviewComment}"/></textarea>
                                <div class="review-comment-count" id="review-comment-count">
                                    <span data-review-comment-count>${fn:length(reviewComment)}</span> / ${maxCommentLength} ký tự
                                </div>
                            </div>
                            <div class="review-form-actions">
                                <button class="btn btn-primary" type="submit">Gửi đánh giá</button>
                                <a class="btn btn-outline-secondary" href="<c:out value='${historyUrl}'/>">Hủy</a>
                            </div>
                            <p class="review-form-note">Đánh giá được hiển thị công khai sau khi nhân viên duyệt.</p>
                        </form>
                    </c:otherwise>
                </c:choose>
            </section>
        </article>
    </main>
    <script src="${ctx}/assets/js/bootstrap.bundle.min.js"></script>
</body>
</html>
