(() => {
    const grid = document.querySelector('.offers-grid');
    const sort = document.querySelector('.offers-sort select');
    if (!grid) return;
    for (const button of grid.querySelectorAll('.offer-open')) {
        const dialog = document.getElementById(button.getAttribute('aria-controls'));
        button.addEventListener('click', () => dialog.showModal());
        dialog.addEventListener('click', event => {
            if (event.target !== dialog) return;
            const rect = dialog.getBoundingClientRect();
            if (event.clientX < rect.left || event.clientX > rect.right ||
                event.clientY < rect.top || event.clientY > rect.bottom) {
                dialog.close();
            }
        });
    }
    if (sort) {
        const cards = [...grid.children];
        function order() {
            const key = sort.value;
            const value = card => key === 'expiry' ? card.dataset.expiry || '9999-12-31'
                : key === 'rate' ? -Number(card.dataset.rate) : Number(card.dataset.minimum || 0);
            const sorted = [...cards].sort((a, b) => value(a) < value(b) ? -1 : value(a) > value(b) ? 1 : 0);
            grid.append(...sorted);
        }
        sort.parentElement.hidden = false;
        sort.addEventListener('change', order);
        window.addEventListener('pageshow', order);
        order();
    }
})();
