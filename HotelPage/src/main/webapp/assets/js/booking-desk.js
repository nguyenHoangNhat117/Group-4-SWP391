(() => {
    'use strict';
    const desk = document.getElementById('booking-desk');
    const more = desk.querySelector('#bd-more');
    const extra = desk.querySelector('#bd-extra');
    function expand(open) {
        extra.hidden = !open;
        more.setAttribute('aria-expanded', String(open));
    }
    expand(more.getAttribute('aria-expanded') === 'true');
    more.addEventListener('click', () => expand(extra.hidden));
    extra.addEventListener('invalid', () => expand(true), true);

    desk.querySelectorAll('.bd-rooms').forEach(button => {
        const dialog = document.getElementById(button.getAttribute('aria-controls'));
        button.addEventListener('click', () => dialog.showModal());
        dialog.querySelector('button').addEventListener('click', () => dialog.close());
        dialog.addEventListener('click', event => {
            if (event.target !== dialog) return;
            const rect = dialog.getBoundingClientRect();
            if (event.clientX < rect.left || event.clientX > rect.right ||
                event.clientY < rect.top || event.clientY > rect.bottom) dialog.close();
        });
    });
})();
