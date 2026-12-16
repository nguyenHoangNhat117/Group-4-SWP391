(() => {
    "use strict";

    const init = () => {
        const component = document.querySelector("[data-notification-bell]");
        if (!component || component.dataset.notificationReady === "true") return;
        component.dataset.notificationReady = "true";

        const trigger = component.querySelector("[data-notification-toggle]");
        const panel = component.querySelector("[data-notification-panel]");
        const badge = component.querySelector("[data-notification-badge]");
        const items = component.querySelector("[data-notification-items]");
        const status = component.querySelector("[data-notification-status]");
        const countLabel = component.querySelector("[data-notification-count]");
        const announcement = component.querySelector("[data-notification-announcement]");
        const context = component.dataset.contextPath || "";
        const endpoint = `${context}/notifications?view=summary`;
        let inFlight = false;
        let refreshPending = false;
        let stream;
        let lastCount = null;
        let lastRendered = "";
        let stopped = false;

        function positionPanel() {
            if (window.matchMedia("(max-width: 600px)").matches) {
                const top = Math.max(12, Math.round(trigger.getBoundingClientRect().bottom + 12));
                panel.style.setProperty("--notification-panel-top", `${top}px`);
            }
        }

        function closePanel(returnFocus = false) {
            panel.hidden = true;
            trigger.setAttribute("aria-expanded", "false");
            if (returnFocus) trigger.focus();
        }

        function showUnavailable() {
            if (lastRendered) return; // Keep already-fetched items during a temporary outage.
            status.textContent = "Chưa thể tải thông báo. Vui lòng thử lại sau.";
            status.hidden = false;
            countLabel.textContent = "Gần đây";
        }

        function render(data) {
            if (!data || data.available !== true || !Array.isArray(data.items)) {
                showUnavailable();
                return;
            }
            const rawCount = Number(data.unreadCount);
            const unreadCount = Number.isSafeInteger(rawCount) && rawCount >= 0 ? rawCount : 0;
            badge.hidden = unreadCount === 0;
            badge.textContent = unreadCount > 99 ? "99+" : String(unreadCount);
            trigger.setAttribute("aria-label", unreadCount ? `Thông báo, ${unreadCount} chưa đọc` : "Thông báo");
            countLabel.textContent = unreadCount ? `${unreadCount} chưa đọc` : "Đã đọc hết";
            if (lastCount !== null && unreadCount > lastCount) {
                announcement.textContent = `Bạn có ${unreadCount} thông báo chưa đọc.`;
            }
            lastCount = unreadCount;
            const rows = data.items.slice(0, 5).filter(item => /^\d+$/.test(String(item.id)) && String(item.id) !== "0");
            const signature = JSON.stringify(rows);
            if (signature !== lastRendered) {
                const fragment = document.createDocumentFragment();
                rows.forEach(item => {
                    const row = document.createElement("li");
                    const link = document.createElement("a");
                    link.className = "luxe-notification-item-link";
                    link.href = `${context}/notifications?id=${encodeURIComponent(String(item.id))}`;
                    link.dataset.unread = String(item.read !== true);
                    const title = document.createElement("strong");
                    title.textContent = String(item.title || "Thông báo");
                    const preview = document.createElement("p");
                    preview.textContent = String(item.body || "");
                    const time = document.createElement("time");
                    time.textContent = String(item.timeLabel || "");
                    link.append(title, preview, time);
                    row.appendChild(link);
                    fragment.appendChild(row);
                });
                items.replaceChildren(fragment);
                lastRendered = signature;
            }
            status.textContent = "Bạn chưa có thông báo nào.";
            status.hidden = rows.length > 0;
        }

        async function refresh() {
            if (stopped || document.hidden) return;
            if (inFlight) {
                refreshPending = true;
                return;
            }
            inFlight = true;
            const controller = new AbortController();
            const timeout = window.setTimeout(() => controller.abort(), 12000);
            try {
                const response = await fetch(endpoint, {
                    credentials: "same-origin",
                    cache: "no-store",
                    headers: {"Accept": "application/json"},
                    signal: controller.signal
                });
                if (response.redirected || response.status === 401 || response.status === 403) {
                    stopped = true;
                    disconnect();
                    badge.hidden = true;
                    trigger.setAttribute("aria-label", "Thông báo");
                    items.replaceChildren();
                    lastRendered = "";
                    status.textContent = "Vui lòng đăng nhập lại để xem thông báo.";
                    status.hidden = false;
                    countLabel.textContent = "Phiên đăng nhập đã hết hạn";
                    return;
                }
                if (!response.ok) throw new Error("Notifications unavailable");
                render(await response.json());
            } catch (error) {
                showUnavailable();
            } finally {
                window.clearTimeout(timeout);
                inFlight = false;
                if (refreshPending) {
                    refreshPending = false;
                    refresh();
                }
            }
        }

        function connect() {
            if (stream || stopped || document.hidden || !window.EventSource) return;
            stream = new EventSource(context + "/notifications/stream");
            stream.addEventListener("inbox-changed", refresh);
            stream.addEventListener("error", () => {
                if (stream?.readyState === EventSource.CLOSED) {
                    disconnect();
                    refresh();
                }
            });
        }

        function disconnect() {
            stream?.close();
            stream = null;
        }

        trigger.addEventListener("click", event => {
            if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return;
            event.preventDefault();
            const opening = panel.hidden;
            if (opening) {
                const account = document.querySelector("[data-luxe-account]");
                if (account) account.open = false;
                positionPanel();
                panel.hidden = false;
                trigger.setAttribute("aria-expanded", "true");
                refresh();
            } else {
                closePanel();
            }
        });
        document.addEventListener("click", event => {
            if (!component.contains(event.target)) closePanel();
        });
        document.addEventListener("keydown", event => {
            if (event.key === "Escape" && !panel.hidden) {
                event.preventDefault();
                closePanel(true);
            }
        });
        component.addEventListener("focusout", () => {
            window.setTimeout(() => {
                if (!component.contains(document.activeElement)) closePanel();
            }, 0);
        });
        window.addEventListener("resize", () => { if (!panel.hidden) positionPanel(); });
        window.addEventListener("scroll", () => { if (!panel.hidden) closePanel(); }, {passive: true});
        document.addEventListener("visibilitychange", () => {
            if (document.hidden) disconnect();
            else {
                connect();
                refresh();
            }
        });
        window.addEventListener("pagehide", disconnect);
        window.addEventListener("pageshow", connect);
        connect();
        if (!stream) refresh();
    };

    if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", init);
    else init();
})();
