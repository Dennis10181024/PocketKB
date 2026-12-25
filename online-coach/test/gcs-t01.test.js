'use strict';
// Test-only adapter for the proposed handoff. No Compose, persistence or model calls.
const test = require('node:test');
const assert = require('node:assert/strict');
const {createRuntime} = require('../../web-pwa/choice-runtime');
const pack = require('../../web-pwa/scenarios/choice/earthquake-school.json');
const fixture = require('./gcs-t01.json');

function suggestions(items) {
  return Array.isArray(items) && items.length >= 2 && items.length <= 4 &&
    items.every(s => typeof s === 'string' && s.trim()) ? items : ['我還不確定', '我想先保留看法'];
}

function accept(turn, reply) {
  if (!turn.requestId || !['sessionId','attempt','revision','phase','requestId','digest']
    .every(key => turn[key] != null && turn[key] === reply[key])) return false;
  turn.requestId = null;
  return true;
}

test('old scenes provide editable neutral suggestions without inference', () => {
  for (const missing of [undefined, [], [''], ['a', ' ']]) {
    assert.deepEqual(suggestions(missing), ['我還不確定', '我想先保留看法']);
  }
});

test('model reply binds to one pending stage only', () => {
  const turn = {sessionId:'s', attempt:1, revision:0, phase:'asking', requestId:'q1', digest:'fixture'};
  const reply = {...turn};
  for (const key of Object.keys(reply)) assert.equal(accept(turn,{...reply,[key]:'stale'}),false);
  assert.equal(accept({...turn,requestId:null},reply),false);
  assert.equal(accept(turn,reply),true);
  assert.equal(accept(turn,reply),false);
});

for (const row of fixture.cases) test('0.1.14 earthquake settlement / ' + row.name, () => {
  assert.equal(pack.meta.id,fixture.packId);
  const runtime = createRuntime(pack,{random:()=>0.4});
  const session = runtime.start();
  const before = runtime.snapshot(session);
  const decisionId = before.state.decisionId;
  assert.equal(decisionId,fixture.decisionId);
  const options = id => pack.decisions.find(d=>d.id===id).options;
  assert.ok(before.decision.options.some(o=>o.id===row.optionId));
  const option = options(decisionId).find(o=>o.id===row.optionId);
  const phases = ['select','preview'];
  const locked = Object.freeze({decisionId,optionId:option.id,revision:before.revision,inputId:'choice-'+before.revision});
  if (option.class !== 'correct') {
    assert.equal(option.class,'misconception');
    const guide = fixture.guidance[option.id];
    phases.push('reason');
    const draft = suggestions(guide.reasonSuggestions)[0];
    const waiting = {locked, sessionId:before.sessionId, attempt:before.attempt, revision:before.revision,
      digest:'fixture', reason:draft+'，我能馬上蹲下', directionId:guide.directionId,
      requestId:'q1',phase:'asking',messages:[{id:'s/1/0/reason/0',text:draft+'，我能馬上蹲下'}]};
    phases.push(waiting.phase);
    // Simulate loss of the inference process. Restore the committed reason and use the script once.
    const restored = JSON.parse(JSON.stringify(waiting));
    restored.requestId = null;
    assert.equal(accept(restored,waiting),false);
    assert.equal(restored.messages[0].text,restored.reason);
    assert.notEqual(restored.reason,draft);
    assert.deepEqual(restored.locked,locked);
    const answer = {question:guide.question, directionId:restored.directionId,
      text:suggestions(guide.answerSuggestions)[1]+'，我沒有看別的地方'};
    assert.equal(answer.directionId,'cover_position');
    assert.ok(answer.question.endsWith('？'));
    assert.ok(!guide.answerSuggestions.includes(answer.text));
    phases.push('answer','explaining');
  }
  phases.push('teach','settle');
  assert.deepEqual(phases,row.phases);
  assert.deepEqual(runtime.snapshot(session),before);
  let view = runtime.submitChoice(session,locked);
  assert.equal(view.state.decisionId,row.next);
  const log = runtime.records(session);
  runtime.submitChoice(session,locked);
  assert.deepEqual(runtime.records(session),log);
  assert.equal(log.filter(r=>r.optionId===option.id).length,1);
  while (!view.state.ending) {
    assert.ok(view.revision <= pack.decisions.length);
    const next = options(view.state.decisionId).find(o=>o.class==='correct');
    if (view.state.decisionId===row.next && row.repair) assert.equal(next.id,row.repair);
    view = runtime.submitChoice(session,{decisionId:view.state.decisionId,optionId:next.id,
      revision:view.revision,inputId:'choice-'+view.revision});
  }
  assert.ok(runtime.debrief(session).summary);
  assert.equal(view.state.ending.type,row.ending);
  assert.equal(view.state.ending.injury,row.injury);
  if (row.repair) assert.equal(runtime.records(session).filter(r=>r.optionId===row.repair).length,1);
});
