(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    'use strict';
    const root = document.getElementById('booking-folio');
    if (!root) return;
    const nav = root.querySelector('.folio-tabs');
    const workspace = root.querySelector('.booking-counter-workspace');
    const buttons = Array.from(nav.querySelectorAll('button[data-view]'));
    const find = selector => Array.from(root.querySelectorAll(selector));

    // Chỉ phân nhóm các khối đã được JSP cho phép hiển thị.
    const groups = {
        overview: 'details.booking-cancellation',
        guests: '#online-arrivals',
        extension: '#stay-extension, #late-checkout',
        payment: 'section#booking-actions, section.booking-cancellation',
        departure: '#equipment-inspection, #room-returns, .booking-checkout, .departure-workspace, div#booking-actions'
    };
    for (const [view, selector] of Object.entries(groups)) {
        find(selector).forEach(node => { node.dataset.pane = view; });
    }
    let panes = find('[data-pane]');
    const has = view => panes.some(node => node.dataset.pane === view);
    buttons.forEach(button => { button.hidden = !has(button.dataset.view); });
    // Simple booking views read as one page; retain tabs for the active stay workflow.
    const continuous = buttons.filter(button => !button.hidden)
        .every(button => ['overview', 'payment'].includes(button.dataset.view));

    const totals = root.querySelector('#booking-actions .booking-counter-totals');
    if (totals) root.querySelector('#folio-totals').append(totals);
    // Thông báo từ quầy có thể thuộc thao tác khách đến hoặc bàn giao.
    const notices = root.querySelector('#folio-notices');
    find('#booking-actions > .alert, #booking-actions > .card-body > .alert')
        .forEach(alert => notices.append(alert));
    find('[data-auto-dismiss="2000"]').forEach(notice => {
        const timer = window.setTimeout(() => notice.remove(), 2000);
        lifetime.signal.addEventListener('abort', () => window.clearTimeout(timer), {once: true});
    });

    const extension = nav.querySelector('[data-view="extension"]');
    if (!root.querySelector('#late-checkout')) extension.textContent = 'Gia hạn';
    else if (!root.querySelector('#stay-extension')) extension.textContent = 'Trả muộn';
    const pending = find('#equipment-inspection summary .eq-pill--attention').length;
    if (pending) {
        const badge = document.createElement('span');
        badge.textContent = pending;
        badge.setAttribute('aria-label', pending + ' phòng chờ kiểm tra');
        nav.querySelector('[data-view="departure"]').append(badge);
    }

    function select(view) {
        if (!has(view)) view = 'overview';
        panes.forEach(node => { node.hidden = !continuous && node.dataset.pane !== view; });
        buttons.forEach(button => button.setAttribute('aria-pressed', String(button.dataset.view === view)));
        if (workspace) workspace.hidden = !panes.some(node => workspace.contains(node) && !node.hidden);
    }

    function followLocation() {
        const id = location.hash.slice(1);
        const target = document.getElementById(id);
        const pane = target && root.contains(target) && target.closest('[data-pane]');
        // Khi lưu khách bằng popup, máy chủ trả về đường dẫn chung của quầy.
        if (id === 'booking-actions' && root.querySelector('#room-returns .eq-notice')) {
            select('departure');
            root.querySelector('#room-returns').scrollIntoView({block: 'start', behavior: 'instant'});
            return;
        }
        if (id === 'booking-actions' && pane) {
            select(history.state?.bookingView === 'guests' && has('guests') ? 'guests' : pane.dataset.pane);
            (continuous ? pane : nav).scrollIntoView({block: 'start', behavior: 'instant'});
            return;
        }
        if (pane) {
            select(pane.dataset.pane);
            target.scrollIntoView({block: 'start', behavior: 'instant'});
        } else if (id.startsWith('folio-')) {
            select(id.slice(6));
        } else if (root.querySelector('.booking-counter-qr')) {
            select('payment');
        } else {
            select('overview');
        }
    }
    buttons.forEach(button => button.addEventListener('click', () => {
        const view = button.dataset.view;
        select(view);
        history.replaceState({...history.state, bookingView: view}, '', '#folio-' + view);
    }));
    nav.hidden = continuous || buttons.filter(button => !button.hidden).length < 2;
    followLocation();
    listen(window, 'hashchange', followLocation);
    listen(window, 'booking-payment-updated', () => {
        panes = find('[data-pane]');
        select(nav.querySelector('[aria-pressed="true"]')?.dataset.view || 'payment');
    });
})();

    };
    (window.bookingViews ||= {})['booking-tabs'] = initialize;
    initialize();
})();
