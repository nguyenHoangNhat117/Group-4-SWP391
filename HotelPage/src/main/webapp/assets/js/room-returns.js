(() => {
    const toggle = document.querySelector('#room-returns [data-manual-handover]');
    const fields = document.getElementById('handover-fields');
    if (!toggle || !fields) return;

    function syncHandover() {
        fields.hidden = !toggle.checked;
        fields.disabled = !toggle.checked;
        if (!toggle.checked) {
            for (const input of fields.querySelectorAll('input')) input.value = '';
        }
    }

    toggle.addEventListener('change', syncHandover);
    window.addEventListener('pageshow', syncHandover);
    syncHandover();
})();
