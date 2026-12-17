function initializeVoucherUpdate(form, signal) {
    const deactivateMessage = 'Các đơn đang giữ chỗ vẫn giữ ưu đãi; voucher không áp dụng cho lượt mới.';
    const quantity = document.getElementById('quantity');
    const rate = document.getElementById('sale-off');
    const limit = document.getElementById('per-customer-limit');
    const minimum = document.getElementById('minimum-amount');
    const cap = document.getElementById('maximum-discount');
    const start = document.getElementById('start-date');
    const end = document.getElementById('end-date');
    const dateCheck = document.createElement('input');
    dateCheck.type = 'date';
    const active = document.getElementById('active');
    const roomPicker = document.getElementById('room-type-picker');
    const roomTypes = Array.from(roomPicker.querySelectorAll('[name="room-type"]'));
    const used = Number(form.dataset.used);
    const originalRate = Number(form.dataset.rate);
    const originalLimit = Number(form.dataset.limit);
    const hotelDate = new Intl.DateTimeFormat('en-GB', {
        timeZone: form.dataset.timeZone, calendar: 'gregory', numberingSystem: 'latn',
        year: 'numeric', month: '2-digit', day: '2-digit',
        hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23'
    });
    let midnightTimer;

    function refreshDates() {
        const now = new Date();
        const parts = Object.fromEntries(hotelDate.formatToParts(now).map(({type, value}) => [type, value]));
        const today = `${parts.year}-${parts.month}-${parts.day}`;
        if (!start.disabled && form.dataset.start && form.dataset.start <= today) {
            start.value = form.dataset.start;
            start.disabled = true;
            document.getElementById('start-date-wrapper').title = 'Voucher đã có hiệu lực, không thể đổi ngày bắt đầu.';
            document.getElementById('start-lock-help').hidden = false;
        }
        if (!start.disabled && start.min !== today) start.min = today;
        // Keep the start picker available to repair a date range whose end is already in the past.
        dateCheck.value = end.value;
        const startMax = dateCheck.value >= today ? dateCheck.value : '9999-12-31';
        if (!start.disabled && start.max !== startMax) start.max = startMax;
        dateCheck.value = start.value;
        const endMin = dateCheck.value > today ? dateCheck.value : today;
        if (end.min !== endMin) end.min = endMin;
        const elapsedSeconds = Number(parts.hour) * 3600 + Number(parts.minute) * 60 + Number(parts.second);
        clearTimeout(midnightTimer);
        midnightTimer = setTimeout(refreshDates, (86400 - elapsedSeconds) * 1000 - now.getMilliseconds());
    }

    function readMoney(field) {
        const value = field.value;
        const valid = /^(?:[0-9]{1,16}|[0-9]{1,3}(?:\.[0-9]{3}){1,5})$/.test(value);
        const digits = value.replaceAll('.', '');
        field.setCustomValidity(value && (!valid || digits.length > 16) ? 'Nhập số tiền nguyên theo đơn vị đồng.' : '');
        return valid && digits.length <= 16 ? BigInt(digits) : null;
    }

    function formatMoney(field) {
        if (/^[0-9.]*$/.test(field.value)) {
            const digits = field.value.replaceAll('.', '');
            field.value = digits.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
        }
    }

    function refreshAmounts() {
        quantity.setCustomValidity(used > 0 && quantity.validity.rangeUnderflow
            ? `Số lượng không được nhỏ hơn ${used} lượt đã dùng/giữ chỗ.` : '');
        cap.required = Number(rate.value) > 20;
        document.getElementById('cap-required').hidden = !cap.required;
        document.getElementById('limit-warning').hidden =
            !(used > 0 && originalLimit > 0 && limit.value && Number(limit.value) < originalLimit);
        document.getElementById('rate-warning').hidden = !(used > 0 && rate.value && Number(rate.value) !== originalRate);
        const minimumValue = readMoney(minimum);
        const capValue = readMoney(cap);
        if (minimumValue !== null && minimumValue % 1000n !== 0n) {
            minimum.setCustomValidity('Tiền phòng tối thiểu phải là bội số của 1.000 đồng.');
        }
        if (capValue !== null && capValue < 10000n) {
            cap.setCustomValidity('Giảm tối đa phải từ 10.000 đồng.');
        }
        document.getElementById('cap-warning').hidden =
            minimumValue === null || capValue === null || capValue <= minimumValue;
    }

    function refreshRooms() {
        const selected = roomTypes.filter(roomType => roomType.checked);
        document.getElementById('room-type-selection').textContent =
            selected.length ? `Đã chọn ${selected.length} hạng phòng` : 'Chọn hạng phòng';
        if (selected.length) document.getElementById('room-type-error').hidden = true;
        return selected;
    }

    function confirmChange(required, name, message) {
        const field = document.getElementById(name);
        field.checked = required && window.confirm(message);
        return !required || field.checked;
    }

    for (const field of [quantity, rate, limit]) field.addEventListener('input', refreshAmounts);
    for (const field of [minimum, cap]) {
        if (/^[0-9]+$/.test(field.value)) formatMoney(field);
        field.addEventListener('input', () => {
            formatMoney(field);
            refreshAmounts();
        });
    }
    start.addEventListener('change', refreshDates);
    end.addEventListener('change', refreshDates);
    window.addEventListener('pageshow', refreshDates, {signal});
    document.addEventListener('visibilitychange', () => {
        if (!document.hidden) refreshDates();
    }, {signal});
    roomPicker.addEventListener('change', refreshRooms);
    document.addEventListener('click', event => {
        if (!roomPicker.contains(event.target)) roomPicker.open = false;
    }, {signal});
    signal?.addEventListener('abort', () => clearTimeout(midnightTimer), {once: true});

    form.addEventListener('submit', event => {
        refreshDates();
        refreshAmounts();
        if (!form.reportValidity()) {
            event.preventDefault();
            return;
        }
        const selected = refreshRooms();
        if (!selected.length) {
            event.preventDefault();
            roomPicker.open = true;
            document.getElementById('room-type-error').hidden = false;
            roomPicker.querySelector('summary').focus();
            return;
        }
        const selectedOriginal = selected.filter(roomType => roomType.dataset.original === 'true').length;
        if (!confirmChange(Number(rate.value) > 30 && Number(rate.value) !== originalRate,
                'confirm-high-rate', 'Xác nhận cập nhật phần trăm giảm lên trên 30%?')
                || !confirmChange(used > 0 && selectedOriginal < Number(form.dataset.roomCount),
                    'confirm-room-removal', 'Voucher đã có lượt dùng hoặc giữ chỗ. Xác nhận bỏ hạng phòng đã chọn trước đó?')
                || !confirmChange(form.dataset.active === 'true' && !active.checked && Number(form.dataset.reserved) > 0,
                    'confirm-deactivation', deactivateMessage)) {
            event.preventDefault();
        }
    });

    document.getElementById('voucher-confirmations').hidden = true;
    refreshDates();
    refreshAmounts();
    refreshRooms();
}
const standaloneVoucherForm = document.getElementById('voucher-update-form');
if (standaloneVoucherForm) initializeVoucherUpdate(standaloneVoucherForm);
