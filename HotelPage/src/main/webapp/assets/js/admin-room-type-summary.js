(() => {
    const recap = document.querySelector('.type-recap');
    const form = recap.closest('form');
    const money = new Intl.NumberFormat('vi-VN', {style: 'currency', currency: 'VND'});
    function refresh() {
        const name = form.elements.namedItem('name').value.trim();
        const price = form.elements.namedItem('pricePerNight');
        const beds = form.elements.namedItem('beds');
        const guests = document.getElementById('maxTotalGuests');
        const specs = [];
        if (beds.value && beds.validity.valid) specs.push(beds.value + ' giường');
        if (guests.value && guests.validity.valid) specs.push('Tối đa ' + guests.value + ' khách');
        recap.querySelector('[data-type-name]').textContent = name;
        recap.querySelector('[data-type-price]').textContent = price.value && price.validity.valid
            ? money.format(Number(price.value.replaceAll('.', ''))) + ' / đêm' : '';
        recap.querySelector('[data-type-capacity]').textContent = specs.join(' · ');
        recap.hidden = !recap.textContent.trim();
    }
    form.addEventListener('input', refresh);
    window.addEventListener('pageshow', refresh);
    refresh();
})();
