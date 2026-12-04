let activeTooltip;
let activeButton;
const currency = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });

function hideTooltip() {
    if (activeTooltip) {
        activeTooltip.hidePopover();
        activeTooltip = null;
        activeButton = null;
    }
}

function showTooltip(button) {
    const tooltip = button.closest('[data-equipment-product]').querySelector('[popover]');
    if (!tooltip || typeof tooltip.showPopover !== 'function' || activeTooltip === tooltip) {
        return;
    }
    hideTooltip();
    button.removeAttribute('title');
    tooltip.showPopover();
    activeTooltip = tooltip;
    activeButton = button;
    positionTooltip();
}

function positionTooltip() {
    if (!activeTooltip) {
        return;
    }
    const trigger = activeButton.getBoundingClientRect();
    const scrollingPanel = activeButton.closest('.equipment-picker-scroll, .modal-body');
    const panel = scrollingPanel?.getBoundingClientRect();
    if (!activeButton.isConnected || trigger.bottom <= (panel?.top ?? 0)
            || trigger.top >= (panel?.bottom ?? window.innerHeight)) {
        hideTooltip();
        return;
    }
    const size = activeTooltip.getBoundingClientRect();
    const left = Math.max(8, Math.min(trigger.left, window.innerWidth - size.width - 8));
    const below = trigger.bottom + 8;
    const top = below + size.height <= window.innerHeight - 8 ? below : Math.max(8, trigger.top - size.height - 8);
    activeTooltip.style.left = `${left}px`;
    activeTooltip.style.top = `${top}px`;
}

function updatePicker(dialog) {
    const browser = dialog.closest('[data-equipment-browser]');
    const footer = dialog.querySelector('[data-over-stock]');
    if (!footer) {
        return true;
    }
    let total = 0n;
    let valid = true;
    const days = BigInt(browser.dataset.days);
    for (const input of dialog.querySelectorAll('[data-equipment-quantity]')) {
        const product = input.closest('[data-equipment-product]');
        const warning = product.querySelector('[data-equipment-warning]');
        const amount = input.value === '' ? 0 : input.valueAsNumber;
        const max = Number(input.max);
        let message = '';
        if (input.validity.badInput || !Number.isSafeInteger(amount) || amount < 0) {
            message = footer.dataset.invalid;
        } else if (amount > max) {
            message = footer.dataset.overStock.replace('{max}', max);
        }
        warning.hidden = !message;
        warning.textContent = message;
        input.setAttribute('aria-invalid', String(Boolean(message)));
        valid &&= !message;
        const lineTotal = message ? 0n : BigInt(amount) * BigInt(input.dataset.unitPrice.split('.')[0]) * days;
        product.querySelector('[data-equipment-line-total]').textContent = currency.format(lineTotal);
        total += lineTotal;
    }
    footer.querySelector('[data-equipment-estimate]').textContent = currency.format(total);
    footer.querySelector('[data-equipment-save]').disabled = !valid || dialog.dataset.saving === 'true';
    return valid;
}

