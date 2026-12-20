(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    'use strict';
    const root = document.getElementById('booking-folio');
    if (!root || !window.fetch || !window.DOMParser) return;
    let busy = false;

    listen(document, 'submit', async event => {
        const form = event.target;
        if (event.defaultPrevented || !form.matches('#booking-folio form[data-manual-transfer]') ||
            form.elements.action?.value !== 'pay' || form.elements.percent?.value !== '100' ||
            !['cash', 'bank_transfer'].includes(form.elements.method?.value)) return;
        // Chạy sau popup xác nhận và kiểm tra hợp lệ hiện có của offline-counter.js.
        event.preventDefault();
        if (busy) return;
        const data = new URLSearchParams(new FormData(form));
        const endpoint = new URL(form.getAttribute('action'), location.href);
        const current = new URL(location.href);
        if (endpoint.origin !== current.origin) return;
        const notices = root.querySelector('#folio-notices');
        if (!notices) return;
        busy = true;
        const status = document.createElement('div');
        status.className = 'alert alert-info';
        status.setAttribute('role', 'status');
        status.textContent = 'Đang xác nhận thanh toán…';
        notices.replaceChildren(status);
        root.inert = true;
        root.setAttribute('aria-busy', 'true');
        const request = new AbortController();
        const timeout = setTimeout(() => request.abort(), 30000);
        try {
            // Một POST duy nhất. Máy chủ vẫn xử lý giao dịch và chuyển hướng như trước.
            const response = await fetch(endpoint, {
                method: 'POST', body: data, signal: request.signal, cache: 'no-store'
            });
            const final = new URL(response.url);
            if (!response.ok || final.origin !== current.origin ||
                final.pathname !== current.pathname || final.searchParams.get('id') !== current.searchParams.get('id'))
                throw new Error();
            const html = await response.text();
            const parsed = new DOMParser().parseFromString(html, 'text/html');
            const next = parsed.getElementById('booking-folio');
            const pane = next?.querySelector('section#booking-actions');
            const totals = pane?.querySelector('.booking-counter-totals, .checkout-costs');
            const header = next?.querySelector('.booking-status-grid');
            const oldStatus = root.querySelector('#current-booking-status')?.textContent.trim();
            const newStatus = next?.querySelector('#current-booking-status')?.textContent.trim();
            // Chỉ cập nhật tại chỗ khi vẫn cùng trạng thái lưu trú và đã thu đủ.
            // Lỗi nghiệp vụ hoặc màn QR cần được kiểm tra lại qua GET.
            if (!pane || !totals || !header || oldStatus !== newStatus ||
                pane.querySelector('form, .booking-counter-qr') ||
                !root.querySelector('section#booking-actions') ||
                !root.querySelector('.booking-status-grid') || !root.querySelector('#folio-totals'))
                throw new Error();
            const selected = root.querySelector('.folio-tabs [data-view="payment"]')?.getAttribute('aria-pressed') === 'true';
            const legacyTotals = totals.matches('.booking-counter-totals');
            const newTotals = document.importNode(totals, true);
            if (legacyTotals) totals.remove();
            pane.dataset.pane = 'payment';
            pane.hidden = !selected;
            const messages = Array.from(pane.querySelectorAll('.alert'));
            const renderedMessages = messages.map(node => document.importNode(node, true));
            messages.forEach(node => node.remove());
            root.querySelector('#folio-totals').replaceChildren(...(legacyTotals ? [newTotals] : []));
            root.querySelector('.booking-status-grid').replaceWith(document.importNode(header, true));
            root.querySelector('section#booking-actions').replaceWith(document.importNode(pane, true));
            const oldPreview = root.querySelector('#checkout-settlement-preview');
            const nextPreview = next.querySelector('#checkout-settlement-preview');
            if (oldPreview && nextPreview) {
                nextPreview.hidden = oldPreview.hidden;
                oldPreview.replaceWith(document.importNode(nextPreview, true));
            }
            const history = next.querySelector('[aria-labelledby="payment-heading"]');
            const oldHistory = root.querySelector('[aria-labelledby="payment-heading"]');
            if (history && oldHistory) {
                history.dataset.pane = 'payment';
                history.hidden = !selected;
                oldHistory.replaceWith(document.importNode(history, true));
            }
            notices.replaceChildren(...renderedMessages);
            // Không sửa hay tạo lại paymentKey. Các thao tác khác tiếp tục qua máy chủ.
            window.dispatchEvent(new Event('booking-payment-updated'));
        } catch {
            // Không phát lại POST khi mất phản hồi, kể cả khi máy chủ có thể đã ghi tiền.
            form.inert = true;
            form.querySelectorAll('button[type="submit"]').forEach(button => { button.disabled = true; });
            status.textContent = 'Chưa xác minh được kết quả thanh toán. Kiểm tra lại trước khi thu thêm tiền. ';
            const check = document.createElement('button');
            check.type = 'button';
            check.className = 'btn btn-outline-secondary';
            check.textContent = 'Kiểm tra kết quả';
            check.addEventListener('click', () => location.reload());
            status.append(check);
        } finally {
            clearTimeout(timeout);
            root.inert = false;
            root.removeAttribute('aria-busy');
            busy = false;
        }
    });
})();

    };
    (window.bookingViews ||= {})['booking-payment-feedback'] = initialize;
    initialize();
})();
