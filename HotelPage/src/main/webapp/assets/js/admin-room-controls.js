import {createRoomPreview} from './room-preview.js?v=2';

const workspace = document.querySelector('.rm');
const preview = createRoomPreview(document.getElementById('room-preview'));
let filters, map, catalog, result;

function showDeletionReason(button) {
    const {name, rooms, bookings, discounts} = button.dataset;
    const reasons = [];
    if (Number(rooms)) reasons.push(rooms + ' phòng');
    if (Number(bookings)) reasons.push(bookings + ' đơn đặt phòng');
    if (discounts) reasons.push('Đang liên kết với khuyến mãi: ' + discounts);
    const hints = [];
    if (Number(bookings)) {
        hints.push('Cần giữ hạng phòng để bảo toàn lịch sử đặt phòng.');
    } else {
        if (Number(rooms)) hints.push('Hãy chuyển các phòng sang hạng khác trước khi xóa.');
        if (discounts) hints.push('Hãy kiểm tra phạm vi áp dụng trong phần quản lý khuyến mãi.');
    }
    const container = document.getElementById('type-delete-reason');
    const nodes = [];
    if (reasons.length > 0) {
        const intro = document.createElement('p');
        intro.className = 'mb-2';
        intro.textContent = 'Hạng “' + name + '” không thể xóa vì đang có:';
        const list = document.createElement('ul');
        list.className = 'room-lifecycle-reasons';
        for (const reason of reasons) {
            const item = document.createElement('li');
            item.textContent = reason;
            list.append(item);
        }
        nodes.push(intro, list);
    }
    if (hints.length > 0) {
        const note = document.createElement('p');
        note.className = 'room-lifecycle-note';
        note.textContent = hints.join(' ');
        nodes.push(note);
    }
    container.replaceChildren(...nodes);
    document.getElementById('type-delete-blocked').showModal();
}

function filterRooms(values) {
    const more = filters.querySelector('.rm-more');
    const active = Object.entries(values).filter(([key, value]) => key !== 'room-number' && value).length;
    more.textContent = active ? 'Bộ lọc (' + active + ')' : 'Bộ lọc';
    let count = 0;
    const filtering = Object.entries(values).some(([key, value]) => key !== 'floor-number' && value);
    for (const floor of map.querySelectorAll('.rm-floor')) {
        const onFloor = !values['floor-number'] || values['floor-number'] === floor.dataset.floor;
        let matches = 0;
        for (const card of floor.querySelectorAll('.rm-unit')) {
            const room = card.dataset;
            card.hidden = !onFloor ||
                (values['room-number'] && !room.number.includes(values['room-number'].trim())) ||
                (values['room-type-id'] && room.type !== values['room-type-id']) ||
                (values.status && room.state !== values.status) ||
                ((values.stay || values.cleaning) && room.state !== 'available') ||
                (values.stay && room.stay !== values.stay) ||
                (values.cleaning && room.cleaning !== values.cleaning);
            if (!card.hidden) matches++;
        }
        const add = floor.querySelector('.rm-add');
        if (add) add.hidden = filtering;
        floor.hidden = !onFloor || (!matches && filtering);
        count += matches;
    }
    result.hidden = count > 0;
    result.textContent = count ? '' : 'Không có phòng phù hợp.';
}

function filterTypes(values) {
    const rows = [...catalog.querySelectorAll('[data-sale]')];
    const query = values.q.trim().toLocaleLowerCase('vi');
    rows.sort((a, b) => {
        const diff = Number(a.dataset.price) - Number(b.dataset.price);
        return (values.sort && (values.sort === 'asc' ? diff : -diff)) || a.dataset.id - b.dataset.id;
    });
    for (const row of rows) {
        row.hidden = (values.sale && row.dataset.sale !== values.sale) ||
            !row.querySelector('strong').textContent.toLocaleLowerCase('vi').includes(query);
        catalog.append(row);
    }
    const count = rows.filter(row => !row.hidden).length;
    catalog.hidden = count === 0;
    result.hidden = count > 0;
    result.textContent = count ? '' : 'Không có hạng phòng phù hợp.';
}

