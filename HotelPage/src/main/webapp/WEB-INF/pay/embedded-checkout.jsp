<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html class="stay-page" lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Thanh toán chuyển khoản</title>
    <link rel="stylesheet" href="<c:url value='/assets/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/general.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/luxe-shared-shell.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/room-checkout.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/payment-qr-display.css?v=1'/>">
</head>
<body class="body-wrapper">
    <%@ include file="../include/header.jsp" %>
    <main class="stay-content">
        <div class="container stay-shell">
            <a href="<c:url value='/history?view=bookings'/>" class="stay-back"><span>Xem lịch sử đặt phòng</span></a>
            <div class="stay-heading qr-heading"><h1><span>Thanh toán chuyển khoản</span></h1></div>
            <c:url var="qrPageUrl" value="/payment"><c:param name="bookingId" value="${qrBookingId}"/></c:url>
            <fmt:setLocale value="vi_VN" scope="page"/>
            <c:if test="${not empty qrAmount}">
                <fmt:formatNumber var="qrAmountFormatted" value="${qrAmount}" maxFractionDigits="0"/>
            </c:if>
            <div class="qr-layout">
                <aside>
                    <div class="stay-panel stay-summary p-4">
                        <h2 class="h5"><span>Mã đặt phòng</span> #${qrBookingId}</h2>
                        <c:if test="${not empty qrAmount}">
                            <div class="mt-3"><span>Số tiền thanh toán ngay</span></div>
                            <div class="stay-rate"><c:out value="${qrAmountFormatted}"/>&nbsp;VNĐ</div>
                        </c:if>
                        <c:if test="${qrState == 'pending'}">
                            <div class="qr-time rounded-3 p-3 mt-3">
                                <span>Thời gian thanh toán còn lại</span>
                                <div id="qr-clock" class="fs-3 fw-bold" role="timer">--:--</div>
                            </div>
                        </c:if>
                    </div>
                </aside>
                <div>
                    <section class="stay-panel p-3 p-md-4" id="qr-payment-options">
                        <c:choose>
                            <c:when test="${qrState == 'pending'}">
                                <div id="payos-checkout" class="qr-methods ${not empty qrAccountNumber && not empty qrDescription ? 'qr-methods-split' : ''}"
                                     data-page-url="<c:out value='${qrPageUrl}'/>"
                                     data-checkout-url="<c:out value='${qrCheckoutUrl}'/>"
                                     data-return-url="<c:out value='${qrReturnUrl}'/>" data-seconds="${qrSeconds}">
                                    <div class="qr-scan">
                                        <h2 class="h5 fw-bold mb-3"><span>Quét mã QR</span></h2>
                                        <div id="qr-image" class="qr-image" hidden role="img"
                                             aria-label="Quét mã QR"
                                             data-payload="<c:out value='${qrPayload}'/>"></div>
                                        <div id="qr-embedded-fallback" class="qr-embedded-fallback" hidden></div>
                                        <div id="qr-logos" class="qr-logos" hidden>
                                            <img src="https://upload.wikimedia.org/wikipedia/commons/7/77/VietQR_Logo.png"
                                                 width="76" height="23" alt="VietQR" referrerpolicy="no-referrer">
                                            <c:if test="${qrBankBin == '970422'}">
                                                <img src="https://api.vietqr.io/img/MB.png" width="60" height="23"
                                                     alt="MB Bank" referrerpolicy="no-referrer">
                                            </c:if>
                                        </div>
                                        <div id="qr-waiting" class="qr-waiting" role="status" hidden>
                                            <span class="qr-spinner" aria-hidden="true"></span>
                                            <span id="qr-waiting-text"><span>Đang chờ bạn quét mã…</span></span>
                                            <span id="qr-processing-text" hidden><span>Đang xử lý giao dịch…</span></span>
                                            <span id="qr-poll-error" hidden><span>Chưa kiểm tra được trạng thái. Đang thử lại…</span></span>
                                        </div>
                                        <p id="qr-public-page" class="small text-muted mt-3 mb-0" hidden>
                                            <a href="<c:out value='${qrReturnUrl}'/>" class="stay-back"><span>Hiện mã QR trên địa chỉ HTTPS công khai của khách sạn</span></a>
                                        </p>
                                        <p id="qr-fallback" class="small text-muted mt-3 mb-0">
                                            <span>Mở giao dịch trên payOS để xem mã QR và thông tin chuyển khoản.</span>
                                        </p>
                                    </div>
                                <c:if test="${not empty qrAccountNumber && not empty qrDescription}">
                                    <div class="qr-manual">
                                        <h2 class="h5 fw-bold mb-3"><span>Nhập thông tin chuyển khoản</span></h2>
                                        <dl class="qr-transfer-list mb-2">
                                            <c:if test="${not empty qrAccountName}">
                                                <div><dt><span>Chủ tài khoản</span></dt><dd><c:out value="${qrAccountName}"/></dd></div>
                                            </c:if>
                                            <c:if test="${not empty qrBankBin}">
                                                <div>
                                                    <dt><span>Ngân hàng</span></dt>
                                                    <dd><c:choose>
                                                        <c:when test="${qrBankBin == '970422'}"><span>MB Bank (Ngân hàng TMCP Quân đội)</span></c:when>
                                                        <c:otherwise><span>Mã ngân hàng (BIN)</span> <c:out value="${qrBankBin}"/></c:otherwise>
                                                    </c:choose></dd>
                                                </div>
                                            </c:if>
                                            <div>
                                                <dt><span>Số tài khoản</span></dt>
                                                <dd><span id="qr-account"><c:out value="${qrAccountNumber}"/></span>
                                                    <button type="button" class="qr-copy" data-copy-field="qr-account" hidden><span>Sao chép</span><span hidden><span aria-hidden="true">✓</span> <span>Đã chép</span></span></button>
                                                </dd>
                                            </div>
                                            <div>
                                                <dt><span>Số tiền thanh toán ngay</span></dt>
                                                <dd><span><c:out value="${qrAmountFormatted}"/>&nbsp;VNĐ</span>
                                                    <button type="button" class="qr-copy" data-copy-field="qr-amount" hidden><span>Sao chép</span><span hidden><span aria-hidden="true">✓</span> <span>Đã chép</span></span></button>
                                                    <span id="qr-amount" hidden><c:out value="${qrAmount.toBigIntegerExact()}"/></span>
                                                </dd>
                                            </div>
                                            <div>
                                                <dt><span>Nội dung chuyển khoản</span></dt>
                                                <dd><span id="qr-description"><c:out value="${qrDescription}"/></span>
                                                    <button type="button" class="qr-copy" data-copy-field="qr-description" hidden><span>Sao chép</span><span hidden><span aria-hidden="true">✓</span> <span>Đã chép</span></span></button>
                                                </dd>
                                            </div>
                                        </dl>
                                        <p class="small text-muted mb-0"><span>Nhập đúng số tiền và nội dung chuyển khoản trong ứng dụng ngân hàng.</span></p>
                                        <div id="qr-copy-feedback" role="status" class="small mt-2">
                                            <span id="qr-copy-failed" hidden><span>Chưa sao chép được. Hãy chọn và sao chép thông tin thủ công.</span></span>
                                        </div>
                                    </div>
                                </c:if>
                                </div>
                                <div class="qr-actions mt-4">
                                    <a href="<c:out value='${qrCheckoutUrl}'/>" class="stay-back"><span>Mở trên payOS</span></a>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <c:set var="qrStatusLabels" value="${{
                                    'expired': 'Đã hết thời gian thanh toán. Hãy quay lại danh sách đặt phòng để xem trạng thái mới nhất.',
                                    'cancelled': 'Link thanh toán hoặc đơn đặt phòng này đã bị hủy.',
                                    'refunded': 'Khoản chuyển đã được hoàn vào ví của bạn. Vui lòng kiểm tra lịch sử giao dịch.',
                                    'paid': 'Thanh toán đã được xác nhận. Xem số tiền đã thu và số dư trong chi tiết đơn.',
                                    'missing': 'Đơn này chưa có mã QR. Nếu trang xác nhận ban đầu vẫn đang mở, hãy quay lại trang đó.',
                                    'checking': 'payOS đang xử lý giao dịch. Vui lòng kiểm tra lại trạng thái sau ít phút.',
                                    'unavailable': 'Chưa kiểm tra được trạng thái thanh toán. Vui lòng thử lại.',
                                    'payment-failed': 'Không thể tạo mã QR thanh toán. Hãy quay lại danh sách đặt phòng và thử lại.',
                                    'not-configured': 'Thanh toán qua payOS chưa được cấu hình đầy đủ. Vui lòng liên hệ khách sạn để được hỗ trợ.'
                                }}"/>
                                <p class="mb-3" role="status"><span><c:out value="${qrStatusLabels[qrState]}" default="${qrState}"/></span></p>
                                <c:if test="${qrState == 'unavailable' || qrState == 'checking'}">
                                    <a class="stay-back" href="<c:out value='${qrPageUrl}'/>"><span>Tải lại trang thanh toán</span></a>
                                </c:if>
                            </c:otherwise>
                        </c:choose>
                    </section>
                </div>
            </div>
        </div>
    </main>
    <%@ include file="../include/footer.jsp" %>
    <script src="<c:url value='/assets/js/bootstrap.bundle.min.js'/>"></script>
    <c:if test="${not empty qrRequestKey}">
        <span hidden id="confirmed-room-selection" data-request-key="<c:out value='${qrRequestKey}'/>"
              data-room-url="<c:url value='/room'/>"></span>
        <script src="<c:url value='/assets/js/confirmed-room-selection.js'/>" defer></script>
    </c:if>
    <c:if test="${qrState == 'pending'}">
        <script src="https://cdnjs.cloudflare.com/ajax/libs/qrcodejs/1.0.0/qrcode.min.js" defer></script>
        <script src="https://cdn.payos.vn/payos-checkout/v1/stable/payos-initialize.js" defer></script>
        <script src="<c:url value='/assets/js/embedded-checkout.js'/>" defer></script>
    </c:if>
</body>
</html>
