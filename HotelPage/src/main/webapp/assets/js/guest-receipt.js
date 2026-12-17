(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    const dialog = document.getElementById('guest-receipt');
    const save = document.querySelector('#online-arrivals .online-arrivals-save');
    if (!save || !dialog?.showModal || !window.fetch) return;
    const form = save.form;
    const error = document.getElementById('guest-save-error');
    const lines = dialog.querySelector('.gr-lines');
    const credit = dialog.querySelector('.gr-credit');
    const consent = dialog.querySelector('input');
    const confirm = dialog.querySelector('[data-confirm]');
    const back = dialog.querySelector('[data-back]');
    const money = n => n.toLocaleString('vi-VN') + ' đ';
    let pending, busy = false;

    function append(parent, tag, text) {
        const node = document.createElement(tag);
        node.textContent = text;
        parent.append(node);
        return node;
    }

    function show(receipt, data) {
        lines.replaceChildren();
        let room;
        for (const item of receipt.lines) {
            if (room !== item.room) {
                room = item.room;
                const guests = [item.adults && item.adults + ' người lớn',
                    item.children && item.children + ' trẻ em', item.infants && item.infants + ' em bé'];
                const heading = append(lines, 'div', '');
                append(heading, 'b', 'Phòng #' + room);
                append(heading, 'small', guests.filter(Boolean).join(' · '));
            }
            const row = append(lines, 'div', '');
            const period = append(row, 'span', item.from + ' – ' + item.to);
            append(period, 'small', item.nights + ' đêm × ' + money(item.rate));
            append(row, 'b', money(item.amount));
        }
        dialog.querySelector('.gr-total strong').textContent = money(receipt.total);
        credit.hidden = !receipt.applied;
        credit.textContent = receipt.applied ? 'Bù từ tiền dư chưa hoàn: ' + money(receipt.applied) : '';
        consent.nextElementSibling.textContent = receipt.applied
            ? 'Khách đồng ý phụ thu và dùng tiền dư để bù trừ'
            : 'Khách đồng ý với số khách và phụ thu';
        consent.checked = false;
        confirm.disabled = true;
        pending = new URLSearchParams(data);
        pending.set('guestApproval', receipt.signature);
        pending.set('guestConsent', 'yes');
        if (!dialog.open) dialog.showModal();
        lines.scrollTop = 0;
    }

    async function send(data) {
        if (busy) return;
        busy = true;
        error.hidden = true;
        save.disabled = back.disabled = confirm.disabled = consent.disabled = true;
        form.inert = true;
        const button = dialog.open ? confirm : save;
        const label = button.textContent;
        button.textContent = 'Đang xử lý…';
        const controller = new AbortController();
        const timeout = setTimeout(() => controller.abort(), 30000);
        try {
            const response = await fetch(form.getAttribute('action'), {
                method:'POST', headers:{'X-Guest-Preview':'dialog'}, body:data, redirect:'error', signal:controller.signal
            });
            if (!response.ok) throw new Error();
            const result = await response.json();
            if (result.redirect) {
                const next = new URL(result.redirect, location.href);
                // A fragment-only navigation leaves the old form and dialog in place.
                if (next.pathname === location.pathname && next.search === location.search) {
                    history.replaceState(history.state, '', next.href);
                    location.reload();
                } else {
                    location.assign(next.href);
                }
                return;
            }
            show(result, data);
        } catch {
            if (dialog.open) dialog.close();
            error.textContent = 'Chưa xác minh được kết quả. Tải lại trang và kiểm tra lịch sử trước khi thử lại.';
            error.hidden = false;
            error.scrollIntoView({block:'nearest'});
        } finally {
            clearTimeout(timeout);
            button.textContent = label;
        }
        busy = false;
        form.inert = false;
        save.disabled = back.disabled = consent.disabled = false;
        if (dialog.open) consent.focus();
    }

    form.addEventListener('submit', event => {
        event.preventDefault();
        send(new URLSearchParams(new FormData(form)));
    });
    consent.addEventListener('change', () => { confirm.disabled = !consent.checked; });
    confirm.addEventListener('click', () => { if (consent.checked && pending) send(pending); });
    back.addEventListener('click', () => dialog.close());
    dialog.addEventListener('cancel', event => { if (busy) event.preventDefault(); });
    dialog.addEventListener('close', () => { pending = null; consent.checked = false; });
    listen(window, 'pageshow', event => {
        if (event.persisted && busy) location.reload();
    });
})();

    };
    (window.bookingViews ||= {})['guest-receipt'] = initialize;
    initialize();
})();
