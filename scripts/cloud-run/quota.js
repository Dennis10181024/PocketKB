'use strict';
const {createHash,timingSafeEqual}=require('node:crypto');

// A single private object holds counters only. Read by generation, then replace
// with an ifGenerationMatch precondition. Missing state never resets a budget.
function storage(bucket, send=fetch) {
  if(!/^[a-z][a-z0-9-]{2,62}$/.test(bucket||''))throw Error('未設定計數儲存空間');
  const api='https://storage.googleapis.com/';
  const object='storage/v1/b/'+bucket+'/o/usage.json';
  let bearer='',expires=0;
  async function request(path,options={}){
    if(Date.now()>=expires){
      const reply=await send('http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token',{
        headers:{'Metadata-Flavor':'Google'},redirect:'error',signal:AbortSignal.timeout(3000)});
      if(!reply.ok)throw Error('無法取得執行身分');
      const token=await reply.json();
      if(!token.access_token)throw Error('未取得執行身分');
      bearer='Bearer '+token.access_token;
      expires=Date.now()+Math.max(0,token.expires_in-90)*1000;
    }
    return send(api+path,{...options,headers:{Authorization:bearer,'Content-Type':'application/json',
      'Cache-Control':'no-cache'},redirect:'error',signal:AbortSignal.timeout(4000)});
  }
  return {
    async read(){
      const meta=await request(object+'?fields=generation');
      if(!meta.ok)throw Error('無法取得計數版本');
      const {generation}=await meta.json();
      if(!/^[1-9][0-9]*$/.test(generation))throw Error('版本錯誤');
      const data=await request(object+'?alt=media&ifGenerationMatch='+generation);
      if(data.status===412)return null;
      if(!data.ok)throw Error('無法讀取計數');
      return {generation,counts:await data.json()};
    },
    async replace(generation,counts){
      const result=await request('upload/storage/v1/b/'+bucket+'/o?uploadType=media&name=usage.json&ifGenerationMatch='+generation,
        {method:'POST',body:JSON.stringify(counts)});
      if(result.status===412)return false;
      if(!result.ok)throw Error('無法保留額度');
      return true;
    }
  };
}

function createQuota(env,store=storage(env.PK_BUCKET)){
  const hashes=(env.PK_INVITES||'').split('.');
  const per=Number(env.PK_PER_INVITE),total=Number(env.PK_TOTAL);
  if(![per,total].every(n=>Number.isSafeInteger(n)&&n>=1&&n<=1000)||
     !hashes.every(s=>/^[0-9a-f]{64}$/.test(s))||new Set(hashes).size!==hashes.length)
    throw Error('邀請或額度設定錯誤');
  const members=hashes.map(h=>Buffer.from(h,'hex'));
  async function transact(id,reserve){
    if(!/^member[1-9]\d*$/.test(id))throw Error('未知邀請');
    for(let i=0;i<5;i++){
      const row=await store.read();
      if(!row)continue;
      const {counts,generation}=row;
      if(!counts||counts.version!==1||!counts.used||Array.isArray(counts.used)||typeof counts.used!=='object'||
          Object.entries(counts.used).some(([k,n])=>!/^member[1-9]\d*$/.test(k)||!Number.isSafeInteger(n)||n<0))
        throw Error('計數損毀');
      const used=Object.values(counts.used).reduce((a,b)=>a+b,0);
      const n=counts.used[id]||0, left=Math.max(0,Math.min(per-n,total-used));
      if(!reserve)return left;
      if(left===0)return false;
      if(await store.replace(generation,{version:1,used:{...counts.used,[id]:n+1}}))return true;
    }
    throw Error('請稍後再試');
  }
  return {
    identify(token){
      const digest=createHash('sha256').update(token).digest();
      const i=members.findIndex(hash=>timingSafeEqual(hash,digest));
      return i<0?null:'member'+(i+1);
    },
    remaining:id=>transact(id,false),
    reserve:id=>transact(id,true)
  };
}
module.exports={storage,createQuota};
