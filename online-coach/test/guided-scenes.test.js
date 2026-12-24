'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const {readFileSync}=require('node:fs');
const http=require('node:http');
const {photoRoute,scenes}=require('../../scripts/opening-image');
const base='../../web-pwa/scenarios/choice/';
const index=require(base+'scenes.json');
const extras=require(base+'transfer-v1.json').episodes;
test('all scene and followup references are unique, offline and complete',()=>{
  const used=new Set();
  function check(n){
    assert.ok(Number.isInteger(n)&&n>=0&&!used.has(n),String(n));
    used.add(n);
    const bytes=readFileSync(require.resolve('../../web-pwa/frames/'+Math.floor(n/16)+'.png'));
    assert.equal(bytes.toString('ascii',1,4),'PNG');
  }
  for(const m of require(base+'manifest.json').packs){
    assert.ok(scenes[m.id]);
    const row=index[m.id];
    check(row.opening);
    for(const d of require(base+m.file).decisions){
      const pair=row.decisions[d.id];
      check(pair.frame);
      assert.match(pair.ask,/？」?$/u);
      if(pair.responses)assert.deepEqual(Object.keys(pair.responses).sort(),d.options.map(o=>o.id).sort());
      for(const cue of pair.reasonCues||[])assert.ok(cue.terms.length&&cue.ask.endsWith('？'));
      for(const o of d.options)assert.ok(o.class==='correct'?d.review.why:d.review.mistakes[o.id].problem);
    }
    for(const e of extras[m.id]||[])check(row.episodes[e.at]);
  }
  assert.equal(used.size,184);
});
test('opening image gateway requires consent, trial code and supported scene, never forwards credentials from player',async t=>{
  let count=0;
  const trial='local-test-only-999';
  const handler=photoRoute({GEMINI_API_KEY:'fake',POCKETKB_IMAGE_MODEL:'gemini-test',POCKETKB_PHOTO_CODE:trial,POCKETKB_PHOTO_LIMIT:'1'},async(url,init)=>{
    count++;
    assert.ok(!JSON.stringify(init).includes(trial));
    assert.ok(init.body.includes(scenes.drill_fire_dorm));
    assert.deepEqual(JSON.parse(init.body).generationConfig.imageConfig,{aspectRatio:'16:9',imageSize:'1K'});
    return {ok:true,json:async()=>({candidates:[{content:{parts:[{inlineData:{mimeType:'image/png',data:'YWJj'}}]}}]})};
  });
  const server=http.createServer(handler);
  await new Promise(r=>server.listen(0,'127.0.0.1',r));
  t.after(()=>server.close());
  const send=extra=>fetch('http://127.0.0.1:'+server.address().port,{method:'POST',headers:{
    'content-type':'image/jpeg','x-play-code':trial,'x-scenario':'drill_fire_dorm','x-photo-consent':'one-opening',...extra
  },body:Buffer.from([255,216,255,217])});
  assert.equal((await send({'x-play-code':'wrong'})).status,403);
  assert.equal((await send({'x-photo-consent':''})).status,400);
  assert.equal((await send({'x-scenario':'../invalid'})).status,400);
  const probe=code=>fetch('http://127.0.0.1:'+server.address().port,{method:'HEAD',headers:{
    'x-play-code':code,'x-scenario':'drill_fire_dorm'}});
  assert.equal((await probe('bad')).status,403);
  assert.equal((await probe(trial)).status,204);
  assert.equal(count,0);
  const ok=await send({});
  assert.equal(ok.headers.get('cache-control'),'no-store');
  assert.equal(await ok.text(),'abc');
  assert.equal((await send({})).status,429);
  assert.equal((await probe(trial)).status,429);
  assert.equal(count,1);
});

test('local follow-up uses the reason and a separate request, rejects unrelated or leading output',async()=>{
  const qa=require('../../web-pwa/rag-qa'),kb=require('../../web-pwa/kb/fire.json');
  const pack=require('../../web-pwa/scenarios/choice/fire-dorm.json');
  const context=qa.coachContext(pack,'door','elevator',{beats:[],events:[]});
  const args={context,reason:'電梯亮著就能下樓吧',fallback:'備用問題',requestId:'trial-follow'};
  for(const row of require('../../web-pwa/kb/followup-vectors.json')){
    let req;
    const result=await qa.followUp(kb,args,{generate:r=>{req=r;return {text:row.text,failureReason:row.failure};}});
    assert.ok(req.prompt.includes(args.reason));
    assert.equal(req.passages.length,1);
    assert.equal(req.requestId,args.requestId);
    assert.equal(result.source,row.source,JSON.stringify(result));
    assert.equal(result.question,row.source==='model'?row.text:args.fallback);
  }
  const none=await qa.followUp(kb,args,{generate:()=>assert.fail('no evidence')},{retrieve:()=>[]});
  assert.equal(none.validation,'no_match');
});
