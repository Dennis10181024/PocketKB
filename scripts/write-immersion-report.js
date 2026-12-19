'use strict';

const fs = require('node:fs');
const { execFileSync } = require('node:child_process');
const root = '../web-pwa/scenarios/choice/';
const manifest = require(root+'manifest.json');
const vectors = require(root+'test-vectors.json');
const { optionAudit } = require('../online-coach/test/step51b-report');
const { createRuntime } = require('../web-pwa/choice-runtime');
const baseline = '256aaac';
const cell = value => String(value).replaceAll('|','｜').replaceAll('\n','<br>');
const klass = { correct:'正確', risk_or_delay:'危險或延誤', misconception:'迷思', partial:'不完整' };
const hazards = {
  fire:'火災',
  earthquake:'地震',
  flood:'颱風洪水',
  manmade:'人為災難',
  earthquake_fire:'複合災害',
};
const expectedTime = {
  fire:'8–10 分鐘',
  earthquake:'8–10 分鐘',
  flood:'8–10 分鐘',
  manmade:'約 8–10 分鐘',
  earthquake_fire:'約 8–10 分鐘',
};
const write = [];

function replay(pack, row) {
  const runtime = createRuntime(pack, {random:()=>.41});
  const ses = runtime.start();
  const transcript = [];
  let view = runtime.snapshot(ses);
  transcript.push('| '+[0,'開場',view.lines.join('<br>')].map(cell).join(' | ')+' |');
  for(const [index,optionId] of row.choices.entries()){
    const option=view.decision.options.find(o=>o.id===optionId);
    const prompt=view.decision.prompt;
    view=runtime.submitChoice(ses,{decisionId:view.decision.id,optionId,revision:view.revision,inputId:'report-'+index});
    transcript.push('| '+[index+1,prompt+'<br>「'+option.text+'」',view.lines.join('<br>')].map(cell).join(' | ')+' |');
  }
  return {transcript,view,review:runtime.debrief(ses),records:runtime.records(ses)};
}

write.push('# 方案 B 沉浸演練與計畫書對齊報告','',
  '**草稿，待人工審查。** 本報告以版本化資料重播，沒有招募受試者或量測真人完成時間。OpenAI API 呼叫 0 次。',
  '', '## 五大災種與系統交付','',
  '| 五大災種 | 情境 | 選單分類 | 估計單場 |','| --- | --- | --- | --- |');
const selected = manifest.packs.filter(entry=>entry.status!=='draft').map(entry=>({
  entry,pack:require(root+entry.file),tests:vectors.scenarios.find(test=>test.file===entry.file),
}));
for(const {pack} of selected)write.push('| '+[hazards[pack.meta.hazard],pack.meta.title,
  pack.meta.status==='practice_review'?'自主練習，待專家審查':'正式實驗候選，待人工審查',expectedTime[pack.meta.hazard]].join(' | ')+' |');
write.push('','估計包含情境閱讀、7–8 次主要決策、作答緩衝與回顧。實際節奏待前導試測。致命分支最多兩個額外決策，主線提前結束。',
  '', '## 主實驗時間預算','',
  '| 階段 | 分鐘 |','| --- | ---: |',
  '| 同意、提醒與操作示範 | 4 |','| 前測 | 10 |','| 三個情境、回顧與必要重試 | 33 |',
  '| 後測 | 10 |','| 結束說明 | 3 |','| 合計 | 60 |','',
  '採單組前後測，估計招募 30–50 人。三個正式情境依流程文件輪換。知識題包含 20 道選擇題及 3 道跨場所短答，GSE 與 KSA 另記分。主動對照與第 7 天測驗列為加強方案。',
  '', '## RQ1 評估工具','',
  '同一套 50 題使用手機 Gemma 4 E2B 量化模型與桌面未量化參考模型重跑。離線工具輸出 ROUGE-L、BLEU 與人工事實標註表。Android 開發者設定可匯出 CSV，含原生首字延遲、生成速度及可取得的記憶體指標。門檻為 ROUGE-L > 0.70、BLEU > 0.50、≥ 8 tokens/s、TTFT < 3 秒、RAM < 8 GB。兩端真實模型成果待實機。',
  '', '[研究流程](experiment/PROCEDURE_DRAFT.md) · [RQ1 評估計畫](RQ1_EVAL_PLAN.md) · [音效授權](ASSET_LICENSES.md)','',
  '## 下坡路線與研究紀錄','',
  '致命選項當回合計入致命錯誤。後續兩個決策可改善受困結局，無法回到最佳路徑。重來從選擇前的狀態開始，維持場次 ID，另記 attempt。緩衝結束寫入 `bufferEndedAtMs`，作答時間自選項顯示起計，扣除在背景的時間。遷移題記錄場所、選項與判定。',
  '',
  '急救嚴重度與救援時程屬模擬設定，待人工審查。乾側、通訊設備與位置依該分支的已知情境設計。濕布不視為能抵擋或過濾火場毒氣。',
  '', '[消防署火場避難](https://www.nfa.gov.tw/pro/index.php?article_id=5720&code=list&flag=detail&ids=113) · [花蓮縣消防局電梯受困通報](https://www.hlcfd.gov.tw/News_Content.aspx?n=5624&s=104953) · [臺北捷運列車安全設備](https://www.metro.taipei/cp.aspx?n=C4B618682DB27979&s=7AB21391531CA32D)');

