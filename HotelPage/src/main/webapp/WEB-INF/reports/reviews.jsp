<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="ui" tagdir="/WEB-INF/tags"%>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:url var="reviewsUrl" value="/staff/reviews"/>
<!doctype html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Quản lý đánh giá</title>
    <link rel="stylesheet" href="${ctx}/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/assets/css/general.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-modern.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-shared-shell.css">
    <link rel="stylesheet" href="${ctx}/assets/css/luxe-ui.css">
    <link rel="stylesheet" href="${ctx}/assets/css/hotel-reports.css">
    <link rel="stylesheet" href="${ctx}/assets/css/management.css">
    <link rel="stylesheet" href="${ctx}/assets/css/reviews.css">
</head>
<body class="management-page hotel-reports-body staff-reviews-page">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="staff-review-main">
        <ui:workspaceBanner section="Phản hồi khách hàng" title="Quản lý đánh giá"/>
        <c:choose>
            <c:when test="${reviewLoadError or requestScope.totalReviews == null}">
                <p class="alert alert-warning" role="alert">Chưa thể tải đánh giá. <a href="${reviewsUrl}">Thử lại</a></p>
            </c:when>
            <c:otherwise>
                <section aria-labelledby="review-summary-title">
                    <h2 id="review-summary-title">Tổng hợp đánh giá</h2>
                    <div class="staff-review-summary">
                        <div class="staff-review-controls">
                            <dl class="review-metrics">
                                <div><dt>Tổng số đánh giá</dt><dd>${totalReviews}</dd></div>
                                <div><dt>Điểm trung bình đã duyệt</dt><dd>
                                    <c:choose>
                                        <c:when test="${approvedCount > 0}">
                                            <fmt:formatNumber value="${approvedAverage}" maxFractionDigits="1"/> <small>/ 5</small>
                                        </c:when>
                                        <c:otherwise>—</c:otherwise>
                                    </c:choose>
                                </dd></div>
                                <div><dt>Chờ duyệt / Bị từ chối</dt><dd>${awaitingOrRejected}</dd></div>
                                <div><dt>Đã duyệt</dt><dd>${approvedCount}</dd></div>
                            </dl>
                            <form method="get" action="${reviewsUrl}" class="staff-review-filters">
                                <fieldset class="review-rating-filter">
                                    <legend class="visually-hidden">Điểm đánh giá</legend>
                                    <ui:review-stars field="rating" selected="${selectedRating}"/>
                                </fieldset>
                                <div class="review-status-filter">
                                    <select id="review-status-filter" name="reviewStatus" class="review-status-select" aria-label="Trạng thái đánh giá">
                                        <option value="">Tất cả</option>
                                        <option value="pending" ${selectedStatus == 'pending' ? 'selected' : ''}>Chờ duyệt</option>
                                        <option value="approved" ${selectedStatus == 'approved' ? 'selected' : ''}>Đã duyệt</option>
                                        <option value="rejected" ${selectedStatus == 'rejected' ? 'selected' : ''}>Đã từ chối</option>
                                    </select>
                                    <span class="review-status-placeholder" aria-hidden="true">Trạng thái</span>
                                </div>
                                <div class="staff-review-filter-actions">
                                    <button type="submit" class="btn btn-primary">Tìm kiếm</button>
                                    <a class="btn btn-outline-secondary" href="${reviewsUrl}">Xóa bộ lọc</a>
                                </div>
                            </form>
                        </div>
                        <div class="review-distribution">
                            <h3>Phân bố sao đã duyệt</h3>
                            <c:if test="${approvedCount == 0}"><p>Chưa có đánh giá đã duyệt.</p></c:if>
                            <div class="review-distribution-bars">
                                <c:forEach var="i" begin="1" end="5">
                                    <c:set var="score" value="${6 - i}"/>
                                    <c:set var="count" value="${approvedRatingCounts[score]}"/>
                                    <div class="review-distribution-row">
                                        <span>${score} ★</span>
                                        <span class="review-distribution-track" aria-hidden="true">
                                            <span style="width:${approvedCount > 0 ? count * 100 / approvedCount : 0}%"></span>
                                        </span>
                                        <strong>${count}</strong>
                                    </div>
                                </c:forEach>
                            </div>
                        </div>
                    </div>
                </section>

                <c:choose>
                    <c:when test="${param.message == 'approved'}">
                        <p class="alert alert-success" role="status">Đã duyệt đánh giá.</p>
                    </c:when>
                    <c:when test="${param.message == 'rejected'}">
                        <p class="alert alert-success" role="status">Đã từ chối đánh giá.</p>
                    </c:when>
                    <c:when test="${param.message == 'already-processed'}">
                        <p class="alert alert-info" role="status">Đánh giá đã được xử lý.</p>
                    </c:when>
                    <c:when test="${param.message == 'update-failed' or param.message == 'invalid-review'}">
                        <p class="alert alert-warning" role="alert">Chưa thể cập nhật đánh giá. Vui lòng thử lại.</p>
                    </c:when>
                </c:choose>

                <section class="staff-review-list" aria-labelledby="review-list-title">
                    <header class="staff-review-list-heading">
                        <h2 id="review-list-title">Danh sách phản hồi khách hàng</h2>
                    </header>
                    <c:choose>
                        <c:when test="${empty reviews}">
                            <p class="staff-review-empty">Không có đánh giá phù hợp.</p>
                        </c:when>
                        <c:otherwise>
                            <table class="staff-review-table" role="table" aria-labelledby="review-list-title">
                                <colgroup>
                                    <col class="review-col-booking-id">
                                    <col class="review-col-stay">
                                    <col class="review-col-guest">
                                    <col class="review-col-feedback">
                                    <col class="review-col-review-date">
                                    <col class="review-col-decision">
                                </colgroup>
                                <thead role="rowgroup"><tr role="row">
                                    <th scope="col" role="columnheader">ID</th>
                                    <th scope="col" role="columnheader">Phòng / Lưu trú</th>
                                    <th scope="col" role="columnheader">Khách hàng</th>
                                    <th scope="col" role="columnheader">Phản hồi</th>
                                    <th scope="col" role="columnheader">Ngày đánh giá</th>
                                    <th scope="col" role="columnheader">Trạng thái</th>
                                </tr></thead>
                                <tbody role="rowgroup">
                                    <c:forEach var="review" items="${reviews}">
                                        <tr role="row">
                                            <td role="cell" class="staff-review-booking-id">
                                                <span class="staff-review-cell-label" aria-hidden="true">ID</span>
                                                <strong>#${review.booking.id}</strong>
                                            </td>
                                            <td role="cell" class="staff-review-stay">
                                                <span class="staff-review-cell-label" aria-hidden="true">Phòng / Lưu trú</span>
                                                <c:if test="${empty review.booking.details}">
                                                    <span class="staff-review-secondary">Chưa có thông tin phòng</span>
                                                </c:if>
                                                <c:forEach var="room" items="${review.booking.details}">
                                                    <div class="staff-review-room">
                                                        <c:choose>
                                                            <c:when test="${room.roomNumber > 0}">
                                                                <a href="${ctx}/details?roomNumber=${room.roomNumber}">Phòng ${room.roomNumber}</a>
                                                            </c:when>
                                                            <c:otherwise>Chưa xếp phòng</c:otherwise>
                                                        </c:choose>
                                                        <c:if test="${not empty room.roomTypeName}"> · <c:out value="${room.roomTypeName}"/></c:if>
                                                        <c:if test="${not empty room.checkInDate and not empty room.checkOutDate}">
                                                            <span class="staff-review-secondary">
                                                                ${fn:substring(room.checkInDate, 8, 10)}/${fn:substring(room.checkInDate, 5, 7)}/${fn:substring(room.checkInDate, 0, 4)} –
                                                                ${fn:substring(room.checkOutDate, 8, 10)}/${fn:substring(room.checkOutDate, 5, 7)}/${fn:substring(room.checkOutDate, 0, 4)}
                                                            </span>
                                                        </c:if>
                                                    </div>
                                                </c:forEach>
                                            </td>
                                            <td role="cell" class="staff-review-guest">
                                                <span class="staff-review-cell-label" aria-hidden="true">Khách hàng</span>
                                                <strong><c:choose>
                                                    <c:when test="${not empty review.booking.customer.user.displayName}">
                                                        <c:out value="${review.booking.customer.user.displayName}"/>
                                                    </c:when>
                                                    <c:when test="${not empty review.booking.customer.firstName or not empty review.booking.customer.lastName}">
                                                        <c:out value="${review.booking.customer.firstName}"/> <c:out value="${review.booking.customer.lastName}"/>
                                                    </c:when>
                                                    <c:otherwise>Khách #${review.booking.customer.customerID}</c:otherwise>
                                                </c:choose></strong>
                                                <c:if test="${not empty review.booking.customer.user.username}">
                                                    <span class="staff-review-secondary"><c:out value="${review.booking.customer.user.username}"/></span>
                                                </c:if>
                                            </td>
                                            <td role="cell" class="staff-review-feedback">
                                                <span class="staff-review-cell-label" aria-hidden="true">Phản hồi</span>
                                                <div class="staff-review-score">
                                                    <span class="review-display-stars" aria-hidden="true">★★★★★<span style="width:${review.star * 20}%">★★★★★</span></span>
                                                    <strong><fmt:formatNumber value="${review.star}" maxFractionDigits="1"/> / 5</strong>
                                                </div>
                                                <div class="staff-review-text"><c:out value="${review.comment}" default="Chưa có nhận xét"/></div>
                                            </td>
                                            <td role="cell" class="staff-review-date">
                                                <span class="staff-review-cell-label" aria-hidden="true">Ngày đánh giá</span>
                                                <c:if test="${not empty review.reviewDate}">
                                                    ${fn:substring(review.reviewDate, 8, 10)}/${fn:substring(review.reviewDate, 5, 7)}/${fn:substring(review.reviewDate, 0, 4)}
                                                </c:if>
                                                <span class="staff-review-secondary staff-review-record-id">Đánh giá #${review.reviewID}</span>
                                            </td>
                                            <td role="cell" class="staff-review-decision">
                                                <span class="staff-review-cell-label" aria-hidden="true">Trạng thái</span>
                                                <c:choose>
                                                    <c:when test="${review.reviewStatus == 'approved'}"><span class="review-status approved">Đã duyệt</span></c:when>
                                                    <c:when test="${review.reviewStatus == 'rejected'}"><span class="review-status rejected">Đã từ chối</span></c:when>
                                                    <c:when test="${review.reviewStatus == 'pending'}">
                                                        <span class="review-status pending">Chờ duyệt</span>
                                                        <div class="staff-review-row-actions">
                                                            <c:forEach var="decision" begin="0" end="1">
                                                                <c:set var="approve" value="${decision == 0}"/>
                                                                <form action="${ctx}/staff/reviews/moderate" method="post"
                                                                      data-confirm="${approve ? 'Duyệt đánh giá này?' : 'Từ chối đánh giá này?'}">
                                                                    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.reviewModerationCsrfToken}'/>">
                                                                    <input type="hidden" name="reviewID" value="${review.reviewID}">
                                                                    <input type="hidden" name="action" value="${approve ? 'approve' : 'reject'}">
                                                                    <input type="hidden" name="page" value="${currentPage}">
                                                                    <input type="hidden" name="rating" value="${selectedRating}">
                                                                    <input type="hidden" name="reviewStatus" value="${selectedStatus}">
                                                                    <button type="submit" class="row-action ${approve ? 'inspect' : 'danger'}"
                                                                    aria-label="${approve ? 'Duyệt đánh giá' : 'Từ chối đánh giá'}"
                                                                    title="${approve ? 'Duyệt đánh giá' : 'Từ chối đánh giá'}">
                                                                <ui:actionIcon name="${approve ? 'check' : 'close'}"/>
                                                            </button>
                                                                </form>
                                                            </c:forEach>
                                                        </div>
                                                    </c:when>
                                                </c:choose>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </c:otherwise>
                    </c:choose>
                    <c:if test="${totalPages > 1}">
                        <div class="staff-review-pages hotel-reports admin-reports">
                            <c:set var="paginationLabel" value="Trang phản hồi khách hàng"/>
                            <%@ include file="report-list-pagination.jsp" %>
                            <span class="staff-review-page-summary">Trang ${currentPage} / ${totalPages}</span>
                        </div>
                    </c:if>
                </section>
            </c:otherwise>
        </c:choose>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
    <script src="${ctx}/assets/js/bootstrap.bundle.min.js"></script>
    <script src="${ctx}/assets/js/management.js"></script>
</body>
</html>
