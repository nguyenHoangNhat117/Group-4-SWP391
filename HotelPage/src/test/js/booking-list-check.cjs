const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const script = fs.readFileSync(path.resolve(__dirname, '../../main/webapp/assets/js/booking-desk.js'), 'utf8');
const escape = s => String(s || '').replaceAll('&', '&amp;').replaceAll('"', '&quot;').replaceAll('<', '&lt;');
const fixture = url => {
    const p = new URL(url).searchParams;
    const keyword = p.get('keyword') || '';
    return `<meta charset="UTF-8"><div id="booking-desk">
    <nav class="bd-cards"><button type="submit" form="bd-filter" name="task" value="arrivals">Nhận hôm nay</button></nav>
    <div id="bd-feedback"></div><form id="bd-filter" action="/booking-management" method="get">
    <input name="view" value="list" type="hidden"><input id="keyword" name="keyword" value="${escape(keyword)}">
    <input name="sort" type="hidden" value="${escape(p.get('sort'))}">
    <input id="date" type="date" name="from-date" value="${escape(p.get('from-date'))}">
    <button type="button" id="bd-more" aria-expanded="false">Bộ lọc</button>
    <div id="bd-extra"><input name="room-number" pattern="[0-9]+"></div>
    <button type="submit" class="bd-submit" name="task" value="${escape(p.get('task'))}">Tìm kiếm</button>
    <div class="bd-buttons"><a href="/booking-management">Đặt lại</a></div></form>
    <div id="bd-results"><p id="result">${escape(keyword)}:${escape(p.get('page'))}:${escape(p.get('sort'))}</p>
    <table><tr><th><button data-sort>Ngày</button></th></tr></table>
    <button class="bd-rooms" aria-controls="rooms-1">Phòng</button>
    <dialog id="rooms-1"><div class="bd-modal-title"><button type="button">Đóng</button></div></dialog>
    <nav class="booking-pagination"><a href="/booking-management?view=list&keyword=${encodeURIComponent(keyword)}&page=2">Tiếp</a></nav>
    <a id="detail" href="/booking-management?view=detail&id=1">Chi tiết đơn</a></div></div>
    <script>window.pageMarker = Math.random();</script><script>${script}</script>`;
};
(async () => {
    const browser = await chromium.launch({channel: 'msedge', headless: true});
    try {
        const page = await browser.newPage();
        let mode = 'ok', documents = 0, requests = 0, release;
        const delayed = new Promise(resolve => {release = resolve;});
        await page.route('http://booking.test/**', async route => {
            requests++;
            if (route.request().isNavigationRequest()) documents++;
            const url = route.request().url();
            if (mode === 'fail') return route.fulfill({status: 500, body: 'Error'});
            if (mode === 'login') return route.fulfill({body: '<form>Đăng nhập</form>'});
            if (new URL(url).searchParams.get('keyword') === 'slow') await delayed;
            await route.fulfill({contentType: 'text/html; charset=utf-8', body: fixture(url)}).catch(() => {});
        });
        await page.goto('http://booking.test/staff/dashboard?view=list');
        const marker = await page.evaluate(() => window.pageMarker);
        await page.evaluate(() => {window.originalForm=document.getElementById('bd-filter');window.originalDate=document.getElementById('date');});
        async function search(word) {
            await page.locator('#keyword').fill(word);
            await page.locator('.bd-submit').click();
        }
        await search('99');
        await page.waitForFunction(() => document.getElementById('result').textContent === '99::');
        assert.equal(await page.evaluate(() => window.pageMarker), marker);
        assert.equal(await page.evaluate(() => window.originalForm===document.getElementById('bd-filter') && window.originalDate===document.getElementById('date')), true);
        await page.locator('.bd-cards button').click();
        await page.waitForFunction(() => location.search.includes('task=arrivals'));
        await page.locator('.booking-pagination a').click();
        await page.waitForFunction(() => document.getElementById('result').textContent === '99:2:');
        await page.locator('[data-sort]').click();
        await page.waitForFunction(() => document.getElementById('result').textContent === '99::asc');
        assert.equal(await page.locator('th').getAttribute('aria-sort'), 'ascending');
        await page.goBack();
        await page.waitForFunction(() => document.getElementById('result').textContent === '99:2:');
        await page.goForward();
        await page.waitForFunction(() => document.getElementById('result').textContent === '99::asc');
        await page.locator('.bd-rooms').click();
        assert.equal(await page.locator('dialog').evaluate(d => d.open), true);
        await page.locator('dialog button').click();
        assert.equal(await page.locator('dialog').evaluate(d => d.open), false);
        console.log('PASS search, task, pagination, sort, history, dialogs; form and calendar retained');
        await search('slow');
        await search('latest');
        await page.waitForFunction(() => document.getElementById('result').textContent.startsWith('latest:'));
        release();
        assert.equal(await page.locator('#keyword').inputValue(), 'latest');
        const prior = await page.locator('#result').textContent();
        for (const fail of ['fail', 'login']) {
            mode = fail;
            await search('failed');
            await page.waitForFunction(() => document.querySelector('[role=status]').textContent.startsWith('Chưa cập nhật'));
            assert.equal(await page.locator('#result').textContent(), prior);
        }
        mode = 'ok';
        await page.locator('.bd-buttons a').click();
        await page.waitForFunction(() => document.getElementById('result').textContent === '::');
        assert.equal(await page.locator('#keyword').inputValue(), '');
        assert.equal(documents, 1);
        const count = requests;
        await page.locator('#bd-more').click();
        await page.locator('[name=room-number]').fill('invalid');
        await page.locator('.bd-submit').click();
        assert.equal(requests, count);
        await page.locator('#detail').click();
        await page.waitForURL('**view=detail**');
        assert.equal(documents, 2);
        console.log('PASS latest request wins; errors/session expiry preserve data; reset and validation; detail navigates normally');
    } finally {await browser.close();}
})().catch(error => {console.error(error);process.exitCode=1;});
