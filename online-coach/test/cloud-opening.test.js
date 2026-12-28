'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const {createHash}=require('node:crypto');
const {once}=require('node:events');
const {server}=require('../../scripts/cloud-run/service');
const {createQuota,storage}=require('../../scripts/cloud-run/quota');
const tokens=['test-a','test-b'];
const env={GEMINI_API_KEY:'fake',PK_TOTAL:'2',PK_PER_INVITE:'1',
  PK_INVITES:tokens.map(t=>createHash('sha256').update(t).digest('hex')).join('.')};

function counters(){
  let generation=1, counts={version:1,used:{}};
  return {
    read:async()=>({generation,counts}),
    async replace(expected,next){
      await new Promise(r=>setImmediate(r));
      if(expected!==generation)return false;
      counts=next; generation++;return true;
    }
  };
}
test('two instances cannot spend the last reservation twice; restart retains the project cap',async()=>{
  const store=counters(), start=()=>createQuota({...env,PK_TOTAL:1},store);
  const results=await Promise.all([start().reserve('member1'),start().reserve('member2')]);
  assert.deepEqual(results.sort(),[false,true]);
  assert.equal(await start().remaining('member2'),0);
});
test('30 individual cards reject retired tokens and concurrent duplicate uses across restarts',async()=>{
  const store=counters(), cards=Array.from({length:30},(_,i)=>'fixture-'+i);
  const config={...env,PK_TOTAL:30,PK_INVITES:cards.map(t=>createHash('sha256').update(t).digest('hex')).join('.')};
  const start=()=>createQuota(config,store);
  assert.equal(start().identify(tokens[0]),null);
  for(const code of cards){
    const id=start().identify(code);
    assert.equal(await start().remaining(id),1);
    assert.deepEqual((await Promise.all([start().reserve(id),start().reserve(id)])).sort(),[false,true]);
    assert.equal(await start().remaining(id),0);
  }
});
test('two invites share 30 lifetime requests even across restarts',async()=>{
  const store=counters(), config={...env,PK_TOTAL:30,PK_PER_INVITE:30};
  const start=()=>createQuota(config,store);
  for(let i=0;i<29;i++)assert.equal(await start().reserve('member1'),true);
  assert.equal(await start().remaining('member2'),1);
  assert.equal(await start().reserve('member2'),true);
  for(const id of ['member1','member2'])assert.equal(await start().reserve(id),false);
  assert.throws(()=>createQuota({...config,PK_TOTAL:31},store));
});
test('missing, corrupted or persistently conflicting state cannot reset quota',async()=>{
  for(const counts of [null,{version:1,used:{member1:-1}},{version:1,used:[]}]){
    await assert.rejects(createQuota(env,{read:async()=>({counts})}).reserve('member1'));
  }
  await assert.rejects(createQuota(env,{read:async()=>null}).reserve('member1'));
  assert.throws(()=>createQuota({...env,PK_INVITES:''},counters()));
});
test('Cloud Storage uses generation preconditions and never puts invites in the counter',async()=>{
  const seen=[];
  const store=storage('test-bucket',async(url,init)=>{
    seen.push(url);
    assert.equal(init.redirect,'error');
    if(url.startsWith('http://metadata.google.internal/')){
      assert.equal(init.headers['Metadata-Flavor'],'Google');
      return Response.json({access_token:'mock',expires_in:300});
    }
    assert.equal(init.headers.Authorization,'Bearer mock');
    if(url.includes('fields=generation'))return Response.json({generation:'12345678901234567'});
    assert.match(url,/ifGenerationMatch=12345678901234567$/);
    if(init.method==='POST'){
      assert.deepEqual(JSON.parse(init.body),{version:1,used:{member1:1}});
      return new Response(null,{status:412});
    }
    return Response.json({version:1,used:{}});
  });
  const {generation}=await store.read();
  assert.equal(await store.replace(generation,{version:1,used:{member1:1}}),false);
  assert.equal(seen.length,4);
});
test('mobile photo API checks consent, invite, scene, JPEG, per-code budget and upstream failure',async t=>{
  const store=counters(), q=createQuota(env,store);
  let calls=0;
  const s=server(env,async(url,opts)=>{
    calls++;
    assert.ok(!opts.body.includes(tokens[0]));
    if(calls===2)return new Response(null,{status:403});
    return Response.json({candidates:[{content:{parts:[{inlineData:{mimeType:'image/png',data:'AQID'}}]}}]});
  },q);
  s.listen(0,'127.0.0.1');
  t.after(()=>s.close());
  await once(s,'listening');
  const root='http://127.0.0.1:'+s.address().port;
  const call=(method,headers={},body=Buffer.from([255,216,255,217]))=>fetch(root+'/opening-image',{
    method,headers:{'X-Scenario':'drill_fire_dorm','X-Photo-Consent':'one-opening',
      'Content-Type':'image/jpeg','X-Play-Code':tokens[0],...headers},body:method==='HEAD'?undefined:body
  });
  assert.equal((await fetch(root+'/healthz')).status,200);
  assert.equal((await fetch(root+'/opening-image?code=bad')).status,404);
  assert.equal((await call('HEAD',{'X-Play-Code':'wrong'})).status,403);
  assert.equal((await call('POST',{'X-Photo-Consent':'no'})).status,400);
  assert.equal((await call('POST',{'X-Scenario':'unknown'})).status,400);
  assert.equal((await call('POST',{},Buffer.alloc(10))).status,400);
  assert.equal((await call('HEAD')).headers.get('X-Photo-Remaining'),'1');
  assert.equal(calls,0);
  assert.equal((await call('POST')).status,200);
  assert.equal((await call('HEAD')).headers.get('X-Photo-Remaining'),'0');
  assert.equal((await call('POST')).status,429);
  assert.equal((await call('POST',{'X-Play-Code':tokens[1]})).status,424);
  assert.equal(await createQuota(env,store).remaining('member2'),0);
  assert.equal(calls,2);
});
