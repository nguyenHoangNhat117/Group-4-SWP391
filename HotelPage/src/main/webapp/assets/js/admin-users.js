(() => {
    'use strict';

    if (window.bootstrap) {
        document.querySelectorAll('.users-modal[data-return-url]').forEach(element => {
            element.addEventListener('hidden.bs.modal', () => window.location.replace(element.dataset.returnUrl));
            bootstrap.Modal.getOrCreateInstance(element).show();
        });

        document.querySelectorAll('.users-page [data-bs-toggle="tooltip"]').forEach(action => {
            bootstrap.Tooltip.getOrCreateInstance(action, {
                container: document.body,
                customClass: 'users-tooltip',
                delay: {show: 140, hide: 70}
            });
        });

        document.querySelectorAll('[data-users-dropdown]').forEach(select => {
            const wrapper = document.createElement('div');
            wrapper.className = 'dropdown users-dropdown';
            const trigger = document.createElement('button');
            trigger.type = 'button';
            trigger.className = 'users-dropdown-trigger dropdown-toggle';
            trigger.dataset.bsToggle = 'dropdown';
            trigger.dataset.bsDisplay = 'static';
            trigger.setAttribute('aria-expanded', 'false');
            trigger.setAttribute('aria-controls', `${select.id}-choices`);
            trigger.setAttribute('aria-labelledby', `${select.id}-label ${select.id}-value`);

            const value = document.createElement('span');
            value.id = `${select.id}-value`;
            trigger.append(value);

            const menu = document.createElement('ul');
            menu.className = 'dropdown-menu users-dropdown-menu';
            menu.id = `${select.id}-choices`;
            const items = Array.from(select.options, (option, index) => {
                const entry = document.createElement('li');
                const item = document.createElement('button');
                item.type = 'button';
                item.className = 'dropdown-item';
                item.textContent = option.textContent;
                item.addEventListener('click', () => {
                    select.selectedIndex = index;
                    select.dispatchEvent(new Event('change', {bubbles: true}));
                    bootstrap.Dropdown.getOrCreateInstance(trigger).hide();
                    trigger.focus();
                });
                entry.append(item);
                menu.append(entry);
                return item;
            });
            const sync = () => {
                value.textContent = select.selectedOptions[0]?.textContent || '';
                items.forEach((item, index) => {
                    const selected = index === select.selectedIndex;
                    item.classList.toggle('active', selected);
                    if (selected) item.setAttribute('aria-current', 'true');
                    else item.removeAttribute('aria-current');
                });
            };
            wrapper.append(trigger, menu);
            select.after(wrapper);
            select.hidden = true;
            select.addEventListener('change', sync);
            document.getElementById(`${select.id}-label`).addEventListener('click', () => trigger.focus());
            sync();
        });
    }

    const setup = document.getElementById('credential-setup');
    if (setup) {
        const token = setup.elements.token;
        if (!token.value) {
            token.value = window.location.hash.slice(1);
        }
        const valid = /^[1-9][0-9]{0,9}\.[0-9]{1,12}\.[A-Za-z0-9_-]{43}$/.test(token.value);
        document.getElementById('setup-link-error').hidden = valid;
        setup.querySelector('button[type=submit]').disabled = !valid;
    }

    const dateFrom = document.getElementById('users-date-from');
    const dateTo = document.getElementById('users-date-to');
    if (dateFrom && dateTo) {
        const validateDates = () => {
            if (dateTo.type !== 'date') return;
            const reversed = dateFrom.value && dateTo.value && dateFrom.value > dateTo.value;
            dateTo.setCustomValidity(reversed ? 'Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.' : '');
        };
        dateFrom.addEventListener('input', validateDates);
        dateTo.addEventListener('input', validateDates);
        validateDates();
    }

    document.querySelectorAll('.users-page form[method=post]').forEach(form => {
        form.addEventListener('submit', event => {
            if (event.defaultPrevented || (form.hasAttribute('data-confirm') && form.dataset.confirmed !== 'true')) return;
            if (form.dataset.submitting === 'true') {
                event.preventDefault();
                return;
            }
            form.dataset.submitting = 'true';
            form.querySelectorAll('button[type=submit]').forEach(button => {
                button.disabled = true;
                button.setAttribute('aria-busy', 'true');
            });
        });
    });

    window.addEventListener('pageshow', event => {
        if (event.persisted) {
            document.querySelectorAll('.users-page form[data-submitting]').forEach(form => {
                delete form.dataset.submitting;
                form.querySelectorAll('button[aria-busy=true]').forEach(button => {
                    button.disabled = false;
                    button.removeAttribute('aria-busy');
                });
            });
        }
    });
})();
