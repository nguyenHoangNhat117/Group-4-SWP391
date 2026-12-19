const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const read = file => fs.readFileSync(path.resolve(__dirname, '../../main/webapp', file), 'utf8');
const dialog = read('WEB-INF/room/room-lifecycle.jspf').replace(/<%@.*?%>/, '')
    .replace(/<c:url[^>]*>/, '/room').replace(/<c:out[^>]*>/, 'test');

(async () => {
    const browser = await chromium.launch({headless: true, executablePath: process.env.CHROME_PATH});
    try {
        const page = await browser.newPage({viewport: {width: 375, height: 700}});
        const submissions = [];
        await page.route('**/*', route => {
            const req = route.request();
            const url = new URL(req.url());
            if (url.pathname === '/') return route.fulfill({contentType: 'text/html', body:
                `<meta charset="utf-8"><div data-room-actions data-number="103" data-state="out_of_service">
                <button data-room-action="reopen-room">Open</button>
                <button data-room-action="retire-room">Close</button></div>
                <div data-room-actions data-number="102" data-state="available">
                    <button data-room-action="confirm-clean">Clean</button>
                </div>${dialog}
                <script type="module" src="/admin-room-lifecycle.js"></script>`});
            if (url.pathname === '/admin-room-lifecycle.js') return route.fulfill({
                contentType: 'text/javascript', body: read('assets/js/admin-room-lifecycle.js')});
            if (url.pathname === '/admin-room-controls.js') return route.fulfill({
                contentType: 'text/javascript', body: 'export function refreshWorkspace(message, target) { window.refreshed = target; }'});
            if (url.pathname === '/room') {
                if (req.method() === 'POST') submissions.push([url.search, req.postData()]);
                return route.fulfill({json: {message: 'OK'}});
            }
            return route.abort();
        });
        await page.goto('http://hotel.test/');
        const open = page.locator('[data-room-action="reopen-room"]');
        const modal = page.locator('#room-lifecycle');
        for (const choice of ['clean', 'dirty']) {
            await open.click();
            assert(await modal.locator('input[value="dirty"]').isChecked());
            await modal.locator('input[value="' + choice + '"]').check();
            await modal.locator('[data-room-confirm]').click();
            await modal.waitFor({state: 'hidden'});
        }
        await page.locator('[data-room-action="retire-room"]').click();
        assert(await modal.locator('[data-reopen-cleaning]').isHidden());
        assert.equal(await modal.locator('form').evaluate(form => new FormData(form).has('cleaning')), false);
        await modal.locator('form [data-room-close]').click();
        const clean = page.locator('[data-room-action="confirm-clean"]');
        await clean.click();
        assert.equal(await modal.locator('h2').textContent(), 'Xác nhận đã dọn phòng #102');
        assert(await modal.locator('[data-reopen-cleaning]').isHidden());
        await modal.locator('form [data-room-close]').click();
        assert.equal(submissions.length, 2);
        await clean.click();
        await modal.locator('[data-room-confirm]').click();
        await modal.waitFor({state: 'hidden'});
        assert.equal(await page.evaluate(() => window.refreshed), '[data-open="unit-102"]');
        assert.deepEqual(submissions.slice(0, 2).map(item => item[1]), ['cleaning=clean', 'cleaning=dirty']);
        assert.equal(submissions.length, 3);
        assert.equal(submissions[2][0], '?action=confirm-clean&roomNumber=102');
    } finally {
        await browser.close();
    }
})().catch(error => { console.error(error); process.exitCode = 1; });
