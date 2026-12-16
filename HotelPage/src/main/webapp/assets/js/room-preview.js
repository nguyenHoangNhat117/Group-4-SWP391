export function createRoomPreview(element) {
    if (!element || !window.bootstrap?.Modal) {
        return null;
    }

    const modal = window.bootstrap.Modal.getOrCreateInstance(element);
    const title = element.querySelector('.modal-title');
    const close = element.querySelector('.btn-close');
    const status = element.querySelector('[data-preview-status]');
    const content = element.querySelector('[data-preview-content]');
    let active;

    async function open(trigger, {name, url, stock, soldOut, nightlyPrice, bookingButton}) {
        if (active) {
            return;
        }
        const request = new AbortController();
        active = {trigger, request};
        title.textContent = name;
        status.textContent = element.dataset.loading;
        status.hidden = false;
        content.replaceChildren();
        modal.show(trigger);

        try {
            const response = await fetch(url, {
                signal: request.signal, cache: 'no-store', redirect: 'error'
            });
            if (!response.ok) {
                throw new Error('Room preview request failed');
            }
            const fragment = await response.text();
            if (request.signal.aborted) {
                return;
            }

            content.innerHTML = fragment;
            status.hidden = true;
            const badge = content.querySelector('[data-preview-stock]');
            if (badge && stock) {
                badge.textContent = stock;
                badge.toggleAttribute('data-sold-out', Boolean(soldOut));
                badge.hidden = false;
            }
            const price = content.querySelector('[data-preview-price]');
            if (price && nightlyPrice) {
                price.textContent = nightlyPrice;
            }
            const book = content.querySelector('[data-preview-book]');
            if (book && bookingButton) {
                book.disabled = bookingButton.disabled;
                book.addEventListener('click', () => bookingButton.form.requestSubmit(bookingButton));
            }
        } catch {
            if (!request.signal.aborted) {
                status.textContent = element.dataset.failed;
            }
        }
    }

    element.addEventListener('shown.bs.modal', () => close.focus({preventScroll: true}));
    element.addEventListener('hide.bs.modal', () => active?.request.abort());
    element.addEventListener('hidden.bs.modal', () => {
        const trigger = active?.trigger;
        active = null;
        trigger?.focus({preventScroll: true});
    });

    return {open};
}
