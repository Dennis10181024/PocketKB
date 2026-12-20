'use strict';

const assert = require('node:assert/strict');
const { chromium } = require(process.env.POCKETKB_PLAYWRIGHT_MODULE || 'playwright');
const { serve } = require('../scripts/play-server');
const { finishChoiceCoach } = require('./test-choice-coach');

async function test() {
  const { server } = serve({ port: 0 });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const base = 'http://127.0.0.1:'+server.address().port;
  let browser;
  try {
    browser = await chromium.launch({ executablePath: process.env.POCKETKB_CHROME ||
      'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, args:["--disable-gpu"] });
    const context = await browser.newContext({ serviceWorkers: 'block' });
    let remoteRequests = 0;
    await context.route('**/*', route => {
      if (route.request().url().startsWith(base+'/')) return route.continue();
      remoteRequests++;
      return route.abort();
    });
    const page = await context.newPage();
    const dialogs = [];
    page.on('dialog', dialog => { dialogs.push(dialog.message()); void dialog.dismiss(); });
    await page.addInitScript(() => {
      Object.defineProperty(navigator, 'gpu', {
        value: { requestAdapter: async () => ({ features: new Set(['shader-f16']) }) }
      });
      Object.defineProperty(navigator.storage, 'getDirectory', {
        value: async () => ({ getFileHandle: async () => {
          const size = Number(localStorage.getItem('test-model-bytes'));
          if (!size) throw new DOMException('Absent fixture', 'NotFoundError');
          return { getFile: async () => ({ size }) };
        } })
      });
    });
    await page.route("**/vendor/rag-sdk/manifest.json", route => route.fulfill({status:404}));
    const finish = async () => {
      await page.locator('[data-choice-pack="drill_fire_dorm"]').click();
      await page.locator('#choice-start').click();
      for (const id of ['elevator','elevator_d1_ok','elevator_d2_ok']) {
        const reveal = page.locator('#choice-reveal');
        if (await reveal.count()) await reveal.click();
        await page.locator(`[data-choice-option="${id}"]`).click();
        await finishChoiceCoach(page);
      }
      await page.locator('.choice-rag').waitFor();
    };
    await page.goto(base+'/play.html');
    await page.evaluate(() => localStorage.setItem('test-model-bytes', '2008432640'));
    await page.reload();
    await finish();
    const status = page.locator('#choice-rag-model-status');
    const button = page.locator('#choice-rag-download');
    const loadLabel = '載入已下載的 Gemma 4 E2B';
    await page.getByRole('button', { name:loadLabel, exact:true }).waitFor({ timeout:3500 });
    assert.match(await status.innerText(), /已下載.*無須重新下載/);
    await page.route('**/vendor/rag-sdk/manifest.json', route => route.fulfill({ status:404 }));
    await button.click();
    await page.getByText(/尚未準備 LiteRT-LM Web SDK/).waitFor();
    assert.equal(await button.innerText(), loadLabel);
    await page.locator('#choice-reset').click();
    await finish();
    assert.equal(await button.innerText(), loadLabel);
    await page.evaluate(() => localStorage.setItem('test-model-bytes', '1024'));
    await page.reload();
    await finish();
    await page.getByRole('button', { name:/下載 Gemma 4 E2B（約 2\.01 GB）/ }).waitFor();
    assert.match(await status.innerText(), /尚未下載完整模型/);
    await button.click();
    await page.getByText(/尚未下載完整模型/).waitFor();
    assert.equal(dialogs.length, 1);
    const memory=await page.evaluate(async()=>{
      const backend=PocketRagWebModel;
      backend.prepare=async()=>{throw new DOMException('Insufficient GPU memory','GPUOutOfMemoryError');};
      const service=PocketRagQa.localAiService(backend);
      return (await service.generate({type:'coach',prompt:'測試',passages:[],maxTokens:10,timeoutMs:100,requestId:'memory-fixture'})).failureReason;
    });
    assert.equal(memory,'model_memory');
    assert.equal(remoteRequests, 0);
    console.log('PASS Gemma cache: cached model across reload and sessions, failed load, incomplete file, download confirmation');
  } finally {
    await browser?.close();
    await new Promise(resolve => server.close(resolve));
  }
}

test().catch(error => { console.error(error); process.exitCode = 1; });
