import {enhanceBookingSelect} from './booking-select.js';
import {createRoomPreview} from './room-preview.js';

for (const select of document.querySelectorAll('select[data-room-admin-select]')) {
    if (!select.disabled && select.validity.valid && select.options.length > 0) {
        enhanceBookingSelect(select);
    }
}

for (const toggle of document.querySelectorAll('[data-room-list-toggle]')) {
    const roomRows = document.getElementById(toggle.getAttribute('aria-controls'));
    const extraRooms = roomRows.querySelectorAll('[data-extra-room]');
    const moreLabel = toggle.querySelector('[data-room-list-more]');
    const lessLabel = toggle.querySelector('[data-room-list-less]');

    function setExpanded(expanded) {
        for (const room of extraRooms) {
            room.hidden = !expanded;
        }
        toggle.setAttribute('aria-expanded', String(expanded));
        moreLabel.hidden = expanded;
        lessLabel.hidden = !expanded;
    }

    setExpanded(false);
    toggle.parentElement.hidden = false;
    toggle.addEventListener('click', () => {
        const expanded = toggle.getAttribute('aria-expanded') === 'false';
        setExpanded(expanded);
        if (expanded) {
            extraRooms[0].querySelector('[data-admin-room-preview]').focus();
        }
    });
}

const previewElement = document.getElementById('room-preview');
const preview = createRoomPreview(previewElement);
if (preview) {
    const badge = previewElement.querySelector('[data-preview-stock]');
    for (const trigger of document.querySelectorAll('[data-admin-room-preview]')) {
        trigger.addEventListener('click', () => {
            window.bootstrap.Tooltip?.getInstance(trigger)?.hide();
            badge.textContent = trigger.closest('tr').querySelector('[data-room-status]').textContent.trim();
            preview.open(trigger, {name: trigger.dataset.previewName, url: trigger.dataset.previewUrl});
        });
    }
}
