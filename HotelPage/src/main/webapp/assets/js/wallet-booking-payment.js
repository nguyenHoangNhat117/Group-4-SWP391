(() => {
    const root = document.getElementById('wallet-booking-checkout');
    if (!root) return;
    const success = document.getElementById('wallet-payment-success');
    function showSuccess() {
        if (!success || success.open) return;
        const link = success.querySelector('a');
        const countdown = success.querySelector('.wc-success-countdown span');
        const deadline = Date.now() + 5000;
        success.showModal();
        link.addEventListener('click', event => {
            if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
            event.preventDefault();
            clearInterval(countdownTimer);
            location.replace(link.href);
        });
        success.addEventListener('cancel', event => {
            event.preventDefault();
            link.click();
        });
        const countdownTimer = window.setInterval(() => {
            const seconds = Math.ceil((deadline - Date.now()) / 1000);
            if (seconds > 0) {
                countdown.textContent = seconds;
                return;
            }
            link.click();
        }, 250);
    }
    if (success?.dataset.paid === 'true') showSuccess();
    const qr = document.getElementById('wallet-booking-qr');
    if (qr) {
        try {
            if (!window.QRCode) throw new Error('QR library unavailable');
            const qrSize = window.matchMedia('(max-width: 620px)').matches ? 220 : 232;
            new QRCode(qr, {text: qr.dataset.payload, width: qrSize, height: qrSize});
        } catch (error) {
            qr.hidden = true;
            const fallback = document.getElementById('wallet-qr-fallback');
            if (fallback) fallback.hidden = false;
        }
    }
    root.querySelectorAll('[data-copy-field]').forEach(button => {
        const label = button.querySelector('.wc-copy-label');
        let resetLabelTimer;
        button.hidden = false;
        button.addEventListener('click', async () => {
            const field = document.getElementById(button.dataset.copyField);
            const feedback = document.getElementById('wc-copy-feedback');
            try {
                if (!field) throw new Error('Missing field');
                const value = field.textContent.trim();
                if (navigator.clipboard && window.isSecureContext) {
                    await navigator.clipboard.writeText(value);
                } else {
                    const input = document.createElement('textarea');
                    input.value = value;
                    input.style.position = 'fixed';
                    input.style.top = '0';
                    input.style.left = '0';
                    input.style.opacity = '0';
                    document.body.append(input);
                    try {
                        input.select();
                        if (!document.execCommand('copy')) throw new Error('Copy unavailable');
                    } finally {
                        input.remove();
                        button.focus({preventScroll: true});
                    }
                }
                clearTimeout(resetLabelTimer);
                if (label) label.textContent = 'Đã chép ✓';
                button.dataset.copied = 'true';
                if (feedback) feedback.textContent = 'Đã sao chép. Bạn có thể dán vào ứng dụng ngân hàng.';
                resetLabelTimer = window.setTimeout(() => {
                    if (label) label.textContent = 'Sao chép';
                    delete button.dataset.copied;
                }, 2000);
            } catch (error) {
                if (feedback) feedback.textContent = 'Chưa sao chép được. Vui lòng chọn và sao chép thông tin trực tiếp.';
            }
        });
    });
    if (root.dataset.poll !== 'true') return;
    const statusUrl = new URL(root.dataset.pageUrl, location.origin);
    statusUrl.searchParams.set('view', 'qr-status');
    const clock = document.getElementById('wallet-booking-clock');
    const statusText = document.getElementById('wallet-booking-status');
    const waiting = root.querySelector('.wc-waiting');
    const expiry = Number(root.dataset.expires);
    function tick() {
        const seconds = Math.max(0, Math.ceil((expiry - Date.now()) / 1000));
        if (clock) clock.textContent = `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
        root.classList.toggle('wc-expired', seconds === 0);
    }
    tick();
    const timer = setInterval(tick, 1000);
    async function poll() {
        try {
            const response = await fetch(statusUrl, {cache: 'no-store', signal: AbortSignal.timeout(10000)});
            if (response.redirected || response.status === 401 || response.status === 403) {
                location.assign(root.dataset.pageUrl); return;
            }
            if (!response.ok) throw new Error('Unavailable');
            const state = (await response.text()).trim();
            if (state === 'paid') {
                clearInterval(timer);
                showSuccess();
                return;
            }
            if (['cancelled', 'expired', 'credited', 'failed'].includes(state)) {
                clearInterval(timer); location.assign(root.dataset.pageUrl); return;
            }
            if (state !== 'pending') throw new Error('Unexpected status');
            if (waiting) waiting.dataset.connection = 'waiting';
            if (statusText) statusText.textContent = 'Đang chờ xác minh tiền nạp…';
        } catch (error) {
            if (waiting) waiting.dataset.connection = 'retrying';
            if (statusText) statusText.textContent = 'Chưa xác minh được giao dịch. Nếu đã chuyển tiền, vui lòng không chuyển lại.';
        }
        setTimeout(poll, 8000);
    }
    setTimeout(poll, 2000);
})();
