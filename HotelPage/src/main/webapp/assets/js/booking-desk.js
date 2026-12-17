(() => {
    'use strict';
    const desk = document.getElementById('booking-desk');
    if (!desk) return;
    const form = desk.querySelector('#bd-filter');
    const more = desk.querySelector('#bd-more');
    const extra = desk.querySelector('#bd-extra');
    const live = document.createElement('p');
    live.className = 'alert alert-info';
    live.setAttribute('role', 'status');
    live.hidden = true;
    desk.prepend(live);
    let currentUrl = new URL(location.href);
    let controller, revision = 0;
    const supported = () => window.fetch && window.DOMParser;

    function expand(open) {
        extra.hidden = !open;
        more.setAttribute('aria-expanded', String(open));
    }
    expand(more.getAttribute('aria-expanded') === 'true');
    more.addEventListener('click', () => expand(extra.hidden));
    extra.addEventListener('invalid', () => expand(true), true);

    function sortLabels(url) {
        desk.querySelectorAll('[data-sort]').forEach(button => {
            const direction = url.searchParams.get('sort');
            button.closest('th')?.setAttribute('aria-sort',
                direction === 'asc' ? 'ascending' : direction === 'desc' ? 'descending' : 'none');
            const arrow = document.createElement('span');
            arrow.setAttribute('aria-hidden', 'true');
            arrow.textContent = direction === 'asc' ? '↑' : direction === 'desc' ? '↓' : '↕';
            button.append(arrow);
        });
    }
    sortLabels(currentUrl);
    history.replaceState({...history.state, bookingList: true}, '', currentUrl);

    async function update(url, fromHistory = false) {
        const version = ++revision;
        controller?.abort();
        const request = controller = new AbortController();
        const timeout = setTimeout(() => request.abort(), 15000);
        const submitted = new Map(Array.from(form.elements).map(field => [field, field.value]));
        desk.setAttribute('aria-busy', 'true');
        live.textContent = 'Đang tải danh sách…';
        live.hidden = false;
        try {
            const response = await fetch(url, {signal: request.signal, cache: 'no-store'});
            const destination = new URL(response.url);
            if (!response.ok || destination.origin !== location.origin ||
                destination.pathname !== url.pathname) throw new Error();
            const html = await response.text();
            if (version !== revision) return;
            const parsed = new DOMParser().parseFromString(html, 'text/html');
            const next = parsed.getElementById('booking-desk');
            const selectors = ['.bd-cards', '#bd-feedback', '#bd-results'];
            if (!next?.querySelector('#bd-filter') ||
                selectors.some(selector => !next.querySelector(selector))) throw new Error();
            // Giữ form và lịch, đồng bộ giá trị từ kết quả máy chủ.
            for (const field of next.querySelector('#bd-filter').elements) {
                const existing = field.name && form.elements.namedItem(field.name);
                if (existing && ['INPUT', 'SELECT'].includes(existing.tagName)) {
                    if (!fromHistory && existing.value !== submitted.get(existing)) continue;
                    existing.value = field.value;
                    existing.classList.toggle('is-invalid', field.classList.contains('is-invalid'));
                    existing.dispatchEvent(new Event('change'));
                }
            }
            selectors.forEach(selector => desk.querySelector(selector).replaceWith(
                document.importNode(next.querySelector(selector), true)));
            const task = next.querySelector('.bd-submit')?.value || '';
            desk.querySelectorAll('button[name="task"][form="bd-filter"], .bd-submit')
                .forEach(button => { if (!button.closest('.bd-cards')) button.value = task; });
            currentUrl = new URL(url);
            sortLabels(currentUrl);
            if (!fromHistory) history.pushState({...history.state, bookingList: true}, '', currentUrl);
            if (next.querySelector('#bd-more')?.getAttribute('aria-expanded') === 'true') expand(true);
            live.textContent = 'Đã cập nhật danh sách.';
        } catch {
            if (version !== revision) return;
            if (fromHistory) history.replaceState({...history.state, bookingList: true}, '', currentUrl);
            live.textContent = 'Chưa cập nhật được danh sách. Dữ liệu cũ vẫn được giữ. Hãy thử lại hoặc kiểm tra phiên đăng nhập.';
        } finally {
            clearTimeout(timeout);
            if (version === revision) desk.removeAttribute('aria-busy');
        }
    }

    form.addEventListener('submit', event => {
        if (!supported()) return;
        event.preventDefault();
        const url = new URL(form.getAttribute('action'), location.href);
        const data = new FormData(form);
        if (event.submitter?.name) data.append(event.submitter.name, event.submitter.value);
        url.search = new URLSearchParams(data).toString();
        update(url);
    });

    desk.addEventListener('click', event => {
        const button = event.target.closest('.bd-rooms');
        if (button) {
            desk.querySelector('#' + CSS.escape(button.getAttribute('aria-controls')))?.showModal();
            return;
        }
        const dialog = event.target.closest('dialog');
        if (dialog) {
            if (event.target.closest('.bd-modal-title button')) dialog.close();
            else if (event.target === dialog) {
                const rect = dialog.getBoundingClientRect();
                if (event.clientX < rect.left || event.clientX > rect.right ||
                    event.clientY < rect.top || event.clientY > rect.bottom) dialog.close();
            }
            return;
        }
        if (event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey ||
            event.shiftKey || event.altKey || !supported()) return;
        const sort = event.target.closest('[data-sort]');
        if (sort) {
            event.preventDefault();
            const url = new URL(currentUrl);
            url.searchParams.set('sort', url.searchParams.get('sort') === 'asc' ? 'desc' : 'asc');
            url.searchParams.delete('page');
            url.searchParams.delete('page-index');
            update(url);
            return;
        }
        const link = event.target.closest('.booking-pagination a, .bd-buttons a');
        if (!link || link.target || link.hasAttribute('download')) return;
        if (link.closest('.disabled, [aria-disabled="true"]')) { event.preventDefault(); return; }
        const url = new URL(link.href);
        const listPath = new URL(form.getAttribute('action'), location.href).pathname;
        if (url.origin !== location.origin || url.pathname !== listPath ||
            (url.searchParams.get('view') && url.searchParams.get('view') !== 'list')) return;
        event.preventDefault();
        update(url);
    });
    window.addEventListener('popstate', event => {
        if (event.state?.bookingList) update(new URL(location.href), true);
    });
})();
