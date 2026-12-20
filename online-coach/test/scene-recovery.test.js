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
  const parents=pack.decisions.filter(d=>d.options.some(o=>o.followUp));
  assert.ok(parents.length>=5,file);
  if(pack.coach)continue;
  for(const parent of parents){
  test(file+' '+parent.id+' | recovery preserves injuries, defers next scene and rejects incorrect coach context',async()=>{
    const kb=rag.scenarioKb(base,config),rt=createRuntime(pack);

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
      assert.ok(!prior.state.beats.some(b=>b.id===prior.state.resumeBeat.record.id));
      assert.deepEqual(v.state.beats,[...prior.state.beats,prior.state.resumeBeat.record]);
      assert.equal(v.state.resumeBeat,undefined);
      if(parent.id==='aftershock'){
        assert.equal(prior.state.facts.shaking,true);
        assert.equal(v.state.facts.shaking,false);
      }
      if(parent.id==='metro_doors'){
        assert.equal(prior.state.facts.moving,true);
        assert.equal(v.state.facts.moving,false);
      }
      const flag=repairs[parent.id]||Object.keys(pack.catalog.principles.find(p=>p.id===nextId+'_ok').normal.effect.set)[0].slice(6);
      assert.equal(v.state.facts[flag],choice.class==='correct');
    }
  });
  }
}

test('operator | player reports the room, dispatcher asks',()=>{
  const pack=require('../../web-pwa/scenarios/choice/fire-dorm.json');
  const context=rag.coachContext(pack,'operator','operator_myth',{facts:{called:true},beats:[],events:[]},pack.coach);
  const check=text=>rag.validateCoach(base,'你的想法可以理解。'+text,[],context,'比較快');
  assert.equal(check('精確詢問樓層與煙況，縮小搜尋範圍是關鍵。'),'scene_mismatch');
  assert.equal(check('接線員詢問樓層時，要告訴他房號和煙況。'),'pass');
});

for(const {file,cases} of scenarios){
  const pack=require('../../web-pwa/scenarios/choice/'+file);
  if(pack.coach)continue;
  test(file+' | five recovery choices can coexist in one session',()=>{
    const core=createRuntime(pack), s=core.start(), seen=new Set();
    const config=profiles[pack.meta.id], kb=rag.scenarioKb(base,config);
    let view=core.snapshot(s);
    for(let i=0;view.decision && i<pack.limits.maxTurns+5;i++){
      const d=pack.decisions.find(d=>d.id===view.decision.id);
      const choice=d.options.find(o=>o.followUp)||d.options.find(o=>o.class==='correct');
      if(choice.followUp)seen.add(d.id);
      const ctx=rag.coachContext(pack,d.id,choice.id,view.state,config);
      if(d.id==='typhoon_fridge_repair'){
        assert.equal(rag.validateCoach(kb,'你的想法可以理解。保持冰箱關閉，將易腐食物移至常溫保存。',[],ctx,'保存食物'),'contradiction');
      }
      view=core.submitChoice(s,{decisionId:d.id,optionId:choice.id,revision:view.revision,inputId:'multi-'+i});
      if(choice.followUp)assert.equal(view.decision.id,choice.followUp);
    }
    assert.ok(view.state.ending);
    assert.equal(seen.size,5);
    const review=core.debrief(s);
    for(const id of seen)assert.ok(review.mistakes.some(m=>m.decisionId===id));
    const repairs=cases.filter(c=>c.id.startsWith('repair-'));
    assert.equal(repairs.length,15);
    for(const correct of repairs.filter(c=>c.id.endsWith('_ok'))){
      for(const kind of ['myth','risk']){
        const other=repairs.find(c=>c.id===correct.id.replace(/ok$/,kind));
        assert.ok(correct.expected.score.total>other.expected.score.total,other.id);
      }
    }
  });
}
