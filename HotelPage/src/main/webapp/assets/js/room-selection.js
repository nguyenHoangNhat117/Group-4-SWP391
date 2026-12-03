import {enhanceBookingSelect} from './booking-select.js';
import {createRoomPreview} from './room-preview.js';

const selection = document.getElementById('room-selection');
if (selection) {
    enhanceBookingSelect(document.getElementById('sort-by'));

    const modal = document.getElementById('room-preview');
    const cards = new Map();
    const preview = createRoomPreview(modal, ({id, loaded, shown}) => {
        const card = cards.get(id);
        modal.querySelector('[data-preview-stock]').textContent = card.badge.textContent.trim();
        modal.querySelector('[data-preview-add]').disabled = !loaded || !shown || card.add.disabled;
    });
    for (const element of selection.querySelectorAll('[data-room-type]')) {
        const {roomType: id, previewUrl: url} = element.dataset;
        const name = element.querySelector('[data-room-name]').textContent.trim();
        cards.set(id, {
            badge: element.querySelector('[data-room-badge]'),
            add: element.querySelector('[data-add-room]')
        });
        for (const trigger of element.querySelectorAll('[data-preview-open]')) {
            trigger.addEventListener('click', () => preview?.open(trigger, {id, url, name}));
        }
    }
    modal?.querySelector('[data-preview-add]')?.addEventListener('click', () => {
        const card = cards.get(preview?.active?.id);
        if (card && !card.add.disabled) {
            card.add.form.requestSubmit(card.add);
        }
    });
}
