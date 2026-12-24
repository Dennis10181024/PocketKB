'use strict';
const assert=require('node:assert/strict');
const {finishChoiceCoach}=require('./test-choice-coach');
const {chromium}=require(process.env.POCKETKB_PLAYWRIGHT_MODULE||'playwright');
const {createServer}=require('../online-coach/server');
const {ConversationCoach}=require('../online-coach/coach');
const vectors=require('./scenarios/choice/test-vectors.json');

async function main(){
  const server=createServer(new ConversationCoach({ready:false,generate(){throw Error('Unexpected provider call');}}));
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  let browser;
  try{
    browser=await chromium.launch({executablePath:process.env.POCKETKB_CHROME||
      'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true,args:['--disable-gpu']});
    const context=await browser.newContext({viewport:{width:375,height:812}});
    const page=await context.newPage();
    const pageErrors=[], api=[];
    page.on('pageerror',error=>pageErrors.push(error.message));
    page.on('request',request=>{if(new URL(request.url()).pathname.startsWith('/api/'))api.push(request.url());});
    const base='http://127.0.0.1:'+server.address().port;
    const open=async id=>{
      await page.locator('[data-choice-pack="'+id+'"]').click();
      await page.getByText('演練中可能出現受傷的結果，你可以隨時停止。',{exact:true}).waitFor();
      await page.locator('#choice-start').click();
      await page.locator('#choice-reveal').click();
      await page.locator('.choice-option[data-choice-option]').first().waitFor();
    };
    const play=async(file,id)=>{
      const run=vectors.scenarios.find(row=>row.file===file).cases.find(row=>row.id===id);
      for(const option of run.choices){
        const ready=page.locator('#choice-reveal');
        if(await ready.count())await ready.click();
        await page.locator('[data-choice-option="'+option+'"]').click();
        await finishChoiceCoach(page);
      }
    };
    await page.goto(base+'/');
    await page.locator('[data-choice-pack]').nth(1).waitFor();
    assert.equal(await page.locator('[data-choice-pack]').count(),9);
    assert.equal(await page.getByRole('heading',{name:'自主練習'}).count(),1);
    assert.match(await page.locator('[data-choice-pack="flood_low_home_draft"]').innerText(), /待審查/);
    assert.equal(await page.locator('a[href*="?scenario="]').count(),0);
    await page.getByText('演練設定',{exact:true}).click();
    await page.getByLabel('顯示舊版對話劇本').check();
    assert.equal(await page.locator('a[href*="?scenario="]').count(),4);
    await page.getByLabel('顯示舊版對話劇本').uncheck();
    assert.equal(await page.locator('a[href*="?scenario="]').count(),0);
    if(await page.getByLabel('顯示草稿情境').count()){
      await page.getByLabel('顯示草稿情境').check();
      await page.locator('[data-choice-pack="metro_attack_draft"]').click();
      await page.getByText(/包含突發攻擊/).waitFor();
      await page.getByRole('button',{name:'跳過此情境'}).click();
      await page.getByText('演練設定',{exact:true}).click();
      await page.getByLabel('顯示草稿情境').uncheck();
      assert.equal(await page.locator('[data-choice-pack]').count(),5);
      await page.getByLabel('顯示草稿情境').check();
      assert.equal(await page.locator('[data-choice-pack]').count(),9);
    }
    await page.evaluate(()=>navigator.serviceWorker.ready.then(()=>undefined));
    await page.waitForFunction(()=>Boolean(navigator.serviceWorker.controller));
    await context.setOffline(true);
    await page.reload();
    await open('drill_fire_dorm');
    const options=await page.locator('[data-choice-option]').allTextContents();
    const before=await page.locator('#choice-question + p').innerText();
    await page.locator('#choice-observe').click();
    assert.match(await page.locator('.choice-inspection').innerText(),/房門還開著一條縫/);
    await page.locator('#choice-ask').click();
    assert.match(await page.locator('.choice-inspection').innerText(),/小岑/);
    assert.deepEqual(await page.locator('[data-choice-option]').allTextContents(),options);
    assert.equal(await page.locator('#choice-question + p').innerText(),before);
    for(const width of [320,375,812]){
      await page.setViewportSize({width,height:812});
      assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
      assert.ok((await page.locator('[data-choice-option]').first().boundingBox()).height>=48);
    }
    await page.getByText(/消防隊是不是已經知道了/).waitFor();
    assert.equal(await page.locator('[data-episode]').count(),0);
    const beforeFatal=await page.locator('#choice-question + p').innerText();
    await page.locator('[data-choice-option="elevator"]').click();
    assert.equal(await page.locator('#choice-coach-skip').count(),0);
    await page.locator('#choice-coach-reason').fill('煙，…。');
    await page.getByRole('button',{name:'送出理由'}).click();
    await page.getByText('請用一句話說說你的想法').waitFor();
    assert.equal(await page.locator('#choice-question + p').innerText(),beforeFatal);
    await page.locator('#choice-coach-reason').fill('電梯燈還亮著，我想快點離開。');
    await page.getByRole('button',{name:'送出理由'}).click();
    await page.locator('[data-reflect="close_warn"]').click();
    await page.getByText('固定回饋',{exact:true}).waitFor();
    const episode=page.locator('[data-episode="door"]');
    await episode.locator('[data-path="1"]').click();
    assert.match(await episode.innerText(),/可能的代價/);
    await episode.locator('[data-path="0"]').click();
    assert.match(await episode.innerText(),/這樣做的效果/);
    assert.equal(await page.locator('#choice-question + p').innerText(),beforeFatal);
    assert.equal(await page.locator('#choice-question + p').innerText(),beforeFatal);
    await page.locator('#choice-coach-continue').click();
    for (const id of ['elevator_d1_ok','elevator_d2_risk']) {
      await page.locator('#choice-reveal').click();
      await page.locator('[data-choice-option="'+id+'"]').click();
      await finishChoiceCoach(page);
    }
    assert.match(await page.locator('#choice-heading').innerText(),/受困電梯/);
    assert.match(await page.locator('.choice-grade').innerText(),/重傷/);
    assert.match(await page.locator('[aria-labelledby="choice-score-title"]').innerText(),/8 \/ 100/);
    assert.equal(await page.locator('.choice-review ol li').count(),2);
    await page.getByText(/電梯燈還亮著，我想快點離開/).waitFor();
    await page.getByText('計分明細',{exact:true}).click();
    await page.getByText(/決策品質 0 \/ 60/).waitFor();
    await page.getByText(/受困應變 7\.5 \/ 15/).waitFor();
    await page.getByText(/致命路線總分上限 40 分/).waitFor();
    const rag = page.locator('.choice-rag');
    await rag.getByRole('button',{name:'為什麼火災時不能搭電梯？'}).click();
    await rag.getByText(/以下為原始資料/).waitFor();
    await rag.getByRole('link',{name:/防火管理手冊/}).waitFor();
    await rag.getByLabel('輸入你的問題').fill('手機快沒電時要做甚麼');
    await rag.getByRole('button',{name:'查詢',exact:true}).click();
    await rag.getByRole('link',{name:/用手機報案先提供所在地點/}).waitFor();
    await page.locator('#choice-retry').click();
    assert.equal(await page.locator('#choice-question + p').innerText(),beforeFatal);
    await play('fire-dorm.json','all-correct');
    assert.match(await page.locator('#choice-heading').innerText(),/獲救/);
    assert.match(await page.locator('.choice-grade').innerText(),/無傷/);
    await page.getByRole('heading',{name:'做對的決定'}).waitFor();
    await page.getByText('首次分數 8 → 重來後分數 100',{exact:true}).waitFor();
    assert.equal(await page.getByRole('heading',{name:'錯誤逐條解析'}).count(),0);
    assert.equal(await page.getByRole('heading',{name:'關鍵轉折',exact:true}).count(),0);
    await page.locator('#choice-transfer').selectOption('rental');
    await page.locator('[data-transfer-option="exit"]').click();
    assert.match(await page.locator('[role="status"]').last().innerText(),/先判斷路線/);
    await page.locator('#choice-kb').click();
    assert.equal(await page.locator('#searchInput').inputValue(),'濃煙');
    await page.getByRole('button',{name:'演練',exact:true}).click();
    await page.locator('#choice-reset').click();
    await open('drill_fire_dorm');
    const fire=vectors.scenarios.find(bundle=>bundle.file==='fire-dorm.json');
    const rescue=fire.cases.find(row=>row.id==='second-rescue-call');
    for(const optionId of rescue.choices.slice(0,-3)){
      const reveal=page.locator('#choice-reveal');
      if(await reveal.count())await reveal.click();
      await page.locator('[data-choice-option="'+optionId+'"]').click();
      await finishChoiceCoach(page);
    }
    await page.locator('#choice-reveal').click();
    await page.locator('[data-choice-option="stay_still"]').click();
    await finishChoiceCoach(page);
    await page.locator('#choice-reveal').click();
    await page.locator('[data-choice-option="pack_rescuer"]').click();
    await finishChoiceCoach(page);
    await page.getByText(/消防員再次喊/).waitFor();
    assert.equal(await page.locator('[data-choice-option="pack_rescuer"]').count(),0);
    await page.locator('#choice-reveal').click();
    await page.locator('[data-choice-option="reply_on_second_call"]').click();
    await finishChoiceCoach(page);
    await page.getByRole('heading',{name:'延誤後獲救'}).waitFor();
    const waitReview=page.locator('.choice-review li').filter({hasText:'留在房內辨認救援訊號'}).first();
    assert.match(await waitReview.innerText(),/可以同時留意門外的聲音/);
    assert.doesNotMatch(await waitReview.innerText(),/沒有維持關門/);
    await page.locator('#choice-reset').click();
    await open('flood_low_home_draft');
    await play('flood-low-home-draft.json','all-correct');
    await page.locator('.choice-rag [data-rag-suggest]').first().click();
    await page.locator('#choice-rag-results a').first().waitFor();
    assert.match(await page.locator('#choice-rag-results').innerText(),/乾燥/);
    await page.locator('#choice-reset').click();
    await open('earthquake_school');
    await play('earthquake-school.json','reckless');
    await page.locator('.choice-rag [data-rag-suggest]').first().click();
    await page.locator('#choice-rag-results a').first().waitFor();
    assert.match(await page.locator('.choice-grade').innerText(),/中度傷勢・需送醫/);
    for(const line of ['手臂擦傷','小腿撞傷','腳踝扭傷','小維｜手腕受傷'])
      assert.ok((await page.locator('.choice-drill').innerText()).includes(line));
    await page.locator('#choice-reset').click();
    await page.getByText('演練設定',{exact:true}).click();
    assert.equal(await page.getByLabel('非關鍵題詢問理由（可略過）').isChecked(),true);
    await page.getByLabel('正式實驗模式',{exact:true}).check();
    assert.equal(await page.getByLabel('非關鍵題詢問理由（可略過）').isChecked(),false);
    await page.getByLabel('顯示逃生評分',{exact:true}).uncheck();
    assert.equal(await page.locator('[data-choice-pack]').count(),3);
    await open('drill_fire_dorm');
    await play('fire-dorm.json','fatal');
    assert.equal(await page.locator('.choice-rag').count(),0);
    assert.equal(await page.locator('#choice-kb').count(),0);
    assert.equal(await page.locator('#choice-score-title').count(),0);
    const download=page.waitForEvent('download');
    await page.locator('#choice-export').click();
    const log=await (await download).createReadStream();
    const chunks=[];
    for await (const chunk of log)chunks.push(chunk);
    const records=Buffer.concat(chunks).toString('utf8').trim().split('\n').map(JSON.parse);
    assert.equal(records.find(record=>record.score).score.total,0);
    assert.equal(records.find(record=>record.score).score.descent.points,0);
    await page.getByText('請從關鍵決定再試一次，練習走到安全結局。').waitFor();
    await page.locator('#choice-retry').click();
    await play('fire-dorm.json','fatal');
    assert.equal(await page.locator('#choice-retry').count(),0);
    await page.locator('#choice-reset').click();
    await page.getByText('演練設定',{exact:true}).click();
    assert.equal(await page.getByLabel('非關鍵題詢問理由（可略過）').isChecked(),false);
    await page.evaluate(()=>{
      PocketRagWebModel.prepare=async()=> 'ready';
      PocketRagWebModel.generate=async(prompt)=>{
        if(prompt.includes('反思問題')) {
          await new Promise(resolve=>setTimeout(resolve,250));
          return {text:'電梯還有燈就能確定它可以到一樓嗎？',ttftMs:120,tokensPerSecond:15};
        }
        await new Promise(resolve=>setTimeout(resolve,8600));
        return {text:'你看到走廊的煙，這是重要的判斷線索。',ttftMs:8100,tokensPerSecond:12};
      };
    });
    await open('drill_fire_dorm');
    await page.locator('[data-choice-option="elevator"]').click();
    // Simulate two hidden periods without sleeping. Elapsed wall time jumps by 25 seconds.
    await page.evaluate(()=>{
      const origin=performance.now.bind(performance);
      let offset=0;
      Object.defineProperty(performance,'now',{configurable:true,value:()=>origin()+offset});
      for(const ms of [15000,10000]){
        Object.defineProperty(document,'hidden',{configurable:true,value:true});
        document.dispatchEvent(new Event('visibilitychange'));
        offset+=ms;
        delete document.hidden;
        document.dispatchEvent(new Event('visibilitychange'));
      }
    });
    await page.locator('#choice-coach-reason').fill('我看到電梯還有燈。');
    await page.getByRole('button',{name:'送出理由'}).click();
    await page.getByText('教練追問 · 本地 Gemma',{exact:true}).waitFor();
    await page.locator('[data-reflect="close_warn"]').click();
    await page.getByText('固定回饋',{exact:true}).waitFor({timeout:11000});
    const stableReply=await page.locator('#choice-coach-reply').innerText();
    await new Promise(resolve=>setTimeout(resolve,850));
    assert.equal(await page.locator('#choice-coach-reply').innerText(),stableReply);
    await page.locator('#choice-coach-continue').click();
    await page.locator('#choice-reveal').click();
    await page.locator('[data-choice-option="elevator_d1_risk"]').click();
    assert.equal(await page.locator('#choice-coach-reason').count(),1);
    await finishChoiceCoach(page);
    await page.locator('#choice-reveal').click();
    await page.locator('[data-choice-option="elevator_d2_risk"]').click();
    await finishChoiceCoach(page);
    const lateDownload=page.waitForEvent('download');
    await page.locator('#choice-export').click();
    const lateLog=await (await lateDownload).createReadStream();
    const lateChunks=[];
    for await(const chunk of lateLog)lateChunks.push(chunk);
    const lateRecords=Buffer.concat(lateChunks).toString('utf8').trim().split('\n').map(JSON.parse);
    const timed=lateRecords.find(row=>row.eventType==='coach_feedback'&&row.validation==='timeout');
    const late=lateRecords.find(row=>row.eventType==='coach_feedback_late');
    assert.ok(timed?.fallback);
    assert.ok(timed.reasonTimeMs>=0 && timed.reasonTimeMs<25000);
    assert.equal(late?.requestId,timed.requestId);
    assert.equal(late?.response,stableReply);
    assert.equal(late?.modelAnswer,'你看到走廊的煙，這是重要的判斷線索。');
    assert.equal(timed.reflection.correct,true);
    assert.equal(timed.reflection.source,'model');
    assert.equal(timed.reflection.question,'電梯還有燈就能確定它可以到一樓嗎？');
    assert.notEqual(timed.reflection.requestId,timed.requestId);
    assert.equal(timed.optionId,'elevator');
    assert.deepEqual(pageErrors,[]);
    assert.deepEqual(api,[]);
    console.log('PASS choice PWA: mobile widths, legacy toggle, offline cold reload, observe, ask, fatal, retry, rescue, injuries, no API');
  }finally{
    await browser?.close();
    server.close();
  }
}
main().catch(error=>{console.error(error);process.exitCode=1;});
