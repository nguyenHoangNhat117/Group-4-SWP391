<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!doctype html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Nạp tiền vào ví | Luxe Escape</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/bootstrap.min.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/general.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/luxe-modern.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/luxe-shared-shell.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/luxe-ui.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/wallet.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/wallet-top-up.css">
</head>
<body class="wallet-page">
<%@ include file="/WEB-INF/include/header.jsp" %>
<main class="wallet-wrap wallet-top-up-wrap">
    <div class="wallet-eyebrow">Luxe Escape / Tài khoản</div>
    <h1 class="wallet-heading">Nạp tiền vào ví</h1>
    <c:url var="walletUrl" value="/wallet"/>
    <c:url var="createUrl" value="/wallet/top-up"/>
    <section class="wallet-top-up-panel">
        <c:choose>
            <c:when test="${empty topUp}">
                <h2>Nhập số tiền muốn nạp</h2>
                <p class="wallet-top-up-muted">Thanh toán qua PayOS. Số dư chỉ tăng sau khi xác minh giao dịch thành công.</p>
                <c:choose>
                    <c:when test="${paymentConfigured}">
                        <form method="post" action="${createUrl}">
                            <input type="hidden" name="csrfToken" value="${fn:escapeXml(csrfToken)}">
                            <input type="hidden" name="formKey" value="${fn:escapeXml(formKey)}">
                            <label class="form-label" for="topUpAmount">Số tiền (VND)</label>
                            <input id="topUpAmount" class="form-control" type="text" inputmode="numeric" autocomplete="off" placeholder="100.000" aria-describedby="topUpHint" required>
                            <input type="hidden" id="topUpRawAmount" name="amount" value="">
                            <small id="topUpHint">Từ 2.000 đến 50.000.000 VND</small>
                            <div class="wallet-top-up-presets">
                                <button type="button" data-amount="50000">50.000</button>
                                <button type="button" data-amount="100000">100.000</button>
                                <button type="button" data-amount="500000">500.000</button>
                                <button type="button" data-amount="1000000">1.000.000</button>
                            </div>
                            <div class="wallet-top-up-summary">
                                <span>Số tiền nạp</span>
                                <strong id="topUpPreview" aria-live="polite">0 VND</strong>
                            </div>
                            <div class="wallet-top-up-actions">
                                <button type="submit" class="wallet-btn">Thanh toán qua PayOS</button>
                                <a href="${walletUrl}" class="wallet-top-up-back">Quay lại ví</a>
                            </div>
                        </form>
                    </c:when>
                    <c:otherwise>
                        <p>Chưa cấu hình PayOS hoặc địa chỉ HTTPS của hệ thống.</p>
                        <a href="${walletUrl}" class="wallet-top-up-back">Quay lại ví</a>
                    </c:otherwise>
                </c:choose>
            </c:when>
            <c:otherwise>
                <h2>Giao dịch NAP-<c:out value="${topUp.topUpId}"/></h2>
                <p class="wallet-top-up-amount"><fmt:formatNumber value="${topUp.amount}" maxFractionDigits="0"/> VND</p>
                <c:choose>
                    <c:when test="${topUp.status == 'paid'}"><p class="wallet-status paid">Thanh toán thành công. Tiền đã được cộng vào ví.</p></c:when>
                    <c:when test="${topUp.status == 'failed'}"><p class="wallet-status failed">Thanh toán thất bại hoặc đã hết hạn.</p></c:when>
                    <c:otherwise><p class="wallet-status pending">Chờ xác nhận thanh toán.</p><p>Hạn thanh toán: <c:out value="${expiresText}"/></p></c:otherwise>
                </c:choose>
                <c:if test="${not empty notice}"><p class="wallet-top-up-muted"><c:out value="${notice}"/></p></c:if>
                <c:url var="checkUrl" value="/wallet/top-up"><c:param name="topUpId" value="${topUp.topUpId}"/></c:url>
                <div class="wallet-top-up-actions">
                    <c:if test="${canPay}">
                        <form method="post" action="${createUrl}" id="walletResumeLink" data-expires="${expiresEpochMs}" class="w-100">
                            <input type="hidden" name="csrfToken" value="${fn:escapeXml(csrfToken)}">
                            <input type="hidden" name="action" value="resume">
                            <input type="hidden" name="topUpId" value="${topUp.topUpId}">
                            <button type="submit" class="wallet-btn">Tiếp tục thanh toán</button>
                        </form>
                    </c:if>
                    <c:if test="${topUp.status != 'paid'}"><a class="wallet-top-up-back" href="${checkUrl}">Kiểm tra trạng thái</a></c:if>
                    <a class="wallet-top-up-back" href="${walletUrl}">Quay lại ví</a>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</main>
<script>
    (() => {
        const resume = document.getElementById('walletResumeLink');
        if (resume) {
            const check = () => {
                if (Date.now() >= Number(resume.dataset.expires)) {
                    resume.remove();
                    window.location.reload();
                }
            };
            check();
            setInterval(check, 1000);
            window.addEventListener('pageshow', check);
        }
    })();
    (() => {
        const amount = document.getElementById('topUpAmount');
        if (!amount) return;

        const raw = document.getElementById('topUpRawAmount');
        const preview = document.getElementById('topUpPreview');
        const presets = amount.form.querySelectorAll('[data-amount]');
        const submit = amount.form.querySelector('[type="submit"]');
        const format = value => value.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
        const digitsOnly = value => value.replace(/[^0-9]/g, '').replace(/^0+(?=\d)/, '');

        function update(value, caret) {
            const digits = digitsOnly(value);
            const formatted = format(digits);
            amount.value = formatted;
            raw.value = digits;
            preview.textContent = (formatted || '0') + ' VND';
            amount.setCustomValidity('');
            presets.forEach(button => {
                const selected = button.dataset.amount === digits;
                button.classList.toggle('is-selected', selected);
                button.setAttribute('aria-pressed', String(selected));
            });
            if (typeof caret === 'number') {
                const remaining = value.slice(caret).replace(/[^0-9]/g, '').length;
                let position = formatted.length;
                let seen = 0;
                while (position > 0 && seen < remaining) {
                    position--;
                    if (/[0-9]/.test(formatted[position])) seen++;
                }
                amount.setSelectionRange(position, position);
            }
        }

        amount.addEventListener('input', () => update(amount.value, amount.selectionStart));
        amount.addEventListener('keydown', event => {
            const start = amount.selectionStart;
            const end = amount.selectionEnd;
            if (start !== end) return;
            if (event.key === 'Backspace' && start > 1 && amount.value[start - 1] === '.') {
                event.preventDefault();
                update(amount.value.slice(0, start - 2) + amount.value.slice(start), start - 2);
            } else if (event.key === 'Delete' && amount.value[start] === '.') {
                event.preventDefault();
                update(amount.value.slice(0, start) + amount.value.slice(start + 2), start);
            }
        });
        presets.forEach(button => button.addEventListener('click', () => update(button.dataset.amount)));
        amount.form.addEventListener('submit', event => {
            update(amount.value);
            const value = Number(raw.value);
            if (!raw.value || !Number.isSafeInteger(value) || value < 2000 || value > 50000000) {
                event.preventDefault();
                amount.setCustomValidity('Nhập số tiền từ 2.000 đến 50.000.000 VND.');
                amount.reportValidity();
                return;
            }
            submit.disabled = true;
        });
        window.addEventListener('pageshow', () => {
            update(amount.value);
            submit.disabled = false;
        });
        update(amount.value);
    })();
</script>
<script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.min.js"></script>
</body>
</html>
