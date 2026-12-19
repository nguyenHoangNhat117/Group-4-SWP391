import {enhanceBookingSelect} from './booking-select.js';
import {createRoomPreview} from './room-preview.js?v=2';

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

    const preview = createRoomPreview(document.getElementById('room-preview'));
    for (const element of selection.querySelectorAll('[data-room-type]')) {
        const {previewUrl: url, available} = element.dataset;
        const name = element.querySelector('[data-room-name]').textContent.trim();
        const stock = element.querySelector('[data-room-badge]').textContent.replace(/\s+/g, ' ').trim();
        const nightlyPrice = element.querySelector('.room-price').textContent.trim();
        const bookingButton = element.querySelector('[data-add-room]');
        for (const trigger of element.querySelectorAll('[data-preview-open]')) {
            trigger.addEventListener('click', () => preview?.open(trigger, {
                url, name, stock, soldOut: Number(available) === 0, nightlyPrice, bookingButton
            }));
        }
    }
}

window.addEventListener('pageshow', event => {
    if (event.persisted) location.reload();
});
