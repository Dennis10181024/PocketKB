'use strict';
// Run against a locally provisioned model only, in an isolated offline Chrome profile.
const {withOfflineGemma}=require('./rag-web-live');
const {createRuntime}=require('../web-pwa/choice-runtime');
const qa=require('../web-pwa/rag-qa');
const base=require('../web-pwa/kb/fire.json');
const profiles=require('../web-pwa/kb/profiles.json');
const {scenarios}=require('../web-pwa/scenarios/choice/test-vectors.json');
const questions=['火災時可以躲浴室嗎？','地震時怎麼掩護頭部？','捷運車廂如何使用對講機？','淹水受困如何報案？','停電時用什麼照明？','地震受困怎麼發出聲音求救？','山路有路障可以通行嗎？','堰塞湖撤離時可以過橋嗎？','震後聞到瓦斯味怎麼辦？'];
async function main(){
 const run=await withOfflineGemma(process.argv[2],{},async page=>{
  const results=[];
  for(const [index,set] of scenarios.entries()){
   const pack=require('../web-pwa/scenarios/choice/'+set.file);
   const profile=profiles[pack.meta.id],kb=qa.scenarioKb(base,profile);
   const rt=createRuntime(pack),s=rt.start();
   let v=rt.snapshot(s);
   const path=index?set.cases.find(c=>c.id.startsWith('repair-')).choices.slice(0,-1):['close_warn','help_roommate','partial_call'];
   const target=index?pack.decisions.find(d=>d.options[1].followUp).options[1].followUp:'operator';
   for(const optionId of path){
    if(v.decision.id===target)break;
    v=rt.submitChoice(s,{decisionId:v.decision.id,optionId,revision:v.revision,inputId:'test'+v.revision});
   }
   if(v.decision?.id!==target)throw Error(set.file);
   const options=pack.decisions.find(d=>d.id===target).options;
   const contexts=options.slice(0,2).map(o=>qa.coachContext(pack,target,o.id,v.state,profile||pack.coach));
   const row=await page.evaluate(async ({kb,contexts,question,target})=>{
    const api=globalThis.PocketRagQa,svc=api.localAiService(globalThis.PocketRagWebModel);
    const coach=[];
    for(const [n,context] of contexts.entries()){
     const reason=n?'我覺得這樣比較快，想先試試看':context.input.why;
     const out=await api.coach(kb,{context,reason,skipped:null,requestId:target+n},svc);
     coach.push({id:context.optionId,reason,choice:context.input.choice.text,validation:out.validation,
       raw:out.generation?.text,displayed:out.text,ttft:out.generation?.ttftMs,ms:out.generation?.latencyMs});
    }
    return {target,coach,qa:(await api.answerQuestion(kb,question,false,svc)).record};
   },{kb,contexts,question:questions[index],target});
   console.error(set.file,row.coach.map(c=>c.validation),row.qa.validation);
   results.push(row);
  }
  return {results};
 });
 console.log(JSON.stringify(run));
}
main().catch(e=>{console.error(e);process.exitCode=1});
