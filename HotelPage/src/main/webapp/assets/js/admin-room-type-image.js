(() => {
    const input = document.getElementById("picture");
    const filename = document.getElementById("picture-filename");
    const error = document.getElementById("picture-error");
    const reset = document.getElementById("picture-reset");
    const choose = document.getElementById("picture-choose");
    const preview = document.getElementById("room-picture");
    const original = preview.getAttribute("src");
    const originalAlt = preview.alt;
    let selectedUrl;
    const maxFileSize = 10 * 1024 * 1024;

    function showError(kind) {
        const message = kind ? error.dataset[kind + "Error"] : "";
        input.setCustomValidity(message);
        error.textContent = message;
        if (message) {
            input.setAttribute("aria-invalid", "true");
        } else {
            input.removeAttribute("aria-invalid");
        }
    }

    async function validateImage() {
        showError();
        if (selectedUrl) {
            URL.revokeObjectURL(selectedUrl);
            selectedUrl = null;
        }
        if (original) preview.src = original;
        else preview.removeAttribute("src");
        preview.alt = originalAlt;
        preview.hidden = !original;

        const file = input.files[0];
        filename.textContent = file ? file.name : "";
        reset.hidden = !file;
        if (choose) {
            choose.textContent = file ? "Đổi ảnh khác" : "Chọn ảnh hạng phòng";
        }
        if (!file) {
            return;
        }
        if (!/\.(png|jpe?g)$/i.test(file.name)) {
            showError("type");
            return;
        }
        if (file.size > maxFileSize) {
            showError("size");
            return;
        }

        const candidate = new Image();
        const source = URL.createObjectURL(file);
        candidate.src = source;
        try {
            await candidate.decode();
            if (input.files[0] !== file) return;
            selectedUrl = source;
            preview.src = source;
            preview.alt = "Ảnh hạng phòng đã chọn";
            preview.hidden = false;
        } catch {
            if (input.files[0] === file) showError("invalid");
        } finally {
            if (selectedUrl !== source) URL.revokeObjectURL(source);
        }
    }

    const drop = document.getElementById("rt-drop");
    drop.addEventListener("dragover", event => event.preventDefault());
    drop.addEventListener("drop", event => {
        event.preventDefault();
        if (event.dataTransfer.files.length !== 1) return;
        input.files = event.dataTransfer.files;
        input.dispatchEvent(new Event("change", { bubbles: true }));
    });
    input.addEventListener("change", validateImage);
    if (choose) {
        input.addEventListener("invalid", () => {
            if (input.validity.valueMissing) {
                showError("required");
            }
        });
    }
    reset.addEventListener("click", () => {
        input.value = "";
        input.dispatchEvent(new Event("change", { bubbles: true }));
        input.focus();
    });
})();
