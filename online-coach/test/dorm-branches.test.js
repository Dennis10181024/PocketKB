'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const {createRuntime}=require('../../web-pwa/choice-runtime');
const {validatePack}=require('../../web-pwa/choice-pack');
const qa=require('../../web-pwa/rag-qa');
const kb=require('../../web-pwa/kb/fire.json');
const schema=require('../../web-pwa/scenarios/choice/schema-v1.json');
const pack=require('../../web-pwa/scenarios/choice/fire-dorm.json');
function walk(ids){
  const rt=createRuntime(pack),s=rt.start(),view=()=>rt.snapshot(s);
  function take(optionId){
    const {decision,revision}=view();
    return rt.submitChoice(s,{optionId,decisionId:decision.id,revision,inputId:'t'+revision});
  }
  ids.forEach(take);
  return {rt,s,view,take};
}
const base=['close_warn','help_roommate'];
test('operator takes only missing information, does not double charge smoke and retries original report',()=>{
  const {rt,s,view,take}=walk([...base,'partial_call']);
  const prior=view();
  assert.equal(prior.decision.id,'operator');
  assert.equal(prior.state.facts.room,false);
  const next=take('operator_ok');
  assert.equal(next.decision.id,'seal');
  assert.equal(next.state.facts.room,true);
  assert.equal(next.state.facts.condition,true);
  for(const field of ['clock','exposure','injuries','beats'])assert.deepEqual(next.state[field],prior.state[field]);
  for(const id of ['seal_gap','window_signal','keep_line','stay_ready','answer_rescuer'])take(id);
  assert.equal(rt.debrief(s).turning.optionId,'partial_call');
  assert.equal(rt.retry(s).decision.id,'report');
  assert.equal(view().state.facts.room,false);
});
test('hand burn persists after help, exposure escalates when missed',()=>{
  const {take,view}=walk([...base,'full_call','grab_handle']);
  assert.equal(view().decision.id,'burn_help');
  take('burn_help_ok');
  assert.equal(view().state.facts.sealed,true);
  assert.deepEqual(view().state.injuries.filter(x=>x.id==='hand_burn').map(x=>x.severity),['MILD']);
  const missed=walk([...base,'full_call','grab_handle','burn_help_risk','window_signal']).view();
  assert.ok(missed.state.exposure.smoke>view().state.exposure.smoke);
});
test('same room: different prompt and fallback once caller provides room number',async()=>{
  for(const supplied of [true,false]){
    const {view}=walk([...base,'partial_call',supplied?'operator_ok':'operator_myth','seal_gap','window_signal']);
    const ctx=qa.coachContext(pack,'contact','keep_room',view().state);
    let request;
    const result=await qa.coach(kb,{context:ctx,reason:'電量快用完了',skipped:null,requestId:'case'},{
      generate:async req=>{request=req;return {text:'你的想法可以理解。你忘了報房號。'};}
    });
    assert.match(request.prompt,supplied?/已向119報過房號/:/尚未向119報出/);
    assert.doesNotMatch(request.prompt,/消防員再次喊|安全待救獲救/);
    if(supplied){
      assert.equal(result.validation,'scene_mismatch');
      assert.match(result.text,/已報過房號/);
    }
  }
});
test('burn feedback rejects unrelated advice and nested recoveries are invalid',()=>{
  const {view}=walk([...base,'full_call','grab_handle']);
  const ctx=qa.coachContext(pack,'burn_help','burn_help_ok',view().state);
  assert.equal(qa.validateCoach(kb,'選得好！你沒有受傷。',[],ctx,'試試看'),'scene_mismatch');
  const bad=structuredClone(pack);
  bad.decisions.find(d=>d.id==='operator').options[0].followUp='operator';
  assert.throws(()=>validatePack(bad,schema),/follow-up/);
});