function syncMetricState(values) {
    if (map) {
        let activeKey = '';
        if (!values.status && !values.stay && !values.cleaning) activeKey = 'all';
        else if (values.status === 'out_of_service' && !values.stay && !values.cleaning) activeKey = 'retired';
        else if ((!values.status || values.status === 'available') && values.stay === 'empty' && values.cleaning === 'clean') activeKey = 'ready';
        else if ((!values.status || values.status === 'available') && values.stay === 'occupied' && !values.cleaning) activeKey = 'occupied';
        else if ((!values.status || values.status === 'available') && !values.stay && values.cleaning === 'dirty') activeKey = 'dirty';
        for (const metric of workspace.querySelectorAll('[data-kpi-filter]')) {
            metric.setAttribute('aria-pressed', String(metric.dataset.kpiFilter === activeKey));
        }
    } else {
        const sale = values.sale || '';
        for (const metric of workspace.querySelectorAll('[data-kpi-sale]')) {
            metric.setAttribute('aria-pressed', String(metric.dataset.kpiSale === sale));
        }
    }
}

function applyRoomMetricFilter(key) {
    const status = filters.elements.namedItem('status');
    const stay = filters.elements.namedItem('stay');
    const cleaning = filters.elements.namedItem('cleaning');
    const reset = key === 'all';
    if (reset) {
        status.value = '';
        stay.value = '';
        cleaning.value = '';
    } else if (key === 'ready') {
        status.value = 'available';
        stay.value = 'empty';
        cleaning.value = 'clean';
    } else if (key === 'occupied') {
        status.value = 'available';
        stay.value = 'occupied';
        cleaning.value = '';
    } else if (key === 'dirty') {
        status.value = 'available';
        stay.value = '';
        cleaning.value = 'dirty';
    } else if (key === 'retired') {
        status.value = 'out_of_service';
        stay.value = '';
        cleaning.value = '';
    }
    refresh();
}

function refresh() {
    const values = Object.fromEntries(new FormData(filters));
    if (map) filterRooms(values);
    else filterTypes(values);
    syncMetricState(values);
    const next = new URLSearchParams();
    for (const [key, value] of Object.entries(values)) if (value) next.set(key, value);
    history.replaceState(null, '', location.pathname + (next.size ? '?' + next : ''));
}

function bindWorkspace() {
    filters = workspace.querySelector('[data-filters]');
    map = workspace.querySelector('#rm-map');
    catalog = workspace.querySelector('.rm-catalog');
    result = workspace.querySelector('[data-results]');
    const params = new URLSearchParams(location.search);
    for (const dialog of workspace.querySelectorAll('.rm-quick')) bindQuickAdd(dialog);
    for (const details of workspace.querySelectorAll('[data-history]')) bindHistory(details);
    for (const details of workspace.querySelectorAll('[data-service-history]')) bindServiceHistory(details);
    for (const field of filters.elements) {
        if (field.type === 'hidden' || !params.has(field.name)) continue;
        const value = params.get(field.name);
        if (field.options && !Array.from(field.options).some(option => option.value === value)) continue;
        field.value = value;
    }
    filters.addEventListener('input', refresh);
    filters.addEventListener('submit', event => { event.preventDefault(); refresh(); });
    refresh();
}

