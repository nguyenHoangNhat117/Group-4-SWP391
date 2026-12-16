(() => {
    const feedback = document.getElementById('discount-feedback');
    let timer;

    function notify(message, type) {
        clearTimeout(timer);
        const alert = document.createElement('div');
        alert.className = 'alert alert-' + type;
        alert.textContent = message;
        feedback.replaceChildren(alert);
        timer = setTimeout(() => alert.remove(), type === 'success' ? 3000 : 7000);
    }

    document.addEventListener('submit', async event => {
        const form = event.target;
        if (!form.matches('[data-discount-toggle]')) return;
        event.preventDefault();
        const button = form.querySelector('button');
        if (button.disabled) return;

        const data = new URLSearchParams(new FormData(form));
        const actions = form.closest('td');
        const status = actions.previousElementSibling;
        const code = actions.closest('tr').cells[1].textContent.trim();
        const send = () => fetch(form.getAttribute('action'), {
            method: 'POST',
            headers: {'X-Fragment': 'discount-status'},
            body: data
        });

        button.disabled = true;
        try {
            let response = await send();
            if (response.headers.get('X-Discount-Error') === 'confirm-deactivation') {
                if (!window.confirm('Mã ' + code + ' đang có lượt giữ chỗ. Tắt mã cho các lượt đặt mới?')) return;
                data.set('confirm-deactivation', 'yes');
                response = await send();
            }
            if (response.redirected || response.status === 403) {
                notify('Phiên đăng nhập đã hết hạn hoặc bạn không có quyền cập nhật.', 'danger');
                return;
            }
            if (response.headers.get('X-Discount-Error') === 'duplicate-code') {
                notify('Không thể bật vì mã ' + code + ' đang được sử dụng cho khuyến mãi khác.', 'danger');
                return;
            }
            if (!response.ok) throw new Error('Status update failed');

            const row = document.createElement('tr');
            row.innerHTML = await response.text();
            const next = row.querySelector('[data-discount-toggle]');
            if (row.cells.length !== 2 || next?.elements.namedItem('id')?.value !== data.get('id')) {
                throw new Error('Invalid discount fragment');
            }
            const [newStatus, newActions] = row.cells;
            status.replaceWith(newStatus);
            actions.replaceWith(newActions);
            next.querySelector('button').focus({preventScroll: true});
            notify((data.get('target-active') === 'true' ? 'Đã bật mã ' : 'Đã tắt mã ') + code + '.', 'success');
        } catch {
            notify('Chưa thể xác nhận trạng thái mã ' + code + '. Vui lòng thử lại.', 'danger');
        } finally {
            button.disabled = false;
        }
    });
})();
