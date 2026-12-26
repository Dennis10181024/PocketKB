const test = require('node:test')
const assert = require('node:assert/strict')
const {createRuntime} = require('../../web-pwa/choice-runtime')
const {validatePack} = require('../../web-pwa/choice-pack')
const crypto = require('node:crypto')
const fs = require('node:fs')
const path = require('node:path')
const directory = path.resolve(__dirname, '../../web-pwa/scenarios/choice/guided')
const load = file => JSON.parse(fs.readFileSync(path.join(directory, file)))
const scenes = load('scenes.json')
const {vectors} = load('routes.json')
const {packs} = load('manifest.json')
assert.equal(new Set(packs.map(p=>p.id)).size, 5)
for (const entry of packs) {
  test('GCS offline '+entry.id, () => {
    const data = load(entry.file)
    validatePack(data, load('../schema-v1.json'))
    assert.equal(crypto.createHash('sha256').update(fs.readFileSync(path.join(directory,entry.file))).digest('hex'),entry.sha256)
    const scene = scenes[entry.id]
    for (const d of data.decisions) {
      const row = scene.decisions[d.id]
      const wrong = d.options.filter(o=>o.class!=='correct')
      assert.equal(new Set(wrong.map(o=>row.guidance[o.id].question)).size,wrong.length)
      assert.ok(Number.isInteger(row.frame), d.id)
      for (const o of d.options.filter(o=>o.class!=='correct')) {
        const guide = row.guidance[o.id]
        assert.ok(guide.directionId && guide.question)
        for(const list of [guide.reasonSuggestions,guide.answerSuggestions]){
          assert.ok(list.length>=2 && list.length<=4)
          assert.equal(new Set(list).size,list.length)
          assert.ok(list.every(t=>t.trim() && !d.options.some(o=>t===o.text)))
        }
      }
    }
    const cases=vectors.filter(v=>v.id===entry.id)
    assert.deepEqual(cases.map(x=>x.kind),['safe','mistake','fatal','reckless'])
    for(const {steps,kind,score} of cases) {
      const runtime=createRuntime(data)
      const session=runtime.start()
      let view=runtime.snapshot(session)
      for(const step of steps){
        assert.equal(view.state.decisionId,step.decision)
        assert.equal(runtime.observe(session),step.look)
        assert.equal(runtime.ask(session),step.ask)
        assert.deepEqual(runtime.snapshot(session),view)
        view=runtime.submitChoice(session,{decisionId:step.decision,optionId:step.option,inputId:'choice-'+view.revision,revision:view.revision})
        assert.deepEqual(view.lines,step.lines)
        assert.deepEqual(view.state.ending,step.ending)
        assert.equal(view.state.clock,step.clock)
      }
      assert.equal(runtime.debrief(session).score.total,score)
      if(kind==='safe') {
        assert.equal(steps.length,6)
        assert.equal(runtime.debrief(session).score.total,100)
      } else if(kind==='fatal') assert.match(view.state.ending.type,/^CRITICAL/)
      else assert.ok(steps.length>6 && runtime.debrief(session).score.total<100)
    }
  })
}

