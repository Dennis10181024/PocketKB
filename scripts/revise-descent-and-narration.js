'use strict';

const fs=require('node:fs');
const {execFileSync}=require('node:child_process');
const {createHash}=require('node:crypto');
const {createRuntime}=require('../web-pwa/choice-runtime');
const data=require('./descent-revision-data');
const authored=require('./immersion-content');
const folder='web-pwa/scenarios/choice/';
const base='9aaa9e4', coreBase='256aaac';
const read=(file,ref=base)=>JSON.parse(execFileSync('git',['show',ref+':'+file],{encoding:'utf8'}));
const write=(file,value)=>fs.writeFileSync(file,JSON.stringify(value,null,2)+'\n');
const digest=file=>createHash('sha256').update(fs.readFileSync(file)).digest('hex');
const exposureFor=(name,id)=>({
  'fire-dorm':id==='elevator'||id==='smoke'?'smoke':null,
  'earthquake-school':'trauma',
  'flood-low-home-draft':'harm',
  'metro-attack-draft':'harm',
  'earthquake-fire-draft':'harm',
})[name];
const manifest=read(folder+'manifest.json');
const vectors=read(folder+'test-vectors.json');
const audit=read('online-coach/test/step51b-option-audit.json');
const safeEdits={
  'fire-dorm':{elevator_d1:['我按鈕求救、報樓層，再說明外面有煙。',3]},
  'earthquake-school':{elevator_d1:['我按對講鈕、喊求救，再報這部電梯位置。',3]},
  'flood-low-home-draft':{flood_road_act_risk_d1:['我打電話求助、報車號，再說所在位置。',3]},
  'metro-attack-draft':{metro_distance_act_risk_d1:['我快步走向遠離後方騷動的車廂。',1]},
  'earthquake-fire-draft':{quakefire_smoke_act_risk_d2:['我停步、按通話鍵、說出樓梯的位置。',3]},
};

function references(pack){
  const refs=[];
  const walk=(value,path,context=[],guards=[])=>{
    if(Array.isArray(value)){value.forEach((row,index)=>walk(row,path.concat(index),context,guards));return;}
    if(!value||typeof value!=='object')return;
    const trail=value.id?context.concat(value.id):context;
    const conditions=guards.concat(Object.fromEntries(
      ['at','after','fromCount','when','phase'].filter(key=>Object.hasOwn(value,key)&&!value[key]?.always)
        .map(key=>[key,value[key]])));
    for(const [key,item] of Object.entries(value)){
      if (key==='narration'&&typeof item==='string'||key==='openingNarration'){
        refs.push({owner:value,key,id:item,path:path.map(String).join('.'),trail,
          conditions:conditions.filter(item=>Object.keys(item).length)});
      } else if(key!=='narration'&&key!=='narrationRoles')walk(item,path.concat(key),trail,conditions);
    }
  };
  walk(pack,[]);
  return refs;
}

function role(ref){
  const {key,path,id}=ref;
  if(key==='openingNarration')return 'opening';
  if(path.startsWith('endings'))return 'ending';
  if(path.startsWith('consequences')||path.startsWith('catalog.hazards'))return 'consequence';
  if(path.startsWith('presentation.askCompanion')||/^(?:npc_|peer_proposal|companion_observation)/u.test(id))return 'npc';
  if(path.startsWith('catalog')||path.startsWith('decisions'))return 'action';
  return 'world';
}

