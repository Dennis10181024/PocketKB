'use strict';

// Local QA imports already-downloaded bytes into a fresh Chrome profile.
// Production users download the same artifact through the app's confirmation.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { serve } = require('./play-server');
const { finishChoiceCoach } = require('../web-pwa/test-choice-coach');
const suite = require('../web-pwa/kb/coach-vectors.json').filter(row => row.kind);
const firePack = require('../web-pwa/scenarios/choice/fire-dorm.json');
const { cases } = require('../web-pwa/scenarios/choice/test-vectors.json').scenarios.find(row => row.file === 'fire-dorm.json');

const artifact = process.argv[2];
const fullSuite = process.argv.includes('--coach-suite');
const requested = process.argv.slice(3).filter(arg => arg !== '--coach-suite');
const questions = requested.length ? requested : [
  '為什麼火災時不能躲浴室？',
  '為什麼火災時不能搭電梯？',
  '受困時打 119 要說哪些資訊？',
  '火災受困時，可以怎麼從窗邊求救？',
  '樓梯或門外有濃煙時，我應該怎麼辦？',
  ...(!fullSuite ? ['手機快沒電時要做甚麼'] : [])
];

async function withOfflineGemma(artifact, {checkGpu = true}, work) {
  const after = process.env.POCKETKB_GPU_READY_AFTER;
  if (after && (!Number.isFinite(Date.parse(after)) || Date.now() < Date.parse(after)))
    throw new Error('尚未達到允許啟動 WebGPU 的時間');
  if (checkGpu && process.env.POCKETKB_GPU_EVALUATION_FINISHED !== '1')
    throw new Error('請在原 GPU 評測確定結束後，才啟用真實 Gemma 驗收');
  const startedAt = new Date().toISOString();
  if (!artifact || fs.statSync(artifact).size !== 2008432640) throw new Error('需要官方固定版本的 Web .litertlm 路徑');
  const { server } = serve({ port: 0 });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const base = 'http://127.0.0.1:'+server.address().port;
  const temporaryRoot = fs.realpathSync(os.tmpdir());
  const profile = fs.mkdtempSync(path.join(temporaryRoot, 'pocketkb-rag-'));
  let context;
  try {
    const { chromium } = require(process.env.POCKETKB_PLAYWRIGHT_MODULE || 'playwright');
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
    await page.evaluate(() => {
      const model = globalThis.PocketRagWebModel;
      globalThis.liveModelJobs = 0;
      for (const name of ['prepare', 'generate']) {
        const original = model[name];
        model[name] = async (...args) => {
          globalThis.liveModelJobs++;
          try { return await original(...args); }
          finally { globalThis.liveModelJobs--; }
        };
      }
    });
    const result=await work(page);
    assert(requests.every(url=>url.startsWith(base+'/')), 'Offline generation attempted an external request');
    return {startedAt,finishedAt:new Date().toISOString(),...result};
  } finally {
    await context?.close();
    await new Promise(resolve => server.close(resolve));
    const resolved = fs.realpathSync(profile);
    if (path.dirname(resolved) === temporaryRoot && /^pocketkb-rag-[a-z0-9]+$/i.test(path.basename(resolved))) {
      fs.rmSync(resolved, { recursive:true, maxRetries:2, force:true });
    }
  }
}

async function main() {
  const result=await withOfflineGemma(artifact,{checkGpu:fullSuite},async page=>{
    async function runDrill(kind) {
      const selected = suite.filter(row => row.kind === kind);
      await page.locator('[data-choice-pack="drill_fire_dorm"]').click();
      await page.locator('#choice-start').click();
      const captured = new Set();
      for (let i=0;i<18;i++) {
        await page.locator('#choice-question, .choice-rag').first().waitFor();
        if (await page.locator('.choice-rag').count()) break;
        const reveal = page.locator('#choice-reveal');
        if (await reveal.count()) await reveal.click();
        const pageDecisionOptions = new Set(await page.locator('[data-choice-option]').evaluateAll(buttons => buttons.map(button => button.dataset.choiceOption)));
        const row = selected.find(item => !captured.has(item.decisionId) &&
          pageDecisionOptions.has(item.optionId));
        const option = row?.optionId ?? cases.find(item => item.id === 'all-correct').choices.find(id => pageDecisionOptions.has(id))
          ?? (pageDecisionOptions.has('reply_on_second_call') ? 'reply_on_second_call' : null);
        assert(option, 'No fixture option for '+[...pageDecisionOptions]);
        await page.locator('[data-choice-option="'+option+'"]').click();
        if (row) captured.add(row.decisionId);
        await finishChoiceCoach(page,row?.reason,row?async()=>{
          const decision=firePack.decisions.find(item=>item.id===row.decisionId);
          const correct=decision.options.find(item=>item.class==='correct');
          const generated=await page.locator('.choice-coach-source').innerText()==='本地模型';
          const alternative=page.locator('#choice-coach-safer-option');
          if(correct.id!==option && (generated || await alternative.count())) assert((await alternative.innerText()).includes(correct.text));
          else assert.equal(await alternative.count(),0);
        }:undefined);
      }
      await page.locator('.choice-rag').waitFor();
      if (kind) assert.equal(captured.size,4,kind);
    }
    function getRows() {
      return (async()=>{
        const download = page.waitForEvent('download');
        await page.locator('#choice-export').click();
        return fs.readFileSync(await (await download).path(),'utf8').trim().split(/\r?\n/).map(JSON.parse);
      })();
    }
    const qaRows=[], coachRows=[], lateRows=[];
    for (const [index,kind] of (fullSuite ? ['right_right','right_wrong','wrong_reasonable','wrong_wrong'] : [null]).entries()) {
      await runDrill(kind);
      if (!index) for (const question of questions) {
        await page.locator('#choice-rag-question').fill(question);
        await page.locator('#choice-rag-form button[type=submit]').click();
        await page.getByText(/查詢完成，耗時/).waitFor({timeout:110000});
        console.error('已完成問答：'+question);
      }
      await page.waitForFunction(() => globalThis.liveModelJobs === 0,{},{timeout:90000});
      let rows = await getRows();
      // A timed-out UI response is exported immediately. Its model completion gets a later row.
      for (let poll=0;poll<10&&rows.filter(r=>r.eventType==='coach_feedback_late').length<
        rows.filter(r=>r.eventType==='coach_feedback'&&r.validation==='timeout').length;poll++) {
        await new Promise(resolve=>setTimeout(resolve,250));
        rows=await getRows();
      }
      qaRows.push(...rows.filter(row=>row.eventType==='rag_qa'));
      if (kind) {
        coachRows.push(...rows.filter(row=>row.eventType==='coach_feedback'&&row.keyDecision).map(row=>({...row,kind})));
        lateRows.push(...rows.filter(row=>row.eventType==='coach_feedback_late').map(row=>({...row,kind})));
      }
      await page.locator('#choice-reset').click();
      console.error('已完成宿舍火災：'+(kind??'問答'));
    }
    assert.equal(qaRows.length,questions.length);
    if (fullSuite) assert.equal(coachRows.length,16);
    assert(qaRows.every(row=>row.modelAnswer&&row.modelVersion),'Some questions did not reach real model generation');
    return {qa:qaRows,coach:coachRows,late:lateRows};
  });
  console.log(JSON.stringify(result));
}

module.exports={withOfflineGemma};
if(require.main===module)main().catch(error => { console.error(error); process.exitCode=1; });
