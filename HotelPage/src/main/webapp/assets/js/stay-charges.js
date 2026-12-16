(() => {
    document.querySelectorAll('.sc-extension-open').forEach(button => {
        const dialog = document.getElementById(button.getAttribute('aria-controls'));
        if (!dialog) return;
        button.addEventListener('click', () => dialog.showModal());
        dialog.querySelector('[data-extension-close]').addEventListener('click', () => dialog.close());
    });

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
        const context = form.querySelector('[data-review-context]');
        const updateDecision = () => {
            const approve = decision.value === 'approve';
            form.querySelectorAll('[data-review-approve]').forEach(field => {
                field.hidden = !approve;
                const input = field.querySelector('input');
                input.required = approve;
                input.disabled = !approve;
            });
            const quantity = Number(chargeId.selectedOptions[0]?.dataset.quantity || 0);
            total.hidden = !approve;
            total.textContent = 'Tổng bồi thường: ' + money.format(quantity * Number(price.value || 0)) + ' đ';
        };
        const updateCase = (prefill) => {
            const data = chargeId.selectedOptions[0]?.dataset || {};
            price.max = data.cap || '1000000000';
            if (prefill || !price.value) price.value = Number(data.proposed) > 0 ? data.proposed : '';
            const parts = [];
            if (data.note) parts.push(data.note);
            if (data.proposed && data.cap) parts.push('Đề xuất ' + money.format(Number(data.proposed)) + ' đ mỗi chiếc');
            if (data.cap) parts.push('Tối đa ' + money.format(Number(data.cap)) + ' đ mỗi chiếc');
            context.textContent = parts.join(' · ');
            context.hidden = parts.length === 0;
            updateDecision();
        };
        chargeId.addEventListener('change', () => updateCase(true));
        decision.addEventListener('change', updateDecision);
        price.addEventListener('input', updateDecision);
        document.querySelectorAll('[data-review-case]').forEach(link => link.addEventListener('click', () => {
            chargeId.value = link.dataset.reviewCase;
            updateCase(true);
            chargeId.focus({preventScroll: true});
        }));
        updateCase(false);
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
