<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<!doctype html>
<html lang="vi" class="stay-charges-page">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Phụ phí lưu trú</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-ui.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/stay-charges.css?v=8'/>">
    <c:if test="${reviewer and empty bookingId and review}">
        <link rel="stylesheet" href="<c:url value='/assets/css/departure-follow-up.css?v=1'/>">
    </c:if>
    <link rel="stylesheet" href="<c:url value='/assets/css/equipment-workflow.css?v=1'/>">
    <script defer src="<c:url value='/assets/js/stay-charges.js?v=6'/>"></script>
    <script defer src="<c:url value='/assets/js/equipment-workflow.js?v=1'/>"></script>
</head>
<body>
<div class="body-wrapper">
    <%@ include file="/WEB-INF/include/header.jsp" %>
    <main class="container sc-page">
        <c:url var="chargeUrl" value="/stay-charges"/>
        <c:choose>
            <c:when test="${reviewer}">
                <c:url var="backUrl" value="${empty bookingId ? '/dashboard' : '/stay-charges'}"/>
            </c:when>
            <c:when test="${not empty stay.Offline}">
                <c:url var="backUrl" value="/counter-payment"><c:param name="bookingId" value="${bookingId}"/></c:url>
            </c:when>
            <c:otherwise>
                <c:url var="backUrl" value="/booking-management"><c:param name="view" value="detail"/><c:param name="id" value="${bookingId}"/></c:url>
            </c:otherwise>
        </c:choose>
        <c:set var="chargeHeading">${reviewer and empty bookingId ? 'Quản lý phụ phí lưu trú' : 'Phụ phí lưu trú'}<c:if test="${not empty bookingId}"> #${bookingId}</c:if></c:set>
        <ui:workspaceBanner section="Lưu trú" title="${chargeHeading}">
            <a class="btn btn-outline-secondary" href="${backUrl}">${reviewer ? 'Quay lại' : 'Chi tiết đặt phòng'}</a>
        </ui:workspaceBanner>
        <c:if test="${reviewer and empty bookingId}">
            <nav class="sc-review-tabs" aria-label="Nhóm phụ phí lưu trú">
                <a href="${chargeUrl}" aria-current="${review ? 'false' : 'page'}">Sự cố &amp; Bồi thường
                    <c:if test="${not empty damageQueue and not damageQueue.unavailable}">
                        <span title="Khoản bồi thường chờ duyệt">${damageQueue.pendingCount}</span>
                    </c:if>
                </a>
                <a href="${chargeUrl}?tab=exceptions" aria-current="${review ? 'page' : 'false'}">Ngoại lệ lưu trú
                    <c:if test="${cancelCount gt 0 or (not empty exceptionQueue and not exceptionQueue.unavailable)}">
                        <span title="Yêu cầu chờ duyệt">${fn:length(exceptionQueue.cases) + fn:length(exceptionQueue.rooms) + cancelCount}</span>
                    </c:if>
                </a>
            </nav>
        </c:if>
        <c:if test="${not empty message and empty reviewForm}">
            <div id="extension-result" class="eq-notice ${stayMessageError ? 'eq-notice--error' : 'eq-notice--success'}"
                 role="${stayMessageError ? 'alert' : 'status'}"><c:out value="${message}"/></div>
        </c:if>
        <c:choose>
            <c:when test="${reviewer and empty bookingId and review}">
                <%@ include file="extension-requests.jspf" %>
                <section class="sc-panel" aria-labelledby="exception-title">
                    <h2 id="exception-title">Miễn phụ phí trả phòng muộn</h2>
                    <%@ include file="departure-cases.jspf" %>
                </section>
            </c:when>
            <c:when test="${stay.unavailable or queue.unavailable}">
                <p class="alert alert-warning" role="alert">Cần chạy migration stay_charges.sql để mở bảng kê.</p>
            </c:when>
            <c:when test="${reviewer and empty bookingId}">
                <section class="sc-panel" aria-labelledby="sc-review-title">
                    <div class="sc-panel-heading">
                        <h2 id="sc-review-title">Hồ sơ cần theo dõi</h2>
                        <form method="get" action="${chargeUrl}" class="sc-lookup">
                            <input class="form-control" name="bookingId" type="number" min="1" placeholder="Mã đơn" aria-label="Mã đơn" required>
                            <button class="btn btn-outline-primary">Mở bảng kê</button>
                        </form>
                    </div>
                    <c:if test="${empty queue.cases}"><p class="sc-empty">Không có sự cố chờ xử lý.</p></c:if>
                    <ul class="sc-queue">
                        <c:forEach var="entry" items="${queue.cases}">
                            <c:url var="itemUrl" value="/stay-charges"><c:param name="bookingId" value="${entry.BookingID}"/></c:url>
                            <li>
                                <div><strong>Đơn #${entry.BookingID}</strong>
                                    <c:if test="${entry.PendingCount gt 0}"><span class="eq-pill eq-pill--attention">${entry.PendingCount} khoản chờ duyệt</span></c:if>
                                </div>
                                <a class="eq-button eq-button--secondary" href="${itemUrl}${entry.PendingCount gt 0 ? '#stay-review' : ''}">
                                    ${entry.PendingCount gt 0 ? 'Xử lý bồi thường' : 'Mở bảng kê'}
                                </a>
                            </li>
                        </c:forEach>
                    </ul>
                </section>
                <%@ include file="stay-damage-rates.jspf" %>
            </c:when>
            <c:otherwise>
                <c:if test="${reviewer and not empty stay.waiting and (stay.Status eq 'confirmed' or stay.Status eq 'checked_in')}">
                    <details class="sc-panel"><summary>Duyệt khách đến muộn</summary>
                        <form method="post" class="sc-form" action="${chargeUrl}">
                            <%@ include file="stay-charge-token.jspf" %>
                            <input type="hidden" name="action" value="arrival_hold">
                            <select class="form-select" name="room" aria-label="Phòng chờ nhận" required>
                                <c:forEach var="r" items="${stay.waiting}"><option value="${r.BookingDetailID}">#${r.BookingDetailID} · <c:out value="${r.BookedRoomTypeName}"/> ${r.UntilLocal}</option></c:forEach>
                            </select>
                            <label>Giữ đến<input type="datetime-local" name="until" class="form-control" required></label>
                            <label>Giờ khách dự kiến đến và lý do<input class="form-control" name="reason" maxlength="250" required></label>
                            <button class="btn btn-primary">Duyệt giữ phòng</button>
                        </form>
                    </details>
                </c:if>
                <c:if test="${not empty stay.FolioReason}">
                    <p role="status">Tài chính còn mở · Phụ trách #${stay.FolioOwner} · Hạn ${stay.FolioDue} · <c:out value="${stay.FolioReason}"/></p>
                </c:if>
                <c:if test="${reviewer and (stay.Status eq 'completed' or stay.Status eq 'checked_out' or stay.Status eq 'checked_in')}">
                    <details class="sc-panel"><summary>Mở tài chính và nhận theo dõi</summary>
                        <form class="sc-form" method="post" action="${chargeUrl}">
                            <%@ include file="stay-charge-token.jspf" %>
                            <input type="hidden" name="action" value="folio_open">
                            <label>Lý do<input class="form-control" name="reason" required maxlength="300"></label>
                            <label>Hạn xử lý<input class="form-control" name="due" type="date" min="${today}" required></label>
                            <button class="btn btn-primary">Xác nhận</button>
                        </form>
                    </details>
                </c:if>
                <c:if test="${stay.ExtensionReview}">
                    <section class="sc-panel"><strong>Khoản gia hạn đã quá hạn giữ · Chưa ghi thu</strong>
                        <c:if test="${reviewer}">
                            <form class="sc-form" method="post" action="${chargeUrl}">
                                <%@ include file="stay-charge-token.jspf" %>
                                <input type="hidden" name="action" value="extension_resolved">
                                <label>Kết quả kiểm tra và chứng từ hoàn bên ngoài nếu có<input class="form-control" name="reason" required maxlength="500"></label>
                                <button class="btn btn-primary">Xác nhận đã xử lý ngoài hệ thống</button>
                            </form>
                        </c:if>
                    </section>
                </c:if>
                <c:forEach var="miss" items="${stay.missed}">
                    <section class="sc-panel">
                        <strong>Khách không đến · <c:out value="${miss.BookedRoomTypeName}"/> #${miss.BookingDetailID}</strong>
                        <p>Giá phòng trước điều chỉnh <ui:money amount="${miss.Gross}"/></p>
                        <c:choose>
                            <c:when test="${miss.MissedReduction ne null}">Đã giảm <ui:money amount="${miss.MissedReduction}"/></c:when>
                            <c:when test="${reviewer}">
                                <form method="post" class="sc-form" action="${chargeUrl}">
                                    <%@ include file="stay-charge-token.jspf" %>
                                    <input type="hidden" name="action" value="missed_review">
                                    <input type="hidden" name="room" value="${miss.BookingDetailID}">
                                    <label>Giảm theo chính sách (đ)<input type="number" name="price" min="0" step="1" max="${miss.Gross}" class="form-control" required></label>
                                    <label>Căn cứ tính tiền<input name="reason" class="form-control" maxlength="300" required></label>
                                    <button class="btn btn-primary">Chốt đối soát</button>
                                </form>
                            </c:when>
                            <c:otherwise>Chờ quản trị viên đối soát</c:otherwise>
                        </c:choose>
                    </section>
                </c:forEach>
                <dl class="sc-totals">
                    <div><dt>Tổng tiền đơn</dt><dd><ui:money amount="${stay.TotalPrice}"/></dd></div>
                    <div><dt>Đã thu sau hoàn</dt><dd><ui:money amount="${stay.Paid}"/></dd></div>
                    <div class="sc-totals-accent"><dt>${stay.refund gt 0 ? 'Được phép hoàn' : 'Còn phải thu'}</dt><dd><ui:money amount="${stay.refund gt 0 ? stay.refund : stay.remaining}"/></dd></div>
                </dl>
                <c:if test="${stay.awaitingRefund gt 0}">
                    <p class="alert alert-warning">Tiền dư chưa được duyệt hoàn · <ui:money amount="${stay.awaitingRefund}"/></p>
                </c:if>
                <c:if test="${not reviewer and stay.inHouse}">
                    <section class="sc-panel" aria-labelledby="sc-new-title">
                        <h2 id="sc-new-title">Ghi phát sinh</h2>
                        <div class="sc-actions" data-stay-actions>
                            <details>
                                <summary>Dịch vụ</summary>
                                <form class="sc-form" method="post" action="${chargeUrl}" data-stay-price>
                                    <%@ include file="stay-charge-token.jspf" %>
                                    <input type="hidden" name="action" value="service">
                                    <label class="sc-field sc-wide">Tên dịch vụ
                                        <input class="form-control" name="title" maxlength="250" placeholder="Ví dụ: Minibar" required>
                                    </label>
                                    <c:set var="roomRequired" value="${false}"/>
                                    <%@ include file="stay-charge-room.jspf" %>
                                    <label class="sc-field">Số lượng<input class="form-control" type="number" name="quantity" min="1" max="1000" value="1" required></label>
                                    <label class="sc-field">Đơn giá (đ)<input class="form-control" type="number" name="price" min="1" max="1000000000" step="1" required></label>
                                    <div class="sc-submit sc-wide"><output aria-live="polite" data-stay-total>0 đ</output><button class="btn btn-primary">Ghi phí dịch vụ</button></div>
                                </form>
                            </details>
                            <details>
                                <summary>Thuê thiết bị</summary>
                                <form class="sc-form" method="post" action="${chargeUrl}" data-stay-price>
                                    <%@ include file="stay-charge-token.jspf" %>
                                    <input type="hidden" name="action" value="rental">
                                    <label class="sc-field sc-wide">Thiết bị
                                        <select class="form-select" name="equipment" required>
                                            <option value="">Chọn thiết bị</option>
                                            <c:forEach var="equipment" items="${equipment}">
                                                <option value="${equipment.id}:${equipment.dailyPrice}"><c:out value="${equipment.name}"/> · <c:out value="${equipment.dailyPrice.stripTrailingZeros().toPlainString()}"/> đ/ngày</option>
                                            </c:forEach>
                                        </select>
                                    </label>
                                    <c:set var="roomRequired" value="${true}"/>
                                    <%@ include file="stay-charge-room.jspf" %>
                                    <label class="sc-field">Số lượng<input class="form-control" type="number" name="quantity" min="1" max="1000" value="1" required></label>
                                    <label class="sc-field">Ngày bắt đầu<input class="form-control" type="date" name="start" min="${today}" value="${today}" required></label>
                                    <label class="sc-field">Ngày kết thúc<input class="form-control" type="date" name="end" min="${today}" required></label>
                                    <div class="sc-submit sc-wide"><output aria-live="polite" data-stay-total>0 đ</output><button class="btn btn-primary">Xác nhận thuê</button></div>
                                </form>
                            </details>
                        </div>
                    </section>
                </c:if>
                <c:if test="${not reviewer and stay.canReportDamage and not empty stay.rooms}">
                    <%@ include file="stay-damage-report.jspf" %>
                </c:if>
                <section class="sc-panel sc-ledger" aria-labelledby="sc-ledger-title">
                    <h2 id="sc-ledger-title">Bảng kê phụ phí</h2>
                    <c:set var="hasAdjustable" value="${false}"/>
                    <c:set var="hasReviewable" value="${false}"/>
                    <c:set var="hasReleasable" value="${false}"/>
                    <c:choose>
                        <c:when test="${empty stay.items and empty stay.otherCharges and empty stay.rentals}">
                            <p class="sc-empty">Chưa có khoản phát sinh.</p>
                        </c:when>
                        <c:otherwise>
                            <div class="sc-ledger-scroll" tabindex="0" role="region" aria-labelledby="sc-ledger-title">
                                <table class="sc-ledger-table">
                                    <thead>
                                        <tr>
                                            <th scope="col">Khoản mục</th>
                                            <th scope="col">Phòng</th>
                                            <th scope="col">Số lượng × Đơn giá</th>
                                            <th scope="col">Thời gian ghi</th>
                                            <th scope="col" class="sc-ledger-amount">Thành tiền</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <c:forEach var="line" items="${stay.items}">
                                            <c:if test="${reviewer and line.Status eq 'pending'}"><c:set var="hasReviewable" value="${true}"/></c:if>
                                            <c:if test="${reviewer and stay.Status ne 'completed' and line.Status eq 'posted' and line.Kind ne 'adjustment' and line.Kind ne 'extension'
                                                and (line.Balance gt 0 or (line.Kind eq 'rental' and not line.StockReleased))}">
                                                <c:set var="hasAdjustable" value="${true}"/>
                                                <c:if test="${line.Kind eq 'rental' and not line.StockReleased}"><c:set var="hasReleasable" value="${true}"/></c:if>
                                            </c:if>
                                            <tr>
                                                <th scope="row">
                                                    <span class="sc-ledger-title"><c:out value="${line.Title}"/></span>
                                                    <span class="sc-ledger-type">
                                                        <c:choose>
                                                            <c:when test="${line.Kind eq 'extra_guest'}">Phụ thu khách</c:when>
                                                            <c:when test="${line.Kind eq 'extension'}">Gia hạn</c:when>
                                                            <c:when test="${line.Kind eq 'service'}">Dịch vụ</c:when>
                                                            <c:when test="${line.Kind eq 'rental'}">Thuê thiết bị</c:when>
                                                            <c:when test="${line.Kind eq 'damage'}">Hư hỏng / mất</c:when>
                                                            <c:otherwise>Điều chỉnh giảm</c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                    <c:if test="${line.Kind eq 'rental'}">
                                                        <span class="sc-ledger-caption">${line.RentalFrom} – ${line.RentalTo}<c:if test="${line.StockReleased}"> · Đã trả tồn kho</c:if></span>
                                                    </c:if>
                                                    <c:if test="${not empty line.Note}"><span class="sc-ledger-caption"><c:out value="${line.Note}"/></span></c:if>
                                                    <c:if test="${not empty line.CancelReason}">
                                                        <span class="sc-ledger-caption">Lý do · <c:out value="${line.CancelReason}"/></span>
                                                    </c:if>
                                                    <c:if test="${not empty line.ReviewNote}">
                                                        <span class="sc-ledger-caption"><c:out value="${line.ReviewNote}"/></span>
                                                        <c:if test="${not empty line.ReviewedAt}">
                                                            <span class="sc-ledger-caption"><c:out value="${line.ReviewedBy}"/> · <c:out value="${line.ReviewedAt}"/></span>
                                                        </c:if>
                                                    </c:if>
                                                </th>
                                                <td class="sc-ledger-room">${empty line.RoomNumber ? 'Toàn đơn' : '#'}${line.RoomNumber}</td>
                                                <td class="sc-ledger-price">
                                                    <c:choose>
                                                        <c:when test="${line.Kind eq 'extra_guest' or line.Kind eq 'extension' or line.Kind eq 'service' or line.Kind eq 'rental' or (line.Kind eq 'damage' and line.Status eq 'posted')}">
                                                            ${line.Quantity} × <ui:money amount="${line.UnitPrice}"/>${line.Kind eq 'rental' ? '/ngày' : ''}
                                                        </c:when>
                                                        <c:when test="${line.Kind eq 'damage'}">${line.Quantity}</c:when>
                                                        <c:otherwise>—</c:otherwise>
                                                    </c:choose>
                                                </td>
                                                <td class="sc-ledger-time">
                                                    <c:out value="${line.RecordedAt}"/>
                                                    <span class="sc-ledger-caption"><c:out value="${line.RecordedBy}"/></span>
                                                </td>
                                                <td class="sc-ledger-amount">
                                                    <c:choose>
                                                        <c:when test="${line.Status eq 'pending'}"><span class="sc-status">${empty line.DisputedAt ? 'Chờ xác minh' : 'Tranh chấp'}</span>
                                                        <c:if test="${line.UnitPrice gt 0}"><small>Đề xuất ${line.Quantity} × <ui:money amount="${line.UnitPrice}"/></small></c:if>
                                                        <c:out value="${line.GuestResponse}"/>
                                                        <c:if test="${reviewer}">
                                                            <a class="eq-button eq-button--secondary" href="#stay-review" data-review-case="${line.ChargeID}">Xử lý</a>
                                                        </c:if>
                                                        <c:if test="${not reviewer and empty line.DisputedAt}">
                                                            <details><summary>Ghi tranh chấp</summary>
                                                                <form method="post" action="${chargeUrl}">
                                                                    <%@ include file="stay-charge-token.jspf" %>
                                                                    <input type="hidden" name="action" value="dispute">
                                                                    <input type="hidden" name="chargeId" value="${line.ChargeID}">
                                                                    <input class="form-control" name="response" aria-label="Phản hồi của khách" required maxlength="250">
                                                                    <button class="btn btn-outline-primary">Ghi nhận</button>
                                                                </form>
                                                            </details>
                                                        </c:if></c:when>
                                                        <c:when test="${line.Status eq 'rejected'}"><span class="sc-ledger-type">Không thu phí</span></c:when>
                                                        <c:otherwise>
                                                            <strong class="${line.Kind eq 'adjustment' ? 'sc-ledger-credit' : ''}"><ui:money amount="${line.Amount}"/></strong>
                                                            <c:if test="${line.Kind eq 'extension'}">
                                                                <c:if test="${not empty line.ExtensionRequestType}">
                                                                    <span class="sc-ledger-caption">
                                                                        ${line.ExtensionRequestType eq 'refund' ? 'Hoàn tiền' : 'Giảm phí'} · <ui:money amount="${line.ExtensionRequestAmount}"/> ·
                                                                        ${line.CancelState eq 'pending' ? 'Chờ duyệt' : (line.CancelState eq 'approved' ? 'Đã duyệt' : 'Đã từ chối')}
                                                                    </span>
                                                                    <c:if test="${reviewer and line.CancelState eq 'pending'}">
                                                                        <a href="${chargeUrl}?tab=exceptions#cancel-${line.ChargeID}">Xem yêu cầu</a>
                                                                    </c:if>
                                                                </c:if>
                                                                <c:if test="${not reviewer and (stay.inHouse or stay.Status eq 'checked_out')}">
                                                                    <c:set var="cancelNow" value="${stay.inHouse and line.canCancel and line.Balance eq line.Amount}"/>
                                                                    <c:set var="requestReduction" value="${line.started and line.Balance gt 0}"/>
                                                                    <c:set var="retryRefund" value="${line.ExtensionRequestType eq 'refund' and line.CancelState eq 'rejected' and stay.awaitingRefund gt 0}"/>
                                                                    <c:choose>
                                                                        <c:when test="${not stay.cancelReview}">
                                                                            <small>Cần cập nhật extension_finance_review.sql.</small>
                                                                        </c:when>
                                                                        <c:when test="${line.CancelState ne 'pending' and (cancelNow or requestReduction or retryRefund)}">
                                                                            <c:set var="extensionActionLabel" value="${cancelNow ? 'Hủy gia hạn' : (retryRefund ? 'Gửi lại yêu cầu hoàn' : 'Đề nghị giảm phí')}"/>
                                                                            <button type="button" class="sc-extension-open" aria-haspopup="dialog"
                                                                                    aria-controls="extension-action-${line.ChargeID}">${extensionActionLabel}</button>
                                                                            <dialog class="sc-extension-dialog" id="extension-action-${line.ChargeID}"
                                                                                    aria-labelledby="extension-title-${line.ChargeID}">
                                                                                <h3 id="extension-title-${line.ChargeID}">${extensionActionLabel}</h3>
                                                                                <p><c:out value="${line.Title}"/></p>
                                                                                <form method="post" action="${chargeUrl}">
                                                                                    <%@ include file="stay-charge-token.jspf" %>
                                                                                    <input type="hidden" name="chargeId" value="${line.ChargeID}">
                                                                                    <c:choose>
                                                                                        <c:when test="${cancelNow}">
                                                                                            <input type="hidden" name="action" value="extension_cancel_now">
                                                                                            <input type="hidden" name="amount" value="${stay.TotalPrice}">
                                                                                            <input type="hidden" name="expectedCredit" value="${line.refundOnCancel}">
                                                                                            <dl>
                                                                                                <div><dt>Ngày trả sau hủy</dt><dd>${line.originalDate}</dd></div>
                                                                                                <div><dt>Tổng đơn sau hủy</dt><dd><ui:money amount="${line.afterCancel}"/></dd></div>
                                                                                            </dl>
                                                                                            <c:if test="${line.refundOnCancel gt 0}">
                                                                                                <div class="sc-refund-note">Gửi duyệt hoàn <b><ui:money amount="${line.refundOnCancel}"/></b></div>
                                                                                            </c:if>
                                                                                        </c:when>
                                                                                        <c:when test="${retryRefund}">
                                                                                            <input type="hidden" name="action" value="extension_resend">
                                                                                            <input type="hidden" name="version" value="${line.CancelRequestKey}">
                                                                                        </c:when>
                                                                                        <c:otherwise>
                                                                                            <input type="hidden" name="action" value="extension_reduce">
                                                                                            <label>Số tiền giảm (đ)<input class="form-control" type="number" name="amount" min="1" max="${line.Balance}" step="1" required></label>
                                                                                        </c:otherwise>
                                                                                    </c:choose>
                                                                                    <label>${cancelNow ? 'Lý do hủy' : 'Lý do'}<input class="form-control" name="reason" required maxlength="250"></label>
                                                                                    <div class="sc-extension-actions">
                                                                                        <button type="button" data-extension-close>Quay lại</button>
                                                                                        <button type="submit">${cancelNow ? 'Xác nhận hủy' : 'Gửi yêu cầu'}</button>
                                                                                    </div>
                                                                                </form>
                                                                            </dialog>
                                                                        </c:when>
                                                                    </c:choose>
                                                                </c:if>
                                                            </c:if>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </td>
                                            </tr>
                                        </c:forEach>
                                        <c:forEach var="rental" items="${stay.rentals}">
                                            <c:if test="${rental.Prebooked eq 1}">
                                                <tr>
                                                    <th scope="row"><span class="sc-ledger-title"><c:out value="${rental.Title}"/></span><span class="sc-ledger-type">Thuê lúc đặt</span></th>
                                                    <td class="sc-ledger-room">#${rental.RoomNumber}</td><td>${rental.Quantity} chiếc</td><td>—</td>
                                                    <td class="sc-ledger-amount"><strong><ui:money amount="${rental.Amount}"/></strong></td>
                                                </tr>
                                            </c:if>
                                        </c:forEach>
                                        <c:forEach var="existing" items="${stay.otherCharges}">
                                            <tr>
                                                <th scope="row"><span class="sc-ledger-title"><c:out value="${existing.Title}"/></span></th>
                                                <td>—</td><td>—</td><td>—</td><td class="sc-ledger-amount"><strong><ui:money amount="${existing.Amount}"/></strong></td>
                                            </tr>
                                        </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:otherwise>
                    </c:choose>
                    <c:if test="${hasAdjustable}">
                        <div class="sc-ledger-action">
                            <h3>Điều chỉnh giảm</h3>
                            <form class="sc-form" method="post" action="${chargeUrl}" data-stay-adjust>
                                <%@ include file="stay-charge-token.jspf" %>
                                <input type="hidden" name="action" value="adjust">
                                <label class="sc-field">Khoản cần điều chỉnh
                                    <select class="form-select" name="chargeId" required>
                                        <option value="">Chọn khoản</option>
                                        <c:forEach var="line" items="${stay.items}">
                                            <c:if test="${line.Status eq 'posted' and line.Kind ne 'adjustment' and line.Kind ne 'extension' and (line.Balance gt 0 or (line.Kind eq 'rental' and not line.StockReleased))}">
                                                <option value="${line.ChargeID}" data-balance="${line.Balance}" data-release="${line.Kind eq 'rental' and not line.StockReleased}"><c:out value="${line.Title}"/> · ${empty line.RoomNumber ? 'Toàn đơn' : '#'}${line.RoomNumber} · <c:out value="${line.RecordedAt}"/></option>
                                            </c:if>
                                        </c:forEach>
                                    </select>
                                </label>
                                <label class="sc-field">Số tiền giảm (đ)<input class="form-control" name="price" type="number" min="0" step="1" required></label>
                                <label class="sc-field sc-wide">Lý do<input class="form-control" name="note" maxlength="500" required></label>
                                <c:if test="${hasReleasable}">
                                    <label class="sc-wide"><input class="form-check-input" type="checkbox" name="release" value="yes">
                                        Hủy lần thuê và trả tồn kho thiết bị chưa giao</label>
                                </c:if>
                                <div class="sc-submit sc-wide"><button class="btn btn-primary">Lưu điều chỉnh</button></div>
                            </form>
                        </div>
                    </c:if>
                    <c:if test="${hasReviewable}">
                        <div id="stay-review" class="sc-ledger-action eq-review">
                            <div class="eq-section-heading">
                                <div><h3>Duyệt bồi thường</h3></div>
                            </div>
                            <c:if test="${not empty reviewForm and not empty message}">
                                <div class="eq-notice eq-notice--error" role="alert"><c:out value="${message}"/></div>
                            </c:if>
                            <form class="sc-form" method="post" action="${chargeUrl}" data-stay-review data-eq-validate>
                                <%@ include file="stay-charge-token.jspf" %>
                                <input type="hidden" name="action" value="review">
                                <div class="sc-wide eq-notice eq-notice--error" data-eq-errors role="alert" tabindex="-1" hidden></div>
                                <label class="eq-field">Sự cố
                                    <select name="chargeId" required>
                                        <option value="">Chọn sự cố</option>
                                        <c:forEach var="line" items="${stay.items}">
                                            <c:if test="${line.Status eq 'pending'}">
                                                <option value="${line.ChargeID}" data-quantity="${line.Quantity}" data-cap="${line.EquipmentDamageCap}"
                                                        data-proposed="${line.UnitPrice.stripTrailingZeros().toPlainString()}" data-note="<c:out value='${line.Note}'/>"
                                                        ${reviewForm.chargeId eq line.ChargeID.toString() ? 'selected' : ''}>
                                                    <c:out value="${line.Title}"/> × ${line.Quantity} · ${empty line.RoomNumber ? 'Chưa có số phòng' : line.RoomNumber}
                                                </option>
                                            </c:if>
                                        </c:forEach>
                                    </select>
                                </label>
                                <label class="eq-field">Quyết định
                                    <select name="decision" required>
                                        <option value="">Chọn cách xử lý</option>
                                        <option value="approve" ${reviewForm.decision eq 'approve' ? 'selected' : ''}>Duyệt bồi thường</option>
                                        <option value="reject" ${reviewForm.decision eq 'reject' ? 'selected' : ''}>Đóng, không thu</option>
                                    </select>
                                </label>
                                <div class="eq-review-context sc-wide" data-review-context hidden></div>
                                <label class="eq-field" data-review-approve>Đơn giá duyệt mỗi chiếc (₫)
                                    <input name="price" type="number" min="1" max="1000000000" step="1" value="<c:out value='${reviewForm.price}'/>">
                                </label>
                                <label class="eq-field sc-wide">Lý do
                                    <input name="note" maxlength="500" value="<c:out value='${reviewForm.note}'/>" required>
                                </label>
                                <label class="sc-wide" data-review-approve>
                                    <input type="checkbox" class="form-check-input" name="notified" value="yes" ${reviewForm.notified eq 'yes' ? 'checked' : ''}>
                                    Đã thông báo căn cứ và số tiền cho khách
                                </label>
                                <div class="sc-submit sc-wide">
                                    <output aria-label="Tổng bồi thường" aria-live="polite" data-review-total hidden></output>
                                    <button class="eq-button eq-button--primary">Lưu quyết định</button>
                                </div>
                            </form>
                        </div>
                    </c:if>
                </section>
                <c:if test="${not empty stay.refunds or (not reviewer and (stay.refund gt 0 or stay.canCollectAfterDeparture))}">
                    <section class="sc-panel" aria-labelledby="sc-settlement-title">
                        <h2 id="sc-settlement-title">Thu / hoàn tại quầy</h2>
                        <c:forEach var="refund" items="${stay.refunds}">
                            <div class="sc-line sc-line-heading">
                                <div><strong>Đã hoàn</strong><small><c:out value="${refund.RecordedAt}"/> · ${refund.Method eq 'e_wallet' ? 'Ví khách hàng' : (refund.Method eq 'cash' ? 'Tiền mặt' : 'Chuyển khoản')}</small></div>
                                <strong><ui:money amount="${refund.Amount}"/></strong>
                            </div>
                        </c:forEach>
                        <c:if test="${not reviewer and (stay.refund gt 0 or stay.canCollectAfterDeparture)}">
                            <form class="sc-form sc-settlement" method="post" action="${chargeUrl}" data-stay-settlement>
                                <%@ include file="stay-charge-token.jspf" %>
                                <input type="hidden" name="action" value="${stay.refund gt 0 ? 'refund' : 'collect'}">
                                <input type="hidden" name="expected" value="${stay.refund gt 0 ? stay.refund : stay.remaining}">
                                <label class="sc-field">Phương thức
                                    <select class="form-select" name="method">
                                        <c:if test="${stay.refund gt 0 and stay.canRefundToWallet}"><option value="e_wallet">Ví khách hàng</option></c:if>
                                        <option value="cash">Tiền mặt</option>
                                        <option value="bank_transfer">Chuyển khoản</option>
                                    </select>
                                </label>
                                <label class="sc-field">Mã giao dịch ngân hàng<input class="form-control" name="reference" maxlength="100"></label>
                                <div class="sc-submit sc-wide">
                                    <strong><ui:money amount="${stay.refund gt 0 ? stay.refund : stay.remaining}"/></strong>
                                    <button class="btn btn-primary" data-settlement-submit
                                            data-manual-label="${stay.refund gt 0 ? 'Xác nhận đã hoàn tiền' : 'Xác nhận đã thu bồi thường'}">${stay.refund gt 0 and stay.canRefundToWallet ? 'Hoàn vào ví' : (stay.refund gt 0 ? 'Xác nhận đã hoàn tiền' : 'Xác nhận đã thu bồi thường')}</button>
                                </div>
                                <small class="sc-wide" data-settlement-hint>${stay.refund gt 0 and stay.canRefundToWallet ? 'Tiền sẽ được cộng vào ví của khách hàng trên đơn.' : 'Xác nhận sau khi đã thu hoặc chi tiền thực tế.'}</small>
                            </form>
                        </c:if>
                    </section>
                </c:if>
            </c:otherwise>
        </c:choose>
    </main>
    <%@ include file="/WEB-INF/include/footer.jsp" %>
</div>
<script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
</body>
</html>
