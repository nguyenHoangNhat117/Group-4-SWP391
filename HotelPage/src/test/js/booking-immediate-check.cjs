const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const web = path.resolve(__dirname, '../../main/webapp');
const read = p => fs.readFileSync(path.join(web, p), 'utf8');

(async () => {
    const browser = await chromium.launch({channel: 'msedge', headless: true});
    try {
        const page = await browser.newPage();
        const css = read('assets/css/luxe-ui.css') + read('assets/css/booking-immediate.css');
        for (const name of ['list', 'detail', 'counter-payment', 'stay-charges', 'departure-follow-up']) {
            const jsp = read('WEB-INF/booking-management/' + name + '.jsp');
            assert.match(jsp, /<body class="booking-immediate disable-animation/);
            assert.match(jsp, /booking-immediate.css\?v=1/);
            await page.setContent('<body class="booking-immediate disable-animation"><main><section class="card">Nội dung</section><div style="height:2000px"></div><section class="card" id="actions"><button>Xác nhận</button></section><section hidden id="unavailable">Ẩn theo nghiệp vụ</section></main></body>');
            await page.addStyleTag({content: css});
            await page.addScriptTag({content: read('assets/js/luxe-ui.js')});
            assert.equal(await page.locator('.lx-pre').count(), 0, name);
            assert.equal(await page.locator('#actions').evaluate(el => getComputedStyle(el).opacity), '1', name);
            assert.equal(await page.locator('main').evaluate(el => getComputedStyle(el).animationName), 'none', name);
            assert.equal(await page.locator('#unavailable').isVisible(), false, name);
        }
        console.log('PASS five pages render without scroll reveal; hidden sections stay hidden');

        await page.setContent('<div id="booking-folio"><div id="folio-totals"></div><div id="folio-notices"></div><nav class="folio-tabs" hidden><button data-view="overview">Tổng quan</button><button data-view="guests">Khách</button><button data-view="extension">Gia hạn</button><button data-view="departure">Trả phòng</button></nav><section data-pane="overview">Chi tiết đơn</section><section id="online-arrivals">Khách lưu trú</section><section id="stay-extension">Gia hạn</section><section id="room-returns">Trả phòng</section></div>');
        await page.addScriptTag({content: read('assets/js/booking-tabs.js')});
        for (const [view, id] of [['guests', 'online-arrivals'], ['extension', 'stay-extension'], ['departure', 'room-returns']]) {
            await page.locator('[data-view="' + view + '"]').click();
            assert.equal(await page.locator('#' + id).evaluate(el => el.hidden), false);
            assert.equal(await page.locator('[data-view="' + view + '"]').getAttribute('aria-pressed'), 'true');
        }
        console.log('PASS guest, extension and departure tabs switch on click');

        let release;
        const pending = new Promise(resolve => { release = resolve; });
        await page.route('https://cdn.jsdelivr.net/**', async route => {
            await pending;
            await route.abort();
        });
        await page.route('http://booking.test/**', route => {
            const url = new URL(route.request().url());
            if (url.pathname.endsWith('booking-calendar-loader.js'))
                return route.fulfill({contentType: 'application/javascript', body: read('assets/js/booking-calendar-loader.js')});
            return route.fulfill({contentType: 'text/html; charset=utf-8', body: '<meta charset="UTF-8"><script defer src="/assets/js/booking-calendar-loader.js"></script><input type="date"><button id="ready" onclick="this.textContent=\'Đã bấm\'">Chi tiết đơn</button>'});
        });
        try {
            await page.goto('http://booking.test/list', {waitUntil: 'domcontentloaded', timeout: 3000});
            await page.locator('#ready').click({timeout: 1000});
            assert.equal(await page.locator('#ready').textContent(), 'Đã bấm');
            assert.equal(await page.locator('input').getAttribute('type'), 'date');
        } finally {
            release();
        }
        console.log('PASS pending calendar CDN does not block buttons or native dates');
        const enhanced = await browser.newPage();
        await enhanced.route('https://cdn.jsdelivr.net/**', route => {
            if (route.request().url().endsWith('.css')) return route.fulfill({contentType: 'text/css', body: ''});
            return route.fulfill({contentType: 'application/javascript', body: 'window.Litepicker = class {constructor(){window.calendarReady=true} setOptions(){} show(){} hide(){} clearSelection(){}}'});
        });
        await enhanced.route('http://booking.test/**', route => {
            const url = new URL(route.request().url());
            if (url.pathname.endsWith('.js')) return route.fulfill({contentType: 'application/javascript', body: read('assets/js/' + path.basename(url.pathname))});
            return route.fulfill({contentType: 'text/html', body: '<script defer src="/assets/js/booking-calendar-loader.js"></script><input type="date" value="2026-12-20" min="2026-12-18">'});
        });
        await enhanced.goto('http://booking.test/list', {waitUntil: 'domcontentloaded'});
        await enhanced.waitForFunction(() => window.calendarReady, {timeout: 3000});
        assert.equal(await enhanced.locator('input.shared-date').getAttribute('type'), 'text');
        assert.equal(await enhanced.locator('input.shared-date').inputValue(), '2026-12-20');
        await enhanced.close();
        console.log('PASS loaded calendar enhances inputs and retains selected dates');
        await page.close();
    } finally {
        await browser.close();
    }
})().catch(error => { console.error(error); process.exitCode = 1; });
