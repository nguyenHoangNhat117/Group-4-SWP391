const form = document.getElementById('create-rooms-form');
const saveButton = document.getElementById('create-rooms-submit');

if (form && !saveButton.disabled) {
    const floors = [...form.querySelectorAll('[data-room-floor]')].map(row => ({
        number: row.dataset.roomFloor,
        numbers: JSON.parse(row.dataset.availableNumbers),
        quantity: row.querySelector('[data-floor-quantity]'),
        preview: row.querySelector('[data-floor-preview]')
    }));
    const floorSelection = form.querySelector('[data-floor-selection]');
    const selection = form.querySelector('#room-create-selection');
    const validation = form.querySelector('#room-create-validation');
    const overrides = form.querySelector('#room-create-overrides');
    const list = form.querySelector('#room-create-override-list');
    const template = form.querySelector('#room-create-override-template');
    const previous = new Map([...form.querySelectorAll('[data-key]')].map(el => [el.dataset.key, el.dataset.roomType]));
    const rows = new Map();
    let selectedCount = 0;

    function assignment(floor, number, index) {
        const key = floor.number + '-' + index;
        if (!rows.has(key)) {
            const row = template.content.firstElementChild.cloneNode(true);
            const select = row.querySelector('select');
            const label = row.querySelector('label');
            select.name = 'type-' + key;
            select.id = 'room-type-' + key;
            select.value = previous.get(key) || '';
            if (select.selectedIndex < 0) select.selectedIndex = 0;
            label.htmlFor = select.id;
            label.textContent = 'Phòng ' + number;
            rows.set(key, row);
        }
        return rows.get(key);
    }

    function refresh() {
        const summaries = [];
        const selectedRows = floors.flatMap(floor => {
            if (!floor.quantity) return [];
            const numbers = floor.numbers.slice(0, Number(floor.quantity.value));
            floor.preview.closest('[data-room-floor]').classList.toggle('is-selected', numbers.length > 0);
            if (numbers.length) {
                const line = document.createElement('p');
                const label = document.createElement('strong');
                label.textContent = 'Tầng ' + floor.number;
                line.append(label, numbers.map(number => '#' + number).join(', '));
                summaries.push(line);
            }
            floor.preview.textContent = numbers.length ? numbers.join(', ') : 'Chưa chọn';
            return numbers.map((number, index) => assignment(floor, number, index));
        });
        floorSelection.replaceChildren(...summaries);
        floorSelection.hidden = !summaries.length;
        list.replaceChildren(...selectedRows);
        selectedCount = selectedRows.length;
        overrides.hidden = selectedCount === 0;
        selection.textContent = selectedCount ? 'Sẽ thêm ' + selectedCount + ' phòng' : 'Chưa chọn số lượng phòng';
        if (selectedCount) validation.hidden = true;
    }

    form.addEventListener('change', event => {
        if (event.target.matches('[data-floor-quantity]')) refresh();
    });
    form.addEventListener('submit', event => {
        if (saveButton.disabled || !selectedCount) {
            event.preventDefault();
            if (!selectedCount) {
                validation.hidden = false;
                floors.find(floor => floor.quantity && !floor.quantity.disabled)?.quantity.focus();
            }
            return;
        }
        saveButton.disabled = true;
        form.querySelector('#create-rooms-submit-label').hidden = true;
        form.querySelector('#create-rooms-pending-label').hidden = false;
    });
    window.addEventListener('pageshow', () => {
        saveButton.disabled = false;
        form.querySelector('#create-rooms-submit-label').hidden = false;
        form.querySelector('#create-rooms-pending-label').hidden = true;
        refresh();
    });
    refresh();
}
