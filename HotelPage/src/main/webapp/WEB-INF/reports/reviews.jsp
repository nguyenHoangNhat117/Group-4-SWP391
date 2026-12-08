<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<fmt:setLocale value="vi_VN" />

<c:set var="ctx" value="${pageContext.request.contextPath}" />

<c:choose>
    <c:when test="${requestScope.reviewManagement}">
        <c:url var="reviewRetryUrl" value="/staff/reviews" />
    </c:when>

    <c:otherwise>
        <c:url var="reviewRetryUrl" value="/reports">
            <c:param name="view" value="reviews" />
        </c:url>
    </c:otherwise>
</c:choose>

<!DOCTYPE html>
<html lang="vi" class="hotel-reports-page">

    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">

        <title>Đánh giá khách hàng | Luxe Escape</title>

        <link rel="stylesheet" href="${ctx}/assets/css/bootstrap.min.css">
        <link rel="stylesheet" href="${ctx}/assets/css/general.css">
        <link rel="stylesheet" href="${ctx}/assets/css/luxe-modern.css">
        <link rel="stylesheet" href="${ctx}/assets/css/luxe-shared-shell.css">
        <link rel="stylesheet" href="${ctx}/assets/css/luxe-ui.css">
        <link rel="stylesheet" href="${ctx}/assets/css/hotel-reports.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management.css">
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
</head>

    <body class="management-page hotel-reports-body ${cookie.animation.value == 'disable' ? 'disable-animation' : ''}">

        <%@ include file="/WEB-INF/include/header.jsp" %>

        <main class="hotel-reports"><c:if test="${requestScope.reviewManagement}"><div class="management-hero"><div><div class="eyebrow">LUXE ESCAPE</div><h1><span>Quản lý đánh giá</span></h1><p><span>Điểm, nhận xét và trạng thái duyệt đánh giá của khách hàng.</span></p></div><a class="btn btn-light" href="${ctx}/"><span>← Quay lại</span></a></div></c:if>

            <c:if test="${requestScope.reviewManagement}"><form method="get" action="${ctx}/staff/reviews" class="management-filters"><div><label for="rating"><span>Điểm đánh giá</span></label><select id="rating" name="rating" class="form-select"><option value="">Tất cả</option><c:forEach var="i" begin="2" end="10"><option value="${i / 2}" ${param.rating == i / 2 ? 'selected' : ''}>${i / 2} ★</option></c:forEach></select></div><div><label for="roomStatus"><span>Trạng thái phòng</span></label><select id="roomStatus" name="roomStatus" class="form-select"><option value="">Tất cả</option><option value="available" ${param.roomStatus == 'available' ? 'selected' : ''}>Sẵn sàng</option><option value="maintenance" ${param.roomStatus == 'maintenance' ? 'selected' : ''}>Bảo trì</option><option value="out_of_service" ${param.roomStatus == 'out_of_service' ? 'selected' : ''}>Ngừng phục vụ</option></select></div><div><label for="reviewStatus"><span>Trạng thái đánh giá</span></label><select id="reviewStatus" name="reviewStatus" class="form-select"><option value="">Tất cả</option><option value="pending" ${param.reviewStatus == 'pending' ? 'selected' : ''}>Chờ duyệt</option><option value="approved" ${param.reviewStatus == 'approved' ? 'selected' : ''}>Đã duyệt</option><option value="rejected" ${param.reviewStatus == 'rejected' ? 'selected' : ''}>Đã từ chối</option></select></div><button type="submit" class="btn btn-primary"><span>Tìm kiếm</span></button><a class="btn btn-outline-secondary" href="${ctx}/staff/reviews"><span>Xóa bộ lọc</span></a></form></c:if>
