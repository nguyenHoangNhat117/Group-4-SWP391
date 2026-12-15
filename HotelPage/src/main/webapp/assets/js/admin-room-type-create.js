(() => {
    const capacity = document.getElementById("capacity");
    const children = document.getElementById("maxChildren");
    const infants = document.getElementById("maxInfants");
    const surcharge = document.getElementById("childSurchargePerNight");
    const total = document.getElementById("maxTotalGuests");
    const summary = document.getElementById("room-type-rule-summary");
    const formatVnd = new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND" });

    function readNumber(input) {
        return input.validity.valid && Number.isInteger(input.valueAsNumber) ? input.valueAsNumber : null;
    }

    function updateRules() {
        const standard = readNumber(capacity);
        const additional = readNumber(children);
        const babies = readNumber(infants);
        surcharge.disabled = additional === null || additional === 0;
        if (additional === 0) {
            surcharge.value = "0";
        }
        const charge = surcharge.value === "" && !surcharge.validity.badInput ? 0 : readNumber(surcharge);
        const maxGuests = standard === null || additional === null ? null : standard + additional;
        total.value = maxGuests ?? "";
        if (!summary) return;

        if (standard === null && !capacity.validity.badInput && capacity.value === "") {
            summary.textContent = "Nhập số khách tiêu chuẩn để xem quy tắc sức chứa và phụ thu.";
            return;
        }
        if (maxGuests === null || babies === null || charge === null) {
            summary.textContent = "Kiểm tra số khách và phụ thu để xem quy tắc.";
            return;
        }
        const extra = additional === 0
            ? "Hạng phòng có 0 suất trẻ em bổ sung."
            : `Nhận thêm tối đa ${additional} trẻ em (2–11 tuổi) với phụ thu ${formatVnd.format(charge)}/đêm mỗi suất.`;
        const infantRule = `${babies} bé dưới 2 tuổi${babies > 0 ? " miễn phí" : ""}`;
        summary.textContent = `Giá gốc gồm ${standard} khách (từ 2 tuổi). ${extra} Tổng tối đa ${maxGuests} khách từ 2 tuổi và ${infantRule}.`;
    }

    for (const input of [capacity, children, infants, surcharge]) {
        input.addEventListener("input", updateRules);
    }
    window.addEventListener("pageshow", updateRules);
    updateRules();
})();
