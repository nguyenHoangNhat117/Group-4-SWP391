(() => {
    const field = document.getElementById('new-checkout');
    if (!field) return;
    const form = field.form;
    const rooms = [...form.querySelectorAll('[name="extensionRoom"]')];
    const submit = form.querySelector('button[type="submit"]');
    const panel = document.getElementById('extension-calendar');
    const hint = document.getElementById('extension-hint');
    const [prev, next] = panel.querySelectorAll('button');
    const grid = panel.querySelector('.ext-days');
    const day = 86400000;
    const iso = time => new Date(time).toISOString().slice(0, 10);
    const display = time => iso(time).split('-').reverse().join('/');
    const hotelDate = new Intl.DateTimeFormat('sv-SE', {timeZone:'Asia/Ho_Chi_Minh'});
    let min, max, month;
    const value = document.createElement('input');
    value.type = 'hidden';
    value.name = field.name;
    value.value = field.value;
    field.removeAttribute('name');
    field.required = false;
    field.type = 'button';
    field.after(value);
    field.setAttribute('aria-controls', panel.id);
    field.setAttribute('aria-describedby', hint.id);

    function toggle(open) {
        panel.hidden = !open;
        field.setAttribute('aria-expanded', String(open));
    }

    let revision = 0, availableUntil = 0;
    async function refresh() {
        const current = ++revision;
        availableUntil = 0;
        limits();
        const selected = rooms.filter(r => r.checked);
        if (!selected.length || new Set(selected.map(r => r.dataset.checkout)).size !== 1) return;
        hint.textContent = 'Đang kiểm tra lịch phòng…';
        const data = new URLSearchParams(new FormData(form));
        data.set('action','stay-extension-limit');
        data.set('from',selected[0].dataset.checkout.slice(0,10));
        try {
            // The hidden input named "action" shadows form.action.
            const response = await fetch(form.getAttribute('action'), {method: 'POST', body: data});
            const raw = (await response.text()).trim();
            if (current !== revision) return;
            if (!response.ok || !/^\d{4}-\d{2}-\d{2}$/.test(raw)) {
                hint.textContent = response.status === 409 ? raw : 'Không tải được lịch. Hãy tải lại trang.';
                return;
            }
            availableUntil = Date.parse(raw);
            limits();
        } catch {
            if (current === revision) hint.textContent = 'Không tải được lịch. Hãy chọn lại phòng.';
        }
    }
    function limits() {
        toggle(false);
        const dates = new Set(rooms.filter(r => r.checked).map(r => r.dataset.checkout.slice(0,10)));
        const end = Date.parse([...dates][0]);
        const now = new Date();
        const clock = now.toLocaleTimeString('en-GB',{timeZone:'Asia/Ho_Chi_Minh',hour:'2-digit',minute:'2-digit'});
        min = Math.max(end + day, Date.parse(hotelDate.format(now)) + (clock >= field.dataset.time ? day : 0));
        max = availableUntil;
        field.disabled = dates.size !== 1 || !(min <= max);
        hint.textContent = !dates.size ? 'Chọn phòng trước khi chọn ngày.'
            : dates.size > 1 ? 'Hãy chọn các phòng có cùng ngày trả.'
            : field.disabled ? 'Không có ngày gia hạn hợp lệ.'
            : 'Tối đa ' + display(max) + ' · Trả phòng ' + field.dataset.time;
        const selected = Date.parse(value.value);
        if (field.disabled || !(selected >= min && selected <= max)) value.value = '';
        submit.disabled = !value.value;
        field.value = value.value ? display(selected) : 'Chọn ngày trả mới';
        month = new Date(value.value ? selected : min);
        month.setUTCDate(1);
    }

    function render() {
        const y = month.getUTCFullYear(), m = month.getUTCMonth();
        const after = Date.UTC(y, m + 1, 1);
        panel.querySelector('strong').textContent = 'Tháng ' + (m + 1) + ' / ' + y;
        prev.disabled = +month <= min;
        next.disabled = after > max;
        grid.replaceChildren();
        for (const label of ['T2','T3','T4','T5','T6','T7','CN']) {
            const span = document.createElement('span');
            span.textContent = label;
            grid.append(span);
        }
        for (let t = +month; t < after; t += day) {
            const button = document.createElement('button');
            button.type = 'button';
            if (t === +month) button.style.gridColumnStart = (month.getUTCDay() + 6) % 7 + 1;
            button.textContent = new Date(t).getUTCDate();
            button.setAttribute('aria-label', display(t));
            button.setAttribute('aria-pressed', String(value.value === iso(t)));
            button.disabled = t < min || t > max;
            button.onclick = () => {
                value.value = iso(t);
                limits();
                field.focus();
            };
            grid.append(button);
        }
    }
    rooms.forEach(room => room.addEventListener('change', refresh));
    field.onclick = () => {
        const open = panel.hidden;
        limits();
        if (open && !field.disabled) {
            render();
            toggle(true);
            panel.scrollIntoView({block:'nearest'});
        }
    };
    prev.onclick = () => { month.setUTCMonth(month.getUTCMonth() - 1); render(); };
    next.onclick = () => { month.setUTCMonth(month.getUTCMonth() + 1); render(); };
    document.addEventListener('click', event => {
        if (event.target !== field && !panel.contains(event.target)) toggle(false);
    });
    form.addEventListener('keydown', event => {
        if (event.key === 'Escape' && !panel.hidden) {
            toggle(false);
            field.focus();
        }
    });
    window.addEventListener('pageshow', refresh);
    refresh();
})();