async function savePicker(dialog) {
    const browser = dialog.closest('[data-equipment-browser]');
    const error = dialog.querySelector('[data-equipment-save-error]');
    error.hidden = true;
    if (dialog.dataset.saving === 'true' || !updatePicker(dialog)) {
        return;
    }
    const inputs = Array.from(dialog.querySelectorAll('[data-equipment-quantity]'));
    const body = new URLSearchParams({ roomTypeId: browser.dataset.roomType, from: browser.dataset.from,
        to: browser.dataset.to, csrfToken: browser.dataset.csrf });
    inputs.forEach(input => body.set('equipment-' + input.dataset.equipmentQuantity, input.value || '0'));
    dialog.dataset.saving = 'true';
    dialog.querySelector('[data-equipment-close]').disabled = true;
    updatePicker(dialog);
    try {
        const response = await fetch(browser.dataset.saveUrl, {method: 'POST', body, headers: {Accept: 'application/json'}});
        const result = await response.json();
        if (!response.ok) {
            const conflicted = inputs.find(input => input.dataset.equipmentQuantity === String(result.equipmentId));
            if (conflicted) {
                conflicted.max = result.available;
                conflicted.closest('[data-equipment-product]').querySelector('[data-equipment-limit] strong').textContent = result.available;
                const group = conflicted.closest('[data-equipment-group]');
                dialog.querySelectorAll('[data-equipment-group]').forEach(panel => { panel.hidden = panel !== group; });
                dialog.querySelector('[data-equipment-picker-title]').textContent = group.dataset.categoryName;
                conflicted.focus();
            } else {
                throw new Error('Unable to save equipment selection');
            }
            return;
        }
        const selectedCategories = new Set();
        for (const input of inputs) {
            const quantity = body.get('equipment-' + input.dataset.equipmentQuantity);
            input.defaultValue = quantity;
            if (Number(quantity) > 0) {
                selectedCategories.add(input.closest('[data-equipment-group]').dataset.equipmentGroup);
            }
        }
        for (const category of browser.querySelectorAll('[data-equipment-category]')) {
            const selected = selectedCategories.has(category.dataset.equipmentCategory);
            category.classList.toggle('is-selected', selected);
            category.querySelector('[data-equipment-category-status]').hidden = !selected;
        }
        const summary = browser.querySelector('[data-equipment-summary]');
        summary.querySelector('[data-equipment-count]').textContent = result.count;
        summary.hidden = result.count === 0;
        dialog.close();
    } catch {
        error.hidden = false;
        error.textContent = dialog.querySelector('[data-over-stock]').dataset.error;
    } finally {
        dialog.dataset.saving = 'false';
        dialog.querySelector('[data-equipment-close]').disabled = false;
        updatePicker(dialog);
    }
}

document.addEventListener('click', event => {
    const category = event.target.closest('[data-equipment-category]');
    if (category) {
        const browser = category.closest('[data-equipment-browser]');
        const dialog = browser.querySelector('dialog');
        dialog.querySelectorAll('[data-equipment-group]').forEach(group => {
            group.hidden = group.dataset.equipmentGroup !== category.dataset.equipmentCategory;
            if (!group.hidden) {
                dialog.querySelector('[data-equipment-picker-title]').textContent = group.dataset.categoryName;
            }
        });
        hideTooltip();
        dialog.showModal();
        updatePicker(dialog);
        return;
    }
    const close = event.target.closest('[data-equipment-close]');
    if (close) {
        close.closest('dialog').close();
        return;
    }
    const save = event.target.closest('[data-equipment-save]');
    if (save) {
        savePicker(save.closest('dialog'));
        return;
    }
    const button = event.target.closest('[data-equipment-tooltip]');
    if (button) {
        showTooltip(button);
    } else {
        hideTooltip();
    }
});

document.addEventListener('input', event => {
    if (event.target.matches('[data-equipment-quantity]')) {
        updatePicker(event.target.closest('dialog'));
    }
});

document.addEventListener('close', event => {
    if (event.target.matches('.equipment-picker')) {
        hideTooltip();
        event.target.querySelectorAll('[data-equipment-quantity]').forEach(input => { input.value = input.defaultValue; });
        const error = event.target.querySelector('[data-equipment-save-error]');
        if (error) {
            error.hidden = true;
        }
    }
}, true);

document.addEventListener('cancel', event => {
    if (event.target.matches('.equipment-picker') && event.target.dataset.saving === 'true') {
        event.preventDefault();
    }
}, true);

document.addEventListener('pointerover', event => {
    const button = event.target.closest('[data-equipment-tooltip]');
    if (button && event.pointerType !== 'touch') {
        showTooltip(button);
    }
});
document.addEventListener('pointerout', event => {
    const button = event.target.closest('[data-equipment-tooltip]');
    if (button && event.pointerType !== 'touch' && !button.contains(event.relatedTarget)) {
        hideTooltip();
    }
});
document.addEventListener('focusin', event => {
    const button = event.target.closest('[data-equipment-tooltip]');
    if (button) {
        showTooltip(button);
    } else {
        hideTooltip();
    }
});
document.addEventListener('keydown', event => {
    if (event.key === 'Escape' && activeTooltip) {
        event.stopPropagation();
        hideTooltip();
    }
}, true);
document.addEventListener('scroll', positionTooltip, true);
document.addEventListener('hide.bs.modal', hideTooltip);
