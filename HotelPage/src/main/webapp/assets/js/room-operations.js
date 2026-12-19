(() => {
    function updateSchedule() {
        const now = Date.now();
        document.querySelectorAll('[data-schedule-start]').forEach(label => {
            if (label.dataset.taskComplete !== 'true' && label.dataset.timed === 'true') {
                const parse = value => Date.parse(value.replace(' ', 'T') + '+07:00');
                const start = parse(label.dataset.scheduleStart);
                const end = parse(label.dataset.scheduleEnd);
                if (Number.isFinite(start) && Number.isFinite(end)) {
                    label.textContent = now < start ? 'Chờ dọn phòng' : now > end ? 'Quá giờ, chưa xác nhận' : 'Đang dọn phòng';
                }
            }
            const text=label.textContent.trim();
            label.dataset.state=text==='Đã xác nhận'?'done':text==='Đang dọn phòng'?'active':text.startsWith('Quá giờ')?'late':text.includes('Hoãn')||text==='Đã hủy'?'cancelled':'waiting';
        });
    }
    updateSchedule();
    setInterval(updateSchedule, 15000);

    const extra = document.querySelector('[data-extra-form]');
    if (extra) {
        const room = extra.querySelector('[name="roomNumber"]');
        const floors = [...extra.querySelectorAll('[name="floor"]')];
        room.addEventListener('input', () => {
            if (room.value) floors.forEach(box => { box.checked=false; });
            floors.forEach(box => { box.disabled=Boolean(room.value); });
        });
    }
    const maintenance = document.querySelector('[data-maintenance-form]');
    if (maintenance) {
        const equipment=maintenance.querySelector('[name="equipment"]');
        const version=maintenance.querySelector('[name="equipmentVersion"]');
        const affected=maintenance.querySelector('[name="affected"]');
        equipment.addEventListener('change', () => {
            const chosen=equipment.selectedOptions[0];
            version.value=chosen?.dataset.version || '';
            affected.disabled=!version.value;
            maintenance.querySelector('button[type="submit"]').disabled=!version.value;
            quantityInputs.setBounds(affected,1,Number(chosen?.dataset.available || 1));
            affected.readOnly=Number(chosen?.dataset.available || 1)===1;
            affected.value='1';
            quantityInputs.sync(affected);
        });
    }
    document.querySelectorAll('[data-note-counter]').forEach(note => {
        const counter=document.createElement('small');
        counter.className='ro-note-counter';
        note.after(counter);
        const sync=() => {
            const limit=note.maxLength;
            counter.textContent=note.value.length+'/'+limit;
            counter.classList.toggle('is-limit',note.value.length>=limit);
            note.setCustomValidity(note.required && !note.value.trim() ? 'Nhập ghi chú.' : '');
            if(note.validity.valid) note.classList.remove('ro-invalid-note');
        };
        note.addEventListener('invalid',event=>{
            event.preventDefault();
            note.classList.add('ro-invalid-note');
            if(note.form?.querySelector(':invalid')===note) note.focus();
        });
        note.addEventListener('input',sync);
        note.addEventListener('beforeinput',event=>{
            if(event.data && note.value.length-(note.selectionEnd-note.selectionStart)+event.data.length>note.maxLength) counter.classList.add('is-limit');
        });
        sync();
    });
    const enhanced=new WeakMap();
    import('./booking-select.js').then(({enhanceBookingSelect})=>{
        document.querySelectorAll('select[data-condition]').forEach(select=>{
            const sync=enhanceBookingSelect(select);
            enhanced.set(select,sync);
            select.addEventListener('change',sync);
        });
    }).catch(()=>{});

    const form = document.querySelector('[data-room-report]');
    if (!form || !form.querySelector('button[type="submit"]')) return;
    const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
    const preview = form.querySelector('[data-charge-preview]');
    const initial = form.dataset.kind==='arrival';
    const count = input => input && Number.isFinite(Number(input.value)) ? Math.max(0,Number(input.value)) : 0;
    function supplyInputs(row) {
        return ['count','add','return'].map(name=>row.querySelector('[name^="'+name+'-"]'));
    }
    function additionLimit(row, remaining, returned) {
        return Math.max(0,Number(row.dataset.target)-count(remaining)+count(returned));
    }
    function suggest(row) {
        const [remaining,added,returned]=supplyInputs(row);
        if(!remaining||!added||!returned) return;
        row.dataset.lastCount=String(count(remaining));
        if(returned.type==='number') {
            quantityInputs.setBounds(returned,0,count(remaining));
            returned.value=String(Math.max(0,count(remaining)-Number(row.dataset.target)));
        }
        const max=additionLimit(row,remaining,returned);
        quantityInputs.setBounds(added,0,max);
        added.value=String(max);
        quantityInputs.sync(added);
    }
    function calculateSupply(row) {
        const [remaining,added,returned]=supplyInputs(row);
        if(!remaining) return 0;
        if(returned?.type==='number') quantityInputs.setBounds(returned,0,count(remaining));
        if(added) quantityInputs.setBounds(added,0,additionLimit(row,remaining,returned));
        const charge=Math.max(0,Number(row.dataset.before)-count(remaining))*Number(row.dataset.unit);
        const chargeCell=row.querySelector('[data-supply-charge]');
        if(chargeCell) chargeCell.textContent=money.format(charge);
        const after=row.querySelector('[data-after-quantity]');
        if(after) after.textContent=String(Math.max(0,count(remaining)+count(added)-count(returned)));
        return charge;
    }
    function enableSecond(group, enabled) {
        const row=group.querySelector('[data-secondary="true"]');
        if(!row) return;
        const notes=row.nextElementSibling;
        row.hidden=notes.hidden=!enabled;
        [row,notes].forEach(part=>part.querySelectorAll('input,select,textarea').forEach(control=>{
            control.disabled=!enabled;
            if(!enabled&&control.tagName==='TEXTAREA') {
                control.required=false;
                control.setCustomValidity('');
                control.classList.remove('ro-invalid-note');
            }
        }));
    }
    function calculateDevice(group) {
        const rows=[...group.querySelectorAll('[data-device-row]')];
        if(!rows.length) return 0;
        const first=rows[0],second=rows[1],available=Number(group.dataset.healthy);
        const firstCondition=first.querySelector('[data-condition]');
        const firstAffected=first.querySelector('[name^="affected-"]');
        const secondarySelect=second?.querySelector('[data-condition]');
        const secondaryAffected=second?.querySelector('[name^="affected-"]');
        const damaged=firstCondition.value!=='ok';
        if(!damaged||available<2) enableSecond(group,false);
        if(second&&!second.hidden) {
            const opposite=firstCondition.value==='partial'?'lost':'partial';
            secondarySelect.value=opposite;
            Array.from(secondarySelect.options).forEach(option=>option.disabled=option.value!==opposite);
            enhanced.get(secondarySelect)?.();
        }
        function update(row,input,max,isDamaged) {
            if(input.type==='hidden') input.value=isDamaged?'1':'0';
            else {
                input.readOnly=!isDamaged;
                quantityInputs.setBounds(input,isDamaged?1:0,isDamaged?max:0);
            }
            const display=row.querySelector('[data-fixed-affected]');
            if(display) display.textContent=input.value;
            const notes=row.nextElementSibling;
            const note=notes.querySelector('textarea');
            note.required=isDamaged;
            note.setCustomValidity(isDamaged&&!note.value.trim()?'Nhập ghi chú.':'');
            if(note.validity.valid) note.classList.remove('ro-invalid-note');
            notes.querySelector('[data-required-star]').hidden=!isDamaged;
            const condition=row.querySelector('[data-condition]').value;
            const price=isDamaged?Number(condition==='partial'?group.dataset.partial:group.dataset.full):0;
            row.querySelector('[data-device-price]').textContent=money.format(price);
            return initial?0:price*count(input);
        }
        const activeSecond=Boolean(second&&!second.hidden);
        let total=update(first,firstAffected,available-(activeSecond?Math.max(1,count(secondaryAffected)):0),damaged);
        if(activeSecond) total+=update(second,secondaryAffected,available-count(firstAffected),true);
        const add=group.querySelector('[data-add-condition]');
        if(add) add.hidden=!damaged||activeSecond||count(firstAffected)>=available;
        return total;
    }
    function calculate() {
        let total=0;
        form.querySelectorAll('[data-supply-row]').forEach(row=>total+=calculateSupply(row));
        form.querySelectorAll('[data-device-group]').forEach(group=>total+=calculateDevice(group));
        if(preview) preview.textContent=money.format(total);
    }
    form.addEventListener('click',event=>{
        const button=event.target.closest('[data-add-condition],[data-remove-condition]');
        if(!button) return;
        const group=button.closest('[data-device-group]');
        const add=button.hasAttribute('data-add-condition');
        enableSecond(group,add);
        if(add) {
            const second=group.querySelector('[data-secondary="true"] [name^="affected-"]');
            second.value='1';
        }
        calculate();
    });
    form.addEventListener('change',calculate);
    form.addEventListener('input',event=>{
        if(event.target.matches('[name^="count-"]')) {
            const row=event.target.closest('[data-supply-row]');
            if(row.dataset.lastCount!==String(count(event.target))) suggest(row);
        }
        calculate();
    });
    form.querySelectorAll('[data-supply-row]').forEach(suggest);
    calculate();
})();
