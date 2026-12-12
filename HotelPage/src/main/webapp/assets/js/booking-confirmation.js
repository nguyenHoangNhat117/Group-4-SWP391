import {enhanceBookingSelect} from './booking-select.js';

(() => {
    const form = document.getElementById('booking-confirmation-form');
    const plan = form.elements.namedItem('payment-plan');
    const voucher = form.elements.namedItem('discount-code');
    const policyPlans = form.querySelectorAll('[data-policy-plan]');
    const deposit = plan.querySelector('[value="deposit"]');
    const button = document.getElementById('confirm-booking');
    const buttonLabel = button.querySelector('[data-confirm-label]');
    const due = document.getElementById('confirmation-due');
    const wallet = document.getElementById('confirmation-wallet');
    const walletBalance = wallet ? BigInt(wallet.dataset.balance.split('.')[0]) : null;
    const minimumTopUp = wallet ? BigInt(wallet.dataset.minimumTopUp) : null;
    const walletReady = wallet?.querySelector('[data-wallet-ready]');
    const walletWarning = wallet?.querySelector('[data-wallet-warning]');
    const walletShortfall = wallet?.querySelector('[data-wallet-shortfall]');
    const walletMinimum = wallet?.querySelector('[data-wallet-minimum]');
    const depositRounding = document.getElementById('confirmation-deposit-rounding');
    const gross = BigInt(form.dataset.total.split('.')[0]);
    const total = document.getElementById('confirmation-total');
    const discountRow = document.getElementById('confirmation-discount-row');
    const discount = document.getElementById('confirmation-discount');
    const voucherCode = document.getElementById('confirmation-voucher-code');
    const money = new Intl.NumberFormat('vi-VN', {style: 'currency', currency: 'VND'});
    const syncPlan = enhanceBookingSelect(plan);
    const syncVoucher = enhanceBookingSelect(voucher);
    const rentals = Array.from(form.querySelectorAll('[data-rental-item]'));
    const preview = document.getElementById('rental-preview');
    const dirtyNote = document.getElementById('rental-dirty');
    const search = form.querySelector('[data-equipment-search]');
    const noResults = form.querySelector('[data-equipment-no-results]');
    const days = BigInt(form.dataset.rentalDays || '0');
    let submitting = false;

    function updateRentals() {
        let changed = false;
        let estimate = 0n;
        for (const rental of rentals) {
            const inputs = Array.from(rental.querySelectorAll('[data-rental-quantity]'));
            const counts = inputs.map(input => Math.max(0, Math.trunc(input.valueAsNumber || 0)));
            const used = counts.reduce((sum, amount) => sum + amount, 0);
            const stock = Number(rental.dataset.stock);
            const warning = rental.querySelector('[data-rental-stock-warning]');
            if (warning) {
                warning.hidden = used <= stock;
            }
            inputs.forEach((input, index) => {
                const remaining = Math.max(0, stock - used + counts[index]);
                input.max = remaining;
                input.disabled = remaining === 0 && counts[index] === 0;
                changed ||= counts[index] !== Number(input.defaultValue) || input.validity.badInput;
            });
            if (Number.isSafeInteger(used)) {
                estimate += BigInt(rental.dataset.price.split('.')[0]) * BigInt(used) * days;
            }
        }
        if (preview) {
            preview.textContent = money.format(estimate);
            dirtyNote.hidden = !changed;
        }
    }

    function revealRental(input) {
        input.closest('[data-rental-item]').hidden = false;
        input.closest('details').open = true;
    }

    function update() {
        const net = BigInt((voucher.selectedOptions[0].dataset.total || form.dataset.total).split('.')[0]);
        deposit.disabled = net < 2n;
        if (deposit.disabled && plan.value === 'deposit') {
            plan.value = 'transfer';
        }
        syncPlan();
        syncVoucher();
        discountRow.hidden = net === gross;
        voucherCode.textContent = voucher.value;
        discount.textContent = '−' + money.format(gross - net);
        total.textContent = money.format(net);
        policyPlans.forEach(policy => { policy.hidden = policy.dataset.policyPlan !== plan.value; });
        const isDeposit = plan.value === 'deposit';
        const paymentDue = isDeposit ? (net + 1n) / 2n : net;
        due.textContent = money.format(paymentDue);
        let needsTopUp = false;
        if (wallet) {
            const shortfall = paymentDue - walletBalance;
            needsTopUp = shortfall > 0n;
            walletReady.hidden = shortfall > 0n;
            walletWarning.hidden = shortfall <= 0n;
            walletMinimum.hidden = shortfall >= minimumTopUp;
            if (shortfall > 0n) {
                const formatted = money.format(shortfall);
                if (walletShortfall.textContent !== formatted) walletShortfall.textContent = formatted;
            }
        }
        depositRounding.hidden = !isDeposit || net % 2n === 0n;
        updateRentals();
        // Native validation guides the customer to required fields. If rentals changed,
        // the server returns a new quote for review before creating a payment.
        button.disabled = submitting || form.dataset.conflict === 'true';
        buttonLabel.textContent = submitting ? 'Đang xác nhận…'
                : needsTopUp ? 'Xác nhận & tạo mã QR' : 'Xác nhận & Thanh toán';
    }

    form.addEventListener('invalid', event => {
        if (event.target.matches('[data-rental-quantity]')) revealRental(event.target);
    }, true);
    plan.addEventListener('change', update);
    voucher.addEventListener('change', update);
    form.querySelectorAll('[data-rental-quantity]').forEach(input => input.addEventListener('input', update));
    form.querySelectorAll('[data-rental-info]').forEach(button => {
        const tooltip = new window.bootstrap.Tooltip(button, {
            container: document.body,
            customClass: 'rental-tooltip'
        });
        button.addEventListener('click', () => button.focus());
        button.addEventListener('keydown', event => {
            if (event.key === 'Escape') {
                tooltip.hide();
            }
        });
    });
    if (search) {
        const normalize = text => text.toLocaleLowerCase('vi').normalize('NFD').replace(/\p{M}/gu, '').replaceAll('đ', 'd');
        search.addEventListener('input', () => {
            const query = normalize(search.value.trim());
            rentals.forEach(rental => { rental.hidden = !normalize(rental.dataset.search).includes(query); });
            noResults.hidden = rentals.some(rental => !rental.hidden);
        });
    }
    form.addEventListener('submit', event => {
        if (['back-to-rooms', 'update-equipment', 'remove-equipment'].includes(event.submitter?.name) && !submitting) {
            if (event.submitter.name === 'update-equipment') {
                const invalid = form.querySelector('[data-rental-quantity]:invalid');
                if (invalid) {
                    revealRental(invalid);
                    invalid.reportValidity();
                    event.preventDefault();
                    return;
                }
            }
            return;
        }
        if (button.disabled) {
            event.preventDefault();
            return;
        }
        submitting = true;
        update();
    });
    window.addEventListener('pageshow', () => {
        submitting = false;
        update();
    });
    update();
})();
