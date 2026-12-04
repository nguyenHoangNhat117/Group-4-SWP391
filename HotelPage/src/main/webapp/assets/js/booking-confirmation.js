import {enhanceBookingSelect} from './booking-select.js';

(() => {
    const form = document.getElementById('booking-confirmation-form');
    const consent = form.elements.namedItem('booking-consent');
    const plan = form.elements.namedItem('payment-plan');
    const voucher = form.elements.namedItem('discount-code');
    const deposit = plan.querySelector('[value="deposit"]');
    const button = document.getElementById('confirm-booking');
    const due = document.getElementById('confirmation-due');
    const depositRounding = document.getElementById('confirmation-deposit-rounding');
    const gross = BigInt(form.dataset.total.split('.')[0]);
    const total = document.getElementById('confirmation-total');
    const discountRow = document.getElementById('confirmation-discount-row');
    const discount = document.getElementById('confirmation-discount');
    const voucherCode = document.getElementById('confirmation-voucher-code');
    const money = new Intl.NumberFormat('vi-VN', {style: 'currency', currency: 'VND'});
    const syncPlan = enhanceBookingSelect(plan);
    const syncVoucher = enhanceBookingSelect(voucher);
    let submitting = false;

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
        const isDeposit = plan.value === 'deposit';
        due.textContent = money.format(isDeposit ? (net + 1n) / 2n : net);
        depositRounding.hidden = !isDeposit || net % 2n === 0n;
        button.disabled = submitting || !consent.checked || form.dataset.conflict === 'true';
    }

    consent.addEventListener('change', update);
    plan.addEventListener('change', update);
    voucher.addEventListener('change', update);
    form.addEventListener('submit', event => {
        if (event.submitter?.name === 'back-to-rooms' && !submitting) {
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
