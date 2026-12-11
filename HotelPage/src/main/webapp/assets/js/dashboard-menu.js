(() => {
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
