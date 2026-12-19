(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    const money = new Intl.NumberFormat('vi-VN');
    const normalize = text => text.toLocaleLowerCase('vi').normalize('NFC').trim().replace(/\s+/g, ' ');
    const withoutDiacritics = text => text.normalize('NFD').replace(/\p{M}/gu, '').replaceAll('đ', 'd');
    const nameOrder = new Intl.Collator('vi', {numeric:true, sensitivity:'base'});

    const deleteDialog = document.getElementById('equipment-delete-dialog');
    if (deleteDialog) {
        document.querySelector('[data-eq-delete-open]').addEventListener('click', () => deleteDialog.showModal());
    }

    const relatedList = document.querySelector('.eq-related-list');
    if (relatedList && 'ResizeObserver' in window) {
        const titles = relatedList.querySelectorAll('.eq-related-title');
        const nameLimit = Number(relatedList.dataset.nameLimit);
        const fitName = title => {
            const name = title.firstElementChild;
            name.removeAttribute('style');
            if (!title.clientWidth || name.textContent.length > nameLimit) return;

            const style = getComputedStyle(name);
            const twoLines = Math.ceil(parseFloat(style.lineHeight) * 2);
            const defaultSize = parseFloat(style.fontSize);
            for (let size = defaultSize - .5; name.scrollHeight > twoLines && size >= 11; size -= .5) {
                name.style.fontSize = size + 'px';
            }
            if (name.scrollHeight <= twoLines) return;

            // Reserve two lines for wide names while keeping the text at a readable height.
            const available = title.clientWidth;
            name.style.fontSize = '11px';
            name.style.whiteSpace = 'nowrap';
            const unwrapped = name.scrollWidth;
            name.style.removeProperty('white-space');
            let low = available;
            let high = unwrapped;
            while (low < high) {
                const width = Math.floor((low + high) / 2);
                name.style.inlineSize = width + 'px';
                if (name.scrollHeight <= twoLines) high = width;
                else low = width + 1;
            }
            name.style.inlineSize = high + 'px';
            name.style.transform = 'scaleX(' + (available / high) + ')';
        };
        const widths = new WeakMap();
        const observer = new ResizeObserver(entries => {
            entries.forEach(({target, contentRect}) => {
                if (widths.get(target) === contentRect.width) return;
                widths.set(target, contentRect.width);
                fitName(target);
            });
        });
        titles.forEach(title => observer.observe(title));
        document.fonts.ready.then(() => titles.forEach(fitName));
    }

    document.querySelectorAll('[data-eq-room-select], [data-eq-category-select], [data-eq-editor-select], [data-eq-sort], [data-eq-condition]').forEach(select => {
        import('./booking-select.js').then(({enhanceBookingSelect}) => {
            const sync = enhanceBookingSelect(select);
            if (select.matches('[data-eq-condition]')) select.addEventListener('change', sync);
        }).catch(() => {
            // Keep the native select usable if the enhanced control cannot load.
        });
    });

    document.querySelectorAll('[data-eq-setup]').forEach(form => {
        const pageSize = 10;
        const list = form.querySelector('#eq-setup-list');
        const search = form.querySelector('[data-eq-search]');
        const sort = form.querySelector('[data-eq-sort]');
        const original = Array.from(form.querySelectorAll('[data-eq-device]'));
        const itemLabel = form.dataset.eqItemLabel || 'thiết bị';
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
            count.textContent = money.format(selected) + ' loại ' + itemLabel + ' được chọn';
        };

        const render = (focusPage = false) => {
            const query = normalize(search.value);
            const matchDiacritics = query !== withoutDiacritics(query);
            const matches = ordered.filter(row => {
                const text = normalize(row.querySelector('.eq-setup-device').textContent);
                return (matchDiacritics ? text : withoutDiacritics(text)).includes(query);
            });
            const totalPages = Math.max(1, Math.ceil(matches.length / pageSize));
            page = Math.min(page, totalPages);
            const start = (page - 1) * pageSize;
            const visible = new Set(matches.slice(start, start + pageSize));
            original.forEach(row => { row.hidden = !visible.has(row); });
            empty.hidden = matches.length > 0 || !original.length;
            pagination.hidden = !matches.length;
            pageStatus.textContent = matches.length ? (start + 1) + '–' + Math.min(start + pageSize, matches.length)
                    + ' / ' + matches.length + ' ' + itemLabel : '';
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
            const byPrice = sort.value === 'price-asc' || sort.value === 'price-desc';
            const direction = ['name-desc', 'price-desc'].includes(sort.value) ? -1 : 1;
            ordered = original.slice().sort((left, right) => {
                const leftName = left.querySelector('.eq-setup-device strong').textContent.trim();
                const rightName = right.querySelector('.eq-setup-device strong').textContent.trim();
                const byName = nameOrder.compare(leftName, rightName);
                if (!byPrice) return direction * byName;
                const a = left.dataset.eqPrice;
                const b = right.dataset.eqPrice;
                if (!a || !b) return Number(!a) - Number(!b) || byName;
                return direction * (Number(a) - Number(b)) || byName;
            });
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
        const normal = form.querySelector('[data-eq-mark-normal]');
        if (normal) {
            normal.hidden = false;
            normal.addEventListener('click', () => items.forEach(item => {
                const select = item.querySelector('[data-eq-condition]');
                if (!select.value) {
                    select.value = 'ok';
                    select.dispatchEvent(new Event('change', {bubbles: true}));
                }
            }));
        }
        items.forEach(item => {
            const condition = item.querySelector('[data-eq-condition]');
            const quantityGroup = item.querySelector('[data-eq-damage-quantity]');
            const quantity = quantityGroup.querySelector('input');
            const quantityWarning = quantityGroup.querySelector('small');
            const maximumQuantity = Number(quantity.dataset.eqAffected);
            const priceGroup = item.querySelector('[data-eq-partial-price]');
            const price = priceGroup.querySelector('input');
            const totalGroup = item.querySelector('[data-eq-lost-total]');
            const total = totalGroup.querySelector('output');
            const note = item.querySelector('[data-eq-note]');
            const noteRequired = item.querySelector('[data-eq-note-required]');
            const unitCap = Number(item.dataset.eqUnitCap);
            const quantityError = 'Chỉ nhập số nguyên từ 1 đến ' + maximumQuantity + '.';
            const validQuantity = value => /^[1-9][0-9]*$/.test(value) && Number(value) <= maximumQuantity;
            let lastQuantity = validQuantity(quantity.value) ? quantity.value : '';

            const updateTotal = () => {
                if (condition.value !== 'lost') return;
                total.value = validQuantity(quantity.value) && item.dataset.eqUnitCap !== ''
                    ? money.format(Number(quantity.value) * unitCap) + ' ₫' : '—';
            };
            const checkQuantity = event => {
                const valid = !quantity.value || validQuantity(quantity.value);
                if (valid) lastQuantity = quantity.value;
                else if (event) quantity.value = lastQuantity;
                quantity.setCustomValidity(!valid && !event ? quantityError : '');
                quantityWarning.textContent = valid ? '' : quantityError;
                quantityWarning.hidden = valid;
                updateTotal();
            };
            const update = () => {
                const partial = condition.value === 'partial';
                const lost = condition.value === 'lost';
                const damage = partial || lost;
                item.classList.toggle('has-damage', damage);
                quantityGroup.hidden = !damage;
                quantity.disabled = !damage;
                quantity.required = damage && maximumQuantity > 1;
                priceGroup.hidden = !partial;
                price.disabled = !partial;
                price.required = partial;
                totalGroup.hidden = !lost;
                note.required = damage;
                noteRequired.hidden = !damage;
                updateTotal();
            };
            condition.addEventListener('change', update);
            if (maximumQuantity > 1) {
                quantity.addEventListener('input', checkQuantity);
                checkQuantity();
            }
            update();
        });
    });

    document.querySelectorAll('[data-eq-compensation-max]').forEach(field => {
        const groupedMoney = /^(?:[0-9]+|[0-9]{1,3}(?:\.[0-9]{3})+)$/;
        const max = Number(field.dataset.eqCompensationMax);
        const min = Number(field.dataset.eqCompensationMin || 0);
        const help = document.getElementById(field.getAttribute('aria-describedby'));
        if (!help) return;
        const defaultHelp = help.textContent;
        const formatError = 'Nhập số nguyên đồng, ví dụ 1.000 ₫.';
        const limitError = 'Không được vượt quá ' + money.format(max) + ' ₫.';
        const amountError = digits => Number(digits) > max ? limitError
            : digits && Number(digits) < min ? 'Nhập ít nhất ' + money.format(min) + ' ₫.' : '';
        let lastValidValue = '';

        const showWarning = message => {
            help.textContent = message || defaultHelp;
            help.classList.toggle('eq-limit-message', Boolean(message));
        };
        const insertedText = event => event.data ?? event.dataTransfer?.getData('text/plain');

        field.addEventListener('beforeinput', event => {
            const text = insertedText(event);
            if (!event.inputType.startsWith('insert') || !text) return;
            const candidate = field.value.slice(0, field.selectionStart) + text + field.value.slice(field.selectionEnd);
            const message = !groupedMoney.test(text) ? formatError : amountError(candidate.replaceAll('.', ''));
            if (message) {
                event.preventDefault();
                showWarning(message);
            }
        });

        const update = event => {
            const value = field.value;
            const digits = value.replaceAll('.', '');
            const text = event ? insertedText(event) : null;
            const regroup = event?.inputType?.startsWith('delete') || (text && groupedMoney.test(text));
            const valid = !value || (regroup ? /^[0-9]*$/.test(digits) : groupedMoney.test(value));
            const message = !valid ? formatError : amountError(digits);
            if (message) {
                if (event) field.value = lastValidValue;
                else field.setCustomValidity(message);
                showWarning(message);
                return;
            }
            const formatted = digits.replace(/^0+(?=[0-9])/, '').replace(/\B(?=([0-9]{3})+(?![0-9]))/g, '.');
            if (formatted !== value) {
                let remaining = value.slice(field.selectionEnd).replace(/[^0-9]/g, '').length;
                let caret = formatted.length;
                while (remaining > 0 && caret > 0) {
                    if (formatted[--caret] !== '.') remaining--;
                }
                if (formatted[caret - 1] === '.') caret--;
                field.value = formatted;
                field.setSelectionRange(caret, caret);
            }
            lastValidValue = formatted;
            field.setCustomValidity('');
            showWarning('');
        };
        field.addEventListener('input', update);
        update();
    });

    const maximumCompensation = document.getElementById('equipment-compensation');
    const partialCompensation = document.getElementById('equipment-partial');
    if (maximumCompensation && partialCompensation) {
        const checkCompensation = () => {
            const valid = value => /^(?:[0-9]+|[0-9]{1,3}(?:\.[0-9]{3})+)$/.test(value);
            if (!valid(maximumCompensation.value) || !valid(partialCompensation.value)) return;
            const exceeds = Number(partialCompensation.value.replaceAll('.', '')) > Number(maximumCompensation.value.replaceAll('.', ''));
            partialCompensation.setCustomValidity(exceeds ? 'Giá bị hư hại không được vượt giá tối đa.' : '');
        };
        maximumCompensation.addEventListener('input', checkCompensation);
        partialCompensation.addEventListener('input', checkCompensation);
        checkCompensation();
    }

    document.querySelectorAll('[data-eq-validate]').forEach(form => {
        const summary = form.querySelector('[data-eq-errors]');
        if (!summary) return;
        form.noValidate = true;
        const photo = form.querySelector('[data-eq-photo]');
        if (photo) {
            const preview = form.querySelector('[data-eq-photo-preview]');
            const fallback = form.querySelector('[data-eq-photo-fallback]');
            const error = form.querySelector('[data-eq-photo-error]');
            let previewUrl;
            const reportPhotoError = message => {
                photo.setCustomValidity(message);
                error.textContent = message;
                error.hidden = !message;
            };
            photo.addEventListener('change', () => {
                if (previewUrl) URL.revokeObjectURL(previewUrl);
                previewUrl = undefined;
                preview.removeAttribute('src');
                preview.hidden = true;
                fallback.hidden = false;
                reportPhotoError('');

                const file = photo.files[0];
                if (!file) return;
                if (file.size > 5 * 1024 * 1024) {
                    reportPhotoError('Ảnh vượt quá giới hạn 5 MB.');
                    return;
                }
                const invalidImage = 'Ảnh không hợp lệ. Hãy chọn ảnh JPEG hoặc PNG.';
                if (!file.size || (file.type && !['image/jpeg', 'image/png'].includes(file.type))) {
                    reportPhotoError(invalidImage);
                    return;
                }
                const url = URL.createObjectURL(file);
                previewUrl = url;
                preview.src = url;
                preview.decode().then(() => {
                    if (previewUrl !== url) return;
                    preview.hidden = false;
                    fallback.hidden = true;
                }, () => {
                    if (previewUrl !== url) return;
                    URL.revokeObjectURL(url);
                    previewUrl = undefined;
                    preview.removeAttribute('src');
                    reportPhotoError(invalidImage);
                });
            });
        }
        const shownControl = field => field.closest('.booking-dropdown')?.querySelector('.booking-dropdown-trigger') || field;
        const editor = form.matches('.eq-editor');
        form.querySelectorAll('[data-eq-text-field]').forEach(group => {
            const field = group.querySelector('[maxlength]');
            const count = group.querySelector('[data-eq-character-count]');
            const warning = group.querySelector('[data-eq-limit-message]');
            const limit = field.maxLength;
            const updateText = () => {
                const value = field.value;
                const reachedLimit = value.length >= limit;
                count.textContent = value.length + '/' + limit;
                count.classList.toggle('is-at-limit', reachedLimit);
                const notice = reachedLimit ? 'Đã đạt giới hạn ký tự.' : '';
                if (warning.textContent !== notice) warning.textContent = notice;
                field.setCustomValidity(value.length > limit ? 'Tối đa ' + limit + ' ký tự.'
                    : field.required && value && !value.trim() ? 'Vui lòng nhập nội dung.' : '');
            };
            field.addEventListener('input', updateText);
            field.closest('[data-eq-inspection-item]')?.querySelector('[data-eq-condition]').addEventListener('change', updateText);
            updateText();
        });
        const invalidFields = () => Array.from(form.elements).filter(field => field.willValidate && !field.validity.valid);
        const showErrors = invalid => {
            const first = invalid[0];
            const fieldLabel = first.labels?.[0] || shownControl(first).labels?.[0];
            const label = first.getAttribute('aria-label') || fieldLabel?.firstChild?.textContent?.trim() || 'Thông tin nhập';
            const validity = first.validity;
            let message = first.validationMessage;
            if (validity.valueMissing) message = 'Vui lòng nhập hoặc chọn thông tin.';
            else if (validity.rangeOverflow) message = 'Không được vượt quá ' + money.format(Number(first.max)) + '.';
            else if (validity.rangeUnderflow) message = 'Giá trị tối thiểu là ' + money.format(Number(first.min)) + '.';
            else if (validity.badInput || validity.stepMismatch) message = 'Vui lòng nhập số nguyên hợp lệ.';
            summary.textContent = label + ' — ' + message + (invalid.length > 1 ? ' Kiểm tra thêm các trường được đánh dấu.' : '');
            summary.hidden = false;
        };
        const clear = event => {
            shownControl(event.target).removeAttribute('aria-invalid');
            if (summary.hidden) return;
            if (editor) {
                const invalid = invalidFields();
                if (invalid.length) showErrors(invalid);
                else summary.hidden = true;
            } else if (!form.querySelector('[aria-invalid="true"]')) {
                summary.hidden = true;
            }
        };
        form.addEventListener('input', clear);
        form.addEventListener('change', clear);
        form.addEventListener('submit', event => {
            const invalid = invalidFields();
            if (!invalid.length) return;
            event.preventDefault();
            invalid.forEach(field => shownControl(field).setAttribute('aria-invalid', 'true'));
            const row = invalid[0].closest('[data-eq-device]');
            if (row?.hidden) form.dispatchEvent(new CustomEvent('eq:show-device', {detail: row}));
            showErrors(invalid);
            summary.focus();
        });
    });
})();

    };
    (window.bookingViews ||= {})['equipment-workflow'] = initialize;
    initialize();
})();
