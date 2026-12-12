const cancelDialog = document.getElementById('booking-cancel-dialog');
if (cancelDialog) {
    const rooms = cancelDialog.querySelector('[data-dialog-cancel-rooms]');
    const refund = cancelDialog.querySelector('[data-dialog-cancel-refund]');
    let opener;

    document.querySelectorAll('[data-cancel-rooms]').forEach(link => {
        link.addEventListener('click', event => {
            if (event.defaultPrevented || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
            event.preventDefault();
            opener = link;
            rooms.textContent = link.dataset.cancelRooms;
            refund.textContent = link.dataset.cancelRefund.trim();
            cancelDialog.returnValue = 'keep';
            cancelDialog.showModal();
        });
    });

    cancelDialog.addEventListener('close', () => {
        if (cancelDialog.returnValue === 'continue') {
            window.location.assign(opener.href);
        } else {
            opener?.focus();
        }
    });
}
