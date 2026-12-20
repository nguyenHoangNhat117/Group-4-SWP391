(() => {
    function partyErrors(values, caps) {
        const errors = {};
        for (const [group, label, minimum] of [['adults','Người lớn',1],['children','Trẻ em',0],['infants','Bé dưới 2 tuổi',0]]) {
            if (!Number.isInteger(caps[group]) || caps[group] < minimum) {
                errors[group] = 'Không tải được giới hạn sức chứa. Vui lòng tải lại trang.';
            } else if (values[group] === '' || !Number.isInteger(Number(values[group])) || Number(values[group]) < minimum || Number(values[group]) > caps[group]) {
                errors[group] = `${label} phải là số nguyên từ ${minimum} đến ${caps[group]}.`;
            }
        }
        if (!Number.isInteger(caps.total) || caps.total < 1) errors.total = 'Không tải được giới hạn tổng số khách.';
        else if (!errors.adults && !errors.children && Number(values.adults) + Number(values.children) > caps.total) {
            errors.total = `Tổng người lớn và trẻ em không được vượt ${caps.total} khách; bé dưới 2 tuổi có giới hạn riêng.`;
        }
        return errors;
    }
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    const field = document.getElementById('new-checkout');
    if (!field) return;
    const form = field.form;
    const rooms = [...form.querySelectorAll('[name="extensionRoom"]')];
    const submit = form.querySelector('button[type="submit"]');
    function validateParties() {
        let valid = true;
        for (const room of rooms) {
            const row = room.closest('.ext-room');
            const inputs = {
                adults: row.querySelector('[name^="extendAdults"]'),
                children: row.querySelector('[name^="extendChildren"]'),
                infants: row.querySelector('[name^="extendInfants"]')
            };
            const caps = Object.fromEntries(['adults','children','infants','total'].map(group => {
                const raw = row.dataset['max' + group[0].toUpperCase() + group.slice(1)];
                return [group, raw === '' || raw == null ? NaN : Number(raw)];
            }));
            const values = Object.fromEntries(Object.entries(inputs).map(([group,input]) => [group,input.value]));
            const errors = room.checked ? partyErrors(values,caps) : {};
            for (const [group,input] of Object.entries(inputs)) {
                const message = errors[group] || (group !== 'infants' ? errors.total : '') || '';
                input.setCustomValidity(message);
                input.setAttribute('aria-invalid', String(Boolean(message)));
            }
            const error = row.querySelector('[data-party-error]');
            error.textContent = [...new Set(Object.values(errors))].join(' ');
            error.hidden = !error.textContent;
            const summary = row.querySelector('[data-party-total]');
            const total = Number(values.adults) + Number(values.children);
            summary.textContent = `Người lớn + trẻ em: ${Number.isInteger(total) ? total : '—'}/${caps.total} · Bé dưới 2 tuổi: ${values.infants || '—'}/${caps.infants} (tính riêng)`;
            if (Object.keys(errors).length) valid = false;
        }
        return valid;
    }
    function updateSubmit() {
        const valid = validateParties();
        submit.disabled = !value.value || !valid;
    }
    listen(form,'input', event => {
        if (event.target.matches('.ext-party input')) updateSubmit();
    });
    listen(form,'submit', event => {
        if (!validateParties()) { event.preventDefault(); event.stopImmediatePropagation(); form.reportValidity(); }
    }, {capture:true});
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
        const count = document.getElementById('ext-selected-count');
        if (count) count.textContent = 'Đã chọn ' + selected.length + '/' + rooms.length + ' phòng';
        for (const room of rooms) {
            room.closest('.ext-room').querySelectorAll('input[type="number"]').forEach(input => {
                input.disabled = !room.checked;
            });
        }
        updateSubmit();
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
        hint.textContent = !dates.size ? ''
            : dates.size > 1 ? 'Hãy chọn các phòng có cùng ngày trả.'
            : field.disabled ? 'Không có ngày gia hạn hợp lệ.'
            : 'Tối đa ' + display(max) + ' · Trả phòng ' + field.dataset.time;
        const selected = Date.parse(value.value);
        if (field.disabled || !(selected >= min && selected <= max)) value.value = '';
        updateSubmit();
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
    const receipt = document.getElementById('extension-receipt');
    if (receipt?.showModal) {
        let loading = false;
        form.addEventListener('submit', async event => {
            event.preventDefault();
            if (loading || !value.value || submit.disabled) return;
            loading = true;
            const data = new URLSearchParams(new FormData(form));
            const label = submit.textContent;
            const controller = new AbortController();
            const timeout = setTimeout(() => controller.abort(), 30000);
            submit.disabled = true;
            submit.textContent = 'Đang tính…';
            form.inert = true;
            try {
                const response = await fetch(form.getAttribute('action'), {
                    method:'POST', body:data, headers:{'X-Extension-Preview':'dialog'},
                    signal:controller.signal, redirect:'error'
                });
                const html = await response.text();
                if (response.status === 409) {
                    hint.textContent = html;
                    return;
                }
                if (!response.ok) throw new Error();
                const template = document.createElement('template');
                template.innerHTML = html;
                const approval = template.content.querySelector('.ext-confirm');
                if (!approval || !template.content.querySelector('.ext-slip')) throw new Error();
                const edit = approval.querySelector('[value="stay-extension-edit"]');
                edit.type = 'button';
                edit.onclick = () => receipt.close();
                const consent = approval.querySelector('[name="accepted"]');
                const confirm = approval.querySelector('[value="stay-extension-confirm"]');
                confirm.disabled = true;
                consent.onchange = () => { confirm.disabled = !consent.checked; };
                receipt.replaceChildren(template.content);
                receipt.showModal();
                receipt.scrollTop = 0;
            } catch {
                hint.textContent = 'Không tải được phiếu. Hãy thử lại hoặc tải lại trang.';
            } finally {
                clearTimeout(timeout);
                loading = false;
                form.inert = false;
                submit.textContent = label;
                updateSubmit();
            }
        });
        receipt.addEventListener('close', () => {
            receipt.replaceChildren();
            submit.focus({preventScroll:true});
        });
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
    listen(document, 'click', event => {
        if (event.target !== field && !panel.contains(event.target)) toggle(false);
    });
    form.addEventListener('keydown', event => {
        if (event.key === 'Escape' && !panel.hidden) {
            toggle(false);
            field.focus();
        }
    });
    listen(window, 'pageshow', refresh);
    refresh();
})();

    };
    (window.bookingViews ||= {})['extension-calendar'] = initialize;
    initialize();
})();
