import {enhanceBookingSelect} from './booking-select.js';
import {createRoomPreview} from './room-preview.js';

const selection = document.getElementById('room-selection');
const resetCart = document.querySelector('[name="confirmResetCart"]');
const changeStay = document.getElementById('change-stay-dialog');
if (resetCart && changeStay) {
    const search = resetCart.form;
    const dates = search.elements.namedItem('booking-dates');
    const newDates = changeStay.querySelector('[data-new-stay-dates]');
    let opener;
    let approvedDates;

    search.addEventListener('submit', event => {
        resetCart.value = 'false';
        const approved = approvedDates === dates.value;
        approvedDates = undefined;
        if (event.defaultPrevented || !dates.value || dates.value === resetCart.dataset.cartDates) {
            return;
        }
        if (approved) {
            resetCart.value = 'true';
            return;
        }
        event.preventDefault();
        if (changeStay.open) return;

        opener = event.submitter || search.querySelector('[type="submit"]');
        newDates.textContent = dates.value;
        changeStay.returnValue = 'keep';
        changeStay.showModal();
    });

    changeStay.addEventListener('close', () => {
        opener?.focus();
        if (changeStay.returnValue !== 'continue' || dates.value !== newDates.textContent) return;

        approvedDates = dates.value;
        search.requestSubmit(opener);
        approvedDates = undefined;
    });
}

if (selection) {
    const rooms = selection.querySelector('.cart-rooms');
    if (rooms) {
        const updateFade = () => {
            const remaining = rooms.scrollHeight - rooms.clientHeight - rooms.scrollTop;
            rooms.classList.toggle('has-more', remaining > 1);
        };
        rooms.addEventListener('scroll', updateFade, {passive: true});
        const observer = new ResizeObserver(updateFade);
        observer.observe(rooms);
        for (const item of rooms.children) observer.observe(item);
        updateFade();
    }

    const addedRoom = selection.querySelector('.cart-item.is-added');
    if (addedRoom && window.matchMedia('(min-width: 992px)').matches) {
        addedRoom.scrollIntoView({block: 'nearest', behavior: 'instant'});
    }

    const sortSelect = document.getElementById('sort-by');
    if (sortSelect) {
        enhanceBookingSelect(sortSelect);
    }

    const modal = document.getElementById('room-preview');
    const cards = new Map();
    const preview = createRoomPreview(modal, ({id}) => {
        const card = cards.get(id);
        const stock = modal?.querySelector('[data-preview-stock]');
        if (stock && card?.badge) {
            stock.textContent = card.badge.textContent.trim();
        }
    });
    for (const element of selection.querySelectorAll('[data-room-type]')) {
        const {roomType: id, previewUrl: url} = element.dataset;
        const name = element.querySelector('[data-room-name]').textContent.trim();
        cards.set(id, {
            badge: element.querySelector('[data-room-badge]')
        });
        for (const trigger of element.querySelectorAll('[data-preview-open]')) {
            trigger.addEventListener('click', () => preview?.open(trigger, {id, url, name}));
        }
    }
}