test('GCS 研究版：每則錯誤回應有自己的追問，重點判斷在玩家選項中', () => {
  const goals = {
    door:/東西兩梯/,roommate:/毒.*煙.*警報.*報案/,report:/五樓503/,window:/停駛.*無煙/,seal:/關房門.*119/,handoff:/未報到.*茶水間/,
    main:/已發生.*桌下.*抓牢/,companion:/高櫃.*護.*等晃完/,aftershock:/停下.*桌下/,stairs:/規模.*震度/,outside:/電線.*窗下/,roll_call:/少一人.*後門/,
    flood_power:/風險.*可能/,flood_wet_panel:/乾處.*遠離積水/,flood_basement:/平台.*別下去/,flood_road:/十五公分.*坑洞/,flood_vertical:/樓體.*內梯.*二樓/,flood_recovery:/飲用水.*消毒/,
    metro_distance:/往後走/,metro_intercom:/司機員.*第三車.*站務/,metro_doors:/廣播/,metro_platform:/站務.*公告/,metro_hide:/站務.*取回/,metro_report:/110.*119/,
    quakefire_assess:/線路.*管路.*火災/,quakefire_gas:/開關.*安全處/,quakefire_smoke:/煙況.*震損/,quakefire_call:/四樓.*未確認/,quakefire_after:/評估.*瓦斯公司/,quakefire_cover:/暫停使用.*檢查/
  }
  let longest=0, shortest=0, count=0
  for (const entry of packs) {
    const p=load(entry.file)
    const scene=scenes[entry.id]
    assert.equal(scene.research,true)
    assert.equal(Array.isArray(scene.episodes),false)
    const questions = new Set()
    const visited = new Set(vectors.filter(v=>v.id===entry.id).flatMap(v=>v.steps.map(s=>s.decision)))
    for(const d of p.decisions){
      assert.ok(visited.has(d.id))
      const good=d.options.find(o=>o.class==='correct')
      if(d.when.clock){
        assert.match(good.text,goals[d.id])
        const lengths=d.options.map(o=>o.text.length)
        assert.ok(Math.max(...lengths)-Math.min(...lengths)<=4,d.id)
        longest+=Number(good.text.length===Math.max(...lengths))
        shortest+=Number(good.text.length===Math.min(...lengths))
        count++
      }
      for(const o of d.options.filter(o=>o!==good)){
        const guide=scene.decisions[d.id].guidance[o.id]
        assert.ok(!questions.has(guide.question),guide.question)
        questions.add(guide.question)
        assert.equal(guide.directionId,o.id)
        assert.ok(p.coach.feedback[o.id])
      }
    }
    assert.equal(questions.size,18)
  }
  assert.equal(count,30)
  assert.ok(longest/count<=.35 && shortest/count<=.35)
})
test('GCS 不把校內、車庫或車廂的線索帶到下一場景',()=>{
  for(const v of vectors) for(const s of v.steps){
    const cues = s.ask + s.look
    if(s.decision==='roll_call'){
      assert.match(cues,/老師|名冊/)
      assert.doesNotMatch(cues,/地板|桌腳|晃動/)
    }
    if(s.decision==='metro_report'){
      assert.match(cues,/廣場|站外/)
      assert.doesNotMatch(cues,/堵|遮蔽|找不到出口/)
    }
    if(s.decision==='flood_road'){
      const pack = load(packs.find(p=>p.id===v.id).file)
      const d=pack.decisions.find(x=>x.id===s.decision)
      assert.doesNotMatch(cues+d.options.map(o=>o.text).join(''),/開車|發動|引擎|駕車/)
      assert.match(pack.presentation.narration.scene_flood_road[0],/車留在地下室/)
    }
  }
})
test('GCS 每個可見選項實際送出，受困後第一次與第二次應變所有組合都能結算',()=>{
  for(const entry of packs){
    const p=load(entry.file)
    const rt=createRuntime(p)
    const seen=new Set()
    for(const v of vectors.filter(v=>v.id===entry.id)){
      function replay(ids){
        const session=rt.start()
        let view=rt.snapshot(session)
        for(const id of ids){
          view=rt.submitChoice(session,{decisionId:view.state.decisionId,optionId:id,inputId:'choice-'+view.revision,revision:view.revision})
        }
        return {view,session}
      }
      const prefix=[]
      for(const s of v.steps){
        const d=p.decisions.find(x=>x.id===s.decision)
        for(const o of d.options){
          const {view}=replay([...prefix,o.id])
          assert.ok(view.lines.length)
          seen.add(o.id)
          if(o.followUp)assert.equal(view.state.decisionId,o.followUp)
        }
        prefix.push(s.option)
      }
      if(v.kind==='fatal'){
        const downs=v.steps.slice(-2).map(s=>p.decisions.find(x=>x.id===s.decision))
        for(const a of downs[0].options) for(const b of downs[1].options){
          const {session,view}=replay([...prefix.slice(0,-2),a.id,b.id])
          assert.match(view.state.ending.type,/^CRITICAL/)
          assert.ok(rt.debrief(session).score.total<=40)
        }
      }
    }
    assert.equal(seen.size,27)
  }
})
