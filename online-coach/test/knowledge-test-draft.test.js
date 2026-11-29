'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const repo = path.resolve(__dirname, '../..');
const draft = fs.readFileSync(path.join(repo, 'docs/experiment/KNOWLEDGE_TEST_DRAFT.md'), 'utf8');
const letters = '甲乙丙丁';
const trim = text => text.replace(/[\p{P}\s]/gu, '');

test('plan B knowledge draft has 20 four-option items, rationales and stem variants with length audit', () => {
  const questions = draft.split(/(?=^### \d{2}｜)/mu).slice(1);
  assert.equal(questions.length, 20);
  assert.equal(questions.filter(body => Number(body.match(/### (\d+)/u)[1]) >= 13).length, 8);
  assert.doesNotMatch(draft, /^## (?:捷運|颱風)/mu);
  const totals = [[], []];
  const answerCounts = new Map();
  for (const body of questions) {
    const title = body.split(/\r?\n/u)[0];
    const options = [...body.matchAll(/^- ([甲乙丙丁])　(.+)$/gmu)];
    const rationales = [...body.matchAll(/^- ([甲乙丙丁])｜(.+)$/gmu)];
    const answer = body.match(/主持人答案為 \*\*([甲乙丙丁])\*\*。.*依據 /u)?.[1];
    assert.equal(options.map(row => row[1]).join(''), letters, title);
    assert.equal(new Set(options.map(row => trim(row[2]))).size, 4, title);
    assert.ok(answer, title);
    assert.equal(rationales.map(row => row[1]).sort().join(''), [...letters].filter(letter => letter !== answer).sort().join(''), title);
    assert.deepEqual([...body.matchAll(/^- ([AB]) 版：./gmu)].map(row => row[1]), ['A', 'B'], title);
    answerCounts.set(answer, (answerCounts.get(answer) ?? 0) + 1);
    for (const [mode, measure] of [text => text, trim].entries()) {
      const lengths = options.map(row => [...measure(row[2])].length);
      const best = lengths[letters.indexOf(answer)];
      totals[mode].push([best === Math.max(...lengths), best === Math.min(...lengths),
        Math.max(...lengths) - Math.min(...lengths)]);
    }
  }

  assert.deepEqual([...answerCounts.values()].sort((a, b) => a - b), [5, 5, 5, 5]);
  const percent = count => count + '/20（' + (count / 20 * 100).toFixed(1) + '%）';
  const modes = ['含標點，排除選項代號', '排除標點、空白與選項代號'];
  for (const [index, mode] of modes.entries()) {
    const set = totals[index];
    const longest = set.filter(row => row[0]).length;
    const shortest = set.filter(row => row[1]).length;
    const spread = Math.max(...set.map(row => row[2]));
    assert.ok(longest <= 7 && shortest <= 7 && spread <= 5, mode);
    assert.ok(draft.includes('| ' + mode + ' | ' + percent(longest) + ' | ' + percent(shortest) + ' | ' + spread + ' 字 |'));
  }
});

test('knowledge stems and options are distinct from the current choice pack text', () => {
  const folder = path.join(repo, 'web-pwa/scenarios/choice');
  const { packs } = require(path.join(folder, 'manifest.json'));
  const originals = packs.flatMap(row => require(path.join(folder, row.file)).decisions.flatMap(decision =>
    [decision.prompt, ...decision.options.map(option => option.text)]));
  const known = new Set(originals.map(trim));
  const written = [...draft.matchAll(/^- (?:[AB] 版：|[甲乙丙丁]　)(.+)$/gmu)];
  assert.equal(written.length, 120);
  assert.deepEqual(written.map(row => trim(row[1])).filter(text => known.has(text)), []);
});

test('three parallel transfer prompts specify independent blinded 0–3 scoring', () => {
  const transfer = draft.split(/^## RQ2 遷移短答/mu)[1];
  assert.ok(transfer);
  const prompts = transfer.split(/(?=^### T[1-3]｜)/mu).slice(1);
  assert.deepEqual(prompts.map(block => block.split(/\r?\n/u)[0]), [
    '### T1｜火災轉移', '### T2｜地震轉移', '### T3｜淹水轉移'
  ]);
  for (const block of prompts) {
    const scoped = block.split(/^### 盲評與資料處理/mu)[0];
    const variants = [...scoped.matchAll(/^\*\*([AB]) 版\*\*：(.+)$/gmu)];
    assert.deepEqual(variants.map(match => match[1]), ['A', 'B']);
    assert.notEqual(trim(variants[0][2]), trim(variants[1][2]));
    assert.equal([...scoped.matchAll(/^- 1 分｜/gmu)].length, 3);
    assert.equal([...scoped.matchAll(/^- 0 分門檻｜/gmu)].length, 1);
    assert.doesNotMatch(scoped, /^- [甲乙丙丁]　/mu);
  }
  assert.match(transfer, /合計 0–9 分/);
  assert.match(transfer, /兩位評分者各自完成/);
  assert.match(transfer, /隱去姓名、時間、研究代碼原值及前後測身分/);
  assert.match(transfer, /第三位盲評覆核/);
});
