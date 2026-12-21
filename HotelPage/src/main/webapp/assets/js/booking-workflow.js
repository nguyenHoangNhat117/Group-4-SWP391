(() => {
    'use strict';
    if (!window.fetch || !window.DOMParser || window.bookingWorkflow) return;
    window.bookingWorkflow = true;
    let busy = false;
    const actions = new Set(['check_in', 'stay-extension-confirm', 'stay-extension-edit', 'return_rooms', 'check_out', 'complete', 'clean']);
    const scripts = new Set(['booking-tabs','offline-counter','guest-limits','equipment-workflow','room-supplies',
        'extension-calendar','guest-receipt','late-checkout','room-returns','room-departures','booking-detail','booking-payment-feedback']);
    const assetBase = new URL('.', document.currentScript.src);
    const restore = form => {
        delete form.dataset.submitting;
        form.removeAttribute('aria-busy');
        if (form.isConnected) form.querySelectorAll('button[type="submit"]').forEach(b => b.disabled = false);
    };
    function feedback(main, text, verify) {
        const notice = document.createElement('div');
        notice.className = 'alert alert-info';
        notice.setAttribute('role', 'status');
        notice.textContent = text;
        if (verify) {
            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'btn btn-outline-secondary';
            button.textContent = 'Kiểm tra kết quả';
            button.onclick = () => location.reload();
            notice.append(' ', button);
        }
        main.prepend(notice);
        return notice;
    }
    async function render(parsed, destination) {
        const incoming = parsed.querySelector('main');
        if (!incoming?.querySelector('#booking-folio, .oc-form, #room-returns')) return false;
        const sources = [...parsed.querySelectorAll('script[src]')].map(s => s.getAttribute('src'));
        for (const link of parsed.querySelectorAll('link[rel="stylesheet"][href]')) {
            const url = new URL(link.getAttribute('href'), destination);
            if (url.origin !== location.origin || !url.pathname.includes('/assets/css/')) continue;
            if ([...document.querySelectorAll('link[rel="stylesheet"]')].some(old => old.href === url.href)) continue;
            const added = document.createElement('link');
            added.rel = 'stylesheet'; added.href = url.href; document.head.append(added);
        }
        // Embedded JSP scripts are reinitialized explicitly through the registry.
        incoming.querySelectorAll('script').forEach(node => node.remove());
        document.querySelector('main').replaceWith(document.importNode(incoming, true));
        document.title = parsed.title;
        document.body.className = parsed.body.className;
        history.replaceState({}, '', destination);
        const needed = new Set();
        for (const source of sources) {
            const url = new URL(source, destination);
            const name = url.pathname.split('/').pop().replace(/\.js$/, '');
            if (url.origin === location.origin && scripts.has(name)) needed.add(name);
        }
        // Include modules inside the main element before its script tags were removed.
        document.dispatchEvent(new Event('booking-content-updated'));
        for (const name of Object.keys(window.bookingViews || {})) {
            window.bookingViews[name](); needed.delete(name);
        }
        for (const name of needed) {
            await new Promise((resolve, reject) => {
                const script = document.createElement('script');
                const version = name === 'offline-counter' ? 'static-qr-2' : name === 'booking-tabs' ? 'continuous-1' : 'workflow-1';
                script.src = new URL(name + '.js?v=' + version, assetBase).href;
                script.onload = resolve; script.onerror = reject;
                document.body.append(script);
            });
        }
        return true;
    }
    document.addEventListener('submit', async event => {
        const form = event.target;
        const action = event.submitter?.name === 'action' ? event.submitter.value : form.elements.action?.value;
        if (event.defaultPrevented || !actions.has(action) || form.method.toLowerCase() !== 'post' ||
            !form.closest('main, dialog')) return;
        const endpoint = new URL(form.getAttribute('action'), location.href);
        if (endpoint.origin !== location.origin) return;
        event.preventDefault();
        if (busy) return;
        const data = new URLSearchParams(new FormData(form));
        if (event.submitter?.name) data.set(event.submitter.name, event.submitter.value);
        busy = true;
        const main = document.querySelector('main');
        main.inert = true;
        const notice = feedback(main, 'Đang xử lý…', false);
        const controller = new AbortController();
        const timer = setTimeout(() => controller.abort(), 30000);
        try {
            const response = await fetch(endpoint, {method:'POST',body:data,signal:controller.signal,cache:'no-store'});
            const destination = new URL(response.url);
            if (!response.ok || destination.origin !== location.origin) throw new Error();
            const parsed = new DOMParser().parseFromString(await response.text(), 'text/html');
            // Fetch strips the fragment of a redirect. Keep room-return feedback in its own tab.
            if (action === 'return_rooms' && parsed.querySelector('#booking-folio')) {
                destination.hash = parsed.querySelector('#room-returns') ? 'room-returns' : 'folio-departure';
            }
            if (parsed.body.classList.contains('guest-preview')) {
                // The preview transaction has not committed. Keep its one-time signature.
                const dialog = document.createElement('dialog');
                dialog.className = 'guest-preview';
                dialog.append(document.importNode(parsed.querySelector('main'), true));
                dialog.querySelectorAll('script').forEach(node => node.remove());
                dialog.querySelector('a').onclick = e => {e.preventDefault();dialog.close();};
                dialog.addEventListener('close', () => {dialog.remove();restore(form);});
                document.body.append(dialog); main.inert = false; notice.remove(); dialog.showModal();
            } else {
                if (!await render(parsed, destination)) throw new Error();
                document.querySelectorAll('dialog.guest-preview').forEach(d => d.remove());
            }
        } catch {
            const visibleMain = document.querySelector('main') || main;
            notice.remove();
            const verify = feedback(visibleMain, 'Chưa xác minh được kết quả. Kiểm tra lại trước khi thực hiện thêm thao tác. Không tự gửi lại yêu cầu.', true);
            const dialog = document.querySelector('dialog[open]');
            if (dialog) dialog.prepend(verify);
            main.inert = false;
            form.inert = true;
            verify.scrollIntoView({block:'nearest'});
        } finally {
            clearTimeout(timer);
            main.inert = false;
            busy = false;
        }
    });
})();
