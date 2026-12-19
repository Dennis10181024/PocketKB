'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const qa=require('../../web-pwa/rag-qa');
const base=require('../../web-pwa/kb/fire.json');
const profiles=require('../../web-pwa/kb/profiles.json');
for (const file of ['fire-dorm','earthquake-school','flood-low-home-draft','metro-attack-draft','earthquake-fire-draft','earthquake-home-trapped-draft','landslide-mountain-road-draft','barrier-lake-downstream-draft','typhoon-outage-draft']) {
  const pack=require('../../web-pwa/scenarios/choice/'+file+'.json');
  const profile=profiles[pack.meta.id], config=profile??pack.coach;
  const kb=qa.scenarioKb(base,profile);
  test(file+' coach covers every option and uses scoped sources',async()=>{
    assert.equal(config.keyDecisions.length,4);
    for(const id of config.keyDecisions)assert.ok(pack.decisions.some(d=>d.id===id));
    for(const d of pack.decisions)for(const o of d.options){
      const context=qa.coachContext(pack,d.id,o.id,{beats:[],events:[]},config);
      const result=await qa.coach(kb,{context,reason:'我想先確認安全',skipped:null,requestId:o.id},{
        async generate(req){
          assert.ok(req.prompt.includes(o.text));
          assert.equal(req.passages.length,1);
          assert.ok(kb.passages.some(p=>p.id===req.passages[0].id));
          return {failureReason:'model_unavailable'};
        }
      });
      assert.ok(result.fallback && result.text.length>8);
      if(profile)assert.equal(result.passages[0].id,profile.optionAnchors?.[o.id]??profile.anchors[d.id]);
      if(o.id==='close_only'){
        assert.equal(result.passages[0].id,'taipei-door');
        const check=text=>qa.validateCoach(kb,'你的想法可以理解。'+text,result.passages,context,'測試');
        assert.equal(check('關上安全門，並引導小岑避難到有窗戶的居室。'),'scene_mismatch');
        assert.equal(check('關門可以阻擋部分煙霧。'),'missing_peer_action');
        assert.equal(check('還需要請小岑退回房裡。'),'pass');
      }
    }
  });
  if(profile?.coachMisconceptions.length)test(file+' coach checks misconceptions',async()=>{
    const [id,option,reason]=profile.hazard==='earthquake' ?
      ['aftershock','cover_aftershock','餘震不用掩護'] : ['flood_wet_panel','flood_wet_panel_ok','穿雨鞋就能關電'];
    const context=qa.coachContext(pack,id,option,{beats:[],events:[]},config);
    const run=text=>qa.coach(kb,{context,reason,skipped:null,requestId:option},
      {generate:async()=>({text:'選對了，理由要修正。'+text})});
    assert.equal((await run('先看現場。')).validation,'missing_correction');
    assert.equal((await run(qa.misconceptions(kb,reason,id)[0].text)).validation,'pass');
  });
  test(file+' review questions retrieve local evidence',async()=>{
    for(const p of kb.passages){
      const passages=qa.retrieve(kb,p.question);
      assert.ok(passages.some(r=>r.id===p.id),p.question);
      const result=await qa.answerQuestion(kb,p.question,true,{generate:async req=>({text:req.passages[0].text+'[1]'})});
      assert.equal(result.record.validation,'pass',p.question);
    }
  });
}
