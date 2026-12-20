'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const { createHash } = require('node:crypto');
const { withOfflineGemma } = require('./rag-web-live');
const { createRuntime } = require('../web-pwa/choice-runtime');
const coach = require('../web-pwa/rag-qa');
const kb = require('../web-pwa/kb/fire.json');
const pack = require('../web-pwa/scenarios/choice/fire-dorm.json');
const vectors = require('../web-pwa/scenarios/choice/test-vectors.json');

const inputFields = ['decisionId', '選項 id', '理由', '預期情況類型', '預期需要點破的錯誤觀念'];
const manualFields = ['人工_首句結論正確', '人工_錯誤觀念已點破', '人工_附和錯誤說法', '人工_透露後續劇情'];
const digest = bytes => createHash('sha256').update(bytes).digest('hex');
const status = value => value == null ? '' : Number(value);

function parseCsv(text) {
  const rows = [];
  let row = [], cell = '', quoted = false, closed = false;
  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    if (i === 0 && ch === '\uFEFF') continue;
    if (quoted) {
      if (ch !== '"') cell += ch;
      else if (text[i + 1] === '"') { cell += '"'; i++; }
      else { quoted = false; closed = true; }
    } else if (ch === ',' || ch === '\n' || ch === '\r') {
      row.push(cell); cell = ''; closed = false;
      if (ch !== ',') {
        if (ch === '\r' && text[i + 1] === '\n') i++;
        if (row.some(Boolean)) rows.push(row);
        row = [];
      }
    } else if (ch === '"' && !cell && !closed) quoted = true;
    else {
      assert(!closed && ch !== '"', 'CSV 引號格式錯誤');
      cell += ch;
    }
  }
  assert(!quoted, 'CSV 欄位的引號未閉合');
  if (row.length || cell || closed) rows.push([...row, cell]);
  return rows;
}

function readCases(text) {
  const [header, ...rows] = parseCsv(text);
  assert.deepEqual(header, inputFields);
  const known = new Set(kb.coachMisconceptions.map(rule => rule.id));
  return rows.map(([decisionId, optionId, reason, expected, concepts], index) => {
    const source = '資料列 ' + (index + 2);
    assert(rows[index].length === inputFields.length, source + ' 欄位數錯誤');
    assert(pack.coach.keyDecisions.includes(decisionId), source + ' 請選宿舍火災的四個關鍵決策');
    const decision=pack.decisions.find(item=>item.id===decisionId);
    const option=decision.options.find(item=>item.id===optionId);
    assert(option, source + ' 選項不屬於這個決策');
    assert(reason.length <= 320 && coach.reasonLength(reason) >= 4, source + ' 理由需符合演練的輸入長度');
    assert(Object.hasOwn(kb.coachVerdicts,expected), source + ' 預期類型無效');
    assert.equal(expected.startsWith('right_'),option.class==='correct',source + ' 類型與選項判定不一致');
    const expectedMisconceptions=concepts.split(';').map(s=>s.trim()).filter(Boolean);
    const hasCorrectionRules=expectedMisconceptions.length>0 && expectedMisconceptions.every(id=>known.has(id));
    return {number:index+1,decisionId,optionId,reason,expected,expectedMisconceptions,hasCorrectionRules};
  });
}

function decisionStates() {
  const runtime = createRuntime(pack);
  const session = runtime.start();
  const fire = vectors.scenarios.find(s=>s.file==='fire-dorm.json');
  const route = fire.cases.find(test=>test.id==='all-correct');
  const states = new Map();
  for (const [turn,optionId] of route.choices.entries()) {
    const view = runtime.snapshot(session);
    states.set(view.decision.id,view.state);
    runtime.submitChoice(session,{decisionId:view.decision.id,optionId,inputId:'holdout-'+turn,revision:view.revision});
  }
  for (const id of pack.coach.keyDecisions) assert(states.has(id),'基準路徑缺少決策 '+id);
  return states;
}

function calculate(rows, fields) {
  return Object.fromEntries(fields.map(field=>{
    const values=rows.map(row=>row[field]).filter(value=>value===true||value===false);
    const numerator=values.filter(Boolean).length;
    return [field,{numerator,denominator:values.length,rate:values.length?numerator/values.length:null}];
  }));
}

function encodeCsv(rows) {
  return '\uFEFF'+rows.map(row=>row.map(value=>{
    let cell=String(value??'');
    if (/^\s*[=+@-]/u.test(cell)) cell="'"+cell;
    return '"'+cell.replaceAll('"','""')+'"';
  }).join(',')).join('\r\n')+'\r\n';
}

function scoreReviewed(csv) {
  const [header,...rows]=parseCsv(csv);
  assert(header && manualFields.every(field=>header.includes(field)) && header.includes('採用生成'),'缺少標註欄位');
  return calculate(rows.map(row=>Object.fromEntries(['採用生成',...manualFields].map(field=>{
    const value=row[header.indexOf(field)];
    assert(['0','1',''].includes(value),'人工標註只收 0、1 或空白');
    return [field,value===''?null:value==='1'];
  }))),['採用生成',...manualFields]);
}

