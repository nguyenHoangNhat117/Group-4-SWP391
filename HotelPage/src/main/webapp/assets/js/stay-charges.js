(() => {
    const money = new Intl.NumberFormat('vi-VN');
    document.querySelectorAll('[data-stay-price]').forEach(form => {
        const fields = form.elements;
        const total = form.querySelector('[data-stay-total]');
        const update = () => {
            let unit = Number(fields.rate ? fields.rate.value.split(':')[1] || 0 : fields.price?.value || 0);
            let days = 1;
            if (fields.equipment) {
                const checkOut = fields.room.selectedOptions[0]?.dataset.checkout || '';
                fields.start.max = checkOut;
                fields.end.max = checkOut;
                unit = Number(fields.equipment.value.split(':')[1] || 0);
                days = Math.max(0, (fields.end.valueAsNumber - fields.start.valueAsNumber) / 86400000 || 0);
                fields.end.setCustomValidity(fields.start.value && fields.end.value && days === 0
                    ? 'Ngày kết thúc phải sau ngày bắt đầu.' : '');
            }
            total.textContent = money.format(Number(fields.quantity.value || 0) * unit * days) + ' đ';
        };
        form.addEventListener('input', update);
        form.addEventListener('change', update);
        update();
    });

    document.querySelectorAll('[data-stay-damage]').forEach(form => {
        const {room, rentedEquipment, title} = form.elements;
        if (!rentedEquipment) return;
        const other = form.querySelector('[data-stay-item]');
        const updateItem = () => {
            other.hidden = rentedEquipment.value !== '';
            title.required = !other.hidden;
        };
        const filter = () => {
            for (const option of rentedEquipment.options) {
                option.hidden = Boolean(option.dataset.room) && option.dataset.room !== room.value;
                option.disabled = option.hidden;
            }
            if (rentedEquipment.selectedOptions[0]?.disabled) rentedEquipment.value = '';
            updateItem();
        };
        room.addEventListener('change', filter);
        rentedEquipment.addEventListener('change', updateItem);
        filter();
    });

    document.querySelectorAll('[data-stay-adjust]').forEach(form => {
        const {chargeId, price, release} = form.elements;
        const update = () => {
            const {balance, release: canRelease} = chargeId.selectedOptions[0]?.dataset || {};
            price.max = balance || '';
            price.min = balance && Number(balance) === 0 ? '0' : '1';
            if (release) {
                release.disabled = canRelease !== 'true';
                if (release.disabled) release.checked = false;
            }
        };
        chargeId.addEventListener('change', update);
        update();
    });

    document.querySelectorAll('[data-stay-review]').forEach(form => {
        const {chargeId, decision, price} = form.elements;
        const total = form.querySelector('[data-review-total]');
        const update = () => {
            const approve = decision.value === 'approve';
            form.querySelectorAll('[data-review-approve]').forEach(field => {
                field.hidden = !approve;
                field.querySelector('input').required = approve;
            });
            const quantity = Number(chargeId.selectedOptions[0]?.dataset.quantity || 0);
            total.hidden = !approve;
            total.textContent = money.format(quantity * Number(price.value || 0)) + ' đ';
        };
        form.addEventListener('change', update);
        price.addEventListener('input', update);
        update();
    });

    document.querySelectorAll('[data-stay-settlement]').forEach(form => {
        const button = form.querySelector('[data-settlement-submit]');
        const hint = form.querySelector('[data-settlement-hint]');
        const update = () => {
            const method = form.elements.method.value;
            form.elements.reference.required = method === 'bank_transfer';
            form.elements.reference.closest('label').hidden = !form.elements.reference.required;
            button.textContent = method === 'e_wallet' ? 'Hoàn vào ví' : button.dataset.manualLabel;
            hint.textContent = method === 'e_wallet' ? 'Tiền sẽ được cộng vào ví của khách hàng trên đơn.'
                : 'Xác nhận sau khi đã thu hoặc chi tiền thực tế.';
        };
        form.elements.method.addEventListener('change', update);
        update();
    });
})();
