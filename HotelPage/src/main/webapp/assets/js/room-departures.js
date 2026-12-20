(() => {
    const hotelClock = new Intl.DateTimeFormat('sv-SE', {
        timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
        hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23'
    });
    const hotelTime = minutes => hotelClock.format(new Date(Date.now() + minutes * 60000)).replace(' ', 'T');
    const seconds = clock => clock.split(':').map(Number).reduce((total, part, i) => total + part * [3600, 60, 1][i], 0);

    function bindRecord(form) {
        const fields = form.elements;
        const output = form.querySelector('output');
        function show(name, visible) {
            const input = fields[name];
            input.closest('label').hidden = !visible;
            input.disabled = !visible;
            input.required = visible;
        }
        function update() {
            const room = fields.roomState.value;
            const vacant = room === 'vacant';
            const known = vacant && fields.finding.value === 'vacant_verified';
            show('checked', room !== 'unchecked');
            form.querySelector('[data-checked-label]').textContent = vacant ? 'Giờ xác nhận thu hồi phòng' : 'Giờ kiểm tra phòng';
            show('finding', vacant);
            show('observed', known);
            show('nextCheck', !known);
            const help = form.querySelector('[data-next-help]');
            help.hidden = known;
            help.textContent = vacant ? 'Ghi căn cứ thu hồi phòng. Admin sẽ chốt khoản phí hoặc nhận theo dõi ngoại lệ; không tự miễn phí vì thiếu giờ bàn giao.'
                : 'Đặt hạn liên hệ hoặc kiểm tra lại để ca trực tiếp tục theo dõi.';
            form.querySelector('[data-vacant-help]').hidden = !vacant;
            const knownHelp = form.querySelector('[data-known-help]');
            if (knownHelp) knownHelp.hidden = !known;
            // Do not use the form-open time as a maximum for a known handover.
            // Only an earlier confirmed vacancy provides an independent upper bound.
            fields.observed.max = form.dataset.knownMax || fields.checked.value || hotelTime(0);
            fields.observed.setCustomValidity(known && fields.observed.value && fields.observed.value > hotelTime(0)
                ? 'Giờ bàn giao không được ở tương lai.' : '');
            fields.checked.max = hotelTime(0);
            output.textContent = '';
            if (!known || !fields.observed.value || !fields.observed.validity.valid) return;
            const [day, clock] = fields.observed.value.split('T');
            const nights = (Date.parse(day) - Date.parse(fields.due.value)) / 86400000;
            const rate = Number(form.dataset.rate);
            const time = seconds(clock);
            const fee = nights < 0 ? 0 : nights * rate + Math.ceil(rate * (time <= seconds(form.dataset.free) ? 0 : time <= 18 * 3600 ? 0.5 : 1));
            output.textContent = 'Phí tạm tính · ' + fee.toLocaleString('vi-VN') + ' ₫';
        }
        function refreshTimes() {
            const now = hotelTime(0);
            fields.checked.max = now;
            fields.nextCheck.min = now;
            if (!form.dataset.originalCheck) fields.checked.value = now;
            if (!fields.nextCheck.value || fields.nextCheck.value <= now) fields.nextCheck.value = hotelTime(15);
            update();
        }
        fields.roomState.onchange = () => {
            const same = fields.roomState.value === form.dataset.originalRoom;
            fields.checked.value = same && form.dataset.originalCheck ? form.dataset.originalCheck : hotelTime(0);
            if (fields.roomState.value !== 'vacant') {
                fields.finding.value = '';
                fields.observed.value = '';
            }
            update();
        };
        fields.finding.onchange = () => {
            update();
        };
        fields.observed.onfocus = update;
        fields.checked.onfocus = update;
        fields.checked.oninput = update;
        fields.observed.oninput = update;
        refreshTimes();
        return refreshTimes;
    }

    function bindFeePolicy(form) {
        const fields = form.elements;
        const output = form.querySelector('output');
        const button = form.querySelector('button');
        const money = value => value.toLocaleString('vi-VN') + ' ₫';
        function update() {
            const basis = fields.feeBasis.value;
            const known = basis === 'known';
            fields.quotedFee.value = '';
            button.disabled = true;
            output.textContent = 'Nhập giờ bàn giao để xem phụ phí.';
            const { rate: rateText, due, recovered, free } = form.dataset;
            const rate = Number(rateText);
            if (!known || !Number.isFinite(rate) || rate < 0) return;
            let amount;
            let calculation;
            if (known) {
                const actual = fields.feeObserved.value;
                if (!actual) { output.textContent = 'Nhập giờ bàn giao có căn cứ.'; return; }
                if (!recovered || actual > recovered || actual > hotelTime(0)) {
                    output.textContent = 'Giờ bàn giao không được sau giờ thu hồi hoặc ở tương lai.'; return;
                }
                const [day, clock] = actual.split('T');
                const nights = (Date.parse(day) - Date.parse(due)) / 86400000;
                const percent = seconds(clock) <= seconds(free) ? 0 : seconds(clock) <= 18 * 3600 ? 50 : 100;
                amount = nights < 0 ? 0 : nights * rate + Math.ceil(rate * percent / 100);
                calculation = nights < 0 ? 'Bàn giao trước ngày trả dự kiến' : `${nights > 0 ? nights + ' ngày × ' + money(rate) + ' + ' : ''}${percent}% × ${money(rate)}`;
            } else return;
            if (!Number.isFinite(amount)) return;
            fields.quotedFee.value = String(amount);
            output.textContent = `${calculation} = ${money(amount)}`;
            button.disabled = false;
        }
        form.addEventListener('input', update);
        form.addEventListener('change', update);
        update();
    }

    function initialize() {
        document.querySelectorAll('[data-departures]').forEach(root => {
            const rows = [...root.querySelectorAll('article[data-status]')];
            const input = root.querySelector('[type=search]');
            const filter = root.querySelector('[data-status-filter]');
            const pages = root.querySelector('[data-pages]');
            const buttons = root.querySelectorAll('[data-state]');
            const normalize = value => value.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/[\s.#-]/g, '');
            const matchesState = (row, state) => !state || (state === 'upcoming' ? row.dataset.upcoming === 'true' : row.dataset.status === state);
            let page = 0;
            function render() {
                const term = normalize(input.value);
                const matches = rows.filter(row => (!filter || matchesState(row, filter.value))
                    && normalize(row.firstElementChild.textContent + ' ' + row.dataset.phone).includes(term));
                rows.forEach(row => { row.hidden = true; });
                matches.slice(page * 10, page * 10 + 10).forEach(row => { row.hidden = false; });
                root.querySelector('[data-empty]').hidden = matches.length > 0;
                pages.hidden = matches.length <= 10;
                pages.firstElementChild.disabled = page === 0;
                pages.lastElementChild.disabled = (page + 1) * 10 >= matches.length;
                pages.querySelector('span').textContent = (page + 1) + ' / ' + Math.ceil(matches.length / 10);
                buttons.forEach(b => b.setAttribute('aria-pressed', String(b.dataset.state === filter.value)));
            }
            function reset() { page = 0; render(); }
            buttons.forEach(b => {
                b.querySelector('b').textContent = rows.filter(r => matchesState(r,b.dataset.state)).length;
                b.onclick = () => { filter.value = b.dataset.state; reset(); };
            });
            pages.firstElementChild.onclick = () => { page--; render(); };
            pages.lastElementChild.onclick = () => { page++; render(); };
            input.oninput = reset;
            if (filter) filter.onchange = reset;
            rows.forEach(row => {
                const dialog = row.querySelector('dialog');
                dialog.querySelectorAll('[data-fee-policy]').forEach(bindFeePolicy);
                const form = dialog.querySelector('[data-departure-record-v2]');
                const refresh = form ? bindRecord(form) : () => {};
                row.querySelector('[data-open]').onclick = () => { refresh(); dialog.showModal(); };
                dialog.querySelector('[data-close]').onclick = () => dialog.close();
            });
            const target = rows.findIndex(row => '#' + row.id === location.hash);
            if (target >= 0) {
                page = Math.floor(target / 10);
                render();
                const button = rows[target].querySelector('[data-open]');
                if (!rows[target].querySelector('dialog').open) button.click();
            } else {
                render();
            }
        });
    }
    (window.bookingViews ||= {})['room-departures'] = initialize;
    initialize();
})();