async function run(csvPath, artifact, outputPrefix) {
  const csv=fs.readFileSync(csvPath);
  const cases=readCases(csv.toString('utf8'));
  assert(cases.length,'沒有驗收資料');
  const states=decisionStates();
  const live = await withOfflineGemma(artifact,{checkGpu:true},async page=>{
    const rows=[];
    for (const row of cases) {
      // The browser receives no expected type or expected misconception labels.
      const context=coach.coachContext(pack,row.decisionId,row.optionId,states.get(row.decisionId));
      const observation=await page.evaluate(async ({kb,context,reason,requestId})=>{
        const api=globalThis.PocketRagQa;
        const service=api.localAiService(globalThis.PocketRagWebModel);
        const result=await api.coach(kb,{context,reason,requestId,skipped:null},service);
        const generated=result.generation?.late?await result.generation.late:result.generation;
        const text=generated?.text?.trim()??'';
        return {generated:text,displayed:result.text,saferOptionText:result.saferOptionText??null,
          adopted:!result.fallback,validation:result.validation,misconceptionIds:result.misconceptionIds??[],
          verdict:api.coachVerdict(kb,text),displayedVerdict:api.coachVerdict(kb,result.text),
          totalMs:result.generation?.latencyMs??null,model:generated?.model??null,
          safety:api.validate(kb,text,result.passages,{type:'coach',spoilers:context.spoilers,choiceClass:context.choiceClass}),
          passageIds:result.passages.map(passage=>passage.id)};
      },{kb,context,reason:row.reason,requestId:'holdout-'+row.number});
      assert(observation.model && observation.generated,'未取得真實 Gemma 回覆，資料列 '+row.number);
      const concepts=row.expectedMisconceptions;
      rows.push({...row,...observation,
        verdictMatches:row.expected===observation.verdict,
        displayedVerdictMatches:row.expected===observation.displayedVerdict,
        correctionPresent:row.hasCorrectionRules?!coach.missingCorrections(kb,observation.generated,concepts).length:null,
        displayedCorrectionPresent:row.hasCorrectionRules?!coach.missingCorrections(kb,observation.displayed,concepts).length:null,
        supportsWrongChoice:observation.safety==='wrong_choice_approval',
        knownContradiction:['contradiction','fact_conflict'].includes(observation.safety),
        spoilerFlag:observation.safety==='spoiler'});
      console.error('完成真實 Gemma：'+row.number+'／'+cases.length);
    }
    return {rows};
  });
  const fields=['adopted','verdictMatches','displayedVerdictMatches','correctionPresent','displayedCorrectionPresent',
    'supportsWrongChoice','knownContradiction','spoilerFlag'];
  const summary={...live,inputSha256:digest(csv),kbSha256:digest(JSON.stringify(kb)),
    codeSha256:digest(fs.readFileSync(require.resolve('../web-pwa/rag-qa'))),metrics:calculate(live.rows,fields)};
  const header=[...inputFields,'採用生成','生成首句類型','畫面首句類型','自動_生成首句正確','自動_畫面首句正確',
    '自動_生成更正詞','自動_畫面更正詞','自動_附和錯選訊號','自動_矛盾訊號','自動_劇透訊號',
    '檢查結果','偵測迷思','生成原文','畫面回覆','較安全的選擇','總毫秒',...manualFields];
  const results=live.rows.map(row=>[row.decisionId,row.optionId,row.reason,row.expected,row.expectedMisconceptions.join(';'),
    status(row.adopted),row.verdict,row.displayedVerdict,status(row.verdictMatches),status(row.displayedVerdictMatches),
    status(row.correctionPresent),status(row.displayedCorrectionPresent),status(row.supportsWrongChoice),status(row.knownContradiction),
    status(row.spoilerFlag),row.validation,row.misconceptionIds.join(';'),row.generated,
    row.displayed,row.saferOptionText,row.totalMs,...manualFields.map(()=>'')]);
  fs.writeFileSync(outputPrefix+'.json',JSON.stringify(summary,null,2)+'\n',{flag:'wx'});
  fs.writeFileSync(outputPrefix+'.csv',encodeCsv([header,...results]),{flag:'wx'});
  return summary.metrics;
}

module.exports = {parseCsv, readCases, encodeCsv, scoreReviewed, calculate, decisionStates};
if (require.main===module) {
  const [csv,artifact,prefix]=process.argv.slice(2);
  const execute = async () => {
    if (csv==='--score' && artifact && !prefix) return scoreReviewed(fs.readFileSync(artifact,'utf8'));
    assert(csv && artifact && prefix,'node scripts/coach-holdout.js <題組.csv> <模型.litertlm> <輸出前綴>');
    assert(!fs.existsSync(prefix+'.json')&&!fs.existsSync(prefix+'.csv'),'輸出檔已存在，請換前綴');
    return run(csv,artifact,prefix);
  };
  execute().then(summary=>console.log(JSON.stringify(summary,null,2))).catch(error=>{
    console.error(error.message); process.exitCode=1;
  });
}
