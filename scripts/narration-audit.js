'use strict';

const {createHash}=require('node:crypto');
const ranges={action:[10,35],world:[30,80],consequence:[30,80],npc:[10,80],opening:[100,160],ending:[30,80]};
const compact=text=>text.replace(/[\s\p{P}]/gu,'');
const template=/我一時還能清楚聽見自己的呼吸聲|其餘動靜還混在一塊|我把注意力放回眼前可控的下一步|再根據現場變化決定下一步/u;
const hash=value=>createHash('sha256').update(JSON.stringify(value)).digest('hex');

function narrationIssues(pack){
  const roles=pack.presentation.narrationRoles;
  if(!roles)return [];
  const entries=[], issues=[], sentences=new Map();
  const add=(kind,anchors,message)=>issues.push({kind,hash:hash([kind,...anchors]),message});
  for(const [id,lines] of Object.entries(pack.presentation.narration)){
    const role=roles[id];
    const [min,max]=ranges[role];
    for(const [index,line] of lines.entries()){
      const label=id+' #'+(index+1);
      const anchor=[id,index,line,role];
      const chars=[...compact(line)];
      if(template.test(line))add('template',[anchor],label+'｜殘留共用套句。');
      if(chars.length<min||chars.length>max)add('length',[anchor],label+'｜'+role+' '+chars.length+' 字，範圍 '+min+'–'+max+'。');
      for(const phrase of line.split(/[。！？;；\n]+/u).map(compact).filter(Boolean)){
        if(!sentences.has(phrase))sentences.set(phrase,[]);
        sentences.get(phrase).push({label,anchor});
      }
      const grams=new Set();
      for(let i=0;i+6<=chars.length;i++)grams.add(chars.slice(i,i+6).join(''));
      entries.push({label,anchor,grams});
    }
  }
  for(const group of sentences.values())if(group.length>2)
    add('repeat',group.map(row=>row.anchor),group.map(row=>row.label).join('、')+'｜同一句 '+group.length+' 次。');
  for(let i=0;i<entries.length;i++)for(let j=i+1;j<entries.length;j++){
    const a=entries[i],b=entries[j];
    const [small,large]=a.grams.size<=b.grams.size?[a.grams,b.grams]:[b.grams,a.grams];
    if(!small.size)continue;
    let common=0;
    for(const gram of small)if(large.has(gram))common++;
    if(common/small.size>.30)add('overlap',[a.anchor,b.anchor],a.label+'／'+b.label+'｜6-gram 重疊 '+(100*common/small.size).toFixed(1)+'%。');
  }
  return issues;
}

module.exports={ranges,narrationIssues};
