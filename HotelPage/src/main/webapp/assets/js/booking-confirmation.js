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
        policyPlans.forEach(policy => { policy.hidden = policy.dataset.policyPlan !== plan.value; });
        const isDeposit = plan.value === 'deposit';
        const paymentDue = isDeposit ? (net + 1n) / 2n : net;
        form.elements.namedItem('quotedDue').value = paymentDue.toString();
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
        button.disabled = submitting || form.dataset.conflict === 'true';
        buttonLabel.textContent = submitting ? 'Đang xác nhận…'
                : needsTopUp ? 'Xác nhận & tạo mã QR' : 'Xác nhận & Thanh toán';
    }

    plan.addEventListener('change', update);
    voucher.addEventListener('change', update);
    form.addEventListener('submit', event => {
        if (['back-to-rooms', 'remove-room'].includes(event.submitter?.name) && !submitting) {
            return;
        }
        if (button.disabled) {
            event.preventDefault();
            return;
        }
        submitting = true;
        update();
    });
    window.addEventListener('pageshow', event => {
        if (event.persisted) return location.reload();
        submitting = false;
        update();
    });
    update();
})();
