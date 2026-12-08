(() => {
    "use strict";
    const compose = document.querySelector("[data-sn-compose]");
    if (!compose) return;
    const title = compose.querySelector("[data-sn-title]");
    const body = compose.querySelector("[data-sn-body]");
    const template = compose.querySelector("[data-sn-template]");
    const boxes = Array.from(compose.querySelectorAll("input[name='recipientIds']"));
    const rows = Array.from(compose.querySelectorAll("[data-sn-customer-row]"));
    const picker = compose.querySelector("[data-sn-recipient-picker]");
    const updateCounts = () => {
        compose.querySelector("[data-sn-title-count]").textContent = `${title.value.length} / 200 ký tự`;
        compose.querySelector("[data-sn-body-count]").textContent = `${body.value.length} / 2.000 ký tự`;
        const all = compose.querySelector("input[name='audience']:checked").value === "all";
        picker.hidden = all;
        boxes.forEach(box => { box.disabled = all; });
        const selected = all ? boxes.length : boxes.filter(box => box.checked).length;
        compose.querySelector("[data-sn-selected-count]").textContent = `${selected} Customer sẽ được chọn khi lưu`;
    };
    title.addEventListener("input", updateCounts);
    body.addEventListener("input", updateCounts);
    compose.querySelectorAll("[data-sn-audience], input[name='recipientIds']").forEach(input => input.addEventListener("change", updateCounts));
    compose.querySelector("[data-sn-apply-template]").addEventListener("click", () => {
        const option = template.selectedOptions[0];
        if (option.value === "general") {
            title.focus();
            compose.querySelector("[data-sn-template-status]").textContent = "Bạn có thể tự nhập hoặc chỉnh sửa tiêu đề và nội dung bên dưới.";
            return;
        }
        title.value = option.dataset.title || "";
        body.value = option.dataset.body || "";
        compose.querySelector("[data-sn-template-status]").textContent = "Đã điền mẫu. Hãy bổ sung thời gian, khu vực và thông tin cụ thể trước khi lưu.";
        updateCounts();
        body.focus();
    });
    compose.querySelector("[data-sn-customer-search]").addEventListener("input", event => {
        const search = event.target.value.normalize("NFC").toLocaleLowerCase("vi").trim();
        rows.forEach(row => { row.hidden = !row.textContent.normalize("NFC").toLocaleLowerCase("vi").includes(search); });
        compose.querySelector("[data-sn-no-customer-results]").hidden = rows.some(row => !row.hidden);
    });
    compose.querySelector("[data-sn-select-visible]").addEventListener("click", () => {
        rows.filter(row => !row.hidden).forEach(row => { row.querySelector("input").checked = true; });
        updateCounts();
    });
    compose.querySelector("[data-sn-clear-selection]").addEventListener("click", () => {
        boxes.forEach(box => { box.checked = false; });
        updateCounts();
    });
    updateCounts();
})();
