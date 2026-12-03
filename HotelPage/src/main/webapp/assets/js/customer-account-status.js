const statusForm = document.getElementById('status-form');
if (statusForm) {
    const selection = document.getElementById('status-selection');
    const save = document.getElementById('status-save');
    const dialog = document.getElementById('status-confirm');
    const apply = document.getElementById('status-apply');

    function updateSaveButton() {
        save.disabled = selection.value === statusForm.dataset.current;
    }

    selection.addEventListener('change', updateSaveButton);
    window.addEventListener('pageshow', updateSaveButton);
    updateSaveButton();

    statusForm.addEventListener('submit', event => {
        if (save.disabled) {
            event.preventDefault();
            return;
        }
        if (event.submitter === apply && dialog.open) {
            dialog.close();
            return;
        }
        event.preventDefault();
        const option = selection.selectedOptions[0];
        document.getElementById('status-target').textContent = option.textContent.trim();
        document.getElementById('status-effect').textContent = option.dataset.hint;
        apply.textContent = option.dataset.action;
        apply.classList.toggle('btn-danger', selection.value !== 'active');
        apply.classList.toggle('btn-primary', selection.value === 'active');
        dialog.showModal();
    });
    document.getElementById('status-cancel').addEventListener('click', () => dialog.close());
}
