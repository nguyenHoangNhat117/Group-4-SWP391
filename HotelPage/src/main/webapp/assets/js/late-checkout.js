(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
(() => {
    const panel = document.getElementById("late-checkout");
    if (!panel) return;

    const overdue = panel.querySelector("[data-late-checkout-overdue]");
    const deadline = Number(panel.dataset.deadline);
    if (overdue && Number.isFinite(deadline) && overdue.hidden) {
        const showOverdue = () => { overdue.hidden = false; };
        window.setTimeout(showOverdue, Math.max(0, deadline - Date.now() + 1));
    }

    const time = panel.querySelector("#late-checkout-time");
    const estimate = panel.querySelector("[data-late-checkout-estimate]");
    const approval = panel.querySelector("[data-late-checkout-approval]");
    if (!time || !estimate) return;

    const format = new Intl.NumberFormat("vi-VN", {maximumFractionDigits: 0});
    time.addEventListener("input", () => {
        if (approval) {
            approval.hidden = time.value !== approval.elements.namedItem("late-checkout-time").value;
        }
        if (!time.value || !time.validity.valid) {
            estimate.textContent = "";
            return;
        }
        const amount = Math.ceil(Number(panel.dataset.nightlyTotal) * (time.value <= panel.dataset.freeUntil ? 0 : time.value > "18:00" ? 1 : 0.5));
        estimate.textContent = "Phí ước tính " + format.format(amount) + " VND. Kiểm tra lịch để xác nhận giờ có thể duyệt.";
    });
})();

    };
    (window.bookingViews ||= {})['late-checkout'] = initialize;
    initialize();
})();
