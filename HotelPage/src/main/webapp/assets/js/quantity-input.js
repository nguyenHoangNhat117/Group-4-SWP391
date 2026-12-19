(() => {
    const selector = 'input[type="number"][data-bounded-quantity]';
    const values = new WeakMap();
    const limits = input => [Number(input.min || 0), input.max === '' ? Number.MAX_SAFE_INTEGER : Number(input.max)];
    const valid = input => {
        const [min, max] = limits(input);
        return /^[0-9]+$/.test(input.value) && Number.isSafeInteger(input.valueAsNumber)
                && input.valueAsNumber >= min && input.valueAsNumber <= max;
    };
    function normalize(input, fallback = input.valueAsNumber) {
        const [min, max] = limits(input);
        const value = Number.isSafeInteger(fallback) ? fallback : min;
        input.value = String(Math.min(max, Math.max(min, value)));
        values.set(input, input.valueAsNumber);
    }
    function setBounds(input, min, max) {
        input.min = String(min);
        input.max = String(Math.max(min, max));
        if(valid(input)) values.set(input,input.valueAsNumber);
        else normalize(input);
    }
    function sync(input) {
        if (!valid(input)) normalize(input, values.get(input));
        else {
            const value=input.valueAsNumber;
            if(input.value!==String(value)) input.value=String(value);
            values.set(input,value);
        }
    }
    function initialize(root = document) {
        root.querySelectorAll(selector).forEach(input => {
            input.step = '1';
            input.inputMode = 'numeric';
            sync(input);
        });
    }
    document.addEventListener('focusin', event => {
        if (event.target.matches(selector)) sync(event.target);
    });
    document.addEventListener('keydown', event => {
        if (event.target.matches(selector) && !event.ctrlKey && !event.metaKey && event.key.length===1 && !/^[0-9]$/.test(event.key)) event.preventDefault();
    }, true);
    document.addEventListener('beforeinput', event => {
        if (event.target.matches(selector) && event.data != null && !/^[0-9]+$/.test(event.data)) event.preventDefault();
    }, true);
    document.addEventListener('paste', event => {
        if (event.target.matches(selector) && !/^[0-9]+$/.test(event.clipboardData.getData('text'))) event.preventDefault();
    }, true);
    document.addEventListener('input', event => {
        const input = event.target;
        if (!input.matches(selector)) return;
        // Allow a deletion to reset to the minimum; never keep a non-integer or out-of-range value.
        if (input.value === '' && !input.validity.badInput && event.inputType?.startsWith('delete')) normalize(input, Number(input.min || 0));
        else sync(input);
    }, true);
    window.quantityInputs = {initialize, setBounds, sync};
    initialize();
})();
