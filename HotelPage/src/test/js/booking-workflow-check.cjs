const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),http=require('node:http');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const dir=path.resolve(__dirname,'../../main/webapp/assets/js');
let stage=0,posts=0,documents=0,preview=false,fail=false;
function page(){
 return `<meta charset="UTF-8"><title>Đơn 100</title><body class="booking-immediate disable-animation"><aside id="shell">Lễ tân</aside><main>
 <div id="booking-folio"><div id="folio-totals"></div><div id="folio-notices"></div>
 <nav class="folio-tabs"><button data-view="overview">Tổng quan</button><button data-view="extension">Gia hạn</button><button data-view="departure">Trả phòng</button></nav>
 <section data-pane="overview"><b id="stage">${stage}</b></section><section id="stay-extension"></section><section id="room-returns"></section>
 <form class="oc-form" method="post" action="/counter-payment"><input name="paymentKey" value="key-${stage}"><input name="action" value="${['check_in','stay-extension-confirm','return_rooms','complete'][stage]||'clean'}"><button type="submit">Xác nhận</button></form>
 </div></main>${['booking-tabs','offline-counter','booking-workflow'].map(s=>'<script src="/assets/js/'+s+'.js"></script>').join('')}</body>`;
}
(async()=>{
 const server=http.createServer((req,res)=>{
  if(req.url.startsWith('/assets/js/')){res.setHeader('Content-Type','application/javascript');res.end(fs.readFileSync(path.join(dir,req.url.split('/').pop().split('?')[0])));return;}
  if(req.headers['sec-fetch-dest']==='document')documents++;
  if(req.method==='POST'){
   posts++;let body='';req.on('data',c=>body+=c);req.on('end',()=>{
    const data=new URLSearchParams(body);
    assert.equal(data.get('paymentKey'),'key-'+stage);
    if(fail){res.writeHead(500);res.end('Error');return;}
    if(preview&&!data.get('guestApproval')){
     res.setHeader('Content-Type','text/html; charset=utf-8');
     res.end('<body class="guest-preview"><main><h1>Phụ thu</h1><form method="post" action="/counter-payment"><input name="action" value="check_in"><input name="paymentKey" value="key-0"><input name="guestApproval" value="signed"><input type="checkbox" required name="guestConsent" value="yes"><a href="/counter-payment">Chọn lại</a><button type="submit">Đồng ý</button></form></main></body>');return;
    }
    stage++;res.writeHead(303,{Location:'/booking-management?view=detail&id=100#folio-overview'});res.end();
   });return;
  }
  res.setHeader('Content-Type','text/html; charset=utf-8');res.end(page());
 });
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const browser=await chromium.launch({channel:'msedge',headless:true});
 try{
  const tab=await browser.newPage(),errors=[];
  tab.on('pageerror',e=>errors.push(e.message));
  await tab.goto('http://127.0.0.1:'+server.address().port+'/counter-payment?bookingId=100');
  await tab.evaluate(()=>window.shell=document.getElementById('shell'));
  for(let expected=1;expected<=4;expected++){
   await tab.locator('form button[type=submit]').click();
   await tab.waitForFunction(n=>document.getElementById('stage')?.textContent===String(n),expected);
   assert.equal(await tab.evaluate(()=>window.shell===document.getElementById('shell')),true);
  }
  assert.equal(posts,4);assert.equal(documents,1);assert.deepEqual(errors,[]);
  console.log('PASS check-in, extension, return and completion update in place; new request keys and sidebar preserved; no duplicate POST/listeners');
  stage=0;preview=true;
  await tab.reload();
  await tab.locator('form button[type=submit]').click();
  await tab.locator('dialog.guest-preview').waitFor();
  assert.equal(stage,0);
  await tab.locator('dialog input[type=checkbox]').check();
  await tab.locator('dialog button[type=submit]').click();
  await tab.waitForFunction(()=>document.getElementById('stage')?.textContent==='1');
  assert.equal(await tab.locator('dialog.guest-preview').count(),0);
  fail=true;
  const before=posts;
  await tab.locator('form button[type=submit]').click();
  await tab.getByRole('button',{name:'Kiểm tra kết quả'}).waitFor();
  assert.equal(posts,before+1);assert.equal(stage,1);
  assert.deepEqual(errors,[]);
  console.log('PASS guest-fee approval signature retained; failed mutation does not retry or claim success');
  await tab.close();
 }finally{await browser.close();server.closeAllConnections();await new Promise(r=>server.close(r));}
})().catch(e=>{console.error(e);process.exitCode=1});
