'use strict';

// Local QA imports already-downloaded bytes into a fresh Chrome profile.
// Production users download the same artifact through the app's confirmation.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { chromium } = require(process.env.POCKETKB_PLAYWRIGHT_MODULE || 'playwright');
const { serve } = require('./play-server');
const { cases } = require('../web-pwa/scenarios/choice/test-vectors.json').scenarios.find(row => row.file === 'fire-dorm.json');

const artifact = process.argv[2];
const questions = process.argv.length > 3 ? process.argv.slice(3) : [
  '為什麼火災時不能躲浴室？',
  '為什麼火災時不能搭電梯？',
  '受困時打 119 要說哪些資訊？',
  '火災受困時，可以怎麼從窗邊求救？',
  '樓梯或門外有濃煙時，我應該怎麼辦？',
  '手機快沒電時要做甚麼'
];

async function main() {
  if (!artifact || fs.statSync(artifact).size !== 2008432640) throw new Error('需要官方固定版本的 Web .litertlm 路徑');
  const { server } = serve({ port: 0 });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const base = 'http://127.0.0.1:'+server.address().port;
  const temporaryRoot = fs.realpathSync(os.tmpdir());
  const profile = fs.mkdtempSync(path.join(temporaryRoot, 'pocketkb-rag-'));
  let context;
  try {
    context = await chromium.launchPersistentContext(profile, { executablePath: process.env.POCKETKB_CHROME ||
      'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, acceptDownloads:true });
    const page = context.pages()[0] || await context.newPage();
    page.on('pageerror', error => console.error('Browser:', error.message));
    page.on('console', message => { if(message.type()==='error')console.error('Browser:',message.text()); });
    const requests = [];
    context.on('request', request => requests.push(request.url()));
    await page.goto(base+'/play.html');
    await page.waitForFunction(() => navigator.serviceWorker.controller != null);
    assert(await page.evaluate(() => PocketRagWebModel.support()), 'Chrome needs WebGPU with shader-f16 and OPFS');
    await page.evaluate(() => { const input=document.createElement('input');input.id='qa-model';input.type='file';
      input.hidden=true;document.body.append(input); });
    await page.locator('#qa-model').setInputFiles(artifact);
    await page.evaluate(async () => {
      const file=document.querySelector('#qa-model').files[0];
      const directory=await navigator.storage.getDirectory();
      const handle=await directory.getFileHandle('73d35ec36cf24347ab4eec1a46f0aafbb9c3a89d-'+file.name,{create:true});
      await file.stream().pipeTo(await handle.createWritable());
    });
    console.error('已匯入驗證過的官方模型，準備本機 SDK。');
    assert.equal(await page.evaluate(() => PocketRagWebModel.prepare()), 'ready');
    await context.setOffline(true);
    await page.reload();
    await page.locator('[data-choice-pack="drill_fire_dorm"]').click();
    await page.locator('#choice-start').click();
    for (const id of cases.find(row => row.id === 'all-correct').choices) {
      const reveal = page.locator('#choice-reveal');
      if (await reveal.count()) await reveal.click();
      await page.locator(`[data-choice-option="${id}"]`).click();
    }
    console.error('已斷網重載並完成宿舍火災。');
    for (const question of questions) {
      await page.locator('#choice-rag-question').fill(question);
      await page.locator('#choice-rag-form button[type=submit]').click();
      await page.getByText(/查詢完成，耗時/).waitFor({timeout:110000});
      console.error('已完成：'+question);
    }
    const download = page.waitForEvent('download');
    await page.locator('#choice-export').click();
    const result = fs.readFileSync(await (await download).path(), 'utf8').trim().split('\n').map(JSON.parse);
    const rows = result.filter(row => row.eventType === 'rag_qa');
    assert.equal(rows.length, questions.length);
    for (const row of rows) console.log(JSON.stringify(row));
    assert(rows.every(row => row.modelAnswer && row.modelVersion), 'Some questions did not reach real model generation');
    assert(requests.every(url=>url.startsWith(base+'/')), 'Offline generation attempted an external request');
  } finally {
    await context?.close();
    await new Promise(resolve=>server.close(resolve));
    const resolved = fs.realpathSync(profile);
    if (path.dirname(resolved) === temporaryRoot && /^pocketkb-rag-[a-z0-9]+$/i.test(path.basename(resolved))) {
      fs.rmSync(resolved, { recursive:true, maxRetries:2, force:true });
    }
  }
}

main().catch(error => { console.error(error); process.exitCode=1; });
