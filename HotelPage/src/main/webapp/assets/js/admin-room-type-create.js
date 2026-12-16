(() => {
    const capacity = document.getElementById("capacity");
    const children = document.getElementById("maxChildren");
    const infants = document.getElementById("maxInfants");
    const price = document.getElementById("pricePerNight");
    const formatVnd = new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND" });
    const minPrice = Number(price.min);
    const maxPrice = Number(price.max);
    const priceFormat = new Intl.NumberFormat("vi-VN");

    // Keep the native number field as a fallback when JavaScript is unavailable.
    price.type = "text";
    price.form.addEventListener("formdata", event => {
        event.formData.set(price.name, price.value.replaceAll(".", ""));
    });

    function formatPrice() {
        const value = price.value;
        const digits = value.replaceAll(".", "");
        const amount = Number(digits);
        const numeric = /^\d{1,9}$/.test(digits);
        const valid = numeric && amount >= minPrice && amount <= maxPrice;
        price.setCustomValidity(value && !valid ? document.getElementById("room-type-price-help").textContent : "");
        if (numeric) {
            const right = value.slice(price.selectionStart).replaceAll(".", "").length;
            price.value = priceFormat.format(amount);
            let caret = price.value.length;
            for (let remaining = right; remaining > 0 && caret > 0;) {
                if (price.value[--caret] !== ".") remaining--;
            }
            price.setSelectionRange(caret, caret);
        }
        return valid ? amount : null;
    }

    // Delete the adjacent digit along with a separator so the caret never gets stuck.
    price.addEventListener("beforeinput", event => {
        const pos = price.selectionStart;
        if (pos !== price.selectionEnd) return;
        if (event.inputType === "deleteContentBackward" && price.value[pos - 1] === ".") {
            price.setSelectionRange(pos - 2, pos);
        } else if (event.inputType === "deleteContentForward" && price.value[pos] === ".") {
            price.setSelectionRange(pos, pos + 2);
        }
    });

    const form = price.form;
    const byId = id => document.getElementById(id);
    const conflicts = byId("rt-conflicts");
    const save = form.querySelector('[type="submit"]');
    const original = new Map(Array.from(form.querySelectorAll("[data-original]"),
        el => [el.dataset.original, el.textContent]));
    const limits = [capacity, children, infants];
    const steps = form.querySelectorAll("[data-step]");
    let dirty = false;
    let blocked = false;
    let lastLimits;
    let timer;

    function updateSave() {
        save.disabled = blocked || (conflicts && !dirty);
    }

    function checkLimits() {
        const key = limits.map(field => field.value).join("/");
        if (!conflicts || key === lastLimits) return;
        lastLimits = key;
        clearTimeout(timer);
        conflicts.replaceChildren();
        blocked = false;
        if (!limits.every(field => field.validity.valid) ||
            !limits.some(field => Number(field.value) < Number(original.get(field.name)))) return;
        const query = new URLSearchParams({view: "capacity", id: form.elements.namedItem("id").value});
        for (const field of limits) query.set(field.name, field.value);
        conflicts.textContent = "Đang kiểm tra các đơn còn hiệu lực…";
        timer = setTimeout(async () => {
            try {
                const response = await fetch(form.action.split("?")[0] + "?" + query, {signal: AbortSignal.timeout(6000)});
                if (!response.ok) throw new Error();
                const ids = await response.json();
                if (key !== lastLimits) return;
                blocked = ids.length > 0;
                conflicts.textContent = blocked ? "Vượt sức chứa mới. Vui lòng kiểm tra các đơn sau " : "Không có đơn vượt sức chứa mới.";
                for (const id of ids) {
                    const link = document.createElement("a");
                    link.href = conflicts.dataset.link + "?view=detail&id=" + id;
                    link.textContent = "#" + id;
                    conflicts.append(link, " ");
                }
                updateSave();
            } catch {
                if (key === lastLimits) conflicts.textContent = "Hệ thống sẽ kiểm tra sức chứa khi lưu.";
            }
        }, 300);
    }

    function render() {
        const nightly = formatPrice();
        const money = amount => formatVnd.format(amount);
        const total = limits.every(field => field.validity.valid)
            ? limits.reduce((sum, field) => sum + Number(field.value), 0) : null;
        for (const button of steps) {
            const field = button.parentElement.querySelector("input");
            button.disabled = field.value !== "" && Number(field.value) === Number(button.dataset.step === "1" ? field.max : field.min);
        }
        byId("description-length").textContent = byId("description").value.length + "/250";
        byId("rt-total").textContent = total ? total + " người" : "—";
        const childFee = Math.round(nightly / 10);
        for (const rate of form.querySelectorAll("[data-rate]")) {
            rate.textContent = nightly ? money(rate.dataset.rate === "adult" ? Math.round(nightly / 5) : childFee) : "—";
        }

        dirty = byId("picture").files.length > 0;
        for (const field of form.querySelectorAll(".rt-sections [name]:not([type=file])")) {
            const before = original.get(field.name) ?? field.defaultValue;
            const after = field === price ? field.value.replaceAll(".", "") : field.value;
            if (before === after) continue;
            dirty = true;
            break;
        }
        checkLimits();
        updateSave();
    }

    for (const button of steps) {
        button.hidden = false;
        button.addEventListener("click", () => {
            const field = button.parentElement.querySelector("input");
            field.stepUp(Number(button.dataset.step));
            render();
        });
    }
    form.addEventListener("input", render);
    byId("picture").addEventListener("change", render);
    form.addEventListener("submit", event => {
        if (blocked) event.preventDefault();
        else dirty = false;
    });
    window.addEventListener("beforeunload", event => {
        if (dirty) {
            event.preventDefault();
            event.returnValue = true;
        }
    });
    window.addEventListener("pageshow", render);
    render();
})();
