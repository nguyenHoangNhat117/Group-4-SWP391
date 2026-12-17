(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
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
    listen(window, 'pageshow', syncHandover);
    syncHandover();
})();

    };
    (window.bookingViews ||= {})['room-returns'] = initialize;
    initialize();
})();