for(const {entry,pack,tests} of selected){
  const old=JSON.parse(execFileSync('git',['show',baseline+':web-pwa/scenarios/choice/'+entry.file],{encoding:'utf8'}));
  const safe=replay(pack,tests.cases.find(row=>row.id==='all-correct'));
  const fatal=replay(pack,tests.cases.find(row=>row.id==='downhill-assisted'));
  const options=optionAudit([pack]);
  const total=options.length;
  const count=key=>options.filter(row=>row[key]).length;
  const rate=key=>count(key)+'／'+total+'（'+(100*count(key)/total).toFixed(1)+'%）';
  const avg=items=>items.reduce((sum,item)=>sum+item.actions,0)/items.length;
  const flat=options.flatMap(row=>row.options);
  const delta=Math.abs(avg(flat.filter(item=>item.class==='correct'))-avg(flat.filter(item=>item.class!=='correct')));
  write.push('', '## '+pack.meta.title,'', '### 兩種開場','', ...pack.presentation.narration[pack.initial.openingNarration].map(line=>'> '+line),
    '', '### 選項及盲測線索','',
    '最長為正確 '+rate('lengthBias')+'，最短為正確 '+rate('shortestBias')+
    '，動作最多為正確 '+rate('actionBias')+'，動作最少為正確 '+rate('fewestActionBias')+'。正誤平均動作數差 '+delta.toFixed(2)+'。',
    '', '| 題目 ID | 選項 | 判定 | 可見動作 | 語氣 | 字數 | 採用 ID |','| --- | --- | --- | ---: | --- | ---: | --- |');
  for(const decision of options)for(const option of decision.options)write.push('| '+[
    decision.id,option.text,klass[option.class],option.actions,option.tone,option.length,option.steps.map(step=>step.id).join('、'),
  ].map(cell).join(' | ')+' |');
  for(const [label,run] of [['全對',safe],['選到致命動作，再完成兩個減害決策',fatal]]) {
    write.push('', '### '+label, '', '| 回合 | 情境與選擇 | 畫面旁白 |','| ---: | --- | --- |',...run.transcript,
      '', '**結果**　'+run.review.result+' '+run.review.summary);
    if(run.review.bestJudgment)write.push('','**本場最關鍵的正確判斷**　'+run.review.bestJudgment.optionText+' '+run.review.bestJudgment.why);
    if(run.review.turning)write.push('','**關鍵轉折**　'+run.review.turning.optionText+' → '+run.review.turning.outcome+' → '+run.review.turning.tip);
    if(run.review.copingWhy)write.push('','**心理因應**　'+run.review.copingWhy);
    if(run.review.companion)write.push('','> '+run.review.companion);
    if(run.review.downhillGood?.length)write.push('','**受困後做對的事**　'+run.review.downhillGood.join('／'));
    write.push('',run.review.sources.map(source=>'['+source.title+']('+source.url+')').join(' · '));
  }
  write.push('', '### 新舊旁白對照','', '| 段落 | 舊版 | 本版 |','| --- | --- | --- |');
  const samples=[old.initial.openingNarration, ...old.beats.filter(row=>!row.hidden).slice(0,2).map(row=>row.normal.narration)];
  for(const id of samples)write.push('| '+[id,old.presentation.narration[id][0],pack.presentation.narration[id][0]].map(cell).join(' | ')+' |');
}

fs.writeFileSync('docs/IMMERSION_REPORT.md','\ufeff'+write.join('\n')+'\n','utf8');
