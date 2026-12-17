(() => {
    const dialog = document.getElementById('voucher-dialog');
    const title = dialog.querySelector('#voucher-dialog-title');
    const content = dialog.querySelector('.voucher-dialog-content');
    const error = dialog.querySelector('.voucher-dialog-error');
    const close = dialog.querySelector('button[data-voucher-close]');
    let pending;
    let editor;
    let saving = false;
    let row;

    function dismiss() {
        if (saving) return;
        pending?.abort();
        editor?.abort();
        dialog.close();
        content.replaceChildren();
    }

    function render(panel) {
        editor?.abort();
        editor = new AbortController();
        content.replaceChildren(panel);
        dialog.dataset.view = panel.dataset.voucherPanel;
        const heading = panel.querySelector('h1, h2');
        title.textContent = heading.textContent.trim();
        heading.remove();
        panel.removeAttribute('aria-labelledby');
        const form = panel.querySelector('#voucher-update-form');
        if (form) initializeVoucherUpdate(form, editor.signal);
        const createForm = panel.querySelector('#voucher-form');
        if (createForm) initializeVoucherCreate(createForm, editor.signal);
        dialog.scrollTop = 0;
        close.disabled = false;
        close.focus({preventScroll: true});
    }

    async function load(url, body) {
        pending?.abort();
        pending = new AbortController();
        const {signal} = pending;
        error.hidden = true;
        saving = Boolean(body);
        if (!saving) {
            title.textContent = 'Thông tin khuyến mãi';
            content.textContent = 'Đang tải thông tin khuyến mãi…';
            dialog.dataset.view = 'loading';
            if (!dialog.open) dialog.showModal();
        }
        content.inert = saving;
        close.disabled = saving;
        dialog.setAttribute('aria-busy', 'true');
        try {
            const response = await fetch(url, {
                method: saving ? 'POST' : 'GET', body, signal, cache: 'no-store'
            });
            const html = await response.text();
            if (signal.aborted) return;
            const page = new DOMParser().parseFromString(html, 'text/html');
            const panel = page.querySelector('[data-voucher-panel]');
            if (panel) {
                render(panel);
                return;
            }

            const feedback = page.querySelector('#discount-feedback .alert-success');
            const refreshedList = page.querySelector('.discount-list');
            if (saving && response.ok && feedback && refreshedList) {
                saving = false;
                dismiss();
                document.getElementById('discount-feedback').replaceChildren(feedback);
                if (dialog.dataset.view === 'create') {
                    document.querySelector('.discount-list + .alert-info')?.remove();
                    document.querySelector('.discount-list').replaceWith(refreshedList);
                    return;
                }
                const updated = page.querySelector('tr[data-voucher-id="' + row.dataset.voucherId + '"]');
                const focusRow = updated || row.nextElementSibling || row.previousElementSibling;
                if (updated) {
                    row.replaceWith(updated);
                } else {
                    row.remove();
                    const empty = page.querySelector('.discount-list + .alert-info');
                    if (empty) document.querySelector('.discount-list').after(empty);
                }
                focusRow?.querySelector('[data-voucher-open]')?.focus({preventScroll: true});
                return;
            }
            if (response.status === 403 || response.redirected) {
                throw new Error('Phiên đăng nhập đã hết hạn hoặc bạn không có quyền thực hiện thao tác này.');
            }
            if (response.status === 404) throw new Error('Không tìm thấy voucher này.');
            throw new Error('Không thể xử lý yêu cầu. Vui lòng thử lại.');
        } catch (failure) {
            if (signal.aborted) return;
            if (!saving) content.replaceChildren();
            error.textContent = failure instanceof TypeError ? 'Không thể kết nối đến máy chủ.' : failure.message;
            error.hidden = false;
            dialog.scrollTop = 0;
        } finally {
            if (pending.signal === signal) {
                saving = false;
                content.inert = false;
                close.disabled = false;
                dialog.removeAttribute('aria-busy');
            }
        }
    }

    document.addEventListener('click', event => {
        const link = event.target.closest('[data-voucher-open]');
        if (!link || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        if (saving) return;
        if (!dialog.contains(link)) row = link.closest('tr');
        load(link.href);
    });
    dialog.addEventListener('click', event => {
        if (event.target.closest('[data-voucher-close]')) {
            event.preventDefault();
            dismiss();
        } else if (event.target === dialog) {
            const box = dialog.getBoundingClientRect();
            if (event.clientX < box.left || event.clientX > box.right ||
                event.clientY < box.top || event.clientY > box.bottom) dismiss();
        }
    });
    dialog.addEventListener('cancel', event => {
        event.preventDefault();
        dismiss();
    });
    dialog.addEventListener('submit', event => {
        if (event.defaultPrevented) return;
        event.preventDefault();
        if (saving) return;
        const form = event.target;
        const data = new URLSearchParams(new FormData(form, event.submitter));
        load(form.getAttribute('action'), data);
    });
})();
