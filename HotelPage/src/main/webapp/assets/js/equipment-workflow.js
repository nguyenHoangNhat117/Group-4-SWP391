(() => {
    const money = new Intl.NumberFormat('vi-VN');
    const normalize = text => text.toLocaleLowerCase('vi').normalize('NFD').replace(/\p{M}/gu, '').replaceAll('đ', 'd');

    document.querySelectorAll('[data-eq-room-select]').forEach(select => {
        import('./booking-select.js').then(({enhanceBookingSelect}) => enhanceBookingSelect(select)).catch(() => {
            // Keep the native select usable if the enhanced control cannot load.
        });
    });

    document.querySelectorAll('[data-eq-setup]').forEach(form => {
        const pageSize = 10;
        const list = form.querySelector('#eq-setup-list');
        const search = form.querySelector('[data-eq-search]');
        const sort = form.querySelector('[data-eq-sort]');
        const original = Array.from(form.querySelectorAll('[data-eq-device]'));
        const count = form.querySelector('[data-eq-count]');
        const empty = form.querySelector('[data-eq-empty]');
        const pagination = form.querySelector('[data-eq-pagination]');
        const pageStatus = form.querySelector('[data-eq-page-status]');
        const controls = form.querySelector('[data-eq-page-controls]');
        let ordered = original;
        let page = 1;

        const updateQuantities = () => {
            let selected = 0;
            original.forEach(row => {
                const input = row.querySelector('[data-eq-quantity]');
                if (!input) return;
                const quantity = Number(input.value);
                row.classList.toggle('is-selected', quantity > 0);
                row.querySelector('[data-eq-step="-1"]').disabled = quantity <= 0;
                row.querySelector('[data-eq-step="1"]').disabled = quantity >= Number(input.max);
                if (quantity > 0) selected++;
            });
            count.textContent = money.format(selected) + ' loại thiết bị được chọn';
        };

        const render = (focusPage = false) => {
            const query = normalize(search.value.trim());
            const matches = ordered.filter(row => normalize(row.querySelector('.eq-setup-device').textContent).includes(query));
            const totalPages = Math.max(1, Math.ceil(matches.length / pageSize));
            page = Math.min(page, totalPages);
            const start = (page - 1) * pageSize;
            const visible = new Set(matches.slice(start, start + pageSize));
            original.forEach(row => { row.hidden = !visible.has(row); });
            empty.hidden = matches.length > 0 || !original.length;
            pagination.hidden = !matches.length;
            pageStatus.textContent = matches.length ? (start + 1) + '–' + Math.min(start + pageSize, matches.length)
                    + ' / ' + matches.length + ' thiết bị' : '';
            controls.replaceChildren();
            if (totalPages === 1) return;

            const addButton = (text, target, label, disabled = false) => {
                const button = document.createElement('button');
                button.type = 'button';
                button.className = 'eq-page-button';
                button.textContent = text;
                button.setAttribute('aria-label', label);
                button.disabled = disabled;
                if (text === String(page)) button.setAttribute('aria-current', 'page');
                button.addEventListener('click', () => {
                    page = target;
                    render(true);
                });
                controls.append(button);
            };
            addButton('‹', page - 1, 'Trang trước', page === 1);
            for (let index = 1; index <= totalPages; index++) addButton(String(index), index, 'Trang ' + index);
            addButton('›', page + 1, 'Trang sau', page === totalPages);
            if (focusPage) controls.querySelector('[aria-current="page"]')?.focus({preventScroll: true});
        };

        const updateSort = () => {
            ordered = original.slice();
            if (sort.value !== 'name') {
                const direction = sort.value === 'price-asc' ? 1 : -1;
                ordered.sort((left, right) => {
                    const a = left.dataset.eqPrice;
                    const b = right.dataset.eqPrice;
                    if (!a || !b) return Number(!a) - Number(!b);
                    return direction * (Number(a) - Number(b));
                });
            }
            ordered.forEach(row => list.insertBefore(row, empty));
            page = 1;
            render();
        };

        form.querySelectorAll('[data-eq-step]').forEach(button => button.addEventListener('click', () => {
            const input = button.parentElement.querySelector('[data-eq-quantity]');
            if (Number(button.dataset.eqStep) > 0) input.stepUp();
            else input.stepDown();
            input.dispatchEvent(new Event('input', {bubbles: true}));
        }));
        form.addEventListener('input', event => {
            if (event.target.matches('[data-eq-quantity]')) updateQuantities();
        });
        search.addEventListener('input', () => {
            page = 1;
            render();
        });
        sort.addEventListener('change', updateSort);
        form.addEventListener('eq:show-device', event => {
            search.value = '';
            page = Math.floor(ordered.indexOf(event.detail) / pageSize) + 1;
            render();
        });
        updateQuantities();
        updateSort();
    });

    document.querySelectorAll('[data-eq-inspection]').forEach(form => {
        const items = Array.from(form.querySelectorAll('[data-eq-inspection-item]'));
        const update = item => {
            const condition = item.querySelector('[data-eq-condition]').value;
            const damage = condition === 'partial' || condition === 'lost';
            item.classList.toggle('has-damage', damage);
            item.querySelectorAll('[data-eq-damage-only]').forEach(label => {
                label.hidden = !damage;
                label.querySelector('input').disabled = !damage;
            });
            item.querySelector('[data-eq-lost-hint]').hidden = condition !== 'lost';
            item.querySelector('[data-eq-affected]').required = damage;
            item.querySelector('[data-eq-proposal]').required = condition === 'partial';
            item.querySelector('[data-eq-note]').required = damage;
        };
        const normal = form.querySelector('[data-eq-mark-normal]');
        normal.hidden = false;
        normal.addEventListener('click', () => items.forEach(item => {
            const select = item.querySelector('[data-eq-condition]');
            if (!select.value) {
                select.value = 'ok';
                select.dispatchEvent(new Event('change', {bubbles: true}));
            }
        }));
        items.forEach(item => {
            item.querySelector('[data-eq-condition]').addEventListener('change', () => update(item));
            update(item);
        });
    });

    document.querySelectorAll('[data-eq-validate]').forEach(form => {
        const summary = form.querySelector('[data-eq-errors]');
        if (!summary) return;
        form.noValidate = true;
        const photo = form.querySelector('[data-eq-photo]');
        if (photo) {
            photo.addEventListener('change', () => {
                const file = photo.files[0];
                photo.setCustomValidity(file && file.size > 5 * 1024 * 1024 ? 'Ảnh vượt quá giới hạn 5 MB.' : '');
            });
        }
        const clear = event => {
            event.target.removeAttribute('aria-invalid');
            if (!form.querySelector('[aria-invalid="true"]')) summary.hidden = true;
        };
        form.addEventListener('input', clear);
        form.addEventListener('change', clear);
        form.addEventListener('submit', event => {
            const invalid = Array.from(form.elements).filter(field => field.willValidate && !field.validity.valid);
            if (!invalid.length) return;
            event.preventDefault();
            invalid.forEach(field => field.setAttribute('aria-invalid', 'true'));
            const first = invalid[0];
            const row = first.closest('[data-eq-device]');
            if (row?.hidden) form.dispatchEvent(new CustomEvent('eq:show-device', {detail: row}));
            const label = first.getAttribute('aria-label') || first.closest('label')?.firstChild?.textContent?.trim() || 'Thông tin nhập';
            const validity = first.validity;
            let message = first.validationMessage;
            if (validity.valueMissing) message = 'Vui lòng nhập hoặc chọn thông tin.';
            else if (validity.rangeOverflow) message = 'Không được vượt quá ' + money.format(Number(first.max)) + '.';
            else if (validity.rangeUnderflow) message = 'Giá trị tối thiểu là ' + money.format(Number(first.min)) + '.';
            else if (validity.badInput || validity.stepMismatch) message = 'Vui lòng nhập số nguyên hợp lệ.';
            summary.textContent = label + ' — ' + message + (invalid.length > 1 ? ' Kiểm tra thêm các trường được đánh dấu.' : '');
            summary.hidden = false;
            summary.focus();
        });
    });
})();