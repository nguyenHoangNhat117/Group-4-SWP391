(() => {
    'use strict';
    // Lịch nâng cao tải độc lập. Khi mất mạng, input date vẫn dùng được.
    const script = document.currentScript;
    if (!script) return;
    const base = new URL('.', script.src);
    const enhance = () => {
        const initializer = document.createElement('script');
        initializer.src = new URL('booking-management-calendar.js?v=shared-calendar-4', base).href;
        initializer.async = true;
        document.head.append(initializer);
    };
    if (typeof window.Litepicker !== 'undefined') {
        enhance();
        return;
    }
    const style = document.createElement('link');
    style.rel = 'stylesheet';
    style.href = 'https://cdn.jsdelivr.net/npm/litepicker/dist/css/litepicker.css';
    document.head.append(style);
    const library = document.createElement('script');
    library.src = 'https://cdn.jsdelivr.net/npm/litepicker/dist/bundle.js';
    library.async = true;
    library.addEventListener('load', enhance, {once: true});
    document.head.append(library);
})();
