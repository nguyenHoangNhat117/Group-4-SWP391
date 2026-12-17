function initializeVoucherCreate(form, signal) {
    const code = document.getElementById('voucher-code');
    const rate = document.getElementById('sale-off');
    const quantity = document.getElementById('quantity');
    const limit = document.getElementById('per-customer-limit');
    const dates = [document.getElementById('start-date'), document.getElementById('end-date')];
    const hotelTime = new Intl.DateTimeFormat('en-GB', {
        timeZone: form.dataset.timeZone, calendar: 'gregory', numberingSystem: 'latn',
        year: 'numeric', month: '2-digit', day: '2-digit',
        hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23'
    });
    let midnightTimer;
    const minimum = document.getElementById('minimum-amount');
    const cap = document.getElementById('maximum-discount');
    const confirmation = document.getElementById('confirm-high-rate');
    const highRate = document.getElementById('high-rate-confirmation');
    const warning = document.getElementById('cap-warning');
    const roomPicker = document.getElementById('room-type-picker');
    const roomPickerSummary = roomPicker.querySelector('summary');
    const roomSelection = document.getElementById('room-type-selection');
    const roomTypeError = document.getElementById('room-type-error');
    const roomTypes = Array.from(roomPicker.querySelectorAll('input[name="room-type"]'));

    function refreshDateBounds() {
        const now = new Date();
        const parts = Object.fromEntries(hotelTime.formatToParts(now).map(({type, value}) => [type, value]));
        const today = `${parts.year}-${parts.month}-${parts.day}`;
        for (const date of dates) {
            if (date.min !== today) date.min = today;
        }

        const elapsedSeconds = Number(parts.hour) * 3600 + Number(parts.minute) * 60 + Number(parts.second);
        clearTimeout(midnightTimer);
        midnightTimer = setTimeout(refreshDateBounds, (86400 - elapsedSeconds) * 1000 - now.getMilliseconds());
    }

    function readMoney(field) {
        const value = field.value;
        const digits = value.replaceAll('.', '');
        const valid = /^(?:\d{1,16}|\d{1,3}(?:\.\d{3}){1,5})$/.test(value) && digits.length <= 16;
        field.setCustomValidity(value && !valid ? 'Nhập số tiền nguyên theo đơn vị đồng.' : '');
        return valid ? BigInt(digits) : null;
    }

    function refreshRoomSelection() {
        const selected = roomTypes.filter(roomType => roomType.checked).length;
        roomSelection.textContent = selected && selected === roomTypes.length ? 'Tất cả hạng phòng'
            : selected > 0 ? `Đã chọn ${selected} hạng phòng` : 'Chọn hạng phòng';
        if (selected > 0) {
            roomTypeError.hidden = true;
        }
        return selected;
    }

    function refresh() {
        cap.required = Number(rate.value) > 20;
        limit.max = quantity.value ? Math.min(10, Number(quantity.value)) : 10;
        const minimumValue = readMoney(minimum);
        const capValue = readMoney(cap);
        if (minimumValue !== null && minimumValue % 1000n !== 0n) {
            minimum.setCustomValidity('Tiền phòng tối thiểu phải là bội số của 1.000 đồng.');
        }
        if (capValue !== null && capValue < 10000n) {
            cap.setCustomValidity('Mức giảm tối đa phải từ 10.000 đồng.');
        }
        warning.hidden = minimumValue === null || capValue === null || capValue <= minimumValue;
    }

    code.addEventListener('input', () => {
        code.value = code.value.replace(/[a-z]/g, letter => letter.toUpperCase());
    });
    rate.addEventListener('input', () => {
        confirmation.checked = false;
        refresh();
    });
    quantity.addEventListener('input', refresh);
    for (const field of [minimum, cap]) {
        field.addEventListener('input', () => {
            if (/^[0-9.]*$/.test(field.value)) {
                const digits = field.value.replaceAll('.', '');
                field.value = digits.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
            }
            refresh();
        });
    }
    roomPicker.addEventListener('change', refreshRoomSelection);
    roomPicker.addEventListener('keydown', event => {
        if (event.key === 'Escape' && roomPicker.open) {
            event.preventDefault();
            roomPicker.open = false;
            roomPickerSummary.focus();
        }
    });
    document.addEventListener('click', event => {
        if (!roomPicker.contains(event.target)) {
            roomPicker.open = false;
        }
    }, {signal});
    window.addEventListener('pageshow', refreshDateBounds, {signal});
    document.addEventListener('visibilitychange', () => {
        if (!document.hidden) refreshDateBounds();
    }, {signal});
    signal?.addEventListener('abort', () => clearTimeout(midnightTimer), {once: true});
    form.addEventListener('submit', event => {
        refreshDateBounds();
        const pastDate = dates.find(date => date.value && date.value < date.min);
        if (pastDate) {
            event.preventDefault();
            queueMicrotask(() => pastDate.reportValidity());
            return;
        }
        if (refreshRoomSelection() === 0) {
            event.preventDefault();
            roomPicker.open = true;
            roomTypeError.hidden = false;
            roomPickerSummary.focus();
            return;
        }
        if (Number(rate.value) > 30 && !confirmation.checked) {
            confirmation.checked = window.confirm('Xác nhận tạo mã có tỷ lệ giảm lớn hơn 30%?');
            if (!confirmation.checked) {
                event.preventDefault();
            }
        }
    });
    highRate.hidden = true;
    refreshDateBounds();
    refresh();
    refreshRoomSelection();
}

const standaloneCreateForm = document.getElementById('voucher-form');
if (standaloneCreateForm) initializeVoucherCreate(standaloneCreateForm);