<%-- Review summary for the currently loaded result set. The selected filters and page apply. --%>
            <c:set var="approvedCount" value="0" />
            <c:set var="pendingCount" value="0" />
            <c:set var="rejectedCount" value="0" />
            <c:set var="starTotal" value="0" />
            <c:set var="fiveStars" value="0" /><c:set var="fourStars" value="0" /><c:set var="threeStars" value="0" /><c:set var="twoStars" value="0" /><c:set var="oneStar" value="0" />
            <c:forEach var="review" items="${reviews}">
                <c:choose>
                    <c:when test="${review.reviewStatus == 'approved'}">
                        <c:set var="approvedCount" value="${approvedCount + 1}" />
                        <c:set var="starTotal" value="${starTotal + review.star}" />
                        <c:choose><c:when test="${review.star == 5}"><c:set var="fiveStars" value="${fiveStars + 1}"/></c:when><c:when test="${review.star == 4}"><c:set var="fourStars" value="${fourStars + 1}"/></c:when><c:when test="${review.star == 3}"><c:set var="threeStars" value="${threeStars + 1}"/></c:when><c:when test="${review.star == 2}"><c:set var="twoStars" value="${twoStars + 1}"/></c:when><c:when test="${review.star == 1}"><c:set var="oneStar" value="${oneStar + 1}"/></c:when></c:choose>
                    </c:when>
                    <c:when test="${review.reviewStatus == 'pending'}"><c:set var="pendingCount" value="${pendingCount + 1}" /></c:when>
                    <c:when test="${review.reviewStatus == 'rejected'}"><c:set var="rejectedCount" value="${rejectedCount + 1}" /></c:when>
                </c:choose>
            </c:forEach>
            <section class="container my-4" aria-label="Tổng hợp đánh giá">
                <h2><span>Tổng hợp đánh giá</span></h2>
                <div class="row g-3">
                    <div class="col-md-3"><div class="card p-3"><strong><span>Tổng số đánh giá</span></strong><h3>${fn:length(reviews)}</h3></div></div>
                    <div class="col-md-3"><div class="card p-3"><strong><span>Đã duyệt</span></strong><h3>${approvedCount}</h3></div></div>
                    <div class="col-md-3"><div class="card p-3"><strong><span>Chờ duyệt / Bị từ chối</span></strong><h3>${pendingCount} / ${rejectedCount}</h3></div></div>
                    <div class="col-md-3"><div class="card p-3"><strong><span>Điểm trung bình đã duyệt</span></strong><h3><c:choose><c:when test="${approvedCount > 0}"><fmt:formatNumber value="${starTotal / approvedCount}" maxFractionDigits="1" minFractionDigits="1"/> / 5</c:when><c:otherwise><span>Không áp dụng</span></c:otherwise></c:choose></h3></div></div>
                        </div>

                        <div class="rating-distribution">
                            <div class="rating-distribution-header">
                                <strong>Phân bố sao đã duyệt</strong>
                                    <span>${approvedCount} đánh giá đã duyệt</span>
                    </div>

                    <c:forEach var="i" begin="2" end="10">
                        <c:set var="index" value="${12 - i}" />
                        <c:set var="ratingValue" value="${index / 2.0}" />
                        <c:set var="ratingCount"
                               value="${approvedRatingCounts[index]}" />

                        <c:if test="${ratingCount > 0}">
                            <div class="rating-distribution-row">
                                <span class="rating-distribution-label">
                                    <fmt:formatNumber
                                        value="${ratingValue}"
                                        pattern="0.0" /> ★
                                </span>

                                <div class="rating-distribution-track">
                                    <div class="rating-distribution-fill"
                                         style="width: ${approvedCount > 0
                                                         ? ratingCount * 100.0 / approvedCount
                                                         : 0}%;">
                                    </div>
                                </div>

                                <strong>${ratingCount}</strong>
                            </div>
                        </c:if>
                    </c:forEach>
                </div>

                <c:if test="${not requestScope.reviewManagement}"><small><span>Tổng hợp chỉ tính đánh giá trên trang hiện tại, không phải toàn bộ kết quả lọc.</span></small></c:if>
                </section>
            <c:choose>
                <c:when test="${requestScope.reviewManagement}">
                    <%-- Report navigation. --%>
                    <c:if test="${not requestScope.reviewManagement}">
                        <div class="report-tabs" aria-label="Menu báo cáo">

                            <a href="${ctx}/reports?view=bookings&amp;page-index=1">
                                <span>Đặt phòng</span>
                            </a>

                            <a href="${ctx}/reports?view=payments&amp;page-index=1">
                                <span>Thanh toán</span>
                            </a>

                            <a href="${ctx}/reports?view=reviews"
                               aria-current="page">
                                <span>Đánh giá</span>
                            </a>

                            <a href="${ctx}/reports?view=month">
                                <span>Doanh thu</span>
                            </a>

                        </div>
                    </c:if>

                </c:when>
                <c:otherwise>
                    <%@ include file="report-list-toolbar.jsp" %>
                </c:otherwise>
            </c:choose>

            <c:choose>

                <%-- A loading failure must not appear as an empty result. --%>
                <c:when test="${not empty reviewLoadError}">

                    <section class="report-panel">

                        <div class="report-panel-heading">
                            <h2><span>Chưa thể tải dữ liệu đánh giá</span></h2>
                        </div>

                        <div class="report-empty" role="alert">

                            <p>
                                <strong>
                                    <c:out value="${reviewLoadError}" />
                                </strong>
                            </p>

                            <a class="report-button primary"
                               href="<c:out value='${reviewRetryUrl}' />">
                                <span>Thử lại</span>
                            </a>

                        </div>

                    </section>

                </c:when>

                <c:otherwise>

                    <%-- Show moderation feedback only after loading succeeds. --%>
                    <c:if test="${requestScope.reviewManagement}">
                        <c:choose>

                            <c:when test="${param.message == 'approved'}">
                                <div class="report-note" role="status">
                                    <span>Đã duyệt đánh giá.</span>
                                </div>
                            </c:when>

                            <c:when test="${param.message == 'rejected'}">
                                <div class="report-note" role="status">
                                    <span>Đã từ chối đánh giá.</span>
                                </div>
                            </c:when>

                            <c:when test="${param.message == 'already-processed'}">
                                <div class="report-note" role="alert">
                                    Đánh giá đã được quản trị viên khác xử lý. Vui lòng tải lại trang.
                                </div>
                            </c:when>


                            <c:when test="${param.message == 'update-failed'}">
                                <div class="report-note" role="alert">
                                    <span>Không thể cập nhật đánh giá.</span>
                                </div>
                            </c:when>

                            <c:when test="${param.message == 'invalid-review'}">
                                <div class="report-note" role="alert">
                                    <span>Yêu cầu đánh giá không hợp lệ.</span>
                                </div>
                            </c:when>

                        </c:choose>
                    </c:if>



                    <section class="report-panel">

                        <div class="report-panel-heading">
                            <h2><span>Danh sách phản hồi khách hàng</span></h2>

                            <span class="report-meta">
                                <c:choose>
                                    <c:when test="${requestScope.reviewManagement}">${fn:length(reviews)} <span>đánh giá</span></c:when>
                                    <c:otherwise>${totalRecords} <span>đánh giá phù hợp ·</span> ${fn:length(reviews)} <span>trên trang này</span></c:otherwise>
                                </c:choose>
                            </span>
                        </div>

                        <c:choose>

                            <c:when test="${not empty reviews}">

                                <div class="report-table-scroll">

                                    <table class="report-table">

                                        <thead>
                                            <tr>
                                                <th scope="col"><span>Đánh giá</span></th>
                                                <th scope="col"><span>Đặt phòng</span></th>
                                                <th scope="col"><span>Phòng / Lưu trú</span></th>
                                                <th scope="col"><span>Khách hàng</span></th>
                                                <th scope="col"><span>Điểm đánh giá</span></th>
                                                <th scope="col"><span>Nhận xét</span></th>
                                                <th scope="col"><span>Ngày đánh giá</span></th>
                                                <th scope="col"><span>Trạng thái</span></th>

                                                <c:if test="${requestScope.reviewManagement}">
                                                    <th scope="col"><span>Thao tác</span></th>
                                                    </c:if>
                                            </tr>
                                        </thead>

                                        <tbody>

                                            <c:forEach var="r" items="${reviews}">

                                                <tr>

                                                    <td>
                                                        <strong>#${r.reviewID}</strong>
                                                    </td>

                                                    <td class="report-nowrap">
                                                        <strong>#${r.booking.id}</strong>

                                                        <span class="report-muted">
                                                            <ui:displayLabel value="${fn:replace(r.booking.status, '_', ' ')}"/>
                                                        </span>
                                                    </td>

                                                    <td>
                                                        <c:choose>

                                                            <c:when test="${not empty r.booking.details}">

                                                                <c:forEach var="detail"
                                                                           items="${r.booking.details}">

                                                                    <div class="report-room">

                                                                        <strong>
                                                                            <c:choose>
                                                                                <c:when test="${empty detail.roomNumber}">Chưa xếp phòng</c:when>
                                                                                <c:otherwise><a href="${ctx}/details?roomNumber=${detail.roomNumber}">
                                                                                    <span>Phòng #</span>${detail.roomNumber}
                                                                                    </a></c:otherwise>
                                                                            </c:choose>
                                                                            <c:if test="${not empty detail.roomTypeName}"> · <c:out value="${detail.roomTypeName}"/></c:if>
                                                                        </strong>

                                                                        <span class="report-muted">
                                                                            ${fn:substring(detail.checkInDate, 8, 10)}/${fn:substring(detail.checkInDate, 5, 7)}/${fn:substring(detail.checkInDate, 0, 4)}
                                                                            → ${fn:substring(detail.checkOutDate, 8, 10)}/${fn:substring(detail.checkOutDate, 5, 7)}/${fn:substring(detail.checkOutDate, 0, 4)}
                                                                        </span>

                                                                    </div>

                                                                </c:forEach>

                                                            </c:when>

                                                            <c:otherwise>
                                                                <span class="report-muted">
                                                                    <span>Chưa có thông tin phòng</span>
                                                                </span>
                                                            </c:otherwise>

                                                        </c:choose>
                                                    </td>

                                                    <td>
                                                        <c:choose>
                                                            <c:when test="${not empty r.booking.customer.user.displayName}">
                                                                <c:out value="${r.booking.customer.user.displayName}" />
                                                            </c:when>

                                                            <c:when test="${not empty r.booking.customer.firstName
                                                                            or not empty r.booking.customer.lastName}">
                                                                <c:out value="${r.booking.customer.firstName}" />
                                                                <c:out value="${r.booking.customer.lastName}" />
                                                            </c:when>

                                                            <c:otherwise>
                                                                <span>Khách hàng #</span>${r.booking.customer.customerID}
                                                            </c:otherwise>
                                                        </c:choose>

                                                        <span class="report-muted">
                                                            <c:out value="${r.booking.customer.user.username}" />
                                                        </span>
                                                    </td>


                                                    <td>
                                                        <div class="review-rating-cell">
                                                            <div class="review-stars"
                                                                 role="img"
                                                                 aria-label="${r.star} out of 5 stars">
                                                                <span class="review-stars-bg">★★★★★</span>
                                                                <span class="review-stars-active"
                                                                      style="width: ${r.star * 20}%;">★★★★★</span>
                                                            </div>

                                                            <div class="review-rating-score">
                                                                <fmt:formatNumber
                                                                    value="${r.star}"
                                                                    pattern="0.0" />
                                                                <span>/ 5</span>
                                                            </div>
                                                        </div>
                                                    </td>


                                                    <td>
                                                        <div class="report-comment"><c:out value="${empty r.comment ? 'Chưa có nhận xét' : r.comment}" /></div>
                                                    </td>

                                                    <td class="report-nowrap">
                                                        <c:out value="${fn:substring(r.reviewDate, 8, 10)}/${fn:substring(r.reviewDate, 5, 7)}/${fn:substring(r.reviewDate, 0, 4)}" />
                                                    </td>

                                                    <td>
                                                        <span class="report-status <c:out value='${r.reviewStatus}' />">
                                                            <c:out value="${r.reviewStatus}" />
                                                        </span>
                                                    </td>

                                                    <%-- Server-side authorization remains enforced by the filter and servlet. --%>
                                                    <c:if test="${requestScope.reviewManagement}">
                                                        <td>
                                                            <div class="report-actions">

                                                                <c:if test="${r.reviewStatus == 'pending'}">

                                                                    <form action="${ctx}/staff/reviews/moderate"
                                                                          method="post" data-confirm="Bạn có chắc muốn thực hiện thao tác duyệt đánh giá này?">
                                                                        <input type="hidden"
                                                                               name="csrfToken"
                                                                               value="${sessionScope.reviewModerationCsrfToken}">

                                                                        <input type="hidden"
                                                                               name="reviewID"
                                                                               value="${r.reviewID}">

                                                                        <input type="hidden"
                                                                               name="action"
                                                                               value="approve">

                                                                        <button type="submit"
                                                                                class="report-button approve">
                                                                            <span>Duyệt</span>
                                                                        </button>

                                                                    </form>

                                                                </c:if>

                                                                <c:if test="${r.reviewStatus == 'pending'}">

                                                                    <form action="${ctx}/staff/reviews/moderate"
                                                                          method="post" data-confirm="Bạn có chắc muốn thực hiện thao tác duyệt đánh giá này?"><input type="hidden" name="csrfToken" value="${sessionScope.reviewModerationCsrfToken}">

                                                                        <input type="hidden"
                                                                               name="reviewID"
                                                                               value="${r.reviewID}">

                                                                        <input type="hidden"
                                                                               name="action"
                                                                               value="reject">

                                                                        <button type="submit"
                                                                                class="report-button reject">
                                                                            <span>Từ chối</span>
                                                                        </button>

                                                                    </form>

                                                                </c:if>

                                                            </div>
                                                        </td>
                                                    </c:if>

                                                </tr>

                                            </c:forEach>

                                        </tbody>

                                    </table>

                                </div>

                            </c:when>

                            <c:otherwise>
                                <div class="report-empty">
                                    <span>Không tìm thấy đánh giá.</span>
                                </div>
                            </c:otherwise>

                        </c:choose>

                    </section>

                </c:otherwise>

            </c:choose>

            <c:if test="${not requestScope.reviewManagement}">
                <%@ include file="report-list-pagination.jsp" %>
            </c:if>
        </main>

        <%@ include file="/WEB-INF/include/footer.jsp" %>

        <script src="${ctx}/assets/js/bootstrap.bundle.min.js"></script>

    <script src="${pageContext.request.contextPath}/assets/js/management.js"></script>
</body>
</html>
