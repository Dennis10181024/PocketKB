'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const {createRuntime}=require('../../web-pwa/choice-runtime');
const rag=require('../../web-pwa/rag-qa');
const base=require('../../web-pwa/kb/fire.json');
const profiles=require('../../web-pwa/kb/profiles.json');
const {scenarios}=require('../../web-pwa/scenarios/choice/test-vectors.json');
const repairs={
  main:'covered',metro_intercom:'operatorNotified',flood_call:'called',typhoon_light:'flashlight',
  home_assess:'assessed',slide_report:'notified',lake_report:'reported',quakefire_assess:'assessed'
};
for(const {file,cases} of scenarios){
  const pack=require('../../web-pwa/scenarios/choice/'+file);
  const config=pack.coach||profiles[pack.meta.id];
  test(file+' | all mistakes retain original attempt, occurrence and option for the coach',()=>{
    for(const decision of pack.decisions){
      for(const option of decision.options){
        const ctx=rag.coachContext(pack,decision.id,option.id,{facts:pack.initial.facts,beats:[],events:[]},config);
        assert.ok(ctx.fixed?.trim() && ctx.input.why?.trim(),option.id);
        if(option.class!=='correct'){
          const mistake=decision.review.mistakes[option.id];
          assert.ok(mistake.problem?.trim() && mistake.risk?.trim(),option.id);
        }
      }
    }
    const rt=createRuntime(pack),s=rt.start();
    let v=rt.snapshot(s);
    for(const optionId of cases.find(c=>c.id==='reckless').choices){
      assert.ok(v.decision.occurrence>=1);
      v=rt.submitChoice(s,{decisionId:v.decision.id,optionId,revision:v.revision,inputId:'t'+v.revision});
    }
    const review=rt.debrief(s),rows=rt.records(s);
    assert.ok(review.mistakes.length && review.score.total<100);
    for(const item of review.mistakes){
      const found=rows.filter(row=>['attempt','decisionId','optionId','occurrence'].every(k=>item[k]===row[k]));
      assert.equal(found.length,1);
      assert.equal(found[0].text,item.optionText);
    }
  });
  if(pack.coach)continue;
  test(file+' | recovery preserves injuries, defers next scene and rejects incorrect coach context',async()=>{
    const kb=rag.scenarioKb(base,config),rt=createRuntime(pack);
    const parent=pack.decisions.find(d=>d.options.some(o=>o.followUp));
    const nextId=parent.options.find(o=>o.followUp).followUp;
    const branch=pack.decisions.find(d=>d.id===nextId);
    for(const choice of branch.options){
      const s=rt.start();
      let v=rt.snapshot(s);
      const play=optionId=>v=rt.submitChoice(s,{decisionId:v.decision.id,optionId,inputId:'r'+v.revision,revision:v.revision});
      for(const option of cases.find(c=>c.id==='all-correct').choices){
        if(v.decision.id===parent.id)break;
        play(option);
      }
      play(parent.options.find(o=>o.followUp).id);
      assert.equal(v.decision.id,nextId);
      const prior=structuredClone(v);
      const future=pack.presentation.narration[prior.state.resumeNarration];
      assert.ok(future && !v.lines.some(t=>future.includes(t)));
      assert.ok(rt.ask(s)&&rt.observe(s));
      const ctx=rag.coachContext(pack,nextId,choice.id,v.state,config);
      const bad=ctx.notes[0].reject[0];
      const out=await rag.coach(kb,{context:ctx,reason:'想先確認狀況',skipped:null,requestId:'sample'},{
        generate:async req=>{
          assert.ok(req.prompt.includes(ctx.scene));
          assert.equal(req.passages[0].id,config.anchors[nextId]);
          assert.ok(future.every(t=>!req.prompt.includes(t)));
          return {text:'我覺得這個做法值得想一想。'+bad+'。'};
        }
      });
      assert.equal(out.fallback,true);
      assert.ok(!out.text.includes(bad));
      assert.deepEqual(rt.snapshot(s),prior);
      play(choice.id);
      assert.equal(v.state.clock,prior.state.clock);
      assert.equal(v.decision.id,prior.state.resumeDecision);
      assert.ok(v.lines.some(t=>future.includes(t)));
      assert.deepEqual(v.state.injuries,prior.state.injuries);
      assert.deepEqual(v.state.beats,prior.state.beats);
      assert.equal(v.state.facts[repairs[parent.id]],choice.class==='correct');
    }
  });
}

test('operator | player reports the room, dispatcher asks',()=>{
  const pack=require('../../web-pwa/scenarios/choice/fire-dorm.json');
  const context=rag.coachContext(pack,'operator','operator_myth',{facts:{called:true},beats:[],events:[]},pack.coach);
  const check=text=>rag.validateCoach(base,'你的想法可以理解。'+text,[],context,'比較快');
  assert.equal(check('精確詢問樓層與煙況，縮小搜尋範圍是關鍵。'),'scene_mismatch');
  assert.equal(check('接線員詢問樓層時，要告訴他房號和煙況。'),'pass');
});
