<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!doctype html>
<html lang="vi" class="stay-page wallet-checkout-root">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Thanh toán đặt phòng | Luxe Escape</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/wallet-booking-payment.css?v=8'/>">
</head>
<body class="body-wrapper wallet-checkout-page">
<%@ include file="../include/header.jsp" %>
<fmt:setLocale value="vi_VN" scope="page"/>
<c:set var="activeQr" value="${checkoutStarted && not empty topUp && paymentState == 'pending'}"/>
<c:url var="historyUrl" value="/history">
    <c:param name="view" value="bookings"/>
    <c:param name="paidBookingId" value="${checkout.bookingId}"/>
</c:url>
<c:set var="shortfallDisplay" value="${walletDue > checkout.balance ? walletDue - checkout.balance : 0}"/>
<c:set var="balanceAfterDisplay" value="${checkout.balance + topUp.amount - walletDue}"/>
<main class="wc-shell" id="wallet-booking-checkout"
      data-page-url="<c:out value='${walletPageUrl}'/>"
      data-poll="${activeQr}" data-expires="${expiresEpochMs}">
    <nav class="wc-topbar" aria-label="Điều hướng thanh toán">
        <a class="wc-back" href="<c:url value='/history?view=bookings'/>"><span aria-hidden="true">←</span> Lịch sử đặt phòng</a>
        <span class="wc-booking-tag">Đặt phòng <strong>#${checkout.bookingId}</strong></span>
    </nav>
    <c:if test="${paymentState != 'paid'}">
    <header class="wc-heading">
        <div class="wc-heading-copy">
        <p class="wc-eyebrow">LUXE ESCAPE</p>
        <h1>Hoàn tất thanh toán</h1>
        <p>${activeQr ? 'Nạp thêm vào ví. Đặt phòng sẽ được thanh toán tự động khi tiền về.' : 'Kiểm tra số dư ví và xác nhận khoản thanh toán của bạn.'}</p>
        </div>
        <c:if test="${activeQr}">
            <ol class="wc-progress" aria-label="Quy trình thanh toán tự động">
                <li class="wc-progress-current" aria-current="step"><span class="wc-progress-marker" aria-hidden="true">1</span><span>Quét mã nạp tiền</span></li>
                <li><span class="wc-progress-marker" aria-hidden="true">2</span><span>Hệ thống xác nhận</span></li>
                <li><span class="wc-progress-marker" aria-hidden="true">3</span><span>Tự động thanh toán đặt phòng</span></li>
            </ol>
        </c:if>
    </header>
    <section class="wc-card" aria-label="Thanh toán đặt phòng">
        <c:choose>
            <c:when test="${activeQr}">
                <div class="wc-checkout-grid">
                    <div class="wc-scan">
                        <div class="wc-scan-heading"><svg class="wc-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><rect x="6" y="2" width="12" height="20" rx="2"/><path d="M10 18h4"/></svg><span>Quét mã bằng ứng dụng ngân hàng</span></div>
                        <h2>Nạp tiền vào ví</h2>
                        <p class="wc-scan-description">Mở ứng dụng ngân hàng và quét mã bên dưới.</p>
                        <c:choose><c:when test="${paymentConfigured}">
                            <div class="wc-qr-frame">
                                            <c:choose><c:when test="${not empty walletQrPayload}">
                                                <div id="wallet-booking-qr" data-payload="<c:out value='${walletQrPayload}'/>" role="img" aria-label="Mã QR nạp tiền thanh toán đặt phòng"></div>
                                                <p id="wallet-qr-fallback" hidden>Không hiển thị được QR. Vui lòng mở trang payOS bên dưới.</p>
                                            </c:when><c:otherwise><p>QR đang được cập nhật.<br>Bạn có thể mở trang payOS bên dưới.</p></c:otherwise></c:choose>
                                        </div>
                                        <div class="wc-qr-caption"><span class="wc-qr-mark" aria-hidden="true">▦</span> VietQR <span>Chuyển khoản nhanh 24/7</span></div>
                                        <c:if test="${not empty topUp.checkoutUrl}"><a class="wc-button wc-button-secondary wc-hosted" href="<c:out value='${topUp.checkoutUrl}'/>">Mở trang thanh toán payOS <span aria-hidden="true">↗</span></a></c:if>
