'use strict';

const fs=require('node:fs');
const {createRuntime}=require('../web-pwa/choice-runtime');
const {ranges,narrationIssues}=require('./narration-audit');
const {references}=require('./revise-descent-and-narration');
const dir='../web-pwa/scenarios/choice/';
const titles={
  'fire-dorm':'宿舍火災',
  'earthquake-school':'學校地震',
  'flood-low-home-draft':'低窪淹水',
  'metro-attack-draft':'捷運突發騷動',
  'earthquake-fire-draft':'震後火災'
};
const selected=process.argv.slice(2);
if(selected.some(id=>!Object.hasOwn(titles,id)))throw new Error('未知的劇本檔名');
const cell=text=>String(text).replaceAll('|','｜').replaceAll('\n','<br>');
const compact=text=>[...text.replace(/[\s\p{P}]/gu,'')].length;
fs.mkdirSync('docs/narration',{recursive:true});

for(const [file,title] of Object.entries(titles)){
  if(selected.length&&!selected.includes(file))continue;
  const pack=require(dir+file+'.json');
  const cooccurs=new Map();
  createRuntime(pack).verifyReachability({onTurn(before,after){
    const keys=Object.keys(after.narrationCounts).filter(id=>after.narrationCounts[id]!==before.narrationCounts[id]);
    for(const id of keys){
      if(!cooccurs.has(id))cooccurs.set(id,new Map());
      for(const other of keys)if(other!==id){
        const counts=cooccurs.get(id);
        counts.set(other,(counts.get(other)||0)+1);
      }
    }
  }});
  const byKey=new Map();
  for(const ref of references(pack)){
    if(!byKey.has(ref.id))byKey.set(ref.id,[]);
    const owner=ref.trail.join(' → ')||ref.path;
    const extra=ref.conditions.length?' '+JSON.stringify(ref.conditions):'';
    byKey.get(ref.id).push(owner+'（'+ref.path+'）'+extra);
  }
  const issues=narrationIssues(pack);
  const report=['# '+title+'旁白工作表','',
    '**草稿，待人工審查。** 每列對應一個旁白鍵，改寫時維持結算資料與引用關係。','',
    '觸發欄列出資料節點與條件所在路徑。同回合欄前 6 名依狀態圖中共同結算的次數排序，次數並非真人資料。開場、觀察和單獨問同伴通常獨立顯示。字數不計空白與標點。','',
    '| key | 角色 | 何時觸發 | 同回合常出現 | 目前內容 | 目標字數 |',
    '| --- | --- | --- | --- | --- | --- |'];
  for(const [id,lines] of Object.entries(pack.presentation.narration)){
    const role=pack.presentation.narrationRoles[id];
    const related=[...(cooccurs.get(id)??[])].sort((a,b)=>b[1]-a[1]||a[0].localeCompare(b[0])).slice(0,6).map(([key])=>'\x60'+key+'\x60');
    report.push('| '+['\x60'+id+'\x60',role,[...new Set(byKey.get(id))].join('<br>'),
      related.join('、')||'—',lines.map(line=>line+'（'+compact(line)+' 字）').join('<br>'),ranges[role].join('–')].map(cell).join(' | ')+' |');
  }
  report.push('','## 旁白 lint','',...(issues.length?issues.map(issue=>'- '+issue.message):['此劇本旁白通過嚴格檢查。']));
  fs.writeFileSync('docs/narration/'+file+'.md','\ufeff'+report.join('\n')+'\n','utf8');
}
