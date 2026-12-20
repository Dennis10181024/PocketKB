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
    const cases={
      earthquake_school:['aftershock','餘震不用掩護'],
      flood_low_home_draft:['flood_wet_panel','穿雨鞋就能關電'],
      metro_attack_draft:['metro_distance_repair','錄影最重要'],
      earthquake_fire_draft:['quakefire_cover_repair','杯子一定要接'],
      earthquake_home_trapped_draft:['home_cover_repair','抓住把手就不會倒'],
      landslide_mountain_road_draft:['slide_alert_repair','去年照用'],
      barrier_lake_downstream_draft:['lake_alert_repair','鄰居沒走就安全'],
      typhoon_outage_draft:['light_retry','放高就安全']
    };
    const [id,reason]=cases[pack.meta.id];
    const option=pack.decisions.find(d=>d.id===id).options.find(o=>o.class==='correct').id;
    const context=qa.coachContext(pack,id,option,{beats:[],events:[]},config);
    assert.equal(qa.misconceptions(kb,reason,id).length,1);
    assert.equal(qa.misconceptions(kb,reason+'嗎？',id).length,0);
    assert.equal(qa.validateCoach(kb,'選得好！選對了，理由要修正。',[],context,reason),'wrong_verdict');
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

test('flood coach distinguishes pedestrian, garage and electrical exposure',()=>{
  const pack=require('../../web-pwa/scenarios/choice/flood-low-home-draft.json');
  const api=require('../../web-pwa/rag-qa');
  const profile=require('../../web-pwa/kb/profiles.json').flood_low_home_draft;
  const kb=api.scenarioKb(require('../../web-pwa/kb/fire.json'),profile);
  const check=(id,text)=>api.validateCoach(kb,'這個判斷需要調整。'+text,[],
    api.coachContext(pack,id,id+'_myth',{},profile),'想先試試');
  assert.equal(check('flood_basement_repair','先叫回阿哲，再確認車輛狀況。'),'scene_mismatch');
  assert.equal(check('flood_basement_repair','叫回阿哲，請他檢查坡道。'),'scene_mismatch');
  assert.equal(check('flood_road_repair','停止行駛，往高處走。'),'scene_mismatch');
  assert.equal(check('flood_wet_panel_repair','退回乾處能避免水接觸電箱。'),'scene_mismatch');
  assert.equal(check('flood_wet_panel_repair','離開濕滑區域，避免觸電。'),'pass');
});
