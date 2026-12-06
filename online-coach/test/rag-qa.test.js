'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const kb = require('../../web-pwa/kb/fire.json');
const vectors = require('../../web-pwa/kb/fire-vectors.json');
const qa = require('../../web-pwa/rag-qa.js');

for (const row of vectors) test('dorm RAG shared vector: '+row.id, async () => {
  let called = 0;
  const model = { version:'test-double', async generate(prompt) {
    called++;
    for (const [i, id] of row.expected.entries()) {
      const passage = kb.passages.find(item => item.id === id);
      assert.ok(prompt.includes(`[${i + 1}] ${passage.title}\n${passage.excerpt}`));
    }
    return row.model === null ? null : { text:row.model.repeat(row.repeat ?? 1), ttftMs:31, tokensPerSecond:12 };
  } };
  const result = await qa.answerQuestion(kb, row.question, true, model);
  assert.deepEqual(result.record.passageIds, row.expected);
  assert.equal(result.record.validation, row.validation);
  assert.equal(called, row.expected.length ? 1 : 0);
  assert.equal(result.record.fallback, row.expected.length > 0 && row.validation !== 'pass');
  assert.equal(result.record.modelAnswer, row.model?.repeat(row.repeat ?? 1) ?? null);
  assert.equal(result.record.ttftMs, row.model ? 31 : null);
  assert.equal(result.record.tokensPerSecond, row.model ? 12 : null);
  assert.equal(result.answer, row.validation === 'pass' ? row.model : row.validation === 'no_match' ? kb.unknown : null);
});

test('personalizes questions and fails closed on thrown errors', async () => {
  const suggested = qa.suggestions(kb, ['bathroom_phone','elevator','bathroom']);
  assert.match(suggested[0], /浴室/);
  assert.match(suggested[1], /電梯/);
  assert.equal(suggested.length, 3);
  const failed = await qa.answerQuestion(kb, suggested[0], true, {generate:async()=>{throw Error('fake') }});
  assert.equal(failed.record.validation, 'model_error');
  assert.equal(failed.record.fallback, true);
});
