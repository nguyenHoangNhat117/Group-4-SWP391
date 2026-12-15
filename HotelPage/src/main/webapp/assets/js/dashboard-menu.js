(() => {
    if (window.bootstrap?.Tooltip) {
        document.querySelectorAll('.row-action, [data-bs-toggle="tooltip"]').forEach(action => {
            // Bootstrap keeps one component per element. Give dropdown hints their own anchor.
            const dropdown = action.matches('[data-bs-toggle="dropdown"]');
            const anchor = dropdown ? action.closest('.dropdown') : action;
            const title = action.getAttribute('title');
            if (dropdown) action.removeAttribute('title');
            const tooltip = bootstrap.Tooltip.getOrCreateInstance(anchor, {
                title,
                container: document.body,
                customClass: 'action-tooltip',
                delay: {show: 140, hide: 70}
            });
            action.addEventListener('click', () => tooltip.hide());
            action.addEventListener('keydown', event => {
                if (event.key === 'Escape') tooltip.hide();
            });
        });
    }

    const toggle = document.querySelector(".dashboard-menu-toggle");
    if (!toggle) return;

    const sidebar = toggle.closest(".dashboard-sidebar");
    toggle.hidden = false;
    function setOpen(open) {
        toggle.setAttribute("aria-expanded", String(open));
        sidebar.classList.toggle("menu-open", open);
    }

    toggle.addEventListener("click", () => setOpen(toggle.getAttribute("aria-expanded") !== "true"));
    document.addEventListener("keydown", event => {
        if (event.key === "Escape" && sidebar.classList.contains("menu-open")) {
            setOpen(false);
            toggle.focus();
        }
    });
})();
