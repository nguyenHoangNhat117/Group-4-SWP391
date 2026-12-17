(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    document.querySelectorAll('select[name="percent"]').forEach(select => {
        const form = select.form;
        const method = form.elements.method;
        const action = form.elements.action;
        const paymentForm = action?.value === "pay";
        const button = form.querySelector('button[type="submit"]');

        const update = () => {
            const target = form.querySelector('[data-counter-due]');
            const amount = Number(select.selectedOptions[0]?.dataset.amount);
            if (target && Number.isFinite(amount)) {
                target.textContent = new Intl.NumberFormat('vi-VN').format(amount) + ' VND';
            }
            if (!paymentForm)
                return;
            const transfer = method.value === "bank_transfer";
            const qr = transfer && !form.hasAttribute('data-manual-transfer');
            const staticQr = form.querySelector('[data-counter-static-qr]');
            if (staticQr) staticQr.hidden = !(transfer && form.hasAttribute('data-manual-transfer'));
            action.value = qr ? "qr" : "pay";
            const note = form.querySelector('[data-counter-method-note]');
            if (qr) {
                button.textContent = "Tạo / mở QR thanh toán";
                note.textContent = "Chỉ tạo QR; chưa ghi nhận đã thu. Hệ thống tự xác nhận sau khi đối soát payOS.";
            } else if (transfer) {
                button.textContent = "Xác nhận đã nhận chuyển khoản";
                note.textContent = "Khách quét mã QR có sẵn tại quầy. Chỉ xác nhận sau khi tài khoản khách sạn đã nhận đủ tiền.";
            } else {
                button.textContent = "Xác nhận đã nhận tiền mặt";
                note.textContent = "Chỉ xác nhận sau khi đã nhận đủ tiền.";
            }
            if (form.matches('.booking-counter-form[data-manual-transfer]')) {
                if (transfer) note.textContent = '';
                note.hidden = transfer;
            }
        };
        select.addEventListener('change', update);
        if (paymentForm)
            method.addEventListener('change', update);
        update();
    });

    document.querySelectorAll('[data-check-in]').forEach(form => {
        const selected = Array.from(form.querySelectorAll('[data-assigned-room]'));
        const selectors = selected.filter(input => input.tagName === 'SELECT');
        const manualRooms = selected.filter(input => input.hasAttribute('data-manual-room')).map(input => {
            const choices = input.closest('.oc-reception-room-entry').querySelector('[data-room-choices]');
            const buttons = Array.from(choices.querySelectorAll('[data-room-choice]'));
            return {
                input, choices, buttons,
                options: new Set(buttons.map(button => Number(button.dataset.roomChoice))),
                feedback: document.getElementById(input.getAttribute('aria-describedby'))
            };
        });
        const auto = form.querySelector('[data-auto-assign]');
        const message = form.querySelector('[data-assignment-message]');
        form.querySelectorAll('[name="receive"]').forEach(toggle => {
            const sync = () => {
                toggle.closest('.oc-checkin-room').querySelectorAll('input:not([name="receive"]),button,select').forEach(field => {
                    field.disabled = !toggle.checked;
                    if (field.hasAttribute('data-manual-room')) field.required = toggle.checked;
                });
                form.querySelector('[data-check-in-guests]')?.dispatchEvent(new Event('input'));
            };
            toggle.addEventListener('change', sync);
            sync();
        });
        const guestInputs = Array.from(form.querySelectorAll('[data-check-in-guests]'));
        const total = form.querySelector('[data-check-in-total]');
        if (total) {
            const updateTotal = () => {
                total.value = guestInputs.reduce((sum, input) => sum + (input.disabled ? 0 : Number(input.value) || 0), 0);
            };
            guestInputs.forEach(input => input.addEventListener('input', updateTotal));
            updateTotal();
        }

        const checkSelection = () => {
            const used = new Set();
            selected.filter(input => input.type === 'hidden').forEach(input => used.add(input.value));
            selectors.forEach(input => {
                const duplicate = input.value && used.has(input.value);
                input.setCustomValidity(duplicate ? 'Phòng này đã được chọn cho dòng khác.' : '');
                if (input.value)
                    used.add(input.value);
            });
            message.textContent = '';
        };
        selectors.forEach(input => input.addEventListener('change', checkSelection));
        if (manualRooms.length) {
            const validateManualRooms = () => {
                const counts = new Map();
                selected.forEach(input => {
                    if (input.disabled || !input.value) return;
                    const room = Number(input.value);
                    counts.set(room, (counts.get(room) || 0) + 1);
                });
                manualRooms.forEach(({input, buttons, options, feedback}) => {
                    if (input.disabled) {
                        buttons.forEach(button => { button.disabled = true; });
                        return;
                    }
                    const room = Number(input.value);
                    let error = '';
                    if (input.value && !options.has(room)) {
                        error = 'Phòng này không có trong danh sách phòng có thể xếp cho hạng đã đặt.';
                    } else if (counts.get(room) > 1) {
                        error = 'Số phòng này đã được nhập cho phòng khác.';
                    }
                    input.setCustomValidity(error);
                    feedback.textContent = input.dataset.roomChecked ? error : '';
                    if (feedback.textContent) input.setAttribute('aria-invalid', 'true');
                    else input.removeAttribute('aria-invalid');
                    buttons.forEach(button => {
                        const option = Number(button.dataset.roomChoice);
                        const isSelected = option === room;
                        button.setAttribute('aria-pressed', String(isSelected));
                        button.disabled = !isSelected && counts.has(option);
                    });
                });
            };
            manualRooms.forEach(({input, choices, buttons}) => {
                const showFeedback = () => {
                    input.dataset.roomChecked = 'true';
                    validateManualRooms();
                };
                input.addEventListener('input', validateManualRooms);
                input.addEventListener('blur', showFeedback);
                input.addEventListener('invalid', showFeedback);
                buttons.forEach(button => button.addEventListener('click', () => {
                    input.value = button.dataset.roomChoice;
                    showFeedback();
                }));
                choices.hidden = false;
            });
            form.querySelectorAll('[name="receive"]').forEach(toggle => toggle.addEventListener('change', validateManualRooms));
            validateManualRooms();
        }
        if (auto) {
            auto.hidden = false;
            auto.addEventListener('click', () => {
                selected.filter(input => !input.disabled && input.dataset.autoRoom).forEach(input => {
                    input.value = input.dataset.autoRoom;
                    input.dispatchEvent(new Event('input'));
                });
                checkSelection();
                message.textContent = selected.some(input => !input.disabled && !input.value)
                        ? 'Chọn thủ công phòng còn thiếu hoặc bỏ chọn phòng chưa sẵn sàng.'
                        : 'Kiểm tra số phòng trước khi xác nhận.';
            });
        }
    });

    function confirmCounter(form, submitter, message, due) {
        if (document.querySelector('.cash-confirm[open]')) return;
        const dialog = document.createElement('dialog');
        dialog.className = 'cash-confirm';
        dialog.setAttribute('aria-labelledby', 'cash-title');
        dialog.setAttribute('aria-describedby', 'cash-question');
        dialog.innerHTML = `
            <h3 id="cash-title"></h3>
            <p id="cash-question"></p>
            <strong></strong>
            <div>
                <button type="button" autofocus>Quay lại</button>
                <button type="button" class="cash-accept"></button>
            </div>`;
        dialog.querySelector('h3').textContent = due ? 'Xác nhận thu tiền mặt' : 'Xác nhận trả phòng';
        dialog.querySelector('p').textContent = message;
        dialog.querySelector('.cash-accept').textContent = due ? 'Đã nhận đủ tiền' : 'Xác nhận trả phòng';
        if (due) dialog.querySelector('strong').textContent = due;
        else dialog.querySelector('strong').remove();
        dialog.querySelector('button').onclick = () => dialog.close();
        dialog.addEventListener('close', () => dialog.remove(), {once:true});
        const percent = form.elements.percent?.value;
        dialog.querySelector('.cash-accept').onclick = () => {
            if (!dialog.open) return;
            dialog.close();
            if (due && (form.elements.action.value !== 'pay' || form.elements.method.value !== 'cash'
                    || percent !== form.elements.percent?.value || due !== form.querySelector('[data-counter-due]').textContent.trim())) return;
            if (!due && form.elements.action.value !== 'check_out') return;
            confirmedForms.add(form);
            try {
                form.requestSubmit(submitter || undefined);
            } finally {
                confirmedForms.delete(form);
            }
        };
        document.body.append(dialog);
        dialog.showModal();
    }

    const confirmedForms = new WeakSet();
    document.querySelectorAll('.oc-form').forEach(form => {
        form.addEventListener('submit', event => {
            if (form.dataset.submitting === 'true') {
                event.preventDefault();
                return;
            }
            if (form.elements.action?.value === 'check_out') {
                const early = form.elements.earlyCheckoutAccepted;
                const message = early
                        ? 'Xác nhận trả phòng sớm? Tổng tiền giữ nguyên; phòng sẽ chuyển sang chờ dọn.'
                        : 'Xác nhận khách đã trả phòng và đã quyết toán đủ các khoản?';
                if (!(early && form.hasAttribute('data-online-checkout')) && !confirmedForms.has(form)) {
                    event.preventDefault();
                    confirmCounter(form, event.submitter, message);
                    return;
                }
            }
            if (form.elements.action?.value === 'pay' && form.elements.method?.value === 'cash') {
                if (!confirmedForms.has(form)) {
                    event.preventDefault();
                    const due = form.querySelector('[data-counter-due]')?.textContent.trim();
                    if (due) confirmCounter(form, event.submitter, 'Bạn đã nhận đủ số tiền này từ khách chưa?', due);
                    return;
                }
            }
            form.dataset.submitting = 'true';
            form.setAttribute('aria-busy', 'true');
            form.querySelectorAll('button[type="submit"]').forEach(button => {
                button.disabled = true;
            });
        });
    });
    listen(window, 'pageshow', () => {
        document.querySelectorAll('.oc-form').forEach(form => {
            delete form.dataset.submitting;
            form.removeAttribute('aria-busy');
            form.querySelectorAll('button[type="submit"]').forEach(button => {
                button.disabled = false;
            });
        });
    });
})();

    };
    (window.bookingViews ||= {})['offline-counter'] = initialize;
    initialize();
})();
