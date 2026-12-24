'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const {episodes}=require('../../web-pwa/scenarios/choice/transfer-v1.json');
const {scenarios}=require('../../web-pwa/scenarios/choice/test-vectors.json');
const {createRuntime}=require('../../web-pwa/choice-runtime');

test('five story sets are reachable on the main paths and support both outcomes',()=>{
  const counts={drill_fire_dorm:4,earthquake_school:4,flood_low_home_draft:5,metro_attack_draft:4,earthquake_fire_draft:5};
  assert.deepEqual(Object.keys(episodes).sort(),Object.keys(counts).sort());
  for(const spec of scenarios){
    const pack=require('../../web-pwa/scenarios/choice/'+spec.file);
    const cards=episodes[pack.meta.id];
    if(!cards) continue;
    const rt=createRuntime(pack),session=rt.start();
    let view=rt.snapshot(session);
    const seen=new Set();
    for(const optionId of spec.cases.find(row=>row.id==='all-correct').choices){
      const decisionId=view.decision.id;
      if(cards.some(card=>card.at===decisionId)) seen.add(decisionId);
      view=rt.submitChoice(session,{optionId,decisionId,inputId:'scene'+view.revision,revision:view.revision});
    }
    assert.equal(seen.size,counts[pack.meta.id]);
    assert.equal(cards.length,seen.size);
    for(const c of cards){
      assert.ok(c.title&&c.scene&&c.lesson&&c.sources.length);
      for(const ref of c.sources)assert.equal(new URL(ref.url).protocol,'https:');
      assert.equal(c.choices.length,2);
      assert.equal(c.choices.filter(o=>o.safe).length,1);
      for(const key of ['text','effect'])assert.equal(new Set(c.choices.map(o=>o[key])).size,2);
    }
  }
});