function normalizeNarration(pack,core){
  const sheet=pack.presentation.narration;
  for(const [key,lines] of Object.entries(core.presentation.narration)){
    if(key!==pack.initial.openingNarration&&sheet[key])sheet[key]=lines;
  }
  if(pack.meta.hazard==='earthquake')for(const key of ['hazard_jump_window','hazard_elevator','hazard_wire']){
    sheet[key]=sheet[key].filter(line=>line!=='通路中斷，我無法繼續跟隊撤離。');
  }
  if(pack.meta.hazard==='fire'){
    for(const key of ['principle_address','principle_room','principle_headcount','principle_condition']){
      sheet[key]=[sheet[key][0].replace('我向接線員','')];
    }
    for(const key of ['smoke_moderate','smoke_severe']){
      sheet[key]=sheet[key].map(line=>line.replace('濃煙暴露累積：吸入濃煙後',''));
    }
  }
  const refs=references(pack);
  const priority=['consequence','ending','opening','npc','world','action'];
  const grouped=new Map();
  for(const ref of refs){
    if(!sheet[ref.id])throw Error('Missing core '+ref.id);
    const fingerprint=JSON.stringify([...sheet[ref.id]].sort());
    if(!grouped.has(fingerprint))grouped.set(fingerprint,[]);
    grouped.get(fingerprint).push(ref);
  }
  const out={}, roles={};
  for(const group of grouped.values()){
    const chosen=[...group].sort((a,b)=>priority.indexOf(role(a))-priority.indexOf(role(b)))[0];
    for(const ref of group)ref.owner[ref.key]=chosen.id;
    out[chosen.id]=sheet[chosen.id];
    roles[chosen.id]=role(chosen);
  }
  pack.presentation.narration=out;
  pack.presentation.narrationRoles=roles;
}

function replaceOption(pack,opt,item,tone){
  if(item)opt.text=item[0];
  const entry=audit[pack.meta.id+':'+opt.id];
  entry.text=opt.text;
  if(item)entry.visibleActions=item[1];
  if(tone)entry.tone=tone;
}
function revise(pack,name,guide){
  const sheet=pack.presentation.narration;
  sheet.companion_observation=sheet.companion_observation?.map(line=> {
    const quoted=line.match(/[^。！？]*[：:][「『].*[」』]/u)?.[0];
    return quoted?.replace(/^.{0,22}，(?=我聽見)/u,'')??line;
  });
  if(!sheet.companion_observation)delete sheet.companion_observation;
  if(name==='flood-low-home-draft')sheet.flood_basement_partial=[
    '濕冷貼在我的掌心。我抓住扶手退開，喊阿哲別再往下看，他手裡還抓著鑰匙。',
    '坡道底下的水聲一陣一陣傳來。我抓著扶手讓出路，朝阿哲喊了一句，他還站在入口附近。',
  ];
  for(const hazard of pack.catalog.hazards.filter(row=>row.downhill)){
    const id=hazard.id;
    const [level,label,delay,rounds]=guide[id];
    const route=hazard.downhill;
    route.entryInjury={id:id+'_entry',subject:'player',label,severity:level};
    route.severeInjury={id:id+'_worse',subject:'player',label:label+'加重',severity:'SEVERE'};
    for(const result of [hazard.normal,...(hazard.cases??[]).map(row=>row.result)]){
      result.effect.delay=delay;
      if(result.effect.injuries)result.effect.injuries=result.effect.injuries.filter(i=>i.subject!=='player');
    }
    const assisted=pack.endings.find(row=>row.id===route.mitigatedEndingId);
    assisted.type='CRITICAL_RESCUE';
    pack.endings.find(row=>row.id===hazard.fatalEndingId).injury='fromInjuries';
    sheet[assisted.narration]=authored[name].downhill[id].mitigatedLines.map(line=>
      line.replaceAll('行控','站務人員').split(/我把注意力放回|我先穩住呼吸/u)[0]);
    // Inspection and settlement retain the authored core. Changed consequences
    // get short factual lines so the worksheet has an accurate starting point.
    for(const [index,decisionId] of route.decisions.entries()){
      const decision=pack.decisions.find(row=>row.id===decisionId);
      const [safe,myth,risk]=decision.options;
      const [mythEdit,riskEdit,riskEffect]=rounds[index];
      replaceOption(pack,safe,safeEdits[name]?.[decisionId]);
      replaceOption(pack,myth,mythEdit,'果斷');
      replaceOption(pack,risk,riskEdit,'果斷');
      const plain=text=>text.replace(/。$/u,'');
      sheet[safe.narration]=[safe.text];
      sheet[myth.narration]=[myth.text];
      sheet[risk.narration]=[riskEffect+'。'];
      const mythRule=pack.catalog.hazards.find(row=>row.id===myth.steps[0].id);
      const riskRule=pack.catalog.hazards.find(row=>row.id===risk.steps[0].id);
      mythRule.normal.effect.delay='受困後延後通報或定位';
      mythRule.review.why='先處理次要事項，讓外界較晚取得位置或現況。';
      riskRule.normal.effect.delay=riskEffect;
      riskRule.review.why=riskEffect+'。';
      riskRule.review.tip='受困時，'+plain(safe.text).replace(/^我/u,'')+'。';
      const field=exposureFor(name,id);
      if(field)riskRule.normal.effect.add={['exposure.'+field]:1};
    }
  }
}

