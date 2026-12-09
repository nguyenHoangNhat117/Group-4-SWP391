(() => {
    if (typeof Litepicker === 'undefined') return;

    const isoDate = /^\d{4}-\d{2}-\d{2}$/;

    document.querySelectorAll('input[type="date"]').forEach(input => {
        const start = input.dataset.afterDate && input.form?.elements.namedItem(input.dataset.afterDate);
        const nativeDate = document.createElement('input');
        nativeDate.type = 'date';

        const minDate = () => {
            const earliest = input.getAttribute('min') || '';
            if (!isoDate.test(start?.value || '')) return earliest;
            if (input.hasAttribute('data-allow-same-date')) return [earliest, start.value].sort().pop();
            const next = new Date(start.value + 'T00:00:00Z');
            if (Number.isNaN(next.getTime())) return earliest;
            next.setUTCDate(next.getUTCDate() + 1);
            return [earliest, next.toISOString().slice(0, 10)].sort().pop();
        };

        const validate = () => {
            nativeDate.min = minDate();
            nativeDate.max = input.getAttribute('max') || '';
            nativeDate.step = input.getAttribute('step') || '1';
            nativeDate.value = input.value;
            const invalid = input.value && (!isoDate.test(input.value) || !nativeDate.value || !nativeDate.validity.valid);
            const error = 'Nhập ngày hợp lệ theo định dạng YYYY-MM-DD và trong khoảng cho phép.';
            input.setCustomValidity(invalid ? error : '');
        };

        const updatePlaceholder = () => {
            const key = input.dataset.datePlaceholder;
            if (key === 'management.createdDate') {
                input.placeholder = 'Ngày tạo tài khoản';
            } else {
                input.placeholder = 'Chọn ngày';
            }
        };

        input.type = 'text';
        input.classList.add('shared-date');
        if (!input.closest('.search-calendar-field')) input.classList.add('has-calendar-icon');
        updatePlaceholder();
        const picker = new Litepicker({
            element: input,
            singleMode: true,
            numberOfMonths: 1,
            numberOfColumns: 1,
            format: 'YYYY-MM-DD',
            lang: 'vi-VN',
            minDate: minDate() || null,
            maxDate: input.getAttribute('max') || null,
            setup(calendar) {
                calendar.on('selected', () => input.dispatchEvent(new Event('change', {bubbles: true})));
            }
        });

        // Typed dates retain the validation of the original native date input.
        input.addEventListener('input', validate);
        input.addEventListener('change', validate);
        input.addEventListener('keydown', event => {
            if (input.disabled) return;
            if (event.key === 'ArrowDown' && event.altKey) {
                event.preventDefault();
                picker.show();
            }
            if (event.key === 'Escape') picker.hide();
        });
        const syncBounds = () => {
            const min = minDate();
            const enteredDate = input.value;
            picker.setOptions({minDate: min || null, maxDate: input.getAttribute('max') || null});
            input.value = enteredDate;
            validate();
            if (input.disabled) picker.hide();
        };
        new MutationObserver(syncBounds).observe(input, {attributes: true, attributeFilter: ['min', 'max', 'step', 'disabled']});
        if (start) {
            start.addEventListener('change', () => {
                if (isoDate.test(input.value) && input.value < minDate()) {
                    picker.clearSelection();
                    input.value = '';
                    input.dispatchEvent(new Event('change', {bubbles: true}));
                }
                syncBounds();
            });
        }
        input.form?.addEventListener('reset', () => setTimeout(syncBounds, 0));
        validate();
    });
})();
