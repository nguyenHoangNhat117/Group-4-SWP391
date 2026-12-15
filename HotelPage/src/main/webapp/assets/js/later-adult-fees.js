(() => {
    const money = new Intl.NumberFormat("vi-VN", {style: "currency", currency: "VND"});
    for (const box of document.querySelectorAll("[data-later-adults]")) {
        const form = box.closest("form");
        const adults = form.elements.namedItem("party-" + box.dataset.room + "-adults");
        const nights = box.querySelector("input");
        const output = box.querySelector("output");
        function refresh() {
            const count = adults.valueAsNumber - Number(box.dataset.laterAdults);
            const correcting = form.elements.correctionReason.value.trim() !== "";
            box.hidden = !(count > 0) || correcting;
            nights.disabled = box.hidden;
            nights.required = !box.hidden;
            output.textContent = !box.hidden && nights.validity.valid
                ? count + " người × " + nights.value + " đêm = " + money.format(count * nights.valueAsNumber * Number(box.dataset.rate))
                : "";
        }
        form.addEventListener("input", refresh);
        window.addEventListener("pageshow", refresh);
        refresh();
    }
})();
