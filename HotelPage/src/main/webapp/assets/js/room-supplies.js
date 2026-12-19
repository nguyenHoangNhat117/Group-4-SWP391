(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    'use strict';
    window.quantityInputs?.initialize();
    const ageSetup=document.querySelector('[data-age-setup]');
    if(ageSetup){
        ageSetup.querySelectorAll('[data-age-row]').forEach(row=>{
            const basis=row.querySelector('select');
            const fields=row.querySelectorAll('[data-bounded-quantity]');
            const update=()=>fields.forEach(input=>{input.disabled=basis.value==='room_type';});
            basis.addEventListener('change',update);
            update();
        });
    }
    const editor = document.querySelector('[data-rs-editor]');
    if (editor) {
        const form = editor;
        const fields = form.elements;
        const preview = form.querySelector('[data-rs-preview]');
        const placeholder = form.querySelector('[data-rs-placeholder]');
        const paidPrice = form.querySelector('[data-rs-paid]');
        const freePrice = form.querySelector('[data-rs-free]');
        const savedPhoto = preview.getAttribute('src');
        let previewUrl;

        function updatePrice() {
            const paid = fields.fee.value === 'paid';
            paidPrice.hidden = !paid;
            freePrice.hidden = paid;
            fields.price.disabled = !paid;
            fields.price.required = paid;
        }

        function showPhoto(src) {
            preview.hidden = !src;
            placeholder.hidden = Boolean(src);
            if (src) preview.src = src;
            else preview.removeAttribute('src');
        }

        function clearPreviewUrl() {
            if (previewUrl) URL.revokeObjectURL(previewUrl);
            previewUrl = undefined;
        }

        form.querySelectorAll('[name="fee"]').forEach(option => option.addEventListener('change', updatePrice));
        fields.photo.addEventListener('change', () => {
            clearPreviewUrl();
            const file = fields.photo.files[0];
            let error = '';
            if (file?.size > 5 * 1024 * 1024) error = 'Ảnh vượt quá 5 MB.';
            else if (file?.type && !['image/jpeg', 'image/png'].includes(file.type)) error = 'Chọn ảnh JPEG hoặc PNG.';
            fields.photo.setCustomValidity(error);
            if (file && !error) previewUrl = URL.createObjectURL(file);
            showPhoto(previewUrl || savedPhoto);
            if (error) fields.photo.reportValidity();
        });
        updatePrice();
    }

    const currency = new Intl.NumberFormat('vi-VN', {style:'currency', currency:'VND'});
    document.querySelectorAll('form[data-eq-inspection]').forEach(form => {
        const lines = form.querySelectorAll('[data-rs-line]');
        if (!lines.length) return;
        function calculate() {
            let total = 0;
            let valid = true;
            for (const line of lines) {
                const input = line.querySelector('input');
                const price = Number(line.dataset.price);
                const count = Number(input.max) - input.valueAsNumber;
                const ok = input.validity.valid && Number.isInteger(count);
                line.classList.toggle('rs-used', ok && count > 0);
                line.querySelector('[data-deduct]').textContent = ok ? count : '—';
                if (price) line.querySelector('[data-cost]').textContent = ok ? currency.format(count * price) : '—';
                if (!ok) valid = false;
                else total += count * price;
            }
            form.querySelector('[data-rs-total]').textContent = valid ? currency.format(total) : '—';
        }
        form.addEventListener('input', calculate);
        form.addEventListener('submit', event => {
            if (event.defaultPrevented || !form.checkValidity()) return;
            const total = form.querySelector('[data-rs-total]').textContent;
            const room = form.closest('details').querySelector('summary strong').textContent;
            if (!window.confirm(room + ' · Phí đồ dùng ' + total + '\nChốt số lượng và gửi báo cáo? Sau khi chốt sẽ không thể kiểm đếm lại.')) {
                event.preventDefault();
            }
        });
        calculate();
    });
    function openReport() {
        const target = document.getElementById(location.hash.slice(1));
        if (target?.matches('details.eq-checklist-card')) target.open = true;
    }
    openReport();
    listen(window, 'hashchange',openReport);
})();

    };
    (window.bookingViews ||= {})['room-supplies'] = initialize;
    initialize();
})();
