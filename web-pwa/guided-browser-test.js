'use strict';
const {chromium}=require(process.env.POCKETKB_PLAYWRIGHT_MODULE||'playwright');
const {serve}=require('../scripts/play-server');
const assert=require('node:assert/strict');
const path=require('node:path');
const images=path.resolve(__dirname,'../android/.tooling');
async function run(){
  const {server}=serve({});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const browser=await chromium.launch({executablePath:process.env.POCKETKB_CHROME||'C:/Program Files/Google/Chrome/Application/chrome.exe',args:['--disable-gpu'],headless:true});
  try{
    const page=await browser.newPage({viewport:{width:393,height:852},serviceWorkers:'block'});
    page.setDefaultTimeout(8000);
    const errors=[];
    let sent=0,probes=0;
    page.on('pageerror',err=>errors.push(String(err)));
    await page.route('**/opening-image',async route=>{
      const req=route.request();
      if(req.method()==='HEAD'){
        assert.equal(req.postDataBuffer(),null);
        probes++;
        return route.fulfill({status:probes===1?503:204});
      }
      sent++;
      assert.equal(req.headers()['x-scenario'],'drill_fire_dorm');
      assert.equal(req.headers()['x-photo-consent'],'one-opening');
      assert.equal(req.headers()['content-type'],'image/jpeg');
      assert.ok(req.postDataBuffer().length<1500000);
      await route.fulfill({path:path.join(__dirname,'play-icon-512.png'),contentType:'image/png'});
    });
    const base='http://127.0.0.1:'+server.address().port;
    await page.goto(base+'/play.html');
    await page.locator('[data-choice-pack="drill_fire_dorm"]').click();
    const canvas=page.locator('.scene-picture canvas').first();
    async function ready(){
      await page.waitForFunction(()=>document.querySelector('canvas[data-frame]')?.getContext('2d').getImageData(20,20,1,1).data[3]===255);
    }
    await ready();
    await page.waitForTimeout(550);
    await page.screenshot({path:path.join(images,'guided-opening.png')});
    await page.getByText('用自己的照片生成開場（選填）',{exact:true}).click();
    for(let n=0;n<2;n++){
      await page.locator('#choice-photo').setInputFiles(path.join(__dirname,'play-icon-192.png'));
      await page.locator('#choice-code').fill('only-local-test');
      await page.locator('#choice-local-preview').waitFor({state:'visible'});
      assert.equal(sent,0);
      assert.equal(probes,n);
      await page.locator('#choice-generate').click();
      await page.getByText(n?/已生成，後續/:/生成未完成/).waitFor();
    }
    assert.equal(sent,1);
    assert.equal(await canvas.getAttribute('data-personal'),'');
    await page.locator('#choice-start').click();
    await ready();
    assert.equal(await canvas.getAttribute('data-personal'),null);
    await page.locator('#choice-reveal').click();
    await ready();await page.waitForTimeout(550);
    await page.locator('.scene-picture').first().evaluate(e=>e.scrollIntoView());
    await page.screenshot({path:path.join(images,'guided-decision.png')});
    await page.locator('[data-choice-option=elevator]').click();
    await page.locator('#choice-coach-reason').fill('電梯還亮著，應該能下樓');
    await page.getByText('送出理由',{exact:true}).click();
    await page.locator('#choice-follow').waitFor();
    await page.locator('#choice-follow').evaluate(e=>e.scrollIntoView({block:'center'}));
    assert.match(await page.locator('#choice-follow').innerText(),/現在有電/);await page.waitForTimeout(550);
    await page.screenshot({path:path.join(images,'guided-dialogue.png')});
    await page.locator('[data-reflect=close_warn]').click();
    await page.getByText(/你這次抓到重點了/).waitFor();
    await page.locator('#choice-coach-continue').click();
    await ready();
    assert.equal(await canvas.getAttribute('data-frame'),'12');
    assert.equal(sent,1);
    assert.deepEqual(errors,[]);
    console.log('PASS consent, retry, opening-only, guided second choice, original elevator consequence');
    if(process.argv.includes('--contact')){
      await page.setViewportSize({width:1152,height:1024});
      await page.setContent('<style>body{margin:0;overflow:hidden}img{vertical-align:top}</style><body>'+Array.from({length:12},(_,i)=>'<img style="vertical-align:top" width="384" height="256" src="'+base+'/frames/'+i+'.png">').join(''));
      await page.screenshot({path:path.join(images,'guided-contact.png')});
    }
  }finally{await browser.close();server.close();}
}
run().catch(e=>{console.error(e);process.exitCode=1;});
