const dialog = document.getElementById('room-lifecycle');
if (dialog) {
    const title = dialog.querySelector('h2');
    const content = dialog.querySelector('[data-room-content]');
    const feedback = dialog.querySelector('[data-room-feedback]');
    const dateFormat = new Intl.DateTimeFormat('vi-VN', {day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'UTC'});
    const stateLabels = {
        available: 'Đang hoạt động',
        maintenance: 'Đang bảo trì',
        out_of_service: 'Ngừng khai thác'
    };
    let opener;
    let room;
    let dirty = false;
    let busy = false;
    // Keep one inline picker inside the modal so it stays in the dialog's top layer.
    const panel = document.createElement('div');
    panel.className = 'maintenance-picker';
    panel.id = 'maintenance-picker';
    panel.hidden = true;
    let picker;
    let activeField;

    function readDate(input) {
        const match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(input.value.trim());
        if (!match) return null;
        const date = new Date(+match[3], +match[2] - 1, +match[1]);
        return date.getDate() === +match[1] && date.getMonth() === +match[2] - 1 ? date : null;
    }

    function closeCalendar() {
        panel.hidden = true;
        activeField?.querySelector('button').setAttribute('aria-expanded', 'false');
        activeField = null;
    }

    function openCalendar(field) {
        closeCalendar();
        activeField = field;
        const start = content.querySelector('#room-maintenance-start');
        const input = field.querySelector('input');
        if (input.readOnly) return;
        const today = dialog.dataset.today || new Date().toLocaleDateString('sv-SE', {timeZone: 'Asia/Ho_Chi_Minh'});
        const minDate = new Date(today + 'T00:00:00');
        const from = readDate(start);
        if (input !== start) {
            if (from && from > minDate) minDate.setTime(from.getTime());
            minDate.setDate(minDate.getDate() + 1);
        }
        const selected = readDate(input);
        const months = panel.parentElement.clientWidth >= 590 ? 2 : 1;
        panel.hidden = false;
        field.querySelector('button').setAttribute('aria-expanded', 'true');
        picker.setOptions({
            minDate, maxDate: dialog.dataset.latestReopen || null, startDate: selected && selected >= minDate ? selected : null,
            numberOfMonths: months, numberOfColumns: months
        });
        if (!selected || selected < minDate) picker.gotoDate(minDate);
        panel.scrollIntoView({block: 'nearest'});
    }

    function setupMaintenanceCalendars() {
        if (!window.Litepicker) return;
        closeCalendar();
        const dates = content.querySelector('.room-maintenance-dates');
        dates.after(panel);
        if (!picker) {
            picker = new Litepicker({
                element: panel, inlineMode: true, singleMode: true,
                lang: 'vi-VN', format: 'DD/MM/YYYY',
                setup(calendar) {
                    calendar.on('selected', date => {
                        if (!activeField) return;
                        const input = activeField.querySelector('input');
                        input.value = date.format('DD/MM/YYYY');
                        const reopen = content.querySelector('#room-maintenance-reopen');
                        if (input !== reopen) {
                            if (readDate(reopen) <= readDate(input)) reopen.value = '';
                            openCalendar(reopen.parentElement);
                        } else {
                            closeCalendar();
                            input.focus({preventScroll: true});
                        }
                    });
                }
            });
        }
        for (const field of dates.querySelectorAll('.room-maintenance-date-input')) {
            const button = field.querySelector('button');
            button.hidden = false;
            button.setAttribute('aria-controls', panel.id);
            button.setAttribute('aria-expanded', 'false');
            button.addEventListener('click', () => activeField === field ? closeCalendar() : openCalendar(field));
            field.querySelector('input').addEventListener('click', () => openCalendar(field));
        }
        dates.closest('form').addEventListener('reset', closeCalendar);
    }

    dialog.addEventListener('click', event => {
        if (!event.composedPath().includes(panel) && !event.target.closest('.room-maintenance-date-input')) closeCalendar();
    }, true);
    dialog.addEventListener('keydown', event => {
        if (event.key === 'Escape' && activeField) {
            event.preventDefault();
            activeField.querySelector('button').focus();
            closeCalendar();
        }
    });
    dialog.addEventListener('close', closeCalendar);



    function url(key, action) {
        const address = new URL(dialog.dataset.endpoint, window.location.href);
        address.searchParams.set(key, action);
        address.searchParams.set('roomNumber', room.number);
        return address;
    }

    function useTemplate(id) {
        content.replaceChildren(document.getElementById(id).content.cloneNode(true));
    }

    function status(message, error = false) {
        feedback.classList.toggle('is-error', error);
        feedback.textContent = message;
    }

    function confirmAction(action) {
        const label = action === 'delete' ? 'Xóa hẳn' : action === 'retire-room' ? 'Ngừng khai thác' : 'Mở lại khai thác';
        const locked = action === 'delete' && room.canDelete === 'false';
        title.textContent = (locked ? 'Không thể xóa' : label) + ' phòng #' + room.number;
        useTemplate('room-confirm-template');
        const text = content.querySelector('[data-room-confirm-text]');
        const form = content.querySelector('form');
        const actionButton = form.querySelector('[data-room-confirm]');
        form.dataset.roomForm = action;
        if (locked) {
            const history = [
                [room.bookings, 'đơn đặt phòng'],
                [room.maintenance, 'lịch bảo trì'],
                [room.service, 'sự kiện dịch vụ']
            ].filter(([count]) => Number(count) > 0).map(([count, label]) => count + ' ' + label).join(', ');
            const retired = room.state === 'out_of_service';
            text.textContent = 'Phòng #' + room.number + ' có ' + history + '. Hồ sơ cần được giữ để đối soát.'
                + (retired ? ' Phòng hiện đã ngừng khai thác.' : '');
            form.querySelector('[data-room-close]').textContent = 'Đóng';
            actionButton.hidden = retired;
            actionButton.type = 'button';
            actionButton.classList.add('btn-outline-danger');
            actionButton.dataset.openRetirement = '';
            actionButton.textContent = 'Ngừng khai thác phòng này';
        } else {
            text.textContent = action === 'delete'
                ? 'Xóa vĩnh viễn hồ sơ phòng này và giải phóng số phòng.'
                : action === 'retire-room'
                    ? 'Phòng sẽ ngừng nhận đặt mới. Lịch sử và số phòng được giữ lại. Bạn có thể mở lại khai thác bất cứ lúc nào.'
                    : 'Phòng trở lại trạng thái đang hoạt động.';
            actionButton.classList.add(action === 'reopen-room' ? 'room-lifecycle-primary' : 'btn-danger');
            actionButton.textContent = label;
        }
    }

    function editPeriod(period) {
        if (busy && period) return;
        const form = content.querySelector('form');
        form.reset();
        form.dataset.roomForm = period ? 'update-maintenance' : 'schedule-maintenance';
        const id = form.elements.namedItem('maintenance-id');
        id.disabled = !period;
        id.value = period?.id ?? '';
        const start = form.elements.namedItem('starts-on');
        start.readOnly = Boolean(period);
        start.parentElement.querySelector('button').disabled = Boolean(period);
        form.querySelector('[data-cancel-edit]').hidden = !period;
        form.querySelector('[type=submit]').textContent = period ? 'Cập nhật lịch' : 'Lưu lịch';
        if (period) {
            const format = value => value.split('-').reverse().join('/');
            start.value = format(period.start);
            const reopen = form.elements.namedItem('reopens-on');
            reopen.value = format(period.reopen);
            form.elements.reason.value = period.reason;
            reopen.focus();
        }
    }

    async function loadMaintenance() {
        const region = content.querySelector('[data-room-maintenance-list]');
        region.textContent = 'Đang tải lịch…';
        try {
            const response = await fetch(url('view', 'maintenance'), {headers: {Accept: 'application/json'}});
            if (!response.ok) throw new Error('Không thể tải lịch bảo trì.');
            const {periods, today, latestReopen} = await response.json();
            if (!region.isConnected) return;
            dialog.dataset.today = today;
            dialog.dataset.latestReopen = latestReopen;
            region.replaceChildren();
            if (!periods.length) {
                region.textContent = 'Chưa có lịch bảo trì.';
            }
            for (const period of periods) {
                const row = document.createElement('form');
                row.className = 'room-maintenance-period';
                row.dataset.roomForm = period.inProgress ? 'end-maintenance' : 'cancel-maintenance';
                const detail = document.createElement('div');
                const dates = document.createElement('strong');
                dates.textContent = dateFormat.format(new Date(period.start)) + ' → ' + dateFormat.format(new Date(period.reopen));
                const reason = document.createElement('div');
                reason.textContent = period.reason;
                detail.append(dates, reason);
                const id = document.createElement('input');
                id.type = 'hidden';
                id.name = 'maintenance-id';
                id.value = period.id;
                const button = document.createElement('button');
                button.type = 'submit';
                button.className = 'btn btn-outline-secondary';
                button.textContent = period.inProgress ? 'Kết thúc sớm' : 'Hủy lịch';
                const edit = document.createElement('button');
                edit.type = 'button';
                edit.className = 'btn btn-outline-secondary';
                edit.textContent = 'Sửa lịch';
                edit.addEventListener('click', () => editPeriod(period));
                row.append(detail, id, edit, button);
                region.append(row);
            }
        } catch (error) {
            region.textContent = error.message;
        }
    }

    function openAction(trigger) {
        opener = trigger.closest('.dropdown')?.querySelector('[data-bs-toggle="dropdown"]') ?? trigger;
        room = trigger.closest('[data-room-actions]').dataset;
        const action = trigger.dataset.roomAction;
        status('');
        if (action === 'update') {
            title.textContent = 'Sửa phòng #' + room.number;
            useTemplate('room-edit-type-template');
            const location = content.querySelector('[data-room-location]');
            location.textContent = 'Phòng #' + room.number + ' · ' + (room.floor ? 'Tầng ' + room.floor : 'Chưa gán tầng') + ' ';
            const state = document.createElement('span');
            state.className = 'room-admin-tag ' + (room.state === 'maintenance' ? 'is-amber' : room.state === 'available' ? 'is-green' : 'is-neutral');
            state.textContent = stateLabels[room.state];
            location.append(state);
            content.querySelector('select').value = room.type;
        } else if (action === 'maintenance') {
            title.textContent = 'Bảo trì phòng #' + room.number + (room.floor ? ' · Tầng ' + room.floor : '');
            useTemplate('room-maintenance-template');
            content.querySelector('[data-cancel-edit]').addEventListener('click', () => {
                if (!busy) editPeriod(null);
            });
            loadMaintenance();
        } else {
            confirmAction(action);
        }
        window.bootstrap?.Tooltip.getInstance(trigger)?.hide();
        dialog.showModal();
        if (action === 'maintenance') setupMaintenanceCalendars();
    }

    document.addEventListener('click', event => {
        const trigger = event.target.closest('[data-room-action]');
        if (trigger && !dialog.open) openAction(trigger);
    });
    dialog.addEventListener('click', event => {
        if (event.target.closest('[data-room-close]') && !busy) dialog.close();
        if (event.target.closest('[data-open-retirement]')) {
            status('');
            confirmAction('retire-room');
            content.querySelector('[data-room-close]').focus();
        }
    });
    dialog.addEventListener('cancel', event => {
        if (busy) event.preventDefault();
    });
    dialog.addEventListener('close', () => {
        if (dirty) window.location.reload();
        else opener?.focus();
    });

    dialog.addEventListener('submit', async event => {
        event.preventDefault();
        const form = event.target;
        const action = form.dataset.roomForm;
        if (!action || busy) return;
        const params = new URLSearchParams(new FormData(form));
        if (action === 'schedule-maintenance' || action === 'update-maintenance') {
            if (action === 'update-maintenance') params.delete('starts-on');
            for (const name of ['starts-on', 'reopens-on']) {
                if (!params.has(name)) continue;
                const date = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(params.get(name).trim());
                if (!date) {
                    status('Nhập ngày theo định dạng dd/mm/yyyy.', true);
                    form.elements.namedItem(name).focus();
                    return;
                }
                params.set(name, date[3] + '-' + date[2] + '-' + date[1]);
            }
        }
        const button = event.submitter;
        busy = true;
        button.disabled = true;
        status('Đang lưu…');
        try {
            const response = await fetch(url('action', action), {
                method: action === 'delete' ? 'DELETE' : 'POST',
                headers: {Accept: 'application/json', 'X-CSRF-Token': dialog.dataset.csrf},
                body: action === 'delete' ? undefined : params
            });
            if (!response.headers.get('content-type')?.includes('application/json')) {
                throw new Error('Phiên đăng nhập có thể đã hết hạn. Hãy tải lại trang.');
            }
            const result = await response.json();
            if (!response.ok) {
                const ids = result.bookingIds?.map(id => '#' + id).join(', ');
                throw new Error(result.message + (ids ? ' Đơn liên quan: ' + ids : ''));
            }
            if (result.roomTypeInactive) {
                result.message += ' Hạng phòng đang tạm ẩn. Hãy mở bán lại hạng khi sẵn sàng nhận khách.';
            }
            dirty = true;
            status(result.message);
            if (action.endsWith('maintenance')) {
                editPeriod(null);
                await loadMaintenance();
                content.querySelector('#room-maintenance-start').focus();
            } else {
                try { sessionStorage.setItem('room-action-notice', result.message); } catch (_) { }
                dialog.close();
            }
        } catch (error) {
            status(error.message || 'Không thể lưu. Hãy thử lại.', true);
        } finally {
            busy = false;
            button.disabled = false;
        }
    });

    const notice = document.getElementById('room-action-notice');
    try {
        const message = sessionStorage.getItem('room-action-notice');
        if (message && notice) {
            notice.textContent = message;
            notice.hidden = false;
            sessionStorage.removeItem('room-action-notice');
        }
    } catch (_) { }
}
