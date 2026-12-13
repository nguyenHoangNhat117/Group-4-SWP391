(() => {
    const grid = document.querySelector('.offers-grid');
    const sort = document.querySelector('.offers-sort select');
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
    const notice = document.querySelector('.offers-notice');
    let timer;
    for (const button of grid.querySelectorAll('.offer-code-row button')) {
        const card = button.closest('.offer');
        const code = card.querySelector('.offer-policy b') || card.querySelector('h3');
        const value = button.dataset.code;
        button.hidden = false;
        button.addEventListener('click', async () => {
            try {
                await navigator.clipboard.writeText(value);
                notice.textContent = 'Đã sao chép mã ' + value;
            } catch {
                const range = document.createRange();
                range.selectNodeContents(code);
                const selection = window.getSelection();
                selection.removeAllRanges();
                selection.addRange(range);
                notice.textContent = 'Đã chọn mã. Dùng lệnh Sao chép trên thiết bị của bạn.';
            }
            clearTimeout(timer);
            timer = setTimeout(() => { notice.textContent = ''; }, 3500);
        });
    }
})();
