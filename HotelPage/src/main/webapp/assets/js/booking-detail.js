(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    "use strict";

    const form = document.getElementById("booking-status-form");
    const dialog = document.getElementById("booking-status-dialog");
    const status = document.getElementById("status");
    const current = document.getElementById("current-booking-status");
    const currentPreview = document.getElementById("booking-dialog-current");
    const nextPreview = document.getElementById("booking-dialog-next");
    if (!form || !dialog) return;
    const transition = dialog.querySelector(".booking-dialog-transition");
    const submit = document.getElementById("booking-dialog-submit");
    let confirmed = false;

    form.addEventListener("submit", (event) => {
        if (confirmed) {
            return;
        }

        event.preventDefault();
        currentPreview.textContent = current.textContent.trim();
        nextPreview.textContent = status.selectedOptions[0].textContent.trim();
        transition.classList.toggle("is-cancellation", status.value === "cancelled");
        if (typeof dialog.showModal === "function") {
            dialog.showModal();
        } else {
            dialog.setAttribute("open", "");
            Object.assign(dialog.style, {position: "fixed", inset: "0", zIndex: "1060", display: "block"});
            document.getElementById("booking-dialog-back").focus();
        }
    });

    function closeDialog() {
        if (typeof dialog.close === "function") dialog.close();
        else {
            dialog.removeAttribute("open");
            dialog.style.display = "none";
        }
    }
    document.getElementById("booking-dialog-back").addEventListener("click", closeDialog);
    submit.addEventListener("click", () => {
        confirmed = true;
        form.requestSubmit();
        confirmed = false;
        closeDialog();
    });
})();

    };
    (window.bookingViews ||= {})['booking-detail'] = initialize;
    initialize();
})();
