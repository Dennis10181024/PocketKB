'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const kb = require('../../web-pwa/kb/fire.json');
const vectors = require('../../web-pwa/kb/fire-vectors.json');
const coachVectors = require('../../web-pwa/kb/coach-vectors.json');
const pack = require('../../web-pwa/scenarios/choice/fire-dorm.json');
const { createRuntime } = require('../../web-pwa/choice-runtime.js');
const qa = require('../../web-pwa/rag-qa.js');

for (const row of vectors) test('dorm RAG shared vector: '+row.id, async () => {
  let called = 0;
  const model = { version:'test-double', async generate(prompt) {
    called++;
    for (const [i, id] of row.expected.entries()) {
      const passage = kb.passages.find(item => item.id === id);
      assert.ok(prompt.includes('['+(i+1)+'] '+passage.title+'\n'+passage.excerpt));
    }
    return row.model === null ? null : { text:row.model.repeat(row.repeat ?? 1), ttftMs:31, tokensPerSecond:12 };
  } };
  const result = await qa.answerQuestion(kb, row.question, true, qa.localAiService(model));
  assert.deepEqual(result.record.passageIds, row.expected);
  assert.equal(result.record.validation, row.validation);
  assert.equal(called, row.expected.length ? 1 : 0);
  assert.equal(result.record.fallback, row.expected.length > 0 && row.validation !== 'pass');
  assert.equal(result.record.modelAnswer, row.model?.repeat(row.repeat ?? 1) ?? null);
  assert.equal(result.record.ttftMs, row.model ? 31 : null);
  assert.equal(result.record.tokensPerSecond, row.model ? 12 : null);
  assert.equal(result.answer, row.validation === 'pass' ? row.model : row.validation === 'no_match' ? kb.unknown : null);
});

for (const row of coachVectors) test('dorm coach shared vector: '+row.id, async () => {
  const valid = qa.reasonLength(row.reason) >= 4;
  assert.equal(valid, row.keyValid ?? !row.skipped);
  if (row.keyValid === false) return;
  const core = createRuntime(pack);
  const session = core.start();
  const snapshot = core.snapshot(session);
  const context = qa.coachContext(pack,row.decisionId,row.optionId,snapshot.state);
  let called = 0, requestPrompt = '';
  const service = qa.localAiService({version:'fake', async generate(prompt,tokens) {
    called++;
    requestPrompt=prompt;
    assert.equal(tokens,160);
    if(row.delayMs)await new Promise(resolve=>setTimeout(resolve,row.delayMs));
    return row.model ? {text:row.model.repeat(row.repeat??1),ttftMs:10,tokensPerSecond:12}:null;
  }});
  const result = await qa.coach(kb,{context,reason:row.reason,skipped:row.skipped??null,
    requestId:row.id, timeoutMs:row.delayMs?10:8000},service);
  assert.equal(result.validation,row.validation);
  assert.equal(called,row.skipped?0:1);
  assert.equal(result.text,row.validation==='pass'?row.model:qa.coachFallback(kb,context,row.reason));
  if(row.misconceptions){
    assert.deepEqual(result.misconceptionIds,row.misconceptions);
    assert.deepEqual(qa.missingCorrections(kb,result.text,row.misconceptions),[]);
  }
  const decision=pack.decisions.find(decision=>decision.id===row.decisionId);
  const selected=decision.options.find(option=>option.id===row.optionId);
  assert.equal(result.saferOptionText??null,(row.validation==='pass'||result.misconceptionIds?.length)&&selected.class!=='correct'?
    decision.options.find(option=>option.class==='correct').text:null);
  assert.deepEqual(core.snapshot(session),snapshot);
  if(called){
    assert.ok(result.passages.length>=1 && result.passages.length<=3);
    assert.ok(requestPrompt.includes(JSON.stringify(row.reason)));
    assert.doesNotMatch(requestPrompt,/arriveAt|rescuerAskedAgain|spoilers|endingId|exposure/);
  }
  if(result.generation?.late)assert.equal((await result.generation.late).text,row.model);
});

test('personalizes questions and falls back on thrown errors', async () => {
  const suggested = qa.suggestions(kb, ['bathroom_phone','elevator','bathroom']);
  assert.match(suggested[0], /浴室/);
  assert.match(suggested[1], /電梯/);
  assert.equal(suggested.length, 3);
  const service=qa.localAiService({generate:async()=>{throw Error('fake')}});
  const failed=await qa.answerQuestion(kb,suggested[0],true,service);
  assert.equal(failed.record.validation,'model_error');
  assert.equal(failed.record.fallback,true);
});

test('cancelling a queued request does not cancel the active request or start the queued model', async () => {
  let resolve;
  let started=0;
  const service=qa.localAiService({generate:()=>{started++;return new Promise(next=>{resolve=next;});}});
  const run=requestId=>service.generate({type:'qa',prompt:'test',passages:[],maxTokens:40,timeoutMs:1000,requestId});
  const active=run('active');
  const queued=run('queued');
  service.cancel('queued');
  await Promise.resolve();
  resolve({text:'完成',ttftMs:1});
  assert.equal((await active).text,'完成');
  assert.equal((await queued).failureReason,'cancelled');
  assert.equal(started,1);
});

test('each live reason group can encounter all four key decisions and reach a conclusion', () => {
  for (const kind of ['right_right','right_wrong','wrong_reasonable','wrong_wrong']) {
    const core=createRuntime(pack);
    const session=core.start();
    const pending=new Map(coachVectors.filter(row=>row.kind===kind).map(row=>[row.decisionId,row.optionId]));
    let view=core.snapshot(session);
    // A decision can open one same-clock exchange, never a nested chain.
    const exchanges=new Set(pack.decisions.flatMap(d=>d.options.map(o=>o.followUp).filter(Boolean)));
    for(let turn=0;view.decision&&turn<pack.limits.maxTurns+exchanges.size;turn++){
      const {id}=view.decision;
      const decision=pack.decisions.find(row=>row.id===id);
      const optionId=pending.get(id)??decision.options.find(row=>row.class==='correct').id;
      pending.delete(id);
      view=core.submitChoice(session,{decisionId:id,optionId,inputId:'fixture-'+turn,revision:view.revision});
    }
    assert.equal(pending.size,0,kind);
    assert.ok(view.state.ending,kind);
  }
});
