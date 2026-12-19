import {refreshWorkspace} from './admin-room-controls.js?v=21';

const dialog = document.getElementById('room-lifecycle');
if (dialog) {
    const title = dialog.querySelector('h2');
    const content = dialog.querySelector('[data-room-content]');
    const feedback = dialog.querySelector('[data-room-feedback]');
    const stateLabels = {
        available: 'Đang hoạt động',
        out_of_service: 'Ngừng khai thác'
    };
    let opener;
    let room;
    let busy = false;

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

    let check;
    async function previewImpact() {
        check?.abort();
        check = new AbortController();
        const {signal} = check;
        const form = content.querySelector('form');
        const submit = form.querySelector('[type="submit"]');
        const target = form.querySelector('select');
        submit.disabled = true;
        status('');
        if (target && target.value === room.type) return;
        status('Đang kiểm tra lịch đặt phòng…');
        try {
            const response = await fetch(url('view', 'impact'), {signal, cache: 'no-store'});
            const data = await response.json();
            if (signal.aborted) return;
            if (!response.ok) {
                status(data.message || 'Không kiểm tra được lịch đặt phòng.', true);
                for (const id of data.bookingIds || []) {
                    feedback.append(' Đơn #' + id);
                }
                return;
            }
            const notes = [];
            if (data.remaining != null) {
                notes.push('Số phòng khai thác của hạng hiện tại: ' + (data.remaining + 1) + ' → ' + data.remaining + '.');
                if (!data.remaining && room.active === 'true') notes.push('Hạng phòng này sẽ tự động ngừng bán.');
            }
            if (target?.selectedOptions[0]?.dataset.active === 'false') notes.push('Hạng mới đang ngừng bán.');
            status(notes.join(' '));
            submit.disabled = false;
        } catch {
            if (!signal.aborted) status('Không kiểm tra được lịch. Hãy đóng và thử lại.', true);
        }
    }

    function confirmAction(action) {
        const label = action === 'confirm-clean' ? 'Xác nhận đã dọn'
            : action === 'delete' ? 'Xóa hẳn' : action === 'retire-room' ? 'Ngừng khai thác' : 'Mở lại khai thác';
        const locked = action === 'delete' && room.canDelete === 'false';
        title.textContent = (locked ? 'Không thể xóa' : label) + ' phòng #' + room.number;
        useTemplate('room-confirm-template');
        const text = content.querySelector('[data-room-confirm-text]');
        const form = content.querySelector('form');
        const actionButton = form.querySelector('[data-room-confirm]');
        form.dataset.roomForm = action;
        if (action === 'confirm-clean') {
            text.textContent = 'Chỉ xác nhận khi phòng đã được dọn và kiểm tra. Hệ thống sẽ lưu người xác nhận và thời gian thực hiện.';
            actionButton.textContent = 'Xác nhận';
            actionButton.classList.add('room-lifecycle-primary');
            return;
        }
        if (action === 'reopen-room') {
            const cleaning = form.querySelector('[data-reopen-cleaning]');
            cleaning.hidden = false;
            cleaning.disabled = false;
        }
        if (locked) {
            const reasons = [
                [room.bookings, 'đơn đặt phòng'],
                [room.service, 'sự kiện dịch vụ']
            ].filter(([count]) => Number(count) > 0).map(([count, label]) => count + ' ' + label);
            const retired = room.state === 'out_of_service';
            if (reasons.length > 0) {
                text.textContent = 'Phòng #' + room.number + ' không thể xóa vì đang có:';
                const list = document.createElement('ul');
                list.className = 'room-lifecycle-reasons';
                for (const reason of reasons) {
                    const item = document.createElement('li');
                    item.textContent = reason;
                    list.append(item);
                }
                const note = document.createElement('p');
                note.className = 'room-lifecycle-note';
                note.textContent = 'Hồ sơ cần được giữ để đối soát.' + (retired ? ' Phòng hiện đã ngừng khai thác.' : '');
                text.after(list, note);
            } else {
                text.textContent = 'Phòng #' + room.number + ' cần được giữ hồ sơ để đối soát.'
                    + (retired ? ' Phòng hiện đã ngừng khai thác.' : '');
            }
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
                    : 'Phòng sẽ được đưa trở lại khai thác.' +
                        (room.active === 'false' ? ' Hạng phòng vẫn ngừng bán cho đến khi bạn mở bán lại.' : '');
            actionButton.classList.add(action === 'reopen-room' ? 'room-lifecycle-primary' : 'btn-danger');
            actionButton.textContent = label;
            if (action === 'retire-room' || (action === 'delete' && room.state === 'available')) previewImpact();
        }
    }

    function openAction(trigger) {
        const sheet = trigger.closest('.rm-sheet');
        opener = sheet ? document.querySelector('[data-open="' + sheet.id + '"]') : trigger;
        sheet?.close();
        room = trigger.closest('[data-room-actions]').dataset;
        const action = trigger.dataset.roomAction;
        status('');
        if (action === 'update') {
            title.textContent = 'Đổi hạng phòng #' + room.number;
            useTemplate('room-edit-type-template');
            const location = content.querySelector('[data-room-location]');
            location.textContent = 'Phòng #' + room.number + ' · ' + (room.floor ? 'Tầng ' + room.floor : 'Chưa gán tầng') + ' ';
            const state = document.createElement('span');
            state.className = 'room-admin-tag ' + (room.state === 'available' ? 'is-green' : 'is-neutral');
            state.textContent = stateLabels[room.state];
            location.append(state);
            const select = content.querySelector('select');
            select.value = room.type;
            const equipment = content.querySelector('[data-equipment-check]');
            const confirmation = equipment.querySelector('input');
            select.addEventListener('change', () => {
                const changed = select.value !== room.type && select.value !== '';
                equipment.hidden = !changed;
                confirmation.disabled = !changed;
                confirmation.checked = false;
                confirmation.value = select.value;
                equipment.querySelector('[data-equipment-type]').textContent = select.selectedOptions[0]?.textContent || '';
                previewImpact();
            });
            previewImpact();
        } else {
            confirmAction(action);
        }
        window.bootstrap?.Tooltip.getInstance(trigger)?.hide();
        dialog.showModal();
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
        check?.abort();
        opener?.focus({preventScroll: true});
    });

    dialog.addEventListener('submit', async event => {
        event.preventDefault();
        const form = event.target;
        const action = form.dataset.roomForm;
        if (!action || busy || form.querySelector('[type="submit"]')?.disabled) return;
        const params = new URLSearchParams(new FormData(form));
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
            dialog.close();
            await refreshWorkspace(result.message, '[data-open="unit-' + room.number + '"]');
        } catch (error) {
            status(error.message || 'Không thể lưu. Hãy thử lại.', true);
        } finally {
            busy = false;
            button.disabled = false;
        }
    });
}
