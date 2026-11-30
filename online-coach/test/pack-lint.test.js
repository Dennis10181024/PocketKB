'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { lint, promptReview, quotedSpeechAudit } = require('../../scripts/pack-lint');
const { narrationIssues } = require('../../scripts/narration-audit');

test('prompt audit distinguishes scene objects from explicit answer cues', () => {
  const options = [
    { class: 'correct', text: '我沿著樓梯維持原隊伍。' },
    { class: 'misconception', text: '我等附近的電梯抵達。' }
  ];
  assert.deepEqual(promptReview({ prompt: '樓梯和電梯都在眼前。我怎麼選？', options }),
    { found: ['電梯', '樓梯'], exclusive: ['樓梯'], duplicated: false, explicit: false });
  assert.equal(promptReview({ prompt: '正確做法是跟好原隊伍。', options }).explicit, true);
  assert.equal(promptReview({ prompt: '老師說：「沿著樓梯維持原隊伍。」', options }).duplicated, true);
});

test('the command verifies registered packs, shared paths and draft status', () => {
  const result = lint();
  assert.deepEqual(result.errors, []);
  assert.ok(result.results.length >= 5);
  assert.ok(result.results.every(row => row.pathCheck.decisions === row.rows.length));
});

test('quoted speech audit flags a cue and ignores quotation marks used for objects', () => {
  const correct = { class: 'correct', text: '我說：「你先跟我走。」' };
  const wrong = { class: 'partial', text: '我走向「出口」標誌。' };
  assert.deepEqual(quotedSpeechAudit([{ options: [correct, wrong] }]), {
    correct: { quoted: 1, total: 1 }, other: { quoted: 0, total: 1 }, onlyCorrect: true
  });
  wrong.text = '我問「要不要等一下？」';
  assert.deepEqual(quotedSpeechAudit([{ options: [correct, wrong] }]), {
    correct: { quoted: 1, total: 1 }, other: { quoted: 1, total: 1 }, onlyCorrect: false
  });
});

test('narration audit catches repeated sentences, near duplicates and role lengths', () => {
  const fixture={presentation:{
    narrationRoles:{a:'action',b:'consequence',c:'world'},
    narration:{a:['消防隊已經確定受困位置。'],b:['消防隊已經確定受困位置。煙仍在五樓。'],
      c:['消防隊已經確定受困位置。樓梯暫時關閉。']},
  }};
  const issues=narrationIssues(fixture);
  assert.ok(issues.some(row=>row.kind==='length'));
  assert.ok(issues.some(row=>row.kind==='repeat'));
  assert.ok(issues.some(row=>row.kind==='overlap'));
  const revised=structuredClone(fixture);
  revised.presentation.narration.b[0]='消防隊已經確定受困位置。煙還在五樓。';
  assert.notEqual(issues.find(row=>row.kind==='length').hash,narrationIssues(revised).find(row=>row.kind==='length').hash);
});
