<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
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
    <link rel="stylesheet" href="<c:url value='/assets/css/stay-charges.css?v=4'/>">
    <script defer src="<c:url value='/assets/js/stay-charges.js?v=3'/>"></script>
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
        <header class="sc-page-heading">
            <h1>Phụ phí lưu trú <c:if test="${not empty bookingId}"><span>#${bookingId}</span></c:if></h1>
            <a class="btn btn-outline-secondary" href="${backUrl}">${reviewer ? 'Quay lại' : 'Chi tiết đặt phòng'}</a>
        </header>
        <c:if test="${not empty message}"><p class="alert alert-info" role="status"><c:out value="${message}"/></p></c:if>
        <c:choose>
            <c:when test="${stay.unavailable or queue.unavailable}">
                <p class="alert alert-warning" role="alert">Cần chạy migration stay_charges.sql để mở bảng kê.</p>
            </c:when>
            <c:when test="${reviewer and empty bookingId}">
                <section class="sc-panel" aria-labelledby="sc-review-title">
                    <div class="sc-panel-heading">
                        <h2 id="sc-review-title">Sự cố chờ xử lý</h2>
                        <form method="get" action="${chargeUrl}" class="sc-lookup">
                            <input class="form-control" name="bookingId" type="number" min="1" placeholder="Mã đơn" aria-label="Mã đơn" required>
                            <button class="btn btn-outline-primary">Mở bảng kê</button>
                        </form>
                    </div>
                    <c:if test="${empty queue.cases}"><p class="sc-empty">Không có sự cố chờ xử lý.</p></c:if>
                    <ul class="sc-queue">
                        <c:forEach var="entry" items="${queue.cases}">
                            <c:url var="itemUrl" value="/stay-charges"><c:param name="bookingId" value="${entry.BookingID}"/></c:url>
                            <li><strong>Đơn #${entry.BookingID}</strong><a class="btn btn-outline-primary" href="${itemUrl}">Xem sự cố</a></li>
                        </c:forEach>
                    </ul>
                </section>
            </c:when>
            <c:otherwise>
                <dl class="sc-totals">
                    <div><dt>Tổng tiền đơn</dt><dd><ui:money amount="${stay.TotalPrice}"/></dd></div>
                    <div><dt>Đã thu sau hoàn</dt><dd><ui:money amount="${stay.Paid}"/></dd></div>
                    <div class="sc-totals-accent"><dt>${stay.refund gt 0 ? 'Cần hoàn' : 'Còn phải thu'}</dt><dd><ui:money amount="${stay.refund gt 0 ? stay.refund : stay.remaining}"/></dd></div>
                </dl>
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
                            <details>
                                <summary>Hư hỏng / mất</summary>
                                <form class="sc-form" method="post" action="${chargeUrl}" data-stay-damage>
                                    <%@ include file="stay-charge-token.jspf" %>
                                    <input type="hidden" name="action" value="damage">
                                    <%@ include file="stay-charge-room.jspf" %>
                                    <label class="sc-field">Thiết bị đã thuê
                                        <select class="form-select" name="rentedEquipment">
                                            <option value="">Vật dụng khác</option>
                                            <c:forEach var="rental" items="${stay.rentals}">
                                                <option value="${rental.EquipmentID}" data-room="${rental.BookingDetailID}"><c:out value="${rental.Title}"/> · #${rental.RoomNumber}</option>
                                            </c:forEach>
                                        </select>
                                    </label>
                                    <label class="sc-field sc-wide" data-stay-item>Tên vật dụng<input class="form-control" name="title" maxlength="250"></label>
                                    <label class="sc-field sc-wide">Tình trạng và căn cứ xác minh<input class="form-control" name="note" maxlength="500" placeholder="Mô tả hoặc mã biên bản" required></label>
                                    <div class="sc-submit sc-wide"><button class="btn btn-primary">Gửi xác minh</button></div>
                                </form>
                            </details>
                        </div>
                    </section>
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
                                            <c:if test="${(reviewer or stay.inHouse) and line.Status eq 'posted' and line.Kind ne 'adjustment'
                                                and (line.Balance gt 0 or (line.Kind eq 'rental' and not line.StockReleased))}">
                                                <c:set var="hasAdjustable" value="${true}"/>
                                                <c:if test="${line.Kind eq 'rental' and not line.StockReleased}"><c:set var="hasReleasable" value="${true}"/></c:if>
                                            </c:if>
                                            <tr>
                                                <th scope="row">
                                                    <span class="sc-ledger-title"><c:out value="${line.Title}"/></span>
                                                    <span class="sc-ledger-type">
                                                        <c:choose>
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
                                                    <c:if test="${not empty line.ReviewNote}">
                                                        <span class="sc-ledger-caption"><c:out value="${line.ReviewNote}"/></span>
                                                        <span class="sc-ledger-caption"><c:out value="${line.ReviewedBy}"/> · <c:out value="${line.ReviewedAt}"/></span>
                                                    </c:if>
                                                </th>
                                                <td class="sc-ledger-room">${empty line.RoomNumber ? 'Toàn đơn' : '#'}${line.RoomNumber}</td>
                                                <td class="sc-ledger-price">
                                                    <c:choose>
                                                        <c:when test="${line.Kind eq 'service' or line.Kind eq 'rental'}">
                                                            ${line.Quantity} × <ui:money amount="${line.UnitPrice}"/>${line.Kind eq 'rental' ? '/ngày' : ''}
                                                        </c:when>
                                                        <c:otherwise>—</c:otherwise>
                                                    </c:choose>
                                                </td>
                                                <td class="sc-ledger-time">
                                                    <c:out value="${line.RecordedAt}"/>
                                                    <span class="sc-ledger-caption"><c:out value="${line.RecordedBy}"/></span>
                                                </td>
                                                <td class="sc-ledger-amount">
                                                    <c:choose>
                                                        <c:when test="${line.Status eq 'pending'}"><span class="sc-status">Chờ xác minh</span></c:when>
                                                        <c:when test="${line.Status eq 'rejected'}"><span class="sc-ledger-type">Đã đóng</span></c:when>
                                                        <c:otherwise>
                                                            <strong class="${line.Kind eq 'adjustment' ? 'sc-ledger-credit' : ''}"><ui:money amount="${line.Amount}"/></strong>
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
                                            <c:if test="${line.Status eq 'posted' and line.Kind ne 'adjustment' and (line.Balance gt 0 or (line.Kind eq 'rental' and not line.StockReleased))}">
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
                        <div class="sc-ledger-action">
                            <h3>Xử lý sự cố</h3>
                            <form class="sc-form" method="post" action="${chargeUrl}" data-stay-review>
                                <%@ include file="stay-charge-token.jspf" %>
                                <input type="hidden" name="action" value="review">
                                <label class="sc-field">Sự cố
                                    <select class="form-select" name="chargeId" required>
                                        <option value="">Chọn sự cố</option>
                                        <c:forEach var="line" items="${stay.items}">
                                            <c:if test="${line.Status eq 'pending'}">
                                                <option value="${line.ChargeID}"><c:out value="${line.Title}"/> · #${line.RoomNumber} · <c:out value="${line.RecordedAt}"/></option>
                                            </c:if>
                                        </c:forEach>
                                    </select>
                                </label>
                                <label class="sc-field">Quyết định<select class="form-select" name="decision" required>
                                    <option value="reject">Đóng, không thu</option><option value="approve">Duyệt bồi thường</option>
                                </select></label>
                                <label class="sc-field" data-review-approve>Số tiền (đ)<input class="form-control" name="price" type="number" min="1" max="1000000000" step="1"></label>
                                <label class="sc-field sc-wide">Lý do<input class="form-control" name="note" maxlength="500" required></label>
                                <label class="sc-wide" data-review-approve><input type="checkbox" class="form-check-input" name="notified" value="yes"> Đã thông báo căn cứ và số tiền cho khách</label>
                                <div class="sc-submit sc-wide"><button class="btn btn-primary">Lưu quyết định</button></div>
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