</c:when><c:otherwise><p class="wc-notice" role="status">Chưa thể tạo QR nạp tiền. Vui lòng thử lại sau.</p></c:otherwise></c:choose>
                        <div class="wc-timer-box"><svg class="wc-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg><span class="wc-timer-label">Mã QR còn hiệu lực</span>
                            <strong id="wallet-booking-clock" role="timer" aria-label="Thời gian thanh toán còn lại">--:--</strong>
                        </div>
                        <span class="wc-expiry">Hết hạn lúc <c:out value="${walletExpiryText}"/></span>
                        <div class="wc-waiting" data-connection="waiting"><span class="wc-status-spinner" aria-hidden="true"></span><span id="wallet-booking-status" role="status">Đang chờ xác minh tiền nạp…</span></div>
                    </div>
                    <div class="wc-amount-panel">
                        <div class="wc-amount-label"><span>Số tiền cần nạp</span><span class="wc-provider">VietQR <span> / payOS</span></span></div>
                        <span id="wc-amount" hidden>${topUp.amount}</span>
                        <div class="wc-topup-total"><strong><fmt:formatNumber value="${topUp.amount}" maxFractionDigits="0"/><small>đ</small></strong>
                            <button class="wc-copy wc-copy-amount" type="button" data-copy-field="wc-amount" aria-label="Sao chép số tiền" hidden><svg class="wc-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><rect x="4" y="7" width="13" height="15" rx="2"/><path d="M8 3h10a3 3 0 0 1 3 3v11"/></svg><span class="wc-copy-label">Sao chép</span></button></div>
                        <p class="wc-amount-caption">Nạp tối thiểu 2.000đ. Tiền dư được giữ trong ví.</p>
                    </div>
                    <div class="wc-manual">
                        <div class="wc-manual-heading"><h2>Thông tin chuyển khoản</h2><span>Hoặc nhập thủ công</span></div>
                                        <c:choose><c:when test="${not empty walletAccountNumber && not empty walletTransferDescription}">
                                            <dl class="wc-bank-details">
                                                <c:if test="${not empty walletBankBin}"><div><dt>Ngân hàng thụ hưởng</dt><dd class="wc-bank-name">
                                                    <c:choose><c:when test="${walletBankBin == '970422'}"><span class="wc-bank-badge">MB</span> MB Bank (Ngân hàng Quân đội)</c:when>
                                                        <c:otherwise>Ngân hàng BIN <c:out value="${walletBankBin}"/></c:otherwise></c:choose>
                                                </dd></div></c:if>
                                                <c:if test="${not empty walletAccountName}"><div><dt>Chủ tài khoản</dt><dd><c:out value="${walletAccountName}"/></dd></div></c:if>
                                                <div><dt>Số tài khoản</dt><dd><span id="wc-account"><c:out value="${walletAccountNumber}"/></span>
                                                    <button class="wc-copy wc-copy-account" type="button" data-copy-field="wc-account" aria-label="Sao chép số tài khoản" hidden><svg class="wc-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><rect x="4" y="7" width="13" height="15" rx="2"/><path d="M8 3h10a3 3 0 0 1 3 3v11"/></svg><span class="wc-copy-label">Sao chép</span></button></dd></div>

                                                <div class="wc-description-row"><dt>Nội dung chuyển khoản</dt><dd><div class="wc-description-content"><code id="wc-description" aria-describedby="wc-description-note"><c:out value="${walletTransferDescription}"/></code>
                                                    <span id="wc-description-note">Vui lòng nhập chính xác nội dung này để hệ thống tự động nhận diện</span></div>
                                                    <button class="wc-copy" type="button" data-copy-field="wc-description" aria-label="Sao chép nội dung chuyển khoản" hidden><svg class="wc-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><rect x="4" y="7" width="13" height="15" rx="2"/><path d="M8 3h10a3 3 0 0 1 3 3v11"/></svg><span class="wc-copy-label">Sao chép</span></button></dd></div>
                                            </dl>
                                            <p class="wc-transfer-hint"><svg class="wc-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M10.3 3.7a2 2 0 0 1 3.4 0l8 14A2 2 0 0 1 20 21H4a2 2 0 0 1-1.7-3.3Z"/><path d="M12 8v5m0 3v1" fill="none" stroke="#fff7ed" stroke-width="2" stroke-linecap="round"/></svg><span>Chuyển đúng số tiền và giữ nguyên nội dung để giao dịch được xác minh tự động.</span></p>
                                            <span id="wc-copy-feedback" class="wc-copy-feedback" role="status" aria-live="polite"></span>
                                        </c:when><c:otherwise><p class="wc-notice">Thông tin chuyển khoản chưa hiển thị được. Vui lòng mở trang payOS để xem thông tin chính xác.</p></c:otherwise></c:choose>

                        <c:if test="${empty topUp.checkoutUrl && paymentConfigured}">
                            <form class="wc-retry" method="post" action="<c:url value='/wallet/booking-payment'/>">
                                <input type="hidden" name="csrfToken" value="${walletCsrf}"><input type="hidden" name="bookingId" value="${checkout.bookingId}">
                                <input type="hidden" name="wallet-paid" value="${checkout.paid}"><button class="wc-button wc-button-secondary" type="submit">Kiểm tra / thử tạo QR lại</button>
                            </form>
                        </c:if>
                    </div>
                    <div class="wc-balance-panel">
                        <h2 class="wc-balance-heading">Ví &amp; thanh toán</h2>
                        <div class="wc-summary-grid">
                            <section class="wc-summary-card wc-payment-summary" aria-label="Nghĩa vụ thanh toán">
                                <dl>
                                    <div><dt>Cần thanh toán</dt><dd><fmt:formatNumber value="${walletDue}" maxFractionDigits="0"/>đ</dd></div>
                                    <div class="wc-shortfall"><dt>Số tiền còn thiếu</dt><dd><fmt:formatNumber value="${shortfallDisplay}" maxFractionDigits="0"/>đ</dd></div>
                                </dl>
                            </section>
                            <section class="wc-summary-card" aria-label="Trạng thái ví">
                                <dl>
                                    <div><dt>Ví hiện tại</dt><dd><fmt:formatNumber value="${checkout.balance}" maxFractionDigits="0"/>đ</dd></div>
                                    <div class="wc-after"><dt>Ví dự kiến còn lại</dt><dd><fmt:formatNumber value="${balanceAfterDisplay > 0 ? balanceAfterDisplay : 0}" maxFractionDigits="0"/>đ</dd></div>
                                </dl>
                            </section>
                        </div>
                        <a class="wc-wallet-link" href="<c:url value='/wallet'/>">Xem ví của tôi <span aria-hidden="true">↗</span></a>
                    </div>
                </div>
            </c:when>
            <c:otherwise><div class="wc-state-panel">
                <span class="wc-eyebrow">ĐẶT PHÒNG #${checkout.bookingId}</span>
                <c:choose>                    <c:when test="${paymentState == 'cancelled' || paymentState == 'expired'}">
                        <div class="wc-state-icon" aria-hidden="true">◷</div><h2 id="wc-payment-title">Yêu cầu thanh toán đã kết thúc</h2>
                        <p class="wc-state-copy" role="status">Yêu cầu đã hết hạn hoặc đặt phòng đã bị hủy. Nếu tiền nạp được xác minh thành công,
                            tiền vẫn được cộng vào ví; hệ thống không tự khôi phục đặt phòng.</p>
                    </c:when>
                    <c:when test="${paymentState == 'credited'}">
                        <div class="wc-state-icon" aria-hidden="true">✓</div><h2 id="wc-payment-title">Đã cộng tiền vào ví</h2>
                        <p class="wc-state-copy" role="status">Tiền đã vào ví nhưng chưa thanh toán được đặt phòng. Vui lòng kiểm tra số dư và trạng thái đặt phòng trước khi thử lại.</p>
                    </c:when>
                    <c:when test="${paymentState == 'failed'}">
                        <div class="wc-state-icon" aria-hidden="true">◷</div><h2 id="wc-payment-title">QR này đã đóng</h2>
                        <p class="wc-state-copy" role="status">Ví chưa bị trừ tiền cho yêu cầu này. Bạn có thể xác nhận lại để tiếp tục thanh toán.</p>
                    </c:when>

                    <c:otherwise><h2>Xác nhận thanh toán bằng ví</h2><p class="wc-state-copy">Dùng số dư ví để thanh toán. Nếu chưa đủ, bạn sẽ nhận QR để nạp phần còn thiếu.</p></c:otherwise>
                </c:choose>
                <dl class="wc-totals wc-state-totals"><div><dt>Cần thanh toán lần này</dt><dd><fmt:formatNumber value="${walletDue}" maxFractionDigits="0"/>đ</dd></div>
                    <div><dt>Số dư ví hiện tại</dt><dd><fmt:formatNumber value="${checkout.balance}" maxFractionDigits="0"/>đ</dd></div></dl>
                <c:if test="${canConfirm && (not checkoutStarted || paymentState == 'failed' || paymentState == 'expired' || paymentState == 'credited')}">
                    <form class="wc-confirm" method="post" action="<c:url value='/wallet/booking-payment'/>">
                        <input type="hidden" name="csrfToken" value="${walletCsrf}"><input type="hidden" name="bookingId" value="${checkout.bookingId}">
                        <input type="hidden" name="wallet-paid" value="${checkout.paid}"><button class="wc-button wc-button-primary" type="submit">Xác nhận thanh toán <span aria-hidden="true">→</span></button>
                    </form>
                </c:if>

                <a class="wc-wallet-link" href="<c:url value='/wallet'/>">Xem ví của tôi <span aria-hidden="true">↗</span></a>
            </div></c:otherwise>
        </c:choose>
    </section>
    <c:if test="${activeQr}">
        <div class="wc-assurance"><span aria-hidden="true">✓</span><p>Tiền vào ví → Tự động thanh toán đặt phòng → Chuyển đến lịch sử đặt phòng.</p></div>
        <details class="wc-help"><summary>Thông tin cần biết khi thanh toán</summary>
            <p>Bạn có thể đóng trang. Sau khi tiền nạp được xác minh, hệ thống vẫn tự thanh toán nếu yêu cầu còn hiệu lực.</p>
            <p>Nếu đặt phòng hết hạn hoặc bị hủy trước khi xác minh, tiền chỉ được cộng vào ví. Rời QR khi chưa chuyển tiền sẽ không trừ ví.</p>
        </details>
    </c:if>
    </c:if>
    <c:if test="${activeQr || paymentState == 'paid'}">
        <dialog id="wallet-payment-success" class="wc-success-dialog" data-paid="${paymentState == 'paid'}" aria-labelledby="wc-success-title">
            <span class="wc-success-icon" aria-hidden="true">✓</span>
            <h2 id="wc-success-title">Thanh toán đặt phòng thành công</h2>
            <a class="wc-button wc-button-primary" href="<c:out value='${historyUrl}'/>#paid-booking-${checkout.bookingId}" autofocus>Xem lịch sử đặt phòng</a>
            <p class="wc-success-countdown">Tự động chuyển sang lịch sử đặt phòng sau <span>5</span> giây…</p>
        </dialog>
        <c:if test="${paymentState == 'paid'}">
            <noscript>
                <section class="wc-card wc-state-panel">
                    <h1>Thanh toán đặt phòng thành công</h1>
                    <a href="<c:out value='${historyUrl}'/>#paid-booking-${checkout.bookingId}">Xem lịch sử đặt phòng</a>
                </section>
            </noscript>
        </c:if>
    </c:if>
</main>
<%@ include file="../include/footer.jsp" %>
<script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
<script src="https://cdnjs.cloudflare.com/ajax/libs/qrcodejs/1.0.0/qrcode.min.js" defer></script>
<script src="<c:url value='/assets/js/wallet-booking-payment.js?v=7'/>" defer></script>
<c:if test="${not empty confirmedOnlineRequestKey}">
    <span hidden id="confirmed-room-selection" data-request-key="<c:out value='${confirmedOnlineRequestKey}'/>" data-room-url="<c:url value='/room'/>"></span>
    <script src="<c:url value='/assets/js/confirmed-room-selection.js'/>" defer></script>
</c:if>
</body>
</html>
