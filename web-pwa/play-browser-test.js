'use strict';
const assert = require('node:assert/strict');
const { mkdir, readFile } = require('node:fs/promises');
const path = require('node:path');
const { chromium } = require(process.env.POCKETKB_PLAYWRIGHT_MODULE || 'playwright');
const { serve, lanAddresses } = require('../scripts/play-server');
const { scenarios } = require('./scenarios/choice/test-vectors.json');
const { packs } = require('./scenarios/choice/manifest.json');
const { finishChoiceCoach } = require('./test-choice-coach');

async function test() {
  const { server } = serve({ lan: lanAddresses().length > 0 });
  await new Promise(resolve => server.listen(0, lanAddresses().length ? '0.0.0.0' : '127.0.0.1', resolve));
  const base = 'http://127.0.0.1:' + server.address().port;
  const endpoint = base + '/play.html';
  let browser;
  try {
    browser = await chromium.launch({
      executablePath: process.env.POCKETKB_CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe',
      args: ['--no-proxy-server', '--disable-gpu'], headless: true
    });
    if (process.argv.includes('--icons')) {
      const page = await browser.newPage();
      const svg = await readFile(path.join(__dirname, 'icon.svg'), 'utf8');
      await page.setContent('<style>html,body{margin:0;background:#172438}svg{width:100vw;display:block}</style>' + svg);
      for (const size of [192, 512]) {
        await page.setViewportSize({ width: size, height: size });
        await page.screenshot({ path: path.join(__dirname, 'play-icon-' + size + '.png') });
      }
      await page.close();
    }
    const context = await browser.newContext({
      viewport: { width: 402, height: 874 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true
    });
    const page = await context.newPage();
    const errors = [], api = [];
    page.on('pageerror', error => errors.push(error.message));
    page.on('request', request => {
      if (new URL(request.url()).pathname.startsWith('/api/')) api.push(request.url());
    });
    const artifacts = path.resolve(__dirname, '../docs/ios-web-screens');
    if (process.argv.includes('--screens')) await mkdir(artifacts, { recursive: true });
    async function capture(name) {
      assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), 402);
      assert.ok(await page.locator('.choice-drill button').evaluateAll(buttons => buttons.every(button =>
        parseFloat(getComputedStyle(button).fontSize) >= 16 && button.getBoundingClientRect().height >= 48
      )));
      if (process.argv.includes('--screens')) {
        await page.screenshot({ path: path.join(artifacts, name + '.png'), fullPage: true, animations: 'disabled' });
      }
    }
    await page.goto(endpoint);
    await page.waitForFunction(() => document.querySelector('#play-connectivity').textContent === '可離線遊玩');
    const install = await page.evaluate(async () => (await fetch('./play.webmanifest')).json());
    assert.equal(install.display, 'standalone');
    assert.equal(install.start_url, './play.html');
    assert.equal(await page.locator('#choice-legacy').count(), 0);
    await capture('01-情境清單');
    await context.setOffline(true);
    await page.reload();
    await page.locator('[data-choice-pack="earthquake_school"]').tap();
    await capture('02-內容提醒');
    await page.locator('#choice-start').tap();
    await page.locator('#choice-reveal').tap();
    await page.locator('[data-choice-option]').first().waitFor();
    await capture('03-離線作答');
    const run = scenarios.find(row => row.file === 'earthquake-school.json').cases.find(row => row.id === 'reckless');
    for (const option of run.choices) {
      const ready = page.locator('#choice-reveal');
      if (await ready.count()) await ready.tap();
      await page.locator('[data-choice-option="' + option + '"]').tap();
      await finishChoiceCoach(page);
    }
    await capture('04-結局與回顧');
    assert.match(await page.locator('#play-root').innerText(), /傷勢清單/);
    const downloadStarted = page.waitForEvent('download');
    await page.locator('#choice-export').tap();
    const download = await downloadStarted;
    assert.match(download.suggestedFilename(), /^PocketKB-.+\.jsonl$/);
    const log = (await readFile(await download.path(), 'utf8')).trim().split('\n').map(JSON.parse);
    assert.equal(log[0].eventType, 'start');
    const feedback = log.filter(row => row.eventType === 'coach_feedback');
    const choices = log.slice(1).filter(row => row.eventType !== 'coach_feedback');
    assert.deepEqual(feedback.map(row => row.optionId), run.choices);
    assert.deepEqual(choices.map(row => row.optionId), run.choices);
    assert.ok(choices.every(row => Number.isInteger(row.bufferEndedAtMs) && row.responseTimeMs >= 0));
    assert.ok(log.at(-1).ending);
    await page.locator('#choice-retry').tap();
    await page.getByText('停止演練', { exact: true }).tap();
    const stopped = page.waitForEvent('download');
    await page.locator('#choice-exit-export').tap();
    const ended = (await readFile(await (await stopped).path(), 'utf8')).trim().split('\n').map(JSON.parse);
    assert.equal(ended.at(-2).eventType, 'retry');
    assert.equal(ended.at(-1).ending, 'EXITED');
    await page.setViewportSize({ width: 320, height: 720 });
    await page.getByText('閱讀設定', { exact: true }).tap();
    await page.getByLabel('文字大小').selectOption('extra');
    await page.getByLabel('高對比').check();
    await page.reload();
    const drill = page.locator('#view-drill');
    await drill.waitFor();
    assert.equal(await drill.getAttribute('data-reading-size'), 'extra');
    assert.equal(await drill.getAttribute('data-high-contrast'), 'true');
    assert.equal(await drill.evaluate(node => getComputedStyle(node).backgroundColor), 'rgb(0, 0, 0)');
    assert.ok(await page.locator('[data-choice-pack]').first().evaluate(node => parseFloat(getComputedStyle(node).fontSize) > 16));
    const drafts = packs.filter(pack => pack.status === 'draft');
    assert.match(await page.locator('[data-choice-pack="flood_low_home_draft"]').innerText(), /待審查/);
    for (const pack of drafts) assert.equal(await page.locator('[data-choice-pack="' + pack.id + '"]').count(), 1);
    await page.getByText('演練設定', { exact: true }).tap();
    await page.getByLabel('顯示草稿情境').check();
    for (const pack of drafts) {
      await page.locator('[data-choice-pack="' + pack.id + '"]').tap();
      await page.locator('#choice-start').tap();
      const group = page.getByRole('group', { name: '我面臨什麼決定' });
      await group.waitFor();
      assert.equal(await group.getAttribute('aria-describedby'), 'choice-question-text');
      assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), 320);
      await page.getByText('停止演練', { exact: true }).tap();
      await page.locator('#choice-reset').tap();
    }
    assert.deepEqual(errors, []);
    assert.deepEqual(api, []);
    const privateHost = lanAddresses()[0];
    if (privateHost) {
      const lanPage = await (await browser.newContext({
        viewport:{width:402,height:874},deviceScaleFactor:2,isMobile:true,hasTouch:true
      })).newPage();
      await lanPage.addInitScript(() => Object.defineProperty(navigator, 'gpu', {value:undefined}));
      await lanPage.goto('http://' + privateHost + ':' + server.address().port + '/play.html');
      assert.equal(await lanPage.evaluate(() => window.isSecureContext), false);
      assert.equal(await lanPage.evaluate(() => Boolean(navigator.gpu)), false);
      assert.match(await lanPage.locator('#play-connectivity').innerText(), /保持 Wi-Fi 連線/);
      await lanPage.locator('[data-choice-pack="drill_fire_dorm"]').click();
      await lanPage.locator('#choice-start').click();
      const fallbackScreens=path.resolve(__dirname,'../docs/phone-playtest-screens');
      if(process.argv.includes('--phone-fallback-screens')) await mkdir(fallbackScreens,{recursive:true});
      const {choices}=scenarios.find(row=>row.file==='fire-dorm.json').cases.find(row=>row.id==='all-correct');
      for(const [index,id] of choices.entries()){
        const reveal=lanPage.locator('#choice-reveal');
        if(await reveal.count()) await reveal.tap();
        await lanPage.locator('[data-choice-option="'+id+'"]').tap();
        await finishChoiceCoach(lanPage,undefined,index===0?async()=>{
          const message=lanPage.getByText('此裝置無法執行本地模型，以下為預設回饋',{exact:true});
          await message.waitFor();
          assert.equal(await lanPage.evaluate(()=>document.documentElement.scrollWidth),402);
          if(process.argv.includes('--phone-fallback-screens'))
            await lanPage.locator('.choice-coach').screenshot({path:path.join(fallbackScreens,'lan-coach.png'),animations:'disabled'});
        }:undefined);
      }
      await lanPage.locator('#choice-rag-question').fill('受困時打 119 要說哪些資訊？');
      await lanPage.locator('#choice-rag-form button[type=submit]').tap();
      await lanPage.getByText('此裝置無法執行本地模型，以下為原始資料。',{exact:true}).waitFor();
      const search=lanPage.locator('#choice-rag-results');
      assert.match(await search.innerText(), /現場地址/);
      assert.ok(await search.getByRole('link').count());
      if(process.argv.includes('--phone-fallback-screens'))
        await lanPage.locator('.choice-rag').screenshot({path:path.join(fallbackScreens,'lan-knowledge.png'),animations:'disabled'});
      console.log('PASS plain LAN HTTP, mobile viewport, disabled WebGPU: coach fallback and source excerpts');
    }
    console.log('PASS phone Web 402×874: 16px/48px, content notice, offline reload, ending and review, zero API');
  } finally {
    await browser?.close();
    await new Promise(resolve => server.close(resolve));
  }
}

test().catch(error => { console.error(error); process.exitCode = 1; });
