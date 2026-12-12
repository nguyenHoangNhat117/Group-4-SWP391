<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${review ? 'Duyệt ngoại lệ phụ phí' : 'Theo dõi bàn giao phòng'}</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <%@ include file="/WEB-INF/include/date-picker.jsp" %>
    <link rel="stylesheet" href="<c:url value='/assets/css/departure-follow-up.css?v=1'/>">
    <script defer src="<c:url value='/assets/js/departure-follow-up.js?v=1'/>"></script>
</head>
<body>
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container departure-page py-4 py-lg-5">
        <div class="departure-page-heading">
            <h1 class="mb-0">${review ? 'Duyệt ngoại lệ phụ phí' : 'Theo dõi bàn giao phòng'}</h1>
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}${review ? '/dashboard' : '/booking-management'}">Quay lại</a>
        </div>
        <c:if test="${not empty message}"><p role="status" class="alert alert-info"><c:out value="${message}"/></p></c:if>
        <c:choose>
            <c:when test="${loadFailed}">
                <p role="alert" class="alert alert-warning">Chưa tải được danh sách. Vui lòng thử lại.</p>
            </c:when>
            <c:when test="${queue.unavailable}">
                <p role="alert" class="alert alert-warning">Cần chạy migration departure_follow_up.sql sau late_checkout.sql.</p>
            </c:when>
            <c:when test="${empty queue.cases}">
                <p class="card card-body">${review ? 'Không có khoản phụ phí chờ duyệt.' : 'Không có đơn quá hạn cần xử lý.'}</p>
            </c:when>
            <c:otherwise>
                <div class="d-grid gap-3">
                    <c:forEach var="entry" items="${queue.cases}">
                        <section class="card departure-card" id="departure-${entry.id}" aria-labelledby="departure-title-${entry.id}">
                            <div class="card-body departure-card-body">
                                <div class="departure-card-heading">
                                    <h2 id="departure-title-${entry.id}">
                                        Đơn #${entry.id} <c:if test="${not empty entry.rooms}"><span>· Phòng <c:out value="${entry.rooms}"/></span></c:if>
                                    </h2>
                                    <c:choose>
                                        <c:when test="${entry.missingRooms > 0}"><span class="departure-status departure-status--late">Thiếu số phòng</span></c:when>
                                        <c:when test="${entry.reviewed}"><span class="departure-status departure-status--done">Đã duyệt bỏ phụ phí</span></c:when>
                                        <c:when test="${not empty entry.handover}"><span class="departure-status departure-status--done">Đã bàn giao · chờ trả phòng</span></c:when>
                                        <c:when test="${entry.finding eq 'vacant_unknown'}"><span class="departure-status departure-status--pending">Chờ duyệt phụ phí</span></c:when>
                                        <c:when test="${entry.finding eq 'still_in'}"><span class="departure-status departure-status--pending">Khách vẫn ở</span></c:when>
                                        <c:when test="${entry.finding eq 'unreachable'}"><span class="departure-status departure-status--pending">Chưa liên hệ được</span></c:when>
                                        <c:otherwise><span class="departure-status departure-status--late">Quá hạn chưa bàn giao</span></c:otherwise>
                                    </c:choose>
                                </div>
                                <dl class="departure-facts">
                                    <div><dt>Hạn trả phòng</dt><dd><c:out value="${entry.deadline}"/></dd></div>
                                    <div>
                                        <c:choose>
                                            <c:when test="${not empty entry.handover}"><dt>Giờ bàn giao</dt><dd><c:out value="${entry.handover}"/></dd></c:when>
                                            <c:when test="${entry.finding eq 'vacant_unknown'}"><dt>Giờ kiểm tra phòng</dt><dd><c:out value="${entry.checked}"/></dd></c:when>
                                            <c:otherwise><dt>Đã quá hạn</dt><dd class="departure-overdue">${entry.overdueMinutes} phút</dd></c:otherwise>
                                        </c:choose>
                                    </div>
                                    <div>
                                        <dt>Lượt nhận tiếp theo</dt>
                                        <dd>${empty entry.nextArrival ? 'Chưa có lịch' : entry.nextArrival}</dd>
                                        <c:if test="${not empty entry.nextArrival}"><dd class="departure-fact-note">Theo phòng hoặc cùng hạng</dd></c:if>
                                    </div>
                                </dl>
                                <c:if test="${not empty entry.note}">
                                    <p class="departure-note"><small>Cập nhật lúc <c:out value="${entry.observed}"/></small><c:out value="${entry.note}"/></p>
                                </c:if>
                                <c:if test="${entry.reviewed}">
                                    <p class="departure-note"><small>Lý do duyệt</small><c:out value="${entry.reviewNote}"/></p>
                                </c:if>
                                <c:if test="${not review}">
                                    <c:choose>
                                        <c:when test="${entry.offline}"><c:url var="details" value="/counter-payment"><c:param name="bookingId" value="${entry.id}"/></c:url></c:when>
                                        <c:otherwise><c:url var="details" value="/booking-management"><c:param name="view" value="detail"/><c:param name="id" value="${entry.id}"/></c:url></c:otherwise>
                                    </c:choose>
                                    <a class="btn btn-outline-primary departure-details-link" href="${details}">Mở chi tiết đơn</a>
                                </c:if>
                                <c:if test="${entry.missingRooms > 0}">
                                    <p class="departure-note">Cần đối chiếu số phòng trong hồ sơ lưu trú trước khi xác minh bàn giao.</p>
                                </c:if>
                                <c:if test="${entry.missingRooms == 0 and (review or (empty entry.handover and not entry.reviewed))}">
                                    <details class="departure-disclosure">
                                        <summary>${review ? 'Xem xét bỏ phụ phí' : 'Ghi kết quả xác minh'}</summary>
                                        <form class="departure-form" method="post" action="<c:url value='/departure-follow-up'/>" ${review ? '' : 'data-departure-record'}>
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <input type="hidden" name="action" value="${review ? 'waive' : 'record'}">
                                            <input type="hidden" name="bookingId" value="${entry.id}">
                                            <input type="hidden" name="requestKey" value="${entry.requestKey}">
                                            <input type="hidden" name="version" value="${entry.version}">
                                            <c:choose>
                                                <c:when test="${review}">
                                                    <p class="departure-form-full mb-0">Xác nhận bỏ phụ phí khi chưa đủ căn cứ. Các khoản đã ghi nhận trên đơn vẫn phải được quyết toán.</p>
                                                </c:when>
                                                <c:otherwise>
                                                    <label class="departure-field"><span>Kết quả xác minh</span>
                                                        <select name="finding" class="form-select" required>
                                                            <option value="">Chọn kết quả</option>
                                                            <c:if test="${entry.finding ne 'vacant_unknown'}">
                                                                <option value="unreachable">Chưa liên hệ được</option>
                                                                <option value="still_in">Khách vẫn ở</option>
                                                                <option value="vacant_unknown">Đã xác nhận bàn giao, chưa rõ giờ</option>
                                                            </c:if>
                                                            <option value="vacant_verified">Đã xác nhận bàn giao, biết rõ giờ</option>
                                                        </select>
                                                    </label>
                                                    <fieldset class="departure-date-time" data-departure-date-time>
                                                        <legend data-departure-time-label>Thời điểm bàn giao hoặc kiểm tra (giờ Việt Nam)</legend>
                                                        <div class="departure-date-time-inputs">
                                                            <input class="form-control" type="text" name="verifiedDate" maxlength="10"
                                                                   pattern="[0-9]{2}/[0-9]{2}/[0-9]{4}" placeholder="dd/mm/yyyy"
                                                                   aria-label="Ngày (dd/mm/yyyy)" autocomplete="off" data-departure-picker>
                                                            <input class="form-control" type="time" name="verifiedTime" aria-label="Giờ (giờ Việt Nam)">
                                                        </div>
                                                        <small class="form-text" data-departure-time-help>Khi chưa rõ giờ bàn giao, nhập thời điểm kiểm tra và xác nhận phòng trống.</small>
                                                    </fieldset>
                                                </c:otherwise>
                                            </c:choose>
                                            <label class="departure-field departure-form-full"><span>${review ? 'Lý do bỏ phụ phí' : 'Ghi chú và căn cứ xác minh'}</span>
                                                <input class="form-control" name="note" maxlength="500" required>
                                            </label>
                                            <div class="departure-form-full departure-form-actions"><button class="btn btn-primary" type="submit">${review ? 'Duyệt bỏ phụ phí' : 'Lưu kết quả'}</button></div>
                                        </form>
                                    </details>
                                </c:if>
                            </div>
                        </section>
                    </c:forEach>
                </div>
            </c:otherwise>
        </c:choose>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
</body>
</html>