function play(pack,choices){
  const runtime=createRuntime(pack,{random:()=>.41}),session=runtime.start();
  let view=runtime.snapshot(session);
  for(const optionId of choices){
    const {decision,revision}=view;
    view=runtime.submitChoice(session,{decisionId:decision.id,optionId,revision,inputId:'migration-'+revision});
  }
  return view;
}

function descentVectors(pack,name){
  const runtime=createRuntime(pack),sample=new Map(),paths=new WeakMap();
  const riskFields=new Map(pack.catalog.hazards.filter(row=>row.downhill).map(row=>[row.id,row]));
  runtime.verifyReachability({
    consistentInjury:true,
    onTurn(before,after,option){
      if(paths.has(before)||before.clock===0&&!before.downhill){
        const path=[...(paths.get(before)??[]),option.id];
        paths.set(after,path);
        if(after.downhill&&after.downhill.index===0){
          const id=after.downhill.hazardId;
          const previous=sample.get(id);
          if(!previous||path.length<previous.path.length)sample.set(id,{path,state:after});
        }
      }
    },
  });
  const order=['ok','myth','risk'],tally={NONE:0,MILD:1,MODERATE:2,SEVERE:3};
  return [...riskFields].flatMap(([id,{downhill:route,fatalEndingId}])=>{
    const {path,state}=sample.get(id);
    const prior=state.injuries.filter(i=>i.subject==='player').reduce((a,i)=>tally[i.severity]>tally[a]?i.severity:a,'NONE');
    return order.flatMap((first,a)=>order.map((second,b)=>{
      const ending=a+b>=2?'CRITICAL_FAILURE':'CRITICAL_RESCUE';
      const injury=a+b?'SEVERE':prior;
      const exposure={...state.exposure};
      const field=exposureFor(name,id);
      if(field)exposure[field]+=(a===2)+(b===2);
      return {id:'descent-'+id+'-'+first+'-'+second,
        choices:[...path,...route.decisions.map((decision,index)=>decision+'_'+[first,second][index])],
        expected:{clock:state.clock+2,ending,injury,exposure,endingId:ending==='CRITICAL_FAILURE'?fatalEndingId:route.mitigatedEndingId},
      };
    }));
  });
}

if(require.main===module){
  for(const [name,guide] of Object.entries(data)){
    const file=name+'.json';
    const pack=read(folder+file),core=read(folder+file,coreBase);
    pack.meta.version=pack.meta.version.replace(/[0-9]+$/u,value=>String(Number(value)+1));
    revise(pack,name,guide);
    normalizeNarration(pack,core);
    write(folder+file,pack);
    const sha=digest(folder+file);
    manifest.packs.find(row=>row.file===file).sha256=sha;
    const suite=vectors.scenarios.find(row=>row.file===file);
    suite.packSha256=sha;
    for(const row of suite.cases){
      if(!row.id.startsWith('fatal')&&row.id!=='downhill-assisted')continue;
      const {state}=play(pack,row.choices);
      const {ending,exposure,clock}=state;
      Object.assign(row.expected,{clock,ending:ending.type,injury:ending.injury,exposure});
    }
    suite.cases.push(...descentVectors(pack,name));
  }
  write(folder+'manifest.json',manifest);
  write(folder+'test-vectors.json',vectors);
  write('online-coach/test/step51b-option-audit.json',audit);
}
module.exports={references};
