document.querySelectorAll('[data-guest-picker]').forEach(picker => {
    const trigger = picker.querySelector('summary');
    const summary = picker.querySelector('[data-guest-summary]');
    const inputs = [...picker.querySelectorAll('[data-guest-unit]')];

    function refreshSummary() {
        const guests = inputs
            .filter(input => input.validity.valid && input.valueAsNumber > 0)
            .map(input => `${input.valueAsNumber} ${input.dataset.guestUnit}`);
        summary.textContent = guests.length ? guests.join(', ') : '0';
    }

    picker.addEventListener('input', refreshSummary);
    picker.addEventListener('invalid', () => { picker.open = true; }, true);
    picker.addEventListener('keydown', event => {
        if (event.key !== 'Escape' || !picker.open) return;
        event.preventDefault();
        picker.open = false;
        trigger.focus();
    });
    document.addEventListener('click', event => {
        if (picker.open && !picker.contains(event.target)) picker.open = false;
    });
    window.addEventListener('pageshow', refreshSummary);
    refreshSummary();
});
