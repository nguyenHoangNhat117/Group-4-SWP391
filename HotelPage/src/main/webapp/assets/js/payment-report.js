(() => {
    'use strict';

    document.querySelectorAll('[data-payment-dialog]').forEach((button) => {
        const dialog = document.getElementById(button.dataset.paymentDialog);
        if (!dialog) return;

        button.addEventListener('click', () => {
            if (!dialog.open) dialog.showModal();
        });
        dialog.querySelectorAll('[data-payment-close]').forEach((close) => {
            close.addEventListener('click', () => dialog.close());
        });
        dialog.addEventListener('close', () => button.focus());
    });
})();
