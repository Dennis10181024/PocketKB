// 僅衍生 Android 研究用短版，不覆寫原包或自主練習進度。
const fs=require('node:fs'), path=require('node:path'), crypto=require('node:crypto')
const dir=path.resolve(__dirname,'../web-pwa/scenarios/choice')
const read=file=>JSON.parse(fs.readFileSync(path.join(dir,file),'utf8'))
const write=(file,data)=>{
  const bytes=JSON.stringify(data)+'\n'
  fs.writeFileSync(path.join(dir,'guided',file),bytes)
  return crypto.createHash('sha256').update(bytes).digest('hex')
}
const {validatePack}=require('../web-pwa/choice-pack')
const {createRuntime}=require('../web-pwa/choice-runtime')
const scenes=read('scenes.json'), manifest=read('manifest.json'), output=[], guided={}, vectors=[]
fs.mkdirSync(path.join(dir,'guided'),{recursive:true})
function shorten(x,cut){
  if(!x||typeof x!=='object')return
  if(x.clock && typeof x.clock==='object'){
    for(const k of Object.keys(x.clock))x.clock[k]-=cut.filter(n=>n<x.clock[k]).length
  }
  for(const v of Object.values(x))shorten(v,cut)
}
// 現場線索、兩種動機、兩個可再思考的角度。避免直接重列原題選項。
const material={
 main:'腳下的搖晃|我怕東西砸下來|我怕留在這裡出不去|桌子和我隔多遠|走道上有什麼在動',
 companion:'小維的反應|我想讓他安心|我怕他自己跑走|他聽不聽得到我|他現在站在哪裡',
 aftershock:'再次晃動的地板|我以為一下就會停|我怕被移動的家具撞到|身旁哪裡能站穩|隊伍還有沒有在動',
 stairs:'樓梯間的人流|我擔心落單|我想避開擁擠|前面的人有多快|腳下有沒有障礙',
 outside:'通往操場的路|我想趕快集合|我想遠離人群|地上有什麼|頭頂有什麼',
 roll_call:'點名時的聲音|我怕老師找不到人|我想確認同學在哪|誰看得見我|誰知道同學的位置',
 door:'門邊的煙|我想看清走廊|我想爭取離開的時間|煙從哪裡來|眼前哪段路看得清',
 roommate:'小岑的焦慮|我怕她衝出去|我也很擔心其他人|她離門有多遠|她現在能聽進什麼',
 report:'電話接通的那一刻|我怕講不清楚|我想趕快通知大家|接電話的人知道什麼|哪些事只有現場知道',
 seal:'房門底下的縫|我想找最快的辦法|我怕手邊的東西不夠用|煙從哪裡滲進來|我手邊有什麼',
 window:'窗戶附近的狀況|我想讓外面看見|我想呼吸新鮮空氣|外面的人看得到什麼|風把煙帶往哪裡',
 handoff:'門外的喊聲|我想先確定來的是誰|我怕漏帶東西|對方聽得到什麼|聲音離我多遠',
 flood_power:'腳邊的地面|我擔心後面會停電|我想先顧好家電|腳下有水嗎|手邊的設備乾不乾',
 flood_wet_panel:'進屋的水|我怕家電損壞|我想避免電路出問題|電箱離我多遠|我會經過哪裡',
 flood_basement:'車庫入口|我不想讓車泡水|我怕阿哲一個人去|坡道的水往哪流|阿哲現在在哪裡',
 flood_road:'路面的積水|我想快點離開|我怕車子熄火|我看得見路面嗎|水流有多快',
 flood_vertical:'樓梯和門口|我擔心被困住|我想保留退路|哪裡還能落腳|水位變得多快',
 flood_call:'求救的位置|我怕手機沒電|我怕沒人知道我們在這|從外面看得見哪裡|接線員聽到了什麼',
 metro_distance:'車廂裡的人潮|我想知道出了什麼事|我怕和同伴走散|人群往哪邊移動|哪裡留有空間',
 metro_intercom:'車廂內的聲音|我怕沒人發現|我想讓別人幫忙|誰聽得到我|我能看清楚什麼',
 metro_doors:'車門外的環境|我急著離開|我想知道車停了沒|外面能落腳嗎|列車還在動嗎',
 metro_platform:'月臺上的人流|我怕跟不上|我想找同行的人|哪裡人最多|人群往哪走',
 metro_hide:'周圍的動靜|我怕錯過消息|我想確認別人的位置|什麼聲音會傳出去|附近能看見什麼',
 metro_report:'站外的通報|我怕說錯|我希望有人來幫忙|我親眼看見什麼|哪些是別人轉述的',
 quakefire_cover:'震動中的房間|我怕出口被擋住|我怕物品掉下來|我身邊有什麼|我能站穩嗎',
 quakefire_gas:'停搖後的氣味|我想找出來源|我怕設備還在運轉|哪裡聞得到|附近有哪些設備',
 quakefire_route:'原先的通道|我熟悉這條路|我怕改道太慢|哪裡看不清楚|震後什麼變了',
 quakefire_smoke:'眼前的煙|我擔心沒退路|我想趕快找到出口|煙往哪裡走|還看得見多遠',
 quakefire_after:'再度晃動的地面|我怕耽誤時間|我擔心又有東西掉下|手邊有什麼|附近哪裡有煙',
 quakefire_call:'震後的求救電話|我怕訊號斷掉|我想讓外面知道現況|位置有沒有變|對方還不知道什麼'
}
function addDirections(scene,p){
 for(const [id,row] of Object.entries(scene.decisions)){
   const d=p.decisions.find(x=>x.id===id)
   if(!d){delete scene.decisions[id];continue}
   const [cue,r1,r2,a1,a2]=(material[id]||[d.review.topic,'我想先爭取時間','我想讓別人發現我的位置','我當時能看見什麼','我還能聽到什麼'].join('|')).split('|')
   row.guidance={}
   for(const o of d.options.filter(o=>o.class!=='correct')){
     row.guidance[o.id]={directionId:id,question:material[id]?'想到'+cue+'，你當時在意的是哪一點？':'回想這一步，你還留意到什麼？',
       reasonSuggestions:[r1,r2],answerSuggestions:['我會注意'+a1,'我會注意'+a2],
       coreGap:o.class==='partial'&&['door','report','companion','flood_call','metro_intercom','quakefire_call'].includes(id)}
   }
 }
}
const plans=[
 ['earthquake-school',[5,7],['assembly','assembly_repair'],['assembly_event']],
 ['fire-dorm',[],['contact','restore_line'],['battery']],
 ['flood-low-home-draft',[6,7],['flood_signal','flood_signal_repair','flood_recovery'],['scene_flood_signal','scene_flood_recovery']],
 ['metro-attack-draft',[5],['metro_barrier'],['scene_metro_barrier']],
 ['earthquake-fire-draft',[1],['quakefire_assess','peer_retry'],['scene_quakefire_assess']]
]
function school(p){
 const peer=p.decisions.find(d=>d.id==='companion')
 peer.prompt='小維指著後門，地板還在晃。我怎麼回他？'
 const lines={
   reassure_peer:'我跟小維說我也會怕，請他一起躲在桌下聽老師。',
   wait_peer:'我請小維起身扶著門框，等老師說可以走再出發。',
   watch_door:'我對小維說：「走，我陪你到後門看看出路。」',
   stop_peer:'我大聲叫小維縮回桌下，免得他走到門邊跌倒。'
 }
 for(const o of peer.options)o.text=lines[o.id]
 peer.review.mistakes.wait_peer.problem='請小維到門框等指示，會讓他在搖晃中離開掩護。'
 const n=p.presentation.narration
 n.aftershock_event=['主震剛停，餘震又來了。窗玻璃嗡嗡作響，腳下的地板再次晃動。','教室才安靜下來，餘震就來了。窗邊的椅子滑開，在地上刮出刺耳的一聲。']
 n.option_wait_peer=['小維依我說的扶住門框，腳步在晃動的門旁停下。他回頭等著老師開口。','「現在可以走嗎？」小維扶著門邊，桌椅碰撞的聲音蓋過他的話。']
 n.peer_proposal=['腳下還在搖。小維撐著椅背想站起來，指著後門問我：「要不要趁現在走？」','桌腳不停刮地。「我好怕，先出去好不好？」小維半站起來，手伸向門把。']
 n.ask_peer[1]='小維抹了一下手心，指著前面：「我聽到老師喊我們班了。」'
 if(JSON.stringify(p).includes('隔壁班'))throw Error('仍有舊提議')
 return p
}
for(const [name,cut,drop,beats] of plans){
 const file=name+'.json',entry=manifest.packs.find(e=>e.file===file)
 let p=read(file)
 const scene=scenes[entry.id], decision=id=>p.decisions.find(d=>d.id===id)
 const lessons=p.decisions.filter(d=>drop.includes(d.id)&&!d.scoreWhenEncountered).map(d=>d.review.why)
 p.meta.version='2.0.0'
 p.decisions=p.decisions.filter(d=>!drop.includes(d.id))
 p.beats=p.beats.filter(b=>!beats.includes(b.id))
 p.consequences=p.consequences.filter(c=>!drop.includes(c.decisionId))
 for(const b of p.beats){
   b.at-=cut.filter(t=>t<b.at).length
   if(beats.includes(b.after?.beat)){
     if(name==='earthquake-fire-draft')delete b.after
     else b.after.beat=name==='earthquake-school'?'outside_event':'scene_metro_hide'
   }
 }
 p.limits.maxTurns-=cut.length
 shorten(p,cut)
 if(name==='earthquake-school'){
   p=school(p)
   scene.decisions.companion.ask='剛才腳下的感覺，會讓你怎麼回應小維？'
   const roll=decision('roll_call').options[0]
   roll.steps.unshift({kind:'principle',id:'stay_group'})
   roll.text='我回到班上應聲報到，說明小維的位置和傷勢。'
 }
 if(name==='fire-dorm'){
   p.coach.spoilers=p.coach.spoilers.filter(r=>!beats.includes(r.beat))
   p.coach.keyDecisions=['door','roommate','report','handoff']
   p.coach.branchNotes=p.coach.branchNotes.filter(n=>!n.at.some(id=>drop.includes(id)))
   const all=new Set(p.decisions.flatMap(d=>d.options.map(o=>o.id)))
   for(const id in p.coach.feedback)if(!all.has(id))delete p.coach.feedback[id]
   decision('wait').scoreWhenEncountered=true
   for(const b of p.beats){
     if(b.id==='arrival')b.at=5
     if(b.id.startsWith('plan_arrival'))b.normal=JSON.parse(JSON.stringify(b.normal).replace(/,7\]/g,',5]'))
   }
 }
 if(name==='flood-low-home-draft'){
   decision('flood_basement').prompt='我的車還在地下室。阿哲握著鑰匙，坡道底下傳來水聲，我打算怎麼辦？'
   p.presentation.narration.scene_flood_basement=['水正往車庫流。阿哲攥著我的車鑰匙，轉過來問我：「你的車怎麼辦？要我陪你去嗎？」','地下車庫傳來拍水聲。鑰匙環碰到欄杆，阿哲說：「你車還在下面，我去幫忙移？」']
   p.consequences.find(c=>c.id==='missed_location_signal').when={all:[{clock:{eq:6}},{fact:'called',eq:false}]}
 }
 if(name==='metro-attack-draft'){
   p.presentation.narration.scene_metro_report=['人潮散開，站務人員指向出口。我走到站外安全區，耳邊還有人在轉述車廂裡的事。','通往站外的路空出來了。我和小宇走到站外安全區，身旁的人各自說著剛才的情況。']
   decision('metro_report').prompt='站外有人轉述車上的事，跟我看見的不完全一樣。我要怎麼通報？'
 }
 if(name==='earthquake-fire-draft'){
   const key=p.beats[0].normal.narration
   p.presentation.narration[key]=p.presentation.narration[key].map(line=>'主震停了。'+line)
 }
 validatePack(p,read('schema-v1.json'))
 const r=createRuntime(p),s=r.start()
 let v=r.snapshot(s),route=[]
 while(!v.state.ending && route.length<16){
   const d=decision(v.state.decisionId),o=d.options.find(o=>o.class==='correct')
   route.push(o.id)
   v=r.submitChoice(s,{decisionId:d.id,optionId:o.id,inputId:'choice-'+v.revision,revision:v.revision})
 }
 console.log(name,route.join(),v.state.ending?.type,r.debrief(s).score?.total)
 if(route.length!==6||r.debrief(s).score.total!==100)throw Error(name)
 for(const kind of ['safe','mistake','fatal']){
   const session=r.start(), steps=[]
   let view=r.snapshot(session),taken=false
   while(!view.state.ending && steps.length<24){
     const d=decision(view.state.decisionId)
     const bad=kind==='fatal'?d.options.find(x=>x.steps.some(t=>d.id!=='flood_wet_panel'&&t.kind==='hazard'&&p.catalog.hazards.some(h=>h.id===t.id&&h.fatalEndingId))):d.options.find(x=>x.followUp)
     const o=(!taken&&kind!=='safe'&&bad)||d.options.find(x=>x.class==='correct')
     if(o===bad)taken=true
     view=r.submitChoice(session,{decisionId:d.id,optionId:o.id,inputId:'choice-'+view.revision,revision:view.revision})
     steps.push({option:o.id,decision:d.id,clock:view.state.clock,ending:view.state.ending})
   }
   if(kind==='fatal'&&!view.state.ending.type.startsWith('CRITICAL'))throw Error(name)
   if(!view.state.ending||kind!=='safe'&&!taken)throw Error(name)
   vectors.push({id:entry.id,kind,steps,score:r.debrief(session).score.total})
 }
 output.push({...entry,sha256:write(file,p)})
 addDirections(scene,p)
 guided[entry.id]={...scene,lessons}
}
write('manifest.json',{packs:output})
write('scenes.json',guided)
write('routes.json',{vectors})
