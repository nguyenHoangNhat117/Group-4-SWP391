const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const web = path.resolve(__dirname, '../../main/webapp');
const read = n => fs.readFileSync(path.join(web, 'assets/js', n), 'utf8');
const form = method => `<form class="oc-form" data-manual-transfer method="post" action="/counter-payment">
<input name="csrfToken" value="token"><input name="paymentKey" value="original-key"><input name="action" value="pay">
<select name="percent"><option value="100" data-amount="210000">100</option></select>
<select name="method"><option value="${method}">${method}</option></select>
<span data-counter-method-note></span><strong data-counter-due>210.000 VND</strong><button type="submit">Xác nhận</button></form>`;
function html(paid, method='cash', scripts=true) {
    return `<meta charset="UTF-8"><div id="booking-folio">
<div class="booking-status-grid"><span id="current-booking-status">Đã nhận phòng</span><span>${paid?'Đã thu đủ':'Còn thiếu'}</span></div>
<div id="folio-totals"></div><nav class="folio-tabs"><button data-view="overview">Tổng quan</button><button data-view="extension">Gia hạn</button><button data-view="payment">Thanh toán</button><button data-view="departure">Trả phòng</button></nav>
<div id="folio-notices"></div><section data-pane="overview">Chi tiết đơn</section>
<div class="booking-counter-workspace"><section id="booking-actions"><div class="card-body">
<div class="booking-counter-totals">${paid?'0 VND':'210.000 VND'}</div>
${paid?'<div class="alert">Đã ghi nhận thao tác thành công.</div><a href="#room-returns">Đến mục trả phòng</a>':form(method)}
</div></section><section id="room-returns"><input name="paymentKey" value="original-key">Bàn giao</section></div>
<section data-pane="payment" aria-labelledby="payment-heading">Lịch sử ${paid?'đã thu':'cũ'}</section></div>
${scripts?'<script>window.marker=1;</script>'+['booking-tabs.js','offline-counter.js','booking-payment-feedback.js'].map(s=>'<script>'+read(s)+'</script>').join(''):''}`;
}
(async () => {
    const http = require('node:http');
    let state;
    const server = http.createServer((req,res) => {
        if(req.headers['sec-fetch-dest']==='document') state.docs++;
        if(req.method==='POST') {
            state.posts++;
            let body='';
            req.on('data', chunk=>body+=chunk);
            req.on('end',()=>{
                state.key=new URLSearchParams(body).get('paymentKey');
                if(state.failure==='connection'){
                    res.writeHead(200,{'Content-Type':'text/html','Content-Length':'9000'});
                    res.flushHeaders();res.write('x');setImmediate(()=>res.destroy());return;
                }
                if(state.failure==='login'){res.writeHead(200,{'Content-Type':'text/html; charset=utf-8'});res.end('Đăng nhập');return;}
                if(state.failure!=='unsettled') state.paid=true;
                res.writeHead(303,{Location:'/booking-management?view=detail&id=100#booking-actions'});
                res.end();
            });
            return;
        }
        res.writeHead(200,{'Content-Type':'text/html; charset=utf-8'});
        res.end(html(state.paid,state.method));
    });
    await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
    const base='http://127.0.0.1:'+server.address().port;
    const browser=await chromium.launch({channel:'msedge',headless:true});
    try {
        for(const method of ['cash','bank_transfer']){
            state={method,paid:false,posts:0,docs:0};
            const page=await browser.newPage();
            await page.goto(base+'/booking-management?view=detail&id=100#folio-payment');
            await page.locator('form button[type=submit]').click();
            if(method==='cash'){
                assert.equal(state.posts,0);
                await page.locator('.cash-accept').click();
            }
            await page.waitForFunction(()=>!document.querySelector('form[data-manual-transfer]'),null,{timeout:5000});
            assert.equal(state.posts,1);assert.equal(state.docs,1);assert.equal(state.key,'original-key');
            assert.match(await page.locator('.booking-status-grid').textContent(),/Đã thu đủ/);
            assert.match(await page.locator('#folio-totals').textContent(),/^0 VND$/);
            assert.match(await page.locator('[aria-labelledby=payment-heading]').textContent(),/đã thu/);
            await page.locator('[data-view=departure]').click();
            assert.equal(await page.locator('#booking-actions').isVisible(),false);
            await page.locator('[data-view=payment]').click();
            assert.equal(await page.locator('#booking-actions').isVisible(),true);
            await page.locator('a[href="#room-returns"]').click();
            await page.locator('#room-returns').waitFor({state:'visible'});
            assert.equal(await page.locator('#room-returns input').inputValue(),'original-key');
            await page.close();
        }
        console.log('PASS cash confirmation and transfer: one POST and PRG, no document navigation, server totals/history, working tabs and original keys');
        for(const failure of ['connection','login','unsettled']){
            state={method:'bank_transfer',failure,paid:false,posts:0,docs:0};
            const page=await browser.newPage();
            await page.goto(base+'/booking-management?view=detail&id=100#folio-payment');
            await page.locator('form button[type=submit]').click();
            await page.getByRole('button',{name:'Kiểm tra kết quả'}).waitFor({timeout:5000});
            assert.equal(state.posts,1);
            assert.equal(await page.locator('form button[type=submit]').isDisabled(),true);
            assert.match(await page.locator('.booking-status-grid').textContent(),/Còn thiếu/);
            assert.equal(await page.locator('#booking-folio').evaluate(el=>el.inert),false);
            await page.close();
        }
        console.log('PASS lost response, login and unsettled result: no repeat POST or false success; verification GET offered');
    } finally {
        await browser.close();
        await new Promise(resolve=>server.close(resolve));
    }
})().catch(e=>{console.error(e);process.exitCode=1});
