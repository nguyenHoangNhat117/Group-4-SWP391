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

const picker = document.querySelector('[data-room-number-picker]');
if (picker) {
    const firstSelect = picker.querySelector('select');
    const floor = firstSelect.form.elements.namedItem('floor-number');
    const rows = picker.querySelector('[data-room-number-rows]');
    const addButton = picker.querySelector('[data-add-room-number]');
    const hint = picker.querySelector('#room-number-help');
    const emptyOption = firstSelect.options[0].cloneNode(true);
    const editing = picker.dataset.editing === 'true';
    const numbersByFloor = new Map();
    for (const option of firstSelect.querySelectorAll('[data-floor]')) {
        const floorNumber = option.dataset.floor;
        if (!numbersByFloor.has(floorNumber)) {
            numbersByFloor.set(floorNumber, []);
        }
        numbersByFloor.get(floorNumber).push(option.value);
    }

    let available = [];
    let limit = 0;

    function selectedRows() {
        return Array.from(rows.querySelectorAll('select'));
    }

    function updateChoices(values) {
        const selected = values.map(value => available.includes(value) ? value : '');
        selectedRows().forEach((select, index) => {
            const value = selected[index] || '';
            const options = available.filter(number => number === value || !selected.includes(number));
            select.replaceChildren(emptyOption.cloneNode(true), ...options.map(number => new Option(number, number)));
            select.value = value;
        });
        if (addButton) {
            addButton.hidden = limit === 0;
            addButton.disabled = selectedRows().length >= limit || selected.includes('');
        }
    }

    function addRow() {
        const row = document.createElement('div');
        row.className = 'd-flex gap-2';
        const select = firstSelect.cloneNode(false);
        select.removeAttribute('id');
        select.setAttribute('aria-label', picker.dataset.label);
        const remove = document.createElement('button');
        remove.type = 'button';
        remove.className = 'btn btn-outline-secondary flex-shrink-0';
        remove.textContent = picker.dataset.remove;
        remove.addEventListener('click', () => {
            row.remove();
            updateChoices(selectedRows().map(field => field.value));
            (addButton.disabled ? firstSelect : addButton).focus();
        });
        row.append(select, remove);
        rows.append(row);
        return select;
    }

    function refresh(values, suggestFirst = false) {
        const selectedFloor = floor.selectedOptions[0];
        const floorSlots = Number(selectedFloor.dataset.roomSlots)
            + Number(editing && floor.value === picker.dataset.currentFloor);
        const slots = editing ? Math.min(floorSlots, 1) : Math.min(floorSlots, Number(picker.dataset.hotelSlots));
        available = floor.value && slots > 0 ? (numbersByFloor.get(floor.value) || []) : [];
        limit = available.length ? Math.min(slots, available.length) : 0;

        const recommendation = available.find(number => number !== picker.dataset.currentNumber);
        if (!floor.value) {
            hint.textContent = picker.dataset.chooseFloor;
        } else if (recommendation) {
            hint.textContent = picker.dataset.recommendation.replace('{number}', recommendation);
        } else {
            hint.textContent = available.length ? picker.dataset.keepNumber : picker.dataset.noNumbers;
        }

        const selections = values.slice(0, Math.max(1, limit));
        if (suggestFirst && !editing && !available.includes(selections[0])) {
            selections[0] = available[0] || '';
        }
        selectedRows().slice(Math.max(1, selections.length)).forEach(select => select.parentElement.remove());
        while (selectedRows().length < selections.length) {
            addRow();
        }
        updateChoices(selections);
    }

    floor.addEventListener('change', () => refresh([firstSelect.value], true));
    rows.addEventListener('change', () => updateChoices(selectedRows().map(select => select.value)));
    if (addButton) {
        addButton.addEventListener('click', () => {
            const selected = selectedRows().map(select => select.value);
            const next = available.find(number => !selected.includes(number));
            if (!next || selected.length >= limit) {
                return;
            }
            const field = addRow();
            updateChoices([...selected, next]);
            field.focus();
        });
    }

    const submitted = picker.dataset.submittedNumbers.trim();
    refresh(submitted ? submitted.split(' ') : [firstSelect.value], !submitted);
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
