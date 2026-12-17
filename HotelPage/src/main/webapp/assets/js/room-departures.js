(() => {
    let lifetime;
    const initialize = () => {
        lifetime?.abort();
        lifetime = new AbortController();
        const listen = (target, type, handler, options = {}) => target.addEventListener(type, handler, {...options, signal: lifetime.signal});
document.querySelectorAll('[data-departures]').forEach(root => {
    const rows = [...root.querySelectorAll('article[data-status]')];
    const input = root.querySelector('[type=search]');
    const filter = root.querySelector('.rd-tools select');
    const pages = root.querySelector('[data-pages]');
    const buttons = root.querySelectorAll('[data-state]');
    const normalize = value => value.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/đ/g,'d').replace(/[\s.#-]/g,'');
    let page = 0;
    function render() {
        const term = normalize(input.value);
        const matches = rows.filter(row => (!filter || !filter.value || row.dataset.status === filter.value)
            && normalize(row.firstElementChild.textContent + ' ' + row.dataset.phone).includes(term));
        rows.forEach(row => row.hidden = true);
        matches.slice(page*10,page*10+10).forEach(row => row.hidden = false);
        root.querySelector('[data-empty]').hidden = matches.length > 0;
        pages.hidden = matches.length <= 10;
        pages.firstElementChild.disabled = page === 0;
        pages.lastElementChild.disabled = (page+1)*10 >= matches.length;
        pages.querySelector('span').textContent = (page+1)+' / '+Math.ceil(matches.length/10);
        buttons.forEach(b => b.setAttribute('aria-pressed',String(b.dataset.state === filter.value)));
    }
    function reset() { page=0; render(); }
    buttons.forEach(b => {
        b.querySelector('b').textContent = rows.filter(r => !b.dataset.state || r.dataset.status === b.dataset.state).length;
        b.onclick = () => { filter.value=b.dataset.state; reset(); };
    });
    pages.firstElementChild.onclick = () => { page--; render(); };
    pages.lastElementChild.onclick = () => { page++; render(); };
    input.oninput = reset;
    if(filter) filter.onchange = reset;
    rows.forEach(row => {
        const dialog = row.querySelector('dialog');
        row.querySelector('[data-open]').onclick = () => dialog.showModal();
        dialog.querySelector('[data-close]').onclick = () => dialog.close();
        const form = dialog.querySelector('form');
        const fields = form.elements;
        if(!fields.finding) return;
        const time = fields.observed;
        function preview() {
            const known = fields.finding.value === 'vacant_verified';
            time.disabled = time.parentElement.hidden = !fields.finding.value.startsWith('vacant_');
            time.previousElementSibling.textContent = known ? 'Giờ bàn giao thực tế' : 'Giờ kiểm tra phòng trống';
            const output = form.querySelector('output');
            output.textContent = '';
            if(!known || !time.value || !time.validity.valid) return;
            const [day,clock] = time.value.split('T');
            const nights = (Date.parse(day)-Date.parse(fields.due.value))/86400000;
            const rate = Number(form.dataset.rate);
            const fee = nights*rate + Math.ceil(rate*(clock<=form.dataset.free ? 0 : clock<='18:00' ? 0.5 : 1));
            output.textContent = 'Phí tạm tính · '+fee.toLocaleString('vi-VN')+' ₫';
        }
        fields.finding.onchange = () => { time.value=''; preview(); };
        time.oninput = preview;
    });
    render();
});

    };
    (window.bookingViews ||= {})['room-departures'] = initialize;
    initialize();
})();
