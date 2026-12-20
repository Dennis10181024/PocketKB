'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const harness = require('../../scripts/coach-holdout');
const baseline = require('../../web-pwa/kb/coach-vectors.json');

const dir = path.join(__dirname,'../../docs/coach-holdout');
const load = name => fs.readFileSync(path.join(dir,name),'utf8');
const header = harness.parseCsv(load('holdout-reasons.csv'))[0];

test('CSV supports BOM, commas, doubled quotes and line breaks', () => {
  assert.deepEqual(harness.parseCsv('\uFEFFa,b\r\n"一句,話","他說""好""\n又停了"\r\n'),
    [['a','b'],['一句,話','他說"好"\n又停了']]);
  assert.throws(()=>harness.parseCsv('a,"unfinished'));
  assert.equal(harness.parseCsv(harness.encodeCsv([['=1+1']]))[0][0],"'=1+1");
});

test('team template empty and 20 new cases independent of original 16 test utterances', () => {
  assert.deepEqual(harness.readCases(load('holdout-reasons.csv')),[]);
  const rows=harness.readCases(load('development-reasons.csv'));
  assert.equal(rows.length,20);
  assert.equal(new Set(rows.map(row=>row.expected)).size,4);
  const old=new Set(baseline.filter(row=>row.kind).map(row=>row.reason.normalize('NFKC')));
  assert(rows.every(row=>!old.has(row.reason.normalize('NFKC'))));
  assert(harness.decisionStates().has('contact'));
});

test('CSV intake accepts unseen misconception labels for human review and rejects mismatched labels', () => {
  const row=['door','close_warn','我覺得門很厚的關係','right_wrong','沒有正式規則的迷思'];
  const [result]=harness.readCases(harness.encodeCsv([header,row]));
  assert.equal(result.hasCorrectionRules,false);
  assert.throws(()=>harness.readCases(harness.encodeCsv([header,[...row.slice(0,3),'wrong_wrong',row[4]]])));
});

test('manual proportions keep unlabelled cases out of each denominator', () => {
  const headings=['採用生成','人工_首句結論正確','人工_錯誤觀念已點破','人工_附和錯誤說法','人工_透露後續劇情'];
  const scores=harness.scoreReviewed(harness.encodeCsv([headings,[1,1,1,0,0],[0,0,'',1,'']]));
  assert.deepEqual(scores['採用生成'],{numerator:1,denominator:2,rate:0.5});
  assert.deepEqual(scores['人工_錯誤觀念已點破'],{numerator:1,denominator:1,rate:1});
  assert.deepEqual(scores['人工_透露後續劇情'],{numerator:0,denominator:1,rate:0});
});
