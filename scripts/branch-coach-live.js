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
   const rt=createRuntime(pack);
   const correct=set.cases.find(c=>c.id==='all-correct').choices;
   const paths=new Map();
   for(const parent of pack.decisions){
    for(const o of parent.options.filter(o=>o.followUp)){
     const pos=correct.findIndex(id=>parent.options.some(x=>x.id===id));
     if(pos<0)throw Error(parent.id);
     if(!paths.has(o.followUp))paths.set(o.followUp,[...correct.slice(0,pos),o.id]);
    }
   }
   if(paths.size<5)throw Error(set.file);
   let ask=true;
   for(const [target,path] of paths){
   const s=rt.start();
   let v=rt.snapshot(s);
   for(const optionId of path){
    if(v.decision.id===target)break;
    v=rt.submitChoice(s,{decisionId:v.decision.id,optionId,revision:v.revision,inputId:'test'+v.revision});
   }
   if(v.decision?.id!==target)throw Error(set.file);
   const options=pack.decisions.find(d=>d.id===target).options;
   const contexts=options.map(o=>qa.coachContext(pack,target,o.id,v.state,profile||pack.coach));
   const row=await page.evaluate(async ({kb,contexts,question,target})=>{
    const api=globalThis.PocketRagQa,svc=api.localAiService(globalThis.PocketRagWebModel);
    const coach=[];
    for(const [n,context] of contexts.entries()){
     const reason=n?'我覺得這樣比較快，想先試試看':context.input.why;
     const out=await api.coach(kb,{context,reason,skipped:null,requestId:target+n},svc);
     coach.push({id:context.optionId,reason,choice:context.input.choice.text,validation:out.validation,
       raw:out.generation?.text,displayed:out.text,ttft:out.generation?.ttftMs,ms:out.generation?.latencyMs});
    }
    return {target,coach,qa:question?(await api.answerQuestion(kb,question,false,svc)).record:null};
   },{kb,contexts,question:ask?questions[index]:null,target});
   console.error(set.file,target,row.coach.map(c=>c.validation),row.qa?.validation??'-');
   results.push({...row,file:set.file});
   ask=false;
   }
  }
  return {results};
 });
 console.log(JSON.stringify(run));
}
main().catch(e=>{console.error(e);process.exitCode=1});
