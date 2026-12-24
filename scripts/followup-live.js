'use strict';
const {withOfflineGemma}=require('./rag-web-live');
const {createRuntime}=require('../web-pwa/choice-runtime');
const qa=require('../web-pwa/rag-qa');
const base=require('../web-pwa/kb/fire.json');
const profiles=require('../web-pwa/kb/profiles.json');
const {scenarios}=require('../web-pwa/scenarios/choice/test-vectors.json');
const reasons={
  door:'我想找比較沒煙的地方',
  main:'櫃子旁的空隙應該夠大',
  metro_distance:'我想拍影片給警察當證據',
  flood_power:'放在桌上就碰不到水了',
  typhoon_light:'蠟燭很亮找東西比較快',
  home_cover:'抓緊櫃子它就不會倒了',
  slide_alert:'去年的路線我很熟',
  lake_alert:'鄰居住很久應該比較懂',
  quakefire_cover:'杯子打破會割到腳'
};
async function main(){
  const result=await withOfflineGemma(process.argv[2],{},async page=>{
    const rows=[];
    for(const s of scenarios){
      const pack=require('../web-pwa/scenarios/choice/'+s.file);
      const profile=profiles[pack.meta.id],kb=qa.scenarioKb(base,profile);
      const rt=createRuntime(pack),session=rt.start();
      let v=rt.snapshot(session);
      const d=pack.decisions.find(row=>row.id===v.decision.id);
      const choice=d.options[1];
      if(choice.class==='correct')throw Error('Test needs a non-correct option for '+d.id);
      const inputs=[[d.id, choice.id, reasons[d.id]]];
      if(v.decision.id==='door')inputs.push(['door','elevator','電梯還亮著應該有電可以下樓'],['door','elevator','小岑腳痛我怕她走不動']);
      if(v.decision.id==='flood_power')inputs.push(['flood_wet_panel','flood_wet_panel_risk','水很淺而且我有穿鞋']);
      for(const [id,option,reason] of inputs){
        for(const optionId of s.cases.find(c=>c.id==='all-correct').choices){
          if(v.decision.id===id)break;
          v=rt.submitChoice(session,{decisionId:v.decision.id,optionId,revision:v.revision,inputId:'test'+v.revision});
        }
        if(!reason||v.decision.id!==id)throw Error(id);
        const context=qa.coachContext(pack,id,option,v.state,profile||pack.coach);
        const out=await page.evaluate(async({kb,context,reason})=>{
          const api=globalThis.PocketRagQa,svc=api.localAiService(globalThis.PocketRagWebModel);
          let raw;
          const generate=svc.generate;
          svc.generate=async req=>{const g=await generate(req);raw=g.text;return g;};
          const out=await api.followUp(kb,{context,reason,requestId:'smoke',fallback:'script'},svc);
          return {raw,...out};
        },{kb,context,reason});
        rows.push({id,option,reason,...out});
        console.error(id,out.validation,out.raw,out.totalMs);
      }
    }
    return {rows};
  });
  console.log(JSON.stringify(result,null,2));
}
main().catch(error=>{console.error(error);process.exitCode=1;});
