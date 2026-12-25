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
    assert.deepEqual(cases.map(x=>x.kind),['safe','mistake','fatal'])
    for(const {steps,kind,score} of cases) {
      const runtime=createRuntime(data)
      const session=runtime.start()
      let view=runtime.snapshot(session)
      for(const step of steps){
        assert.equal(view.state.decisionId,step.decision)
        view=runtime.submitChoice(session,{decisionId:step.decision,optionId:step.option,inputId:'choice-'+view.revision,revision:view.revision})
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
