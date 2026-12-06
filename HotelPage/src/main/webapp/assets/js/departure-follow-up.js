(() => {
    document.querySelectorAll('[data-departure-record]').forEach(form => {
        const finding = form.elements.namedItem('finding');
        const date = form.elements.namedItem('verifiedDate');
        const time = form.elements.namedItem('verifiedTime');
        const dateTime = form.querySelector('[data-departure-date-time]');
        const label = form.querySelector('[data-departure-time-label]');
        const help = form.querySelector('[data-departure-time-help]');

        const updateFields = () => {
            const verified = finding.value === 'vacant_verified';
            const inspection = finding.value === 'vacant_unknown';
            dateTime.hidden = !verified && !inspection;
            date.disabled = time.disabled = dateTime.hidden;
            date.required = time.required = !dateTime.hidden;
            label.textContent = verified ? 'Thời điểm bàn giao (giờ Việt Nam)' : 'Thời điểm kiểm tra (giờ Việt Nam)';
            help.textContent = verified
                ? 'Nhập ngày và giờ bàn giao đã xác minh.'
                : 'Nhập lúc kiểm tra và xác nhận phòng đã trống.';
        };

        finding.addEventListener('change', updateFields);
        updateFields();

        if (typeof Litepicker !== 'undefined') {
            new Litepicker({
                element: date,
                singleMode: true,
                format: 'DD/MM/YYYY',
                lang: 'vi-VN'
            });
        }
    });
})();