function bindQuickAdd(dialog) {
    const form = dialog.querySelector('form');
    const quantity = form.querySelector('[data-quantity]');
    const type = form.elements.namedItem('room-type-id');
    const previewNumbers = form.querySelector('output');
    const error = form.querySelector('[role="alert"]');
    const reload = form.querySelector('[data-reload]');
    const submit = form.querySelector('[type="submit"]');
    const numbers = Array.from(quantity.options, option => option.dataset.number);
    const floor = dialog.closest('.rm-floor').dataset.floor;
    const overrides = form.querySelector('.rm-overrides');
    const assignments = form.querySelector('[data-assignments]');
    const total = form.querySelector('.rm-total');
    let saving = false;

    function updateDefault() {
        const name = type.value ? type.selectedOptions[0].textContent : 'hạng mặc định';
        let custom = 0;
        for (const field of assignments.querySelectorAll('select')) {
            field.options[0].textContent = 'Dùng chung · ' + name;
            if (field.value) custom++;
        }
        total.textContent = 'Sẽ thêm ' + quantity.value + ' phòng' + (custom ? ' · ' + custom + ' phòng chọn hạng riêng' : '');
    }

    function updateNumbers() {
        const count = Number(quantity.value);
        previewNumbers.value = numbers.slice(0, count).map(n => '#' + n).join(', ');
        overrides.hidden = count < 2;
        if (overrides.hidden) overrides.open = false;
        const rows = count > 1 ? count : 0;
        while (assignments.childElementCount > rows) assignments.lastElementChild.remove();
        while (assignments.childElementCount < rows) {
            const index = assignments.childElementCount;
            const label = document.createElement('label');
            label.textContent = 'Phòng ' + numbers[index];
            const field = type.cloneNode(true);
            field.removeAttribute('id');
            field.removeAttribute('autofocus');
            field.required = false;
            field.name = 'type-' + floor + '-' + index;
            field.value = '';
            label.append(field);
            assignments.append(label);
        }
        updateDefault();
    }

    for (const trigger of dialog.closest('.rm-floor').querySelectorAll('[data-quick-add]')) {
        trigger.addEventListener('click', () => {
            form.reset();
            overrides.open = false;
            type.value = filters.elements.namedItem('room-type-id').value;
            updateNumbers();
            dialog.showModal();
        });
    }
    quantity.addEventListener('change', updateNumbers);
    type.addEventListener('change', updateDefault);
    assignments.addEventListener('change', updateDefault);
    reload.addEventListener('click', () => {
        dialog.close();
        refreshWorkspace();
    });
    for (const cancel of form.querySelectorAll('[data-cancel]')) {
        cancel.addEventListener('click', () => { if (!saving) dialog.close(); });
    }
    dialog.addEventListener('cancel', event => { if (saving) event.preventDefault(); });
    form.addEventListener('submit', async event => {
        event.preventDefault();
        if (saving || submit.disabled) return;
        const body = new URLSearchParams(new FormData(form));
        saving = true;
        submit.disabled = true;
        for (const field of form.querySelectorAll('select')) field.disabled = true;
        submit.textContent = 'Đang thêm…';
        try {
            const response = await fetch(form.getAttribute('action'), {
                method: 'POST', headers: {Accept: 'application/json'}, body, redirect: 'error'
            });
            const result = await response.json();
            if (!response.ok || !result.created?.length) {
                throw new Error(result.message || 'Không thể thêm phòng. Hãy tải lại để kiểm tra.');
            }
            dialog.close();
            await refreshWorkspace('Đã thêm phòng ' + result.created.map(number => '#' + number).join(', ') + '.');
        } catch (failure) {
            saving = false;
            error.textContent = failure instanceof TypeError || failure instanceof SyntaxError
                ? 'Chưa xác nhận được kết quả. Hãy tải lại danh sách trước khi thử lại.'
                : failure.message;
            error.hidden = reload.hidden = false;
            submit.hidden = true;
            reload.focus();
        }
    });
}

workspace.addEventListener('click', event => {
    if (event.target.matches('dialog.rm-sheet[open]')) {
        const box = event.target.getBoundingClientRect();
        if (event.clientX < box.left || event.clientX > box.right || event.clientY < box.top || event.clientY > box.bottom) {
            event.target.close();
            return;
        }
    }
    const button = event.target.closest('button');
    if (!button) return;
    const sheet = button.closest('.rm-sheet');
    if (button.matches('[data-kpi-filter]')) {
        const key = button.dataset.kpiFilter;
        applyRoomMetricFilter(button.getAttribute('aria-pressed') === 'true' && key !== 'all' ? 'all' : key);
    } else if (button.matches('[data-kpi-sale]')) {
        const sale = filters.elements.namedItem('sale');
        const nextSale = button.dataset.kpiSale;
        sale.value = button.getAttribute('aria-pressed') === 'true' && nextSale !== '' ? '' : nextSale;
        refresh();
    } else if (button.matches('[data-delete-blocked]')) {
        showDeletionReason(button);
    } else if (button.matches('[data-sale-unavailable]')) {
        document.getElementById('sale-unavailable-message').textContent = button.dataset.saleUnavailable;
        document.getElementById('sale-unavailable').showModal();
    } else if (button.matches('.rm-more')) {
        button.setAttribute('aria-expanded', String(button.getAttribute('aria-expanded') !== 'true'));
    } else if (button.dataset.open) {
        document.getElementById(button.dataset.open).showModal();
    } else if (button.hasAttribute('data-dismiss')) {
        sheet.close();
    } else if (button.dataset.forward) {
        sheet.close();
        const menu = sheet.closest('.rm-type').querySelector('.rm-menu');
        menu.querySelector(button.dataset.forward === 'sale' ? 'form button' : 'button.text-danger').click();
    } else if (button.hasAttribute('data-admin-room-preview')) {
        sheet.close();
        const trigger = document.querySelector('[data-open="' + sheet.id + '"]');
        preview.open(trigger, {name: button.dataset.previewName, url: button.dataset.previewUrl, stock: button.dataset.stock});
    }
});

const bookingStates = {pending:'Chờ xác nhận', confirmed:'Đã xác nhận', checked_in:'Đang ở',
    checked_out:'Đã trả phòng', completed:'Hoàn thành', cancelled:'Đã hủy'};
