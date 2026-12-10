import {enhanceBookingSelect} from './booking-select.js';
import {createRoomPreview} from './room-preview.js';

const selection = document.getElementById('room-selection');
if (selection) {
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
