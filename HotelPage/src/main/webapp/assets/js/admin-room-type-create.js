(() => {
    const capacity = document.getElementById("capacity");
    const children = document.getElementById("maxChildren");
    const infants = document.getElementById("maxInfants");
    const price = document.getElementById("pricePerNight");
    const adultSurcharge = document.getElementById("adultSurchargePerNight");
    const childSurcharge = document.getElementById("childSurchargePerNight");
    const total = document.getElementById("maxTotalGuests");
    const summary = document.getElementById("room-type-rule-summary");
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

    function readNumber(input) {
        return input.validity.valid && Number.isInteger(input.valueAsNumber) ? input.valueAsNumber : null;
    }

    function updateRules() {
        const standard = readNumber(capacity);
        const additional = readNumber(children);
        const babies = readNumber(infants);
        const nightly = formatPrice();
        adultSurcharge.value = nightly === null ? "" : formatVnd.format(Math.round(nightly / 5));
        childSurcharge.value = nightly === null ? "" : formatVnd.format(Math.round(nightly / 10));
        const maxGuests = standard === null || additional === null || babies === null
            ? null : standard + additional + babies;
        total.value = maxGuests ?? "";
        if (!summary) return;

        if (standard === null && !capacity.validity.badInput && capacity.value === "") {
            summary.textContent = "Nhập số khách tiêu chuẩn để xem quy tắc sức chứa và phụ thu.";
            return;
        }
        if (maxGuests === null || nightly === null) {
            summary.textContent = "Kiểm tra số khách và giá phòng để xem quy tắc.";
            return;
        }
        const extra = additional === 0
            ? "Không nhận thêm khách từ 2 tuổi."
            : `Nhận thêm tối đa ${additional} trẻ em (2–11 tuổi) với phụ thu ${childSurcharge.value}/trẻ/đêm.`;
        const infantRule = babies ? `, gồm tối đa ${babies} bé dưới 2 tuổi miễn phí` : "";
        summary.textContent = `Giá gốc gồm ${standard} khách (từ 2 tuổi). ${extra} Tổng tối đa ${maxGuests} khách${infantRule}. Người lớn đến sau ngày nhận phòng: ${adultSurcharge.value}/người/đêm thực ở.`;
    }

    for (const input of [capacity, children, infants, price]) {
        input.addEventListener("input", updateRules);
    }
    window.addEventListener("pageshow", updateRules);
    updateRules();
})();
