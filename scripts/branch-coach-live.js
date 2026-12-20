'use strict';
// Run against a locally provisioned model only, in an isolated offline Chrome profile.
const {withOfflineGemma}=require('./rag-web-live');
const {createRuntime}=require('../web-pwa/choice-runtime');
const qa=require('../web-pwa/rag-qa');
const base=require('../web-pwa/kb/fire.json');
const profiles=require('../web-pwa/kb/profiles.json');
const {scenarios}=require('../web-pwa/scenarios/choice/test-vectors.json');
const questions=['火災時可以躲浴室嗎？','地震時怎麼掩護頭部？','捷運車廂如何使用對講機？','淹水受困如何報案？','停電時用什麼照明？','地震受困怎麼發出聲音求救？','山路有路障可以通行嗎？','堰塞湖撤離時可以過橋嗎？','震後聞到瓦斯味怎麼辦？'];
// Synthetic development reasons, separate from the teammate holdout.
const examples={
 pull_back:['先隔煙才不會讓小岑也吸到','學姊可能還沒聽到警報','衣領拉高我就能看清楚吧'],
 cover_retry:['怕掉下來的東西砸到頭','書包應該擋得住櫃子','我想先把櫃子扶好免得砸到人'],
 metro_distance_repair:['先拉開距離比較不會被捲進去','我想把影片留給警察','不知道出什麼事想問清楚'],
 flood_wet_panel_repair:['怕水碰到電箱會觸電','想把水吸掉不要一直流進來','水很淺可以靠近電箱'],
 flood_basement_repair:['先叫他回來才不會困在地下室','他看一下應該很快','我怕他一個人找車會害怕'],
 flood_road_repair:['我不知道水到底多深','輪胎還露著應該不會太深','我想先幫後面的人探路'],
 flood_signal_repair:['樓下都是水我怕下去滑倒','在轉角我比較聽得到','我去迎接他們比較好找人'],
 flood_retry:['我要讓人知道我們困在哪層樓','房東比我熟這棟樓','直播有人看等於已經報案吧'],
 light_retry:['沒人看著怕蠟燭燒起來','放高一點就不會踢到了','我想幫小晴照路'],
 home_cover_repair:['頭先護好才不會被砸到','抓著把手櫃子就不會倒','我怕箱子摔壞'],
 slide_alert_repair:['去年跟這次警戒區可能不一樣','去年也這樣封路欸','我想親眼看看路牌'],
 lake_alert_repair:['我要知道我們家是不是也要撤','鄰居都沒走我幹嘛走','我看水面就知道要不要走'],
 quakefire_cover_repair:['穩住桌腳才不會失去掩護','杯子破了會割傷人','碗盤太貴了不能摔']
};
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
   const reasons=process.argv.includes('--reasons')?examples[target]:null;
   if(process.argv.includes('--reasons')&&!reasons) continue;
   const s=rt.start();
   let v=rt.snapshot(s);
   for(const optionId of path){
    if(v.decision.id===target)break;
    v=rt.submitChoice(s,{decisionId:v.decision.id,optionId,revision:v.revision,inputId:'test'+v.revision});
   }
   if(v.decision?.id!==target)throw Error(set.file);
   const options=pack.decisions.find(d=>d.id===target).options;
   const contexts=options.map(o=>qa.coachContext(pack,target,o.id,v.state,profile||pack.coach));
   const row=await page.evaluate(async ({kb,contexts,question,target,reasons})=>{
    const api=globalThis.PocketRagQa,svc=api.localAiService(globalThis.PocketRagWebModel);
    const coach=[];
    for(const [n,context] of contexts.entries()){
     const reason=reasons?.[n]??(n?'我覺得這樣比較快，想先試試看':context.input.why);
     const out=await api.coach(kb,{context,reason,skipped:null,requestId:target+n},svc);
     coach.push({id:context.optionId,reason,choice:context.input.choice.text,validation:out.validation,
       raw:out.generation?.text,displayed:out.text,ttft:out.generation?.ttftMs,ms:out.generation?.latencyMs});
    }
    return {target,coach,qa:question?(await api.answerQuestion(kb,question,false,svc)).record:null};
   },{kb,contexts,reasons,question:ask?questions[index]:null,target});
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