function bindLazyHistory(details, query, urlPrefix, dataKey, emptyText, errorText, formatRow) {
    details.addEventListener('toggle', async () => {
        if (!details.open || details.dataset.loaded) return;
        details.dataset.loaded = 'true';
        const list = details.querySelector('div');
        list.textContent = 'Đang tải…';
        try {
            const response = await fetch(urlPrefix + query);
            if (!response.ok) throw new Error();
            const payload = await response.json();
            const items = payload[dataKey] || [];
            list.textContent = items.length ? '' : emptyText;
            for (const item of items) {
                const row = document.createElement('span');
                row.textContent = formatRow(item);
                list.append(row);
            }
        } catch {
            delete details.dataset.loaded;
            list.textContent = errorText;
        }
    });
}
function formatBookingDate(value) {
    return value?.replace(/^(\d{4})-(\d{2})-(\d{2})$/, '$3/$2/$1') || '—';
}

function bindHistory(details) {
    bindLazyHistory(
        details,
        details.dataset.history,
        'room?view=related-bookings&',
        'bookings',
        'Chưa có đơn đặt phòng.',
        'Không tải được đơn. Đóng và mở lại để thử lại.',
        booking => '#' + booking.id + ' · ' + (bookingStates[booking.status] || booking.status)
            + ' · ' + formatBookingDate(booking.arrival) + ' → ' + formatBookingDate(booking.departure)
    );
}
function bindServiceHistory(details) {
    bindLazyHistory(
        details,
        details.dataset.serviceHistory,
        'room?view=service-events&',
        'events',
        'Chưa có sự kiện dịch vụ.',
        'Không tải được sự kiện dịch vụ. Đóng và mở lại để thử lại.',
        event => event.time + ' · ' + event.action + ' · ' + event.actor
    );
}

const errorNotice = document.getElementById('rm-error');
const retry = errorNotice.querySelector('[data-retry]');

function showError(message) {
    errorNotice.querySelector('span').textContent = message;
    errorNotice.hidden = false;
    errorNotice.scrollIntoView({block: 'nearest'});
}

retry.addEventListener('click', () => refreshWorkspace());

// After a committed change, only retry the read. Never repeat the mutation.
export async function refreshWorkspace(message = '', focusSelector = '') {
    const panel = workspace.querySelector('.rm-panel');
    if (panel.inert) return;
    const expanded = filters.querySelector('.rm-more')?.getAttribute('aria-expanded');
    const url = new URL(location.href);
    url.searchParams.set('fragment', 'workspace');
    panel.inert = true;
    panel.setAttribute('aria-busy', 'true');
    retry.disabled = true;
    try {
        const response = await fetch(url, {cache: 'no-store', redirect: 'error'});
        if (!response.ok) throw new Error();
        const template = document.createElement('template');
        template.innerHTML = await response.text();
        const next = template.content.querySelector('.rm-panel');
        if (!next?.querySelector('[data-filters]') || !next.querySelector(map ? '#rm-map' : '.rm-catalog')) {
            throw new Error();
        }
        const y = window.scrollY;
        const x = window.scrollX;
        panel.replaceWith(next);
        bindWorkspace();
        if (expanded) filters.querySelector('.rm-more').setAttribute('aria-expanded', expanded);
        if (focusSelector) next.querySelector(focusSelector)?.focus({preventScroll: true});
        window.scrollTo({left: x, top: y, behavior: 'instant'});
        errorNotice.hidden = true;
    } catch {
        showError((message ? message + ' ' : '') + 'Chưa cập nhật được danh sách. Hãy thử lại.');
    } finally {
        panel.inert = false;
        panel.removeAttribute('aria-busy');
        retry.disabled = false;
    }
}

// management.js dispatches a second submit after the confirmation dialog is accepted.
workspace.addEventListener('submit', async event => {
    const form = event.target;
    if (!form.matches('.rm-menu form[data-confirm]')) return;
    event.preventDefault();
    if (form.dataset.confirmed !== 'true' || workspace.inert) return;
    const body = new URLSearchParams(new FormData(form));
    const id = body.get('id');
    workspace.inert = true;
    try {
        const response = await fetch(form.getAttribute('action'), {
            method: 'POST', headers: {Accept: 'application/json'}, body, redirect: 'error'
        });
        if (!response.headers.get('content-type')?.includes('application/json')) throw new Error();
        const data = await response.json();
        if (!response.ok) {
            showError(data.message || 'Không thể thực hiện thao tác.');
            return;
        }
        workspace.inert = false;
        await refreshWorkspace(data.message, '[data-open="type-' + id + '"]');
    } catch {
        showError('Chưa xác nhận được kết quả. Hãy cập nhật danh sách trước khi thử lại.');
    } finally {
        workspace.inert = false;
    }
});

bindWorkspace();
