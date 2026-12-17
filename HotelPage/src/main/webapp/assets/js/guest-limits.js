(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    for (const info of document.querySelectorAll('.guest-capacity .capacity-info')) {
        const badge = info.closest('.guest-capacity');
        const reveal = () => badge.classList.remove('tip-dismissed');
        info.addEventListener('pointerenter', reveal);
        info.addEventListener('focus', reveal);
        info.addEventListener('click', () => {
            reveal();
            info.focus({preventScroll:true});
        });
        info.addEventListener('keydown', event => {
            if (event.key === 'Escape') badge.classList.add('tip-dismissed');
        });
    }
    for (const footer of document.querySelectorAll('.online-arrivals-footer')) {
        const mode = footer.querySelector('select[name="guestMode"]');
        const reason = footer.querySelector('input[name="correctionReason"]');
        if (!mode || !reason) continue;
        function syncReason() {
            const correcting = mode.value === 'correct';
            reason.closest('label').hidden = !correcting;
            reason.disabled = !correcting;
            reason.required = correcting;
            if (!correcting) reason.value = '';
        }
        mode.addEventListener('change', syncReason);
        listen(window, 'pageshow', syncReason);
        syncReason();
        for (const box of footer.closest('form').querySelectorAll('.guest-short-stay')) {
            const room = box.closest('.arrival-room');
            const counts = Array.from(room.querySelectorAll('input[data-age]'));
            const toggle = box.querySelector('input[type="checkbox"]');
            const panel = box.querySelector('.guest-departures');
            const labels = {adults:'Người lớn', children:'Trẻ em', infants:'Bé dưới 2 tuổi'};
            const due = box.dataset.due;
            const today = new Intl.DateTimeFormat('sv-SE',{timeZone:'Asia/Ho_Chi_Minh'}).format(new Date());
            const additions = field => Math.max(0, Math.min(+field.max,field.valueAsNumber) - Number(field.defaultValue)) || 0;
            const groups = new Map();
            function createGroup(field) {
                const age = field.dataset.age;
                const key = box.dataset.detail + '-' + age;
                const group = document.createElement('div');
                group.className = 'gd-group';
                group.innerHTML = '<div class="gd-head"><b></b><button type="button">+ Thêm nhóm</button></div><div class="gd-rows"></div><small></small>';
                const rows = group.querySelector('.gd-rows');
                const add = group.querySelector('button');
                const note = group.querySelector('small');
                function refresh() {
                    const total = additions(field);
                    group.querySelector('b').textContent = labels[age] + ' · ' + total;
                    const inputs = [...rows.querySelectorAll('input[type=number]')];
                    const left = total - inputs.reduce((n,input)=>n + (input.valueAsNumber || 0),0);
                    inputs.forEach(input => input.max = Math.max(0,left + (input.valueAsNumber || 0)));
                    add.hidden = left <= 0;
                    note.hidden = left === 0;
                    note.textContent = left < 0 ? 'Vượt số khách bổ sung' :
                        left + ' khách ở đến ' + due.split('-').reverse().join('/');
                }
                function insert() {
                    const row = document.createElement('div');
                    row.className = 'gd-row';
                    row.innerHTML = '<label>Số khách<input type="number" min="1" value="1" required></label>' +
                        '<label>Ngày rời<input type="date" required></label><button type="button">Bỏ</button>';
                    const [count,date] = row.querySelectorAll('input');
                    count.name = 'departCount-' + key;
                    date.name = 'departOn-' + key;
                    date.min = today;
                    date.max = due;
                    count.addEventListener('input',refresh);
                    row.querySelector('button').onclick = () => {
                        row.remove();
                        refresh();
                        if (!panel.querySelector('.gd-row')) {
                            toggle.checked = false;
                            syncDeparture();
                        }
                    };
                    rows.append(row);
                    refresh();
                }
                add.onclick = insert;
                panel.append(group);
                groups.set(field,{group,refresh,insert});
                refresh();
            }
            function syncDeparture() {
                const active = counts.filter(field => additions(field)>0);
                box.hidden = !active.length || mode.value === 'leave' || !due || due <= today;
                if (box.hidden) toggle.checked = false;
                panel.hidden = !toggle.checked;
                for (const [field,item] of groups) {
                    if (panel.hidden || !active.includes(field)) {
                        item.group.remove();
                        groups.delete(field);
                    }
                }
                if (panel.hidden) return;
                for (const field of active) {
                    if (!groups.has(field)) createGroup(field);
                    groups.get(field).refresh();
                }
                if (active.length === 1 && !panel.querySelector('.gd-row')) groups.get(active[0]).insert();
            }
            counts.forEach(field => field.addEventListener('input', syncDeparture));
            toggle.addEventListener('change', syncDeparture);
            mode.addEventListener('change', syncDeparture);
            listen(window, 'pageshow', syncDeparture);
            syncDeparture();
        }
    }

    for (const grid of document.querySelectorAll('[data-guest-limit]')) {
        const fields = Array.from(grid.querySelectorAll('input[data-age]'));
        const error = grid.nextElementSibling;
        if (!fields.length || !error?.matches('.guest-error')) continue;
        const limit = Number(grid.dataset.guestLimit);
        const capacity = grid.closest('.arrival-room, .arrival-checkin-party')?.querySelector('.guest-capacity');
        function validate() {
            let message = '';
            let total = 0;
            for (const input of fields) {
                input.setCustomValidity('');
                if (input.disabled) continue;
                const count = input.valueAsNumber;
                const group = input.dataset.age;
                total += count;
                if (count > Number(input.max)) {
                    const age = {adults:'người lớn', children:'trẻ em', infants:'bé dưới 2 tuổi'};
                    message = 'Phòng chỉ nhận tối đa ' + input.max + ' ' + age[group] + '.';
                } else if (group === 'adults' && count === 0) {
                    message = 'Mỗi phòng đang ở cần ít nhất một người lớn.';
                }
            }
            if (capacity) {
                capacity.querySelector('b').textContent = (Number.isFinite(total) ? total : '–') + '/' + limit;
                capacity.classList.toggle('over-limit', total > limit);
            }
            if (!message && total > limit) message = 'Vượt sức chứa tối đa của phòng.';
            error.textContent = message;
            error.hidden = !message;
            fields[0].setCustomValidity(message);
        }
        grid.addEventListener('input', validate);
        grid.closest('form')?.addEventListener('change', validate);
        validate();
    }
})();

    };
    (window.bookingViews ||= {})['guest-limits'] = initialize;
    initialize();
})();
