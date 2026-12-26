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
const stories=require('./gcs-stories')
const motives=Object.fromEntries(`door:我以為轉彎不同就算兩條路|我想先熟悉最近的樓梯
roommate:我以為警報會一起連線報案|我想確定真的起火再通報
report:我以為手機會傳送精確位置|我覺得消防隊最需要知道火因
window:我擔心換路反而迷路|我想趁電梯有電節省時間
seal:我覺得水可以擋住煙|我以為捂住鼻子就能穿過去
handoff:我信任同學轉傳的消息|我擔心他還在裡面
main:我以為有幾秒可以跑出去|我想先知道地震有多大
companion:我聽過三角空間能保命|我想讓他快點到戶外
aftershock:我怕和隊伍走散|我覺得門框比較穩
stairs:我以為同一個地震數字會一樣|我以為數字不同就是兩次地震
outside:我想離電線遠一點|我想幫大家清出一條路
roll_call:我相信隔壁班的消息|我怕老師白跑一趟
flood_power:我以為地圖是即時更新|我以為整區都被水包圍
flood_wet_panel:我以為穿雨鞋可以絕緣|我覺得用工具比較安全
flood_basement:我想再看一眼水深|我怕車子泡水報廢
flood_road:我記得巷子很平坦|我覺得抓牢就不會跌倒
flood_vertical:我想讓人從遠處看見|我想讓消防員好找
flood_recovery:我以為清水就能喝|我覺得過濾兩次就夠了
metro_distance:我想幫警察留下證據|我覺得人多比較有把握
metro_intercom:我以為按鈕會接到車站|我怕隔著話筒說不清楚
metro_doors:我以為前面的人比較清楚|我想趕快離開車廂
metro_platform:我想從小路避開人潮|我怕走錯方向
metro_hide:我覺得有人拉著很穩|我想在下一班車來之前取回
metro_report:我不確定兩個號碼的分工|我想先把傷者人數弄清楚
quakefire_assess:我以為焦味一定是電線|我想等更明確的跡象
quakefire_gas:我想讓空氣快點流通|我覺得房東懂管線
quakefire_smoke:我以為燈亮就代表可以走|我想走熟悉的樓梯
quakefire_call:我想讓救援端知道最壞狀況|我怕提供錯誤消息
quakefire_after:我以為火熄了就能回去|我以為房子安全就能開瓦斯
quakefire_cover:我以為問題出在牆上|我想先測試有沒有電`.split('\n').map(line=>{const [id,pair]=line.split(':');return [id,pair.split('|')]}))
const references=read('transfer-v1.json').episodes
const topics={
 'fire-dorm':[1,0,2,3,2,3],
 'earthquake-school':[0,1,2,2,3,3],
 'metro-attack-draft':[0,1,2,2,3,0],
 'flood-low-home-draft':[0,1,1,2,3,4],
 'earthquake-fire-draft':[0,1,2,3,4,4]
}
const endings={
 'fire-dorm':['集合點的名單核對完了，我和小岑都在操場上。','我和小岑到了集合點，清點和聯絡比預期花了更久。'],
 'earthquake-school':['老師收起名冊，我和小維一起留在操場等通知。','我和小維留在操場，老師花了更久才完成這一排的確認。'],
 'flood-low-home-draft':['我和阿哲回到家，桌上放著今晚要用的飲用水。','想起那晚多等的時間，阿哲望了一眼牆上的水痕。'],
 'metro-attack-draft':['我和小宇在出口旁讓出通道，站務人員接著處理現場。','我們在站外留了下來，直到現場人員核對完通報。'],
 'earthquake-fire-draft':['我和怡安留在開放區，等候檢查結果。','我和怡安重新清點損壞的設備，把還沒查明的項目記下來。']
}
const routes={
 'fire-dorm':['elevator','電梯樓層燈停住了，門邊有煙味。','小岑指著轎廂的通話面板。','轎廂外傳來人聲，門還是關著。','小岑問：「他們聽得見我們嗎？」'],
 'earthquake-school':['wire','電線仍垂在我旁邊，腳步聲靠近了。','小維隔著草地喊：「我過來嗎？」','老師和同學的聲音從遠處傳來。','小維在遠處喊：「我聽得到你！」'],
 'metro-attack-draft':['metro_doors_act_risk','車廂門檻在頭頂，腳下不是月臺。','小宇的聲音從車廂裡傳來。','列車旁空間狹窄，看不清遠處。','我聽見小宇隔著車門喊我的名字。'],
 'flood-low-home-draft':['flood_basement_act_risk','坡道下方的水流擋住了回程。','阿哲喊：「我站不太穩！」','車庫入口水聲更響，泥水漫上坡道。','阿哲問：「外面知道我們在哪嗎？」'],
 'earthquake-fire-draft':['quakefire_smoke_act_risk','煙擋住踏階，我看不見原來的門。','我喊怡安的名字，煙裡聽不清回音。','我仍在樓梯間，煙遮住了轉角。','我再次出聲，分不清人聲從哪裡來。']
}
const repair={
 'fire-dorm':'report|接線員說「訊號很差，請再說一次位置」，我要怎麼補？|門牌上寫著安學路100號五樓503。|小岑拿手電筒照亮房號。|我先補街道門牌、樓層房號|我再說一遍房裡有兩個人|我請他照手機訊號找房間|接線員記下五樓503。|他知道人數，還得比對房間。|搜尋範圍仍涵蓋整棟宿舍。|人數能區分房間嗎？|同一棟樓有幾層共用這個定位？|要補的是能定位的門牌和房號。',
 'earthquake-school':'companion|紙盒掉下後小維喊我，我現在要他往哪裡縮？|空地在他手邊，櫃頂仍有紙箱。|小維喊：「這裡還有東西要掉！」|我請他就近避開櫃子蹲低護頭|我請他抱住櫃腳靠緊櫃子|我請他站上椅子扶穩紙箱|小維縮在空地護住頭頸。|又一個紙箱掉在他腳邊。|椅子一滑，他趕緊蹲回地面。|櫃頂的物品會往哪掉？|椅子在搖晃時能穩住嗎？|遠離傾倒範圍並就地降低重心。',
 'flood-low-home-draft':'flood_basement|坡道水又漲了，阿哲還在觀望，我怎麼帶他離開？|通往平台的幾步階梯還是乾的。|阿哲指著濺濕的鞋尖。|我和他沿乾階退回平台|我陪他靠在坡道邊拍水位|我請他在坡道邊放沙袋|我們一起退回乾燥處。|拍照時又一波水湧上來，我們趕緊退開。|水沖散了沙袋，我們退回平台。|拍照還要在水邊站多久？|搬沙袋會讓人留在哪裡？|已經灌水就離開坡道，別繼續靠近。',
 'metro-attack-draft':'metro_intercom|司機員追問車廂位置，我看哪個標記？|車門上寫第三車，跑馬燈顯示往南港展覽館。|小宇指著車門上方的編號。|我報往南港展覽館第三車|我報下一站是善導寺|我說車上很多人都在往後走|司機員確認了第三車。|站名有了，還得找是哪一車。|司機員得逐車核對人潮。|站名能指出車內位置嗎？|人群移動後怎麼定位？|方向和車號才能縮小車內範圍。',
 'earthquake-fire-draft':'quakefire_assess|焦味愈來愈重，怡安等我決定要不要繼續找原因。|玄關還能通行，牆角有碎屑。|怡安問：「我們還要找多久？」|我帶她退開，保留原因未明的說法|我湊近破損牆面聞味道|我接上檯燈測試電線|我們離開了有異味的牆角。|味道更重，設備仍藏在牆後。|燈閃了一下，裂痕裡傳出異響。|靠近能證明是什麼線路嗎？|通電會讓哪種損壞惡化？|異味足以提高警覺，不必冒險找原因。'
}
const yes={always:true}
const report=['# 研究版五場逐回合紀錄','','草稿，待人工審查。使用 Android 共用資料的 JS 引擎重播。每回合依序列出當下、觀察、同伴、選擇、結算。']
for(const [name,raw] of Object.entries(stories)){
 const file=name+'.json',entry=manifest.packs.find(e=>e.file===file)
 const p=read(file),old=structuredClone(p),scene={research:true,opening:name==='fire-dorm'?167:scenes[entry.id].opening,decisions:{},lessons:[],episodes:scenes[entry.id].episodes}
 const [fatal,...clues]=routes[name]
 const h=old.catalog.hazards.find(x=>x.id===fatal)
 const n={},roles={}
 function put(key,t,role='world',alternate){
   n[key]=[t,alternate]; roles[key]=role;return key
 }
 const decision=id=>p.decisions.find(x=>x.id===id)
 const rows=raw.trim().split('\n')
 if(rows.length!==24)throw Error(name+' 需要六組情境')
 for(const [i,row] of rows.entries()){
   const fields=row.split('|')
   if(fields.length!==[8,2,4,4][i%4]||fields.some(x=>!x.trim()))throw Error(name+' 缺少情境欄位 '+(i+1))
 }
 const coach=p.coach={keyDecisions:[],feedback:{},spoilers:[],branchNotes:[]}
 p.meta.version='3.0.0'
 p.decisions=[];p.beats=[];p.consequences=[];p.phaseRules=[]
 p.limits.maxTurns=6
 p.catalog={principles:[],hazards:[],channels:[]}
 p.endings=old.endings.filter(x=>[h.fatalEndingId,h.downhill.mitigatedEndingId].includes(x.id))
 p.initial.exposure.delay=0
 p.initial.facts={}
 p.review={scoring:p.review.scoring,reflectionPrompt:p.review.reflectionPrompt}
 const sources=topics[name].map(topic=>references[entry.id][topic].sources.filter(ref=>new URL(ref.url).host!=='service.taipower.com.tw').map(ref=>{
   let source=p.meta.sources.find(s=>s.url===ref.url)
   if(!source){source={id:'guide_'+p.meta.sources.length,...ref};p.meta.sources.push(source)}
   return source.id
 }))
 const idAt=i=>rows[i*4].split('|')[0]
 const [parent,q,l,a,...fix]=repair[name].split('|')
 const extra=parent+'_retry'
 const frame=id=>({door:167,roommate:166,window:167,seal:6,handoff:169,main:170,companion:171,aftershock:172,outside:173,flood_power:174,flood_road:176,flood_vertical:177,flood_recovery:178,metro_hide:182,quakefire_cover:187,quakefire_call:186}[id]??scenes[entry.id].decisions[id].frame)
 function context(d,look,ask,frameId){
   const id=d.id
   put('look_'+id+'_context',look,'world',ask+' '+look)
   put('ask_'+id+'_context',ask,'npc',look+' '+ask)
   scene.decisions[id]={frame:frameId,ask:d.prompt,responses:{},reasonCues:[],guidance:{}}
   coach.branchNotes.push({at:[id],scene:look+' '+ask,focus:[d.review.topic],reject:['本場結局','下一題']})
 }
 function guide(d,o,question){
   scene.decisions[d.id].guidance[o.id]={directionId:o.id,question,
    reasonSuggestions:[motives[d.id]?.[d.options.indexOf(o)-1] || '我想爭取一點時間','我拿不定主意，想先看看這個方法行不行'],
    answerSuggestions:['我沒有考慮到這一點，想再看一次現場','我想改成：'+d.options[0].text],coreGap:true}
 }
 function make(i,parts,answers,isFix=false){
   const [id,topic,src,world,prompt,look,ask,why]=parts
   const d={id,prompt,when:isFix?yes:{clock:{eq:i}},options:[],review:{topic,why,mistakes:{}}}
   p.decisions.push(d)
   context(d,look,ask,frame(isFix?parent:id))
   if(isFix)d.scoreWhenEncountered=true
   else if(!i){
     p.initial.decisionId=id;p.initial.openingNarration=put('opening',world,'opening',world+look)
   }else p.beats.push({id:'scene_'+id,at:i,when:yes,repeat:false,decisionId:id,normal:{narration:put('scene_'+id,world,'world',world+look),effect:{}}})
   if(!isFix&&[0,1,2,5].includes(i))coach.keyDecisions.push(id)
   for(const [j,[text,outcome,problem,question]] of answers.entries()){
     const critical=text.startsWith('*'),oid=critical?fatal:id+['_safe','_myth','_risk'][j]
     const kind=j?'hazard':'principle',sourceIds=[...new Set([...sources[i],...critical?h.sourceIds:[src]])]
     const effect=j?{add:{'exposure.delay':1},delay:problem}:{}
     const narration=critical?h.normal.narration:put('result_'+oid,outcome,j?'consequence':'action',look+outcome)
     const rule=critical?h:{id:oid,when:yes,sourceIds,normal:{effect,narration},review:{}}
     rule.review={why:problem||why,tip:why,eligibleWhen:yes,priority:critical?5:2,...(j?{principleId:d.options[0].id}:{})}
     p.catalog[kind+'s'].push(rule)
     const o={id:oid,text:text.replace(/^\*/,''),class:['correct','misconception','risk_or_delay'][j],safety:j?'unsafe':'safe',sourceIds,steps:[{kind,id:oid}],cues:[],effect:{},narration}
     if(j===1&&id===parent)o.followUp=extra
     d.options.push(o)
     if(j){
       d.review.mistakes[oid]={problem,risk:critical?old.presentation.narration[narration][0]:outcome}
       guide(d,o,question)
     }
     coach.feedback[oid]=j?problem+'。'+why:'你掌握了重點。'+why
   }
 }
 for(let i=0;i<6;i++){
   const parts=rows[i*4].split('|')
   make(i,parts,rows.slice(i*4+1,i*4+4).map(x=>x.split('|')))
   if(parts[0]===parent)make(i,[extra,parts[1]+'・再判斷',parts[2],'',q,l,a,fix[8]],[[fix[0],fix[3]],[fix[1],fix[4],fix[4].replace(/。$/,''),fix[6]],[fix[2],fix[5],fix[5].replace(/。$/,''),fix[7]]],true)
 }
 for(const [j,id] of h.downhill.decisions.entries()){
   const d=JSON.parse(JSON.stringify(old.decisions.find(x=>x.id===id)).replaceAll("房內的人","前室的人"))
   p.decisions.push(d);context(d,clues[2*j],clues[2*j+1],frame(id))
   for(const o of d.options){
     for(const t of o.steps){
       const k=t.kind+'s'
       p.catalog[k].push(old.catalog[k].find(x=>x.id===t.id))
     }
     if(o.class!=='correct')guide(d,o,'如果選擇「'+o.text.replace(/。$/,'')+'」，'+(j?'目前的處境會怎麼變？':'誰能知道你的位置？'))
     coach.feedback[o.id]=old.coach?.feedback[o.id]||d.review.why
   }
 }
 const rescue=name.startsWith('flood')
 for(const delayed of [false,true]){
   const id=delayed?'delayed':'safe',type=rescue?(delayed?'DELAYED_RESCUE':'SAFE_RESCUE'):(delayed?'DELAYED_EVACUATION':'SELF_EVACUATION')
   const label=(delayed?'延誤後':'安全')+(rescue?'獲救':'撤離')
   const when={clock:{gte:6}}
   p.endings.push({id,type,phase:'afterBeats',when:delayed?when:{all:[when,{compare:{left:{ref:'exposure.delay'},op:'eq',right:0}}]},injury:'fromInjuries',narration:put('end_'+id,endings[name][+delayed],'ending',label+'。'+endings[name][+delayed]),labels:[{when:yes,text:label}],summaries:[{when:yes,text:label}]})
 }
 delete p.presentation
 for(const key of Object.keys(old.presentation.narration))if(!n[key]&&JSON.stringify(p).includes('"narration":"'+key+'"')){
   n[key]=old.presentation.narration[key].map(t=>t.replaceAll("怡安留在房內","我和怡安隔著濃煙").replaceAll("房內的人","前室的人").replaceAll("阿哲靠著我待定","阿哲靠著我站穩"));roles[key]=old.presentation.narrationRoles[key]
 }
 p.presentation={narration:n,narrationRoles:roles,status:[],look:[{when:yes,narration:'look_'+idAt(0)+'_context'}],askCompanion:[{when:yes,narration:'ask_'+idAt(0)+'_context'}],idle:[{when:yes,narration:'opening'}]}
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
 report.push('', '## '+entry.title+' ／ 無模型時的逐選項追問','','|決策|選擇|預設追問|','|---|---|---|')
 for(const d of p.decisions){
   for(const o of d.options.filter(x=>x.class!=='correct')){
     report.push('|'+d.review.topic+'|'+o.text+'|'+scene.decisions[d.id].guidance[o.id].question+'|')
   }
 }
 for(const kind of ['safe','mistake','fatal','reckless']){
   report.push('', '## '+entry.title+' ／ '+kind)
   const session=r.start(), steps=[]
   let view=r.snapshot(session),taken=false; report.push('',view.lines.join(''))
   while(!view.state.ending && steps.length<24){
     const d=decision(view.state.decisionId)
     const bad=kind==='fatal'?d.options.find(x=>x.steps.some(t=>t.kind==='hazard'&&p.catalog.hazards.some(h=>h.id===t.id&&h.fatalEndingId))):d.options.find(x=>x.followUp)
     const o=kind==='reckless'?d.options.find(x=>x.class==='misconception'):(!taken&&kind!=='safe'&&bad)||d.options.find(x=>x.class==='correct')
     if(o===bad)taken=true
     const look=r.observe(session),ask=r.ask(session)
     report.push('', '### '+d.id+' ／ '+d.prompt,'',look+' '+ask,'','我選了「'+o.text+'」')
     view=r.submitChoice(session,{decisionId:d.id,optionId:o.id,inputId:'choice-'+view.revision,revision:view.revision})
     report.push('', view.lines.join(''))
     steps.push({look,ask,lines:view.lines,option:o.id,decision:d.id,clock:view.state.clock,ending:view.state.ending})
   }
   if(kind==='fatal'&&!view.state.ending.type.startsWith('CRITICAL'))throw Error(name)
   if(!view.state.ending||(kind!=='safe'&&!taken))throw Error(name)
   vectors.push({id:entry.id,kind,steps,score:r.debrief(session).score.total})
 }
 output.push({...entry,sha256:write(file,p)})
 guided[entry.id]=scene
}
write('manifest.json',{packs:output})
write('scenes.json',guided)
write('routes.json',{vectors})

fs.writeFileSync(path.resolve(__dirname,'../docs/GCS_PLAY.md'),report.join('\n')+'\n')
