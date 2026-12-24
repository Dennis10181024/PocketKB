(function publish(root){
  'use strict';

  const esc=text=>String(text??'').replace(/[&<>"']/g,char=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[char]));
  const legacyScenarios=[
    ['earthquake_home_trapped','住家地震受困'],['flood_low_home','低窪住宅淹水'],
    ['landslide_mountain_road','山區土石流'],['barrier_lake_downstream','堰塞湖下游']
  ];
  const directory='./scenarios/choice/';
  const storageKey='pocketkb:show-legacy-drills';
  const displayKey='pocketkb:choice-reading';
  const sizes={standard:'標準',large:'大',extra:'特大'};
  async function request(path,format){
    const response=await fetch(directory+path);
    if(!response.ok)throw new Error('Choice asset unavailable');
    return response[format]();
  }
  function duties(rows,render){
    return rows.length?'<ul>'+rows.map(row=>'<li>'+render(row)+'</li>').join('')+'</ul>':'';
  }
  function injuries(rows){
    const groups=new Map();
    for(const row of rows){
      const key=row.subject+':'+row.label;
      const group=groups.get(key)||{...row,count:0};
      group.count++;
      groups.set(key,group);
    }
    return duties([...groups.values()],row=>esc(row.subjectName+'｜'+row.label+(row.count>1?'（'+row.count+' 次）':'')))||
      '<p>本場無紀錄的傷勢事件。</p>';
  }
  const sourceLink=row=>'<a href="'+esc(row.url)+'" target="_blank" rel="noopener noreferrer">'+esc(row.title)+'</a>';
  function renderScore({score,firstScore}){
    const {decision,result,descent,cap}=score;
    return '<section aria-labelledby="choice-score-title"><h3 id="choice-score-title">逃生評分</h3>'+
      '<p><strong>'+score.total+' / 100</strong> · '+esc(score.rating)+'</p>'+
      (firstScore!=null?'<p>首次分數 '+firstScore+' → 重來後分數 '+score.total+'</p>':'')+
      '<details><summary>計分明細</summary><ul><li>決策品質 '+decision.points+' / '+decision.max+
      '：正確 '+decision.correct+' 題、不完整 '+decision.partial+' 題、錯誤 '+decision.wrong+' 題、未作答 '+decision.unanswered+
      ' 題。正確給全分、不完整給半分。</li>'+
      (descent?'<li>受困應變 '+descent.points+' / '+descent.max+'。受困後做對的事有被計分，但無法彌補最初的致命選擇。</li>':'')+
      '<li>結果 '+result.points+' / '+result.max+
      '：結局基礎 '+result.base+' 分、本人傷勢扣 '+result.injuryDeduction+' 分、同伴傷勢扣 '+result.companionDeduction+
      ' 分。此項最低為 0 分。</li></ul>'+
      (cap?'<p>總分四捨五入至整數。致命路線總分上限 '+cap+' 分。</p>':'')+'</details></section>';
  }
  function renderReview(review, followUp, coachRecords){
    const modern=Array.isArray(review.mistakes);
    const mistakes=modern&&review.mistakes.length?'<h4>錯誤逐條解析</h4><ol class="choice-timeline">'+
      review.mistakes.map(row=>{
        const record=coachRecords.find(item=>item.attempt===row.attempt&&item.decisionId===row.decisionId&&item.occurrence===row.occurrence&&item.optionId===row.optionId);
        return '<li><h5>'+esc(row.topic)+'</h5>'+
        '<p><strong>我選了</strong> 「'+esc(row.optionText)+'」</p>'+
        (record?'<p><strong>你當時的理由</strong> '+esc(record.reason||'未填寫')+'</p><p><strong>教練當時的回應</strong> '+esc(record.response)+'</p>':
          '<p><strong>哪裡有問題</strong> '+esc(row.problem)+'</p>')+
        (record?.reflection?'<p><strong>當時的追問</strong> '+esc(record.reflection.question)+'</p><p><strong>追問時的回答</strong> '+esc(record.reflection.answer)+'</p>':'')+
        '<p><strong>可能導致</strong> '+esc(row.risk)+(row.actual?'<br>本場記錄：'+esc(row.actual):'')+'</p>'+
        (record?'<p><strong>較安全的選項</strong> 「'+esc(row.betterText)+'」<br>':
          '<p><strong>為什麼另一個做法較好</strong> 「'+esc(row.betterText)+'」 '+esc(row.why)+'<br>')+
        row.sources.map(sourceLink).join('、')+'</p></li>';
      }).join('')+'</ol>':'';
    return '<div class="choice-review">'+
      mistakes+followUp+
      (modern?review.goodDecisions.length?'<h4>做對的決定</h4>'+
        duties(review.goodDecisions,row=>'<strong>'+esc(row.topic)+'</strong> '+esc(row.why)):'':review.good.length?
        '<h4>做對的決定</h4>'+duties(review.good,row=>'「'+esc(row.optionText)+'」'+esc(row.why)):'')+
      (review.companion?'<blockquote>'+esc(review.companion)+'</blockquote>':'')+
      (review.copingWhy?'<h4>和同伴一起穩住</h4><p>'+esc(review.copingWhy)+'</p>':'')+
      (review.downhillGood?.length?'<h4>受困後做對的事</h4>'+duties(review.downhillGood,esc):'')+
      (!modern&&review.improvements.length?'<h4>下次可以補上的</h4>'+duties(review.improvements,row=>
        (row.optionText?'「'+esc(row.optionText)+'」<br>':'')+esc(row.text)):'')+
      (!modern&&review.dangers.length?'<h4>這次的危險選擇與後果</h4>'+duties(review.dangers,row=>
        '「'+esc(row.optionText)+'」<br>'+esc(row.outcome)+'<br>'+esc(row.tip)):'')+
      (review.turning&&(!modern||review.fatalTurning)?'<h4>關鍵轉折</h4><p>「'+esc(review.turning.optionText)+'」<br>'+esc(review.turning.outcome)+'<br>'+esc(review.turning.tip)+'</p>':'')+
      (review.sources.length?'<h4>官方依據</h4>'+duties(review.sources,sourceLink):'')+
      '</div>';
  }
  function create(rerender,{choiceOnly=false,study=null,onKnowledge=null}={}){
    let catalog=null, runtime=null, session=null, view=null, review=null, selected=null, currentPack=null;
    let info='', error='', loading=false, openedAt=0;
    let studyLog=null, backgroundAt=null, backgroundTime=0;
    let displayOpen=false, textSize='standard', highContrast=false;
    let showLegacy=false;
    let showDrafts=true;
    let config={audio:true,haptic:true,buffer:3,formal:false,retries:1,kb:false,showScore:true,optionalReasons:true,formalOptionalReasons:false};
    const optionalReasonsKey=()=>config.formal?'formalOptionalReasons':'optionalReasons';
    let transferData=null, locationId='', transferAnswer=null, knowledge=null;
    let baseKb=null, profiles={}, activeKb=null, ragQuestion='', ragReply=null, ragStatus='', ragBusy=false, ragRequest=0, modelBusy=false;
    let modelStatus='', modelAvailability=null, reviewVisible=false;
    const ai=root.PocketRagQa?.localAiService(root.PocketRagWebModel);
    let pendingCoach=null, coachRecords=[];
    let frames={}, photo=null, upload=null, photoStatus='', photoOpen=false;
    function clearPhoto(){
      upload?.abort(); upload=null; photo?.close(); photo=null; photoStatus=''; photoOpen=false;
    }
    function frame(id,description,custom=false){
      if(!Number.isInteger(id))return '';
      return '<figure class="scene-picture"><canvas role="img" width="672" height="320" aria-label="AI 示意圖 · '+esc(description)+'" data-frame="'+id+'"'+
        (custom?' data-personal':'')+'></canvas><figcaption>'+(custom?'個人開場 · AI 示意圖':'AI 情境示意圖')+'</figcaption></figure>';
    }
    function preview(){
      const picture=frame(frames[selected.id]?.opening,selected.title,Boolean(photo)&&!config.formal);
      if(config.formal)return picture;
      if(!root.isSecureContext)return picture+'<p>這個連線無法安全上傳照片，開場使用內建圖。請用 HTTPS 或在電腦本機試玩個人開場。</p>';
      return picture+'<details class="choice-stop" '+(photoOpen?'open':'')+'><summary>用自己的照片生成開場（選填）</summary>'+
        '<p>請避開人臉、門牌和個人資料。按同意後，縮圖會經試玩伺服器送至 Google Gemini。外部處理由服務商政策規範，照片不寫入演練紀錄。只有這一張需要網路。</p>'+
        (upload||photo?'':'<input type="file" id="choice-photo" accept="image/*" aria-label="選擇環境照片">'+
        '<canvas id="choice-local-preview" aria-label="尚未上傳的照片" style="width:100%;max-height:240px;object-fit:contain" hidden></canvas>'+
        '<label>試玩配對碼<input type="password" id="choice-code" autocomplete="off"></label>'+
        '<button id="choice-generate" type="button">同意上傳並生成一張</button>')+
        '<p role="status">'+esc(photoStatus)+'</p><button type="button" id="choice-default">改用預設圖</button></details>';
    }
    async function previewLocal(){
      const file=document.getElementById('choice-photo')?.files?.[0];
      const canvas=document.getElementById('choice-local-preview');
      if(!canvas)return;
      canvas.hidden=true;
      if(!file||file.size>20*1024*1024)return;
      try{
        const image=await createImageBitmap(file);
        if(document.getElementById('choice-photo')?.files?.[0]===file){
          const scale=Math.min(1,640/Math.max(image.width,image.height));
          canvas.width=Math.max(1,Math.round(image.width*scale));
          canvas.height=Math.max(1,Math.round(image.height*scale));
          canvas.getContext('2d').drawImage(image,0,0,canvas.width,canvas.height);
          canvas.hidden=false;
        }
        image.close();
      }catch{ /* The submit handler reports unreadable photos. */ }
    }
    async function generateOpening(){
      const file=document.getElementById('choice-photo')?.files?.[0];
      const code=document.getElementById('choice-code')?.value?.trim();
      if(upload||!selected||view||config.formal)return;
      photoOpen=true;
      if(!root.isSecureContext||!file||file.size>20000000||!(code?.length>=12)){
        photoStatus='請用 HTTPS 或本機網址開啟，選擇 20 MB 以內的照片並填入試玩配對碼。也可以直接開始。';
        refresh();return;
      }
      const task=upload=new AbortController(), id=selected.id;
      const timeout=setTimeout(()=>task.abort(),70000);
      photoStatus='正在生成開場圖…可直接開始，使用預設圖。';refresh();
      try{
        const headers={'X-Play-Code':code,'X-Scenario':id};
        const probe=await fetch('/opening-image',{method:'HEAD',headers,signal:task.signal,cache:'no-store',redirect:'error',credentials:'omit'});
        if(probe.status!==204)throw new Error(String(probe.status));
        const image=await createImageBitmap(file);
        const scale=Math.min(1,1024/Math.max(image.width,image.height));
        const canvas=document.createElement('canvas');
        canvas.width=Math.max(1,Math.round(image.width*scale));canvas.height=Math.max(1,Math.round(image.height*scale));
        canvas.getContext('2d').drawImage(image,0,0,canvas.width,canvas.height);image.close();
        const body=await new Promise(resolve=>canvas.toBlob(resolve,'image/jpeg',0.84));
        if(!body||task.signal.aborted)throw Error();
        const res=await fetch('/opening-image',{method:'POST',body,cache:'no-store',redirect:'error',credentials:'omit',
          signal:task.signal,headers:{...headers,'X-Photo-Consent':'one-opening'}});
        if(!res.ok||!res.headers.get('content-type')?.startsWith('image/'))throw Error(String(res.status));
        const result=await createImageBitmap(await res.blob());
        if(upload!==task){result.close();return;}
        photo=result;photoStatus='已生成，後續使用內建場景。';
      }catch(error){
        const detail={403:'試玩配對碼不符。',413:'請換一張較小的照片。',424:'請管理員檢查 Gemini 金鑰、模型和帳單。',429:'服務忙碌或已達上限。',503:'尚未設定圖片服務。',504:'圖片生成逾時。'};
        if(upload===task)photoStatus='生成未完成，'+(detail[error.message]||'請檢查連線與照片。')+'你仍可用預設圖開始。';
      }
      finally{clearTimeout(timeout);if(upload===task){upload=null;refresh();}}
    }
    function showScenes(){
      for(const canvas of document.querySelectorAll('canvas[data-frame]')){
        const n=Number(canvas.dataset.frame);
        function draw(img,individual){
          const w=img.width/(individual?1:4),h=img.height/(individual?1:4);
          const width=Math.min(w,h*2.1)*(individual?1:0.86);
          const height=width/2.1;
          canvas.getContext('2d').drawImage(img,(individual?0:n%4*w)+(w-width)/2,
            (individual?0:Math.floor(n%16/4)*h)+(h-height)/2,width,height,0,0,672,320);
        }
        if(canvas.hasAttribute('data-personal')&&photo){draw(photo,true);continue;}
        const img=new Image();img.onload=()=>draw(img,false);
        img.onerror=()=>{canvas.parentElement?.remove();};
        img.src='./frames/'+Math.floor(n/16)+'.png';
      }
    }
    let mutedTrack=null, trackId='', revealTimer=null, revealed=false, bufferEndedAtMs=null;
    const reduced=()=>root.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    try{
      showLegacy=!choiceOnly&&localStorage.getItem(storageKey)==='1';
      const saved=JSON.parse(localStorage.getItem(displayKey)??'null');
      if(saved&&Object.hasOwn(sizes,saved.textSize))textSize=saved.textSize;
      highContrast=saved?.highContrast===true;
      Object.assign(config,JSON.parse(localStorage.getItem('pocketkb:choice-immersion')??'null')||{});
    }catch{}
    function profile(hazard){
      return ({fire:'fire',earthquake_fire:'fire',earthquake:'earthquake',flood:'flood',typhoon:'flood',landslide:'flood',barrier_lake:'flood',manmade:'metro'})[hazard];
    }
    function audio(){
      const sound=view?.decision&&profile(currentPack?.meta.hazard);
      const next=config.audio&&!document.hidden&&sound? sound+'-'+(view.state.clock>=3?2:1):'';
      if(next===trackId)return;
      mutedTrack?.pause();
      trackId=next;
      if(!next)return;
      const track=new Audio('./choice-audio/'+next+'.wav');
      track.loop=true;
      track.volume=.22;
      mutedTrack=track;
      track.play().catch(()=>{if(mutedTrack===track)trackId='';});
    }
    function reveal(){
      if(!view?.decision||revealed)return;
      clearTimeout(revealTimer);
      revealed=true;
      bufferEndedAtMs=Date.now();
      startTimer();
      refresh();
    }
    function queueOptions(){
      clearTimeout(revealTimer);
      revealed=false;
      bufferEndedAtMs=null;
      if(!view?.decision)return;
      if(!config.buffer){
        revealed=true;
        bufferEndedAtMs=Date.now();
        startTimer();
      }else if(!document.hidden)revealTimer=setTimeout(reveal,config.buffer*1000);
    }
    function saveConfig(){
      try{localStorage.setItem('pocketkb:choice-immersion',JSON.stringify(config));}catch{}
    }
    const activeTime=()=>(backgroundAt??performance.now())-backgroundTime;
    function startTimer(){
      openedAt=performance.now();
      backgroundTime=0;
      backgroundAt=document.hidden?openedAt:null;
    }
    document.addEventListener('visibilitychange',()=>{
      audio();
      if(!view?.decision)return;
      if(!revealed){queueOptions();return;}
      const now=performance.now();
      if(document.hidden)backgroundAt??=now;
      else if(backgroundAt!==null){
        backgroundTime+=now-backgroundAt;
        backgroundAt=null;
      }
    });
    function refresh(focus=false){
      rerender();
      if(focus)document.querySelector('#choice-heading')?.focus();
    }
    async function loadCatalog(){
      loading=true;
      error='';
      try{
        const manifest=await request('manifest.json','json');
        if(manifest.schemaVersion!==1||!manifest.packs.length||
          manifest.packs.some(row=>!(/^[a-z0-9-]+\.json$/.test(row.file)&&/^[0-9a-f]{64}$/.test(row.sha256))))throw new Error('Invalid catalog');
        catalog=manifest.packs;
        frames=await request('scenes.json','json').catch(()=>({}));
        transferData=await request('transfer-v1.json','json').catch(()=>null);
        profiles=await fetch('./kb/profiles.json').then(r=>r.ok?r.json():{}).catch(()=>({}));
        baseKb=await fetch('./kb/fire.json').then(response=>response.ok?response.json():null).catch(()=>null);
      }catch{error='目前無法載入情境清單。請確認資料已下載後重試。';}
      finally{loading=false;refresh();}
    }
    queueMicrotask(loadCatalog);
    async function start(){
      if(loading||!selected)return;
      clearPhoto();
      loading=true;
      error='';
      refresh();
      try{
        const [bytes,schema]=await Promise.all([request(selected.file,'arrayBuffer'),request('schema-v1.json','json')]);
        const digestApi=choiceOnly&&!root.crypto?.subtle&&root.sha256?
          {digest:(_algorithm,buffer)=>root.sha256.arrayBuffer(buffer)}:undefined;
        const pack=await root.PocketChoicePack.loadVerifiedPack(bytes,selected.sha256,schema,digestApi);
        if(pack.meta.id!==selected.id||pack.meta.title!==selected.title||
          pack.meta.status!==selected.status||pack.meta.contentNotice!==selected.contentNotice)throw new Error('Pack identity mismatch');
        currentPack=pack;
        activeKb=baseKb && root.PocketRagQa.scenarioKb(baseKb,profiles[pack.meta.id]);
        runtime=root.PocketChoiceRuntime.createRuntime(pack);
        session=runtime.start();
        view=runtime.snapshot(session);
        if(study){
          studyLog=study.create({sessionId:session.id,scenarioId:pack.meta.id,
            packVersion:pack.meta.version,packDigest:selected.sha256});
          studyLog.marker('start',view,{formalStudy:config.formal,retryLimit:config.formal?config.retries:null,bufferSeconds:config.buffer});
        }
        if(config.haptic&&!reduced()&&view.decision.id==='main')root.navigator?.vibrate?.(110);
        queueOptions();
        audio();
      }catch{error='情境資料載入或完整性檢查失敗，請重新載入。';}
      finally{loading=false;refresh(true);}
    }
    function reset(){
      clearPhoto();
      cancelRag();
      if(pendingCoach?.busy)ai?.cancel(pendingCoach.askId||pendingCoach.coachRequestId);
      pendingCoach=null;
      coachRecords=[];
      if(!modelBusy&&modelAvailability!=='ready'){
        modelAvailability=null;
        modelStatus='';
      }
      runtime=session=view=review=selected=currentPack=null;
      studyLog=null;
      info=error='';
      locationId='';transferAnswer=null;knowledge=null;
      queueOptions();
      audio();
      refresh(true);
    }
    function cancelRag(){
      ragRequest++;
      if(ragBusy)ai?.cancel('qa-'+(ragRequest-1));
      ragQuestion=ragStatus='';
      ragReply=null;
      ragBusy=false;
    }
    function canAskRag(){
      return reviewVisible&&Boolean(currentPack?.coach || profiles[currentPack?.meta.id])&&view?.state.ending&&!config.formal&&knowledge===null&&activeKb;
    }
    function canPrepareModel(){
      return canAskRag()||(!view&&(selected?.id==='drill_fire_dorm'||profiles[selected?.id]));
    }
    const modelMessage=state=>({
      ready:'Gemma 4 E2B 已載入，可離線問答。',
      cached:'已下載 Gemma 4 E2B。可直接提問或載入模型，無須重新下載。',
      not_downloaded:'這個 Chrome 尚未下載完整模型，仍可查閱原文。',
      unsupported:'此瀏覽器沒有相容的 WebGPU 或本機儲存，仍可查閱原文。',
      sdk_missing:'尚未準備 LiteRT-LM Web SDK，請參考試玩說明。仍可查閱原文。',
      storage_full:'Chrome 網站儲存空間不足，仍可查閱原文。',
      memory:'此裝置沒有足夠的記憶體載入本地模型，仍可查閱原文。',
      download_failed:'模型下載未完成，請確認連線與儲存空間後再試。仍可查閱原文。',
      error:'本地模型未能載入，仍可查閱原文。'
    })[state];
    async function checkModelAvailability(){
      try{return await root.PocketRagWebModel?.availability()||'unsupported';}
      catch{return 'error';}
    }
    async function prepareModel(download){
      const model=root.PocketRagWebModel;
      if(!model)return 'unsupported';
      try{return await model.prepare({download,update:text=>{
        modelStatus=text;
        const element=document.querySelector('#choice-rag-model-status');
        if(element)element.textContent=text;
      }});}catch(error){
        if(model.failureReason?.(error)==='model_memory')return 'memory';
        if(error.name==='QuotaExceededError'||error.message==='storage_full')return 'storage_full';
        if(download&&['download_failed','wrong_size'].includes(error.message))return 'download_failed';
        return error.message==='sdk_missing'?'sdk_missing':'error';
      }
    }
    async function askRag(question,suggested){
      if(!canAskRag()||ragBusy||!question.trim())return;
      const id=++ragRequest;
      const stillCurrent=()=>id===ragRequest&&canAskRag();
      ragQuestion=question.trim().slice(0,activeKb.maxQuestion);
      const started=performance.now();
      const input=ragQuestion;
      ragReply=null;
      ragBusy=true;
      ragStatus='查找離線資料…';
      refresh();
      if(modelAvailability==='ready'){ragStatus='本地模型生成中…';refresh();}
      const reply=await root.PocketRagQa.answerQuestion(activeKb,input,suggested,ai,undefined,'qa-'+id);
      if(!stillCurrent())return;
      modelAvailability=await checkModelAvailability();
      if(!stillCurrent())return;
      modelStatus=modelMessage(reply.record.validation==='model_memory'?'memory':modelAvailability);
      reply.record.totalMs=Math.round(performance.now()-started);
      studyLog?.rag(view,reply.record);
      ragReply=reply;
      ragBusy=false;
      ragStatus='查詢完成，耗時 '+reply.record.totalMs+' 毫秒';
      refresh();
      document.querySelector('#choice-rag-results')?.focus();
    }
    function ragSection(){
      if(!canAskRag())return '';
      const ids=runtime.records(session).filter(row=>row.attempt===view.attempt&&row.optionClass&&row.optionClass!=='correct')
        .map(row=>row.optionId);
      const suggestions=root.PocketRagQa.suggestions(activeKb,ids);
      const busy=ragBusy?'disabled':'';
      const sources=ragReply?.passages.map((source,index)=>'<li><a href="'+esc(source.url)+'" target="_blank" rel="noopener noreferrer">['+
        (index+1)+'] '+esc(source.title)+'</a>'+(ragReply.record.fallback?'<p>'+esc(source.excerpt)+'</p>':'')+'</li>').join('')??'';
      const fallbackReason=ragReply?.record.validation;
      const fallback=ragReply?.record.fallback?'<p>'+esc(
        ['model_unsupported','model_memory'].includes(fallbackReason)?'此裝置無法執行本地模型，以下為原始資料。':
        fallbackReason==='model_unavailable'?'本地模型尚未就緒，以下為原始資料。':'模型回答未能採用，以下為原始資料。')+'</p>':'';
      const notice=activeKb.hazard ? fallback.replace('原始資料','官方資料摘要') : fallback;
      return '<section class="choice-review choice-rag" aria-labelledby="choice-rag-title"><h4 id="choice-rag-title">問口袋知識庫</h4>'+
        '<p>離線查詢。問題與回答會保存在試玩紀錄，請勿輸入個人資料。</p><div class="choice-options">'+
        suggestions.map((text,index)=>'<button type="button" class="ghost" data-rag-suggest="'+index+'" '+busy+'>'+esc(text)+'</button>').join('')+'</div>'+
        '<form id="choice-rag-form"><label for="choice-rag-question">輸入你的問題</label><input id="choice-rag-question" maxlength="160" value="'+esc(ragQuestion)+'" required '+busy+'>'+
        '<div class="choice-tools"><button class="primary" type="submit" '+busy+'>查詢</button>'+
        (ragBusy?'<button id="choice-rag-cancel" type="button" class="ghost">取消查詢</button>':'')+'</div></form>'+
        modelControls()+
        '<p role="status">'+esc(ragStatus)+'</p><div id="choice-rag-results" tabindex="-1">'+
        (ragReply?.answer?'<p>'+esc(ragReply.answer)+'</p>':'')+notice+(sources?'<ol>'+sources+'</ol>':'')+'</div></section>';
    }
    function modelControls(){
      const action={cached:'載入已下載的 Gemma 4 E2B',not_downloaded:'下載 Gemma 4 E2B（約 2.01 GB）'}[modelAvailability];
      return '<p id="choice-rag-model-status" role="status">'+esc(modelStatus||modelMessage(modelAvailability)||'正在檢查 Chrome 裡的模型…')+'</p>'+
        (action?'<button type="button" id="choice-rag-download" class="ghost" '+(modelBusy||ragBusy?'disabled':'')+'>'+esc(action)+'</button>':'');
    }
    function storyCards(at){
      const scenes=transferData?.episodes?.[currentPack?.meta.id]||[];
      if(!scenes.length)return '';
      const intro=at?'':'<h4>換個情況試試看</h4><p>可重看本場沒遇到的情況。短劇情不改變演練分數。</p>';
      return intro+scenes.filter(s=>!at||s.at===at).map(s=>
        '<details data-episode="'+esc(s.at)+'"'+(at?' open':'')+'><summary style="min-height:48px;padding-top:12px">'+
        (at?'換個情況 · ':'')+esc(s.title)+'</summary>'+frame(frames[currentPack.meta.id]?.episodes[s.at],s.title)+'<p>'+esc(s.scene)+'</p>'+
        '<div class="choice-options">'+s.choices.map((o,i)=>
          '<button type="button" class="choice-option" data-path="'+i+'" aria-pressed="false">'+esc(o.text)+'</button>').join('')+
        '</div><div role="status"></div><div hidden><p>'+esc(s.lesson)+'</p>'+duties(s.sources,sourceLink)+'</div>'+
        (at?'<small>可試兩種做法，不影響主線或分數。</small>':'')+'</details>').join('');
    }
    function reflect(current,answerId){
      if(!current?.reflecting||current!==pendingCoach)return;
      const d=currentPack.decisions.find(d=>d.id===current.decisionId);
      const answer=d.options.find(o=>o.id===answerId);
      if(!answer)return;
      const correct=answer.class==='correct';
      current.reflection={...current.askInfo,question:current.followQuestion,answerId,answer:current.scene?.responses?.[answerId]??answer.text,correct,
        reply:correct?'你這次抓到重點了。'+d.review.why:d.review.mistakes[answerId].problem,
        elapsedMs:Math.round(Math.max(0,activeTime()-current.askStarted))};
      current.reflecting=false;
      void sendReason();
    }
    function coachPanel(){
      const current=pendingCoach;
      const label='你為什麼選這個，而不是其他選項？';
      const deviceUnavailable=['model_unsupported','model_memory'].includes(current.result?.validation)||
        modelAvailability==='unsupported';
      return '<section class="choice-review choice-coach" aria-labelledby="choice-coach-title">'+
        '<h3 id="choice-coach-title" tabindex="-1">教練回饋</h3>'+
        '<p class="choice-coach-selection">'+esc(current.optionText)+'</p>'+
        (current.reflecting||current.reflection?'<p class="dialog-user">你的理由　'+esc(current.reason)+'</p>'+
          '<p class="dialog-guide" id="choice-follow" tabindex="-1"><strong>教練追問 · '+(current.askInfo?.source==='model'?'本地 Gemma':'劇本引導')+'</strong><br>'+esc(current.followQuestion)+'</p>':'')+
        (current.askId?'<p role="status">本地模型正在讀你的理由…</p><button id="choice-use-script" type="button">改用劇本追問</button>':
        (current.reflecting?'<p>再想一次，你會怎麼做？這次回答不改變原本的選擇與分數。</p><div class="choice-options">'+
          view.decision.options.map(o=>'<button class="choice-option" type="button" data-reflect="'+esc(o.id)+'">'+esc(current.scene?.responses?.[o.id]??o.text)+'</button>').join('')+'</div>':
        current.result?(current.reflection?'<p class="dialog-user">你再想過後　'+esc(current.reflection.answer)+'</p><p class="dialog-guide">'+esc(current.reflection.reply)+'</p><strong>回到你最初的選擇</strong>':'')+'<p class="choice-coach-source">'+(current.result.fallback?'固定回饋':'本地模型')+'</p>'+
          (current.result.fallback&&deviceUnavailable?
            '<p class="choice-model-unavailable">此裝置無法執行本地模型，以下為預設回饋</p>':'')+
          '<p id="choice-coach-reply" tabindex="-1" role="status">'+esc(current.result.text)+'</p>'+
          (current.result.saferOptionText?'<p id="choice-coach-safer-option"><strong>較安全的選擇</strong> '+esc(current.result.saferOptionText)+'</p>':'')+
          storyCards(current.decisionId)+
          '<button type="button" class="primary" id="choice-coach-continue">繼續</button>':
        current.busy?'<p role="status">'+(deviceUnavailable?'正在準備預設回饋':'本地模型正在回應')+
          '<span class="choice-coach-dots" aria-hidden="true">…</span></p>':
        '<form id="choice-coach-form"><label for="choice-coach-reason">'+label+'</label>'+
          '<textarea id="choice-coach-reason" rows="3" maxlength="320" aria-describedby="choice-coach-help" aria-invalid="'+Boolean(current.error)+'">'+esc(current.reason)+'</textarea>'+
          '<p id="choice-coach-help" '+(current.error?'role="alert"':'')+'>'+esc(current.error||
            (current.needsReason?'至少 4 個字，空白及標點不計。':''))+'</p>'+
          '<div class="choice-tools"><button type="submit" class="primary">送出理由</button>'+
          (current.needsReason?'':'<button type="button" id="choice-coach-skip" class="ghost">略過</button>')+'</div></form>'))+'</section>';
    }
    async function sendReason(skipped=null){
      const current=pendingCoach;
      if(!current||current.busy||current.result||current.reflecting||skipped&&current.needsReason)return;
      const count=root.PocketRagQa.reasonLength(current.reason);
      if(!skipped&&current.needsReason&&count<4){
        current.error='請用一句話說說你的想法';
        refresh();
        document.querySelector('#choice-coach-reason')?.focus();
        return;
      }
      if(skipped)current.reason='';
      const reasonTimeMs=current.reasonMs??Math.round(Math.max(0,activeTime()-current.reasonStarted));
      if(current.followQuestion&&!current.reflection){
        const cue=current.scene?.reasonCues?.find(c=>c.terms.some(term=>current.reason.includes(term)));
        if(cue)current.followQuestion=cue.ask;
        current.reasonMs=reasonTimeMs;
        const requestId=current.coachRequestId+'-follow';
        current.askId=requestId;current.busy=true;
        const scripted=validation=>({question:current.followQuestion,requestId,source:'script',validation});
        const skip=new Promise(resolve=>{current.skipAsk=()=>{ai.cancel(requestId);resolve(scripted('user_skipped'));};});
        refresh();
        const result=await Promise.race([skip,root.PocketRagQa.followUp(activeKb,{
          context:current.context,reason:current.reason,requestId,fallback:current.followQuestion
        },ai).catch(()=>scripted('model_error'))]);
        if(pendingCoach!==current||current.askId!==requestId)return;
        current.askInfo=result;current.followQuestion=result.question;
        current.askStarted=activeTime();current.askId=null;current.skipAsk=null;current.busy=false;current.reflecting=true;
        refresh();document.querySelector('#choice-follow')?.focus();return;
      }
      current.busy=true;
      refresh();
      const recordView=view, logger=studyLog, requestKb=activeKb;
      const input={context:current.context,reason:current.reason,skipped,requestId:current.coachRequestId};
      const result=await root.PocketRagQa.coach(activeKb,input,ai).catch(()=>({
        text:root.PocketRagQa.coachFallback(activeKb,current.context,current.reason),
        validation:'model_error',fallback:true,generation:null,passages:[]
      }));
      if(pendingCoach!==current)return;
      current.result=result;
      current.busy=false;
      const fields={eventType:'coach_feedback',requestId:input.requestId,decisionId:current.decisionId,
        occurrence:current.occurrence,optionId:current.optionId,optionText:current.optionText,keyDecision:current.keyDecision,
        reflection:current.reflection??null,reason:current.reason,skipped:skipped!==null,reasonLength:skipped?0:count,reasonTimeMs,response:result.text,
        saferOptionText:result.saferOptionText??null,misconceptionIds:result.misconceptionIds??[],
        modelAnswer:result.generation?.text??null,validation:result.validation,fallback:result.fallback,
        ttftMs:result.generation?.ttftMs??null,totalMs:result.generation?.latencyMs??0,
        tokensPerSecond:result.generation?.tokensPerSec??null,modelVersion:result.generation?.model??null,
        passageIds:result.passages.map(p=>p.id)};
      coachRecords.push({...fields,attempt:recordView.attempt});
      logger?.feedback(recordView,fields);
      void result.generation?.late?.then(late=>{
        if(late.text==null)return;
        logger?.feedback(recordView,{...fields,eventType:'coach_feedback_late',modelAnswer:late.text,
          validation:root.PocketRagQa.validateCoach(requestKb,late.text.trim(),result.passages,current.context,current.reason),
          ttftMs:late.ttftMs,totalMs:late.latencyMs,tokensPerSecond:late.tokensPerSec,modelVersion:late.model});
      });
      refresh();
      document.querySelector('#choice-coach-reply')?.focus();
    }
    function settle(input,timing){
      if(view.revision!==input.revision)return;
      pendingCoach=null;
      view=runtime.submitChoice(session,input);
      const record=runtime.records(session).at(-1);
      studyLog?.choice(record,timing);
      if(config.haptic&&!reduced()&&(record.hazards.length||/aftershock|^main$/.test(view.decision?.id??'')))
        root.navigator?.vibrate?.(record.hazards.length?[80,55,100]:110);
      info='';
      if(view.state.ending)review=runtime.debrief(session);
      queueOptions();
      audio();
      refresh(true);
    }
    function render(active){
      reviewVisible=active;
      if(!active&&ragBusy)cancelRag();
      let content;
      const button=(id,label,primary=false)=>'<button type="button" id="'+id+'" class="'+(primary?'primary':'ghost')+'">'+label+'</button>';
      const heading=title=>'<h2 id="choice-heading" tabindex="-1">'+esc(title)+'</h2>'+
        '<details class="choice-display" id="choice-display" '+(displayOpen?'open':'')+'>'+
        '<summary>閱讀設定</summary><div class="choice-display-controls">'+
        '<label for="choice-size">文字大小</label><select id="choice-size">'+Object.entries(sizes).map(([id,label])=>
          '<option value="'+id+'" '+(id===textSize?'selected':'')+'>'+label+'</option>').join('')+'</select>'+
        '<label class="choice-setting"><input type="checkbox" id="choice-contrast" '+(highContrast?'checked':'')+'>高對比</label></div></details>';
      const transfer=transferData?.hazards[currentPack?.meta.hazard];
      const optionsVisible=!(config.formal&&view?.attempt-1>=config.retries);
      const makePack=row=>'<button type="button" class="choice-option" data-choice-pack="'+esc(row.id)+'">'+esc(
        (row.status==='draft'?'草稿・':row.status==='pending_review'?'待審查・':row.status==='practice_review'?'待專家審查・':'')+row.title)+'</button>';
      const switchSetting=(key,label)=>'<label class="choice-setting"><input id="choice-pref-'+key+'" type="checkbox" '+(config[key]?'checked':'')+'>'+label+'</label>';
      if(view?.state.ending&&knowledge!==null){
        content=heading('口袋知識庫')+'<p>'+esc(selected.title)+'</p>'+
          '<label for="choice-kb-query">查詢關鍵詞</label><input id="choice-kb-query" value="'+esc(knowledge)+'">'+
          '<div id="choice-kb-results" aria-live="polite">'+knowledgeResults(knowledge)+'</div>'+
          button('choice-kb-back','回到回顧');
      }else if(view?.state.ending){
        content=heading(review.type)+
          (review.injury?'<p class="choice-grade">本人傷勢｜'+esc(review.injury)+'</p>':'')+
          '<p>'+esc(review.summary)+'</p>'+
          (config.showScore&&review.score?renderScore(review):'')+
          duties(view.lines,esc)+'<h3>傷勢清單</h3>'+injuries(review.injuries)+
          '<h3>演練回顧</h3>'+renderReview(review,ragSection(),coachRecords)+storyCards()+
          (!config.formal||config.kb?button('choice-kb','在口袋知識庫查看／提問'):'')+
          (transfer?'<h4>換個場所再想一次</h4><label for="choice-transfer">場所</label><select id="choice-transfer"><option value="">先選一個場所</option>'+
            transferData.locations.map(place=>'<option value="'+place.id+'" '+(place.id===locationId?'selected':'')+'>'+esc(place.label)+'</option>').join('')+'</select>'+
            (locationId?'<p>'+esc(transfer.prompt)+'</p><div class="choice-options">'+transfer.choices.map(option=>
              '<button type="button" class="choice-option" data-transfer-option="'+option.id+'" '+(transferAnswer?'disabled':'')+'>'+esc(option.text)+'</button>').join('')+
              '</div><p role="status">'+esc(transferAnswer?.feedback??'')+'</p>':''):'<h4>帶走一個思考題</h4><p>'+esc(review.reflection)+'</p>')+
          '<div class="choice-tools">'+
          (review.canRetry&&optionsVisible?button('choice-retry','從這個決定重來',true):'')+
          (config.formal&&optionsVisible&&!['SELF_EVACUATION','SAFE_RESCUE'].includes(view.state.ending.type)?
            '<p>請從關鍵決定再試一次，練習走到安全結局。</p>':'')+
          (studyLog?button('choice-export','下載試玩紀錄'):'')+button('choice-reset','回到情境清單')+'</div>';
      }else if(view){
        const cue=transferData?.episodes?.[currentPack.meta.id]?.find(row=>row.at===view.decision.id)?.cue;
        content=heading(selected.title)+
          (pendingCoach?'':frame(frames[selected.id]?.decisions[view.decision.id]?.frame,view.decision.prompt))+
          '<h3>現在發生什麼</h3><div class="choice-scene">'+(cue?[...view.lines,cue]:view.lines).map(line=>'<p>'+esc(line)+'</p>').join('')+'</div>'+
          (view.status.length?'<p class="choice-status">現場狀態｜'+view.status.slice(0,2).map(esc).join('、')+'</p>':'')+
          '<h3 id="choice-question">我面臨什麼決定</h3><p id="choice-question-text">'+esc(view.decision.prompt)+'</p>'+
          (pendingCoach?coachPanel():revealed?'<div class="choice-options" role="group" aria-labelledby="choice-question" aria-describedby="choice-question-text">'+view.decision.options.map(option=>
            '<button type="button" class="choice-option" data-choice-option="'+esc(option.id)+'">'+esc(option.text)+'</button>').join('')+'</div>':
            button('choice-reveal','我想好了'))+
          (pendingCoach?'':'<div class="choice-tools">'+button('choice-observe','先看看四周')+button('choice-ask','問同伴')+'</div>')+
          button('choice-mute',config.audio?'靜音':'開啟環境音')+
          '<p class="choice-inspection" role="status">'+esc(info)+'</p>'+
          '<details class="choice-stop"><summary>停止演練</summary><div class="choice-tools">'+
          button('choice-reset','結束並回到情境清單')+
          (studyLog?button('choice-exit-export','結束並下載紀錄'):'')+'</div></details>';
      }else if(selected){
        content=heading(selected.title)+
          '<p>演練中可能出現受傷的結果，你可以隨時停止。</p>'+
          '<p>劇情與評分為草稿，待人工審查。</p>'+
          (selected.contentNotice?'<p>'+esc(selected.contentNotice)+'</p>':'')+
          preview()+((selected.id==='drill_fire_dorm'||profiles[selected.id])?'<p>選擇後，關鍵題或有風險的選擇會請你說明理由，教練可能再問一句。讀完教練回饋，按「繼續」就會看到結果。</p>':
            '<p>點選一個做法就會送出。「先看看四周」和「問同伴」可先取得線索。</p>')+
          ((selected.id==='drill_fire_dorm'||profiles[selected.id])?'<details class="choice-stop" '+(modelBusy?'open':'')+'><summary>準備本地模型</summary>'+
            '<p>有模型時，教練可回應你的理由。也可以直接用固定回饋開始。</p>'+modelControls()+'</details>':'')+
          '<div class="choice-tools"><button type="button" class="primary" id="choice-start" '+(loading?'disabled':'')+'>'+(loading?'正在載入':'開始演練')+'</button>'+
          button('choice-reset',selected.status==='draft'||selected.contentNotice?'跳過此情境':'回到情境清單')+'</div>';
      }else{
        content=heading('情境演練')+'<p>選一個情境，練習在災害發生時做決定。</p>'+
          '<div class="choice-options">'+(catalog?.filter(row=>!['draft','practice_review'].includes(row.status)).map(makePack).join('')||
          (error?button('choice-refresh','重新載入'):'<p role="status">正在讀取情境清單。</p>'))+'</div>'+
          (!config.formal&&catalog?.some(row=>row.status==='practice_review')?'<h3>自主練習</h3><div class="choice-options">'+
            catalog.filter(row=>row.status==='practice_review').map(makePack).join('')+'</div>':'')+
          (showDrafts&&!config.formal?'<h3>草稿</h3><div class="choice-options">'+catalog?.filter(row=>row.status==='draft').map(makePack).join('')+'</div>':'')+
          '<details class="choice-stop" '+(showLegacy?'open':'')+'><summary>演練設定</summary>'+
          (choiceOnly?'':'<label class="choice-setting"><input id="choice-legacy" type="checkbox" '+(showLegacy?'checked':'')+'>顯示舊版對話劇本</label>')+
          (catalog?.some(row=>row.status==='draft')?'<label class="choice-setting"><input id="choice-drafts" type="checkbox" '+(showDrafts?'checked':'')+'>顯示草稿情境</label>':'')+
          switchSetting('audio','播放環境音')+switchSetting('haptic','觸覺提示')+switchSetting('formal','正式實驗模式')+
          switchSetting('kb','正式實驗可開啟知識庫')+switchSetting('showScore','顯示逃生評分')+
          switchSetting(optionalReasonsKey(),'非關鍵題詢問理由（可略過）')+
          '<label for="choice-pref-buffer">作答前緩衝（秒）</label><select id="choice-pref-buffer">'+[0,3,5,8].map(n=>'<option '+(config.buffer===n?'selected':'')+'>'+n+'</option>').join('')+'</select>'+
          '<label for="choice-pref-retries">正式實驗重來上限</label><select id="choice-pref-retries">'+[1,2,3].map(n=>'<option '+(config.retries===n?'selected':'')+'>'+n+'</option>').join('')+'</select>'+
          (showLegacy?duties(legacyScenarios,([id,title])=>'<a href="./online.html?scenario='+esc(id)+'">'+esc(title)+'</a>')+
            '<p>舊版對話劇本需啟動線上教練服務。</p>':'')+'</details>';
      }
      const exposure=Object.values(view?.state.exposure??{}).reduce((a,b)=>a+b,0);
      const cue=!review&&exposure>0?profile(currentPack?.meta.hazard):'';
      return '<div class="view '+(active?'active':'')+' choice-drill" id="view-drill" data-scene-cue="'+(cue??'')+'" data-reading-size="'+textSize+
        '" data-high-contrast="'+highContrast+'">'+content+
        (error?'<p role="alert">'+esc(error)+'</p>':'')+'</div>';
    }
    function knowledgeResults(query){
      const words=query.trim().split(/\s+/).filter(Boolean);
      const matches=currentPack.catalog.principles.filter(action=>words.some(word=>
        [action.review.why,action.review.tip].some(line=>line.includes(word))));
      const ids=new Set(matches.flatMap(action=>action.sourceIds));
      return matches.length?duties(matches,action=>esc(action.review.tip))+
        duties(currentPack.meta.sources.filter(source=>ids.has(source.id)),source=>'<a href="'+esc(source.url)+'" target="_blank" rel="noopener noreferrer">'+esc(source.title)+'</a>'):
        '<p>目前知識庫沒有相關資料。</p>';
    }
    function bind(){
      for(const card of document.querySelectorAll('[data-episode]')){
        const scene=transferData.episodes[currentPack.meta.id].find(s=>s.at===card.dataset.episode);
        const paths=card.querySelectorAll('[data-path]');
        for(const path of paths)path.addEventListener('click',()=>{
          const option=scene.choices[Number(path.dataset.path)];
          for(const b of paths)b.setAttribute('aria-pressed',String(b===path));
          card.querySelector('[role=status]').textContent=(option.safe?'這樣做的效果｜':'可能的代價｜')+option.effect;
          card.querySelector('div[hidden]')?.removeAttribute('hidden');
        });
      }
      const el=id=>document.querySelector('#choice-'+id);
      showScenes();
      el('generate')?.addEventListener('click',generateOpening);
      el('default')?.addEventListener('click',()=>{clearPhoto();refresh();});
      el('photo')?.addEventListener('change',previewLocal);
      for(const button of document.querySelectorAll('[data-reflect]')){
        const turn=pendingCoach;
        button.addEventListener('click',()=>reflect(turn,button.dataset.reflect));
      }
      if(canPrepareModel()&&modelAvailability===null){
        modelAvailability='checking';
        void checkModelAvailability().then(status=>{
          if(modelAvailability==='checking'){
            modelAvailability=status;
            if(canPrepareModel())refresh();
          }
        });
      }
      el('display')?.addEventListener('toggle',event=>{displayOpen=event.target.open;});
      function saveDisplay(){
        const size=el('size').value;
        if(Object.hasOwn(sizes,size))textSize=size;
        highContrast=el('contrast').checked;
        const drill=document.querySelector('#view-drill');
        drill.dataset.readingSize=textSize;
        drill.dataset.highContrast=String(highContrast);
        try{localStorage.setItem(displayKey,JSON.stringify({textSize,highContrast}));}catch{}
      }
      el('size')?.addEventListener('change',saveDisplay);
      el('contrast')?.addEventListener('change',saveDisplay);
      el('refresh')?.addEventListener('click',()=>{void loadCatalog();refresh();});
      el('start')?.addEventListener('click',start);
      el('reveal')?.addEventListener('click',reveal);
      el('coach-reason')?.addEventListener('input',event=>{pendingCoach.reason=event.target.value;});
      el('coach-form')?.addEventListener('submit',event=>{event.preventDefault();void sendReason();});
      el('coach-skip')?.addEventListener('click',()=>{void sendReason('skipped');});
      el('use-script')?.addEventListener('click',()=>pendingCoach?.skipAsk?.());
      el('coach-continue')?.addEventListener('click',()=>{
        if(pendingCoach?.result)settle(pendingCoach.input,pendingCoach.timing);
      });
      el('mute')?.addEventListener('click',()=>{config.audio=!config.audio;saveConfig();audio();refresh();});
      el('kb')?.addEventListener('click',()=>{
        cancelRag();
        const words={fire:'濃煙',earthquake:'掩護',flood:'積水',manmade:'離開',earthquake_fire:'煙'};
        const keyword=words[currentPack.meta.hazard]||currentPack.meta.title;
        if(onKnowledge?.(currentPack.meta.hazard,keyword))return;
        knowledge=keyword;
        refresh(true);
      });
      el('kb-back')?.addEventListener('click',()=>{knowledge=null;refresh(true);});
      el('kb-query')?.addEventListener('input',event=>{knowledge=event.target.value;el('kb-results').innerHTML=knowledgeResults(knowledge);});
      const questionInput=el('rag-question');
      questionInput?.addEventListener('input',()=>{ragQuestion=questionInput.value;});
      el('rag-form')?.addEventListener('submit',event=>{event.preventDefault();void askRag(questionInput.value,false);});
      el('rag-cancel')?.addEventListener('click',()=>{const text=ragQuestion;cancelRag();ragQuestion=text;refresh();});
      for(const button of document.querySelectorAll('[data-rag-suggest]'))button.addEventListener('click',()=>void askRag(button.textContent,true));
      el('rag-download')?.addEventListener('click',async()=>{
        if(modelBusy||!canPrepareModel())return;
        modelBusy=true;
        modelStatus=modelAvailability==='cached'?'正在載入已下載的模型…':'正在檢查 Chrome 裡的模型…';
        refresh();
        let status=await prepareModel(false);
        if(status==='not_downloaded'&&canPrepareModel()&&root.confirm('下載約 2.01 GB 的 Gemma 4 E2B 模型到這個瀏覽器？'))status=await prepareModel(true);
        modelBusy=false;
        modelAvailability=status==='ready'?status:await checkModelAvailability();
        modelStatus=modelMessage(status);
        refresh();
      });
      el('transfer')?.addEventListener('change',event=>{locationId=event.target.value;transferAnswer=null;refresh();el('transfer')?.focus();});
      for(const button of document.querySelectorAll('[data-transfer-option]'))button.addEventListener('click',()=>{
        if(transferAnswer)return;
        transferAnswer=transferData.hazards[currentPack.meta.hazard].choices.find(item=>item.id===button.dataset.transferOption);
        studyLog?.transfer(view,locationId,transferAnswer);
        refresh();
      });
      for(const key of Object.keys(config))el('pref-'+key)?.addEventListener('change',event=>{
        config[key]=typeof config[key]==='boolean'?event.target.checked:Number(event.target.value);
        if(key==='formal'&&config.formal)cancelRag();
        saveConfig();
        refresh();
        el('pref-'+key)?.closest('details')?.setAttribute('open','');
        el('pref-'+key)?.focus();
      });
      el('reset')?.addEventListener('click',()=>{if(!loading)reset();});
      el('export')?.addEventListener('click',()=>study.save(session.id,studyLog.jsonl()));
      el('exit-export')?.addEventListener('click',()=>{
        studyLog.marker('exit',view);
        study.save(session.id,studyLog.jsonl());
        reset();
      });
      el('retry')?.addEventListener('click',()=>{
        cancelRag();
        view=runtime.retry(session);
        studyLog?.marker('retry',view);
        review=null;info='';transferAnswer=null;locationId='';queueOptions();audio();refresh(true);
      });
      const inspect=kind=>{
        info=runtime[kind](session);
        el('heading').parentElement.querySelector('.choice-inspection').textContent=info;
      };
      el('observe')?.addEventListener('click',()=>inspect('observe'));
      el('ask')?.addEventListener('click',()=>inspect('ask'));
      el('legacy')?.addEventListener('change',event=>{
        showLegacy=event.target.checked;
        try{localStorage.setItem(storageKey,showLegacy?'1':'0');}catch{}
        refresh();
        el('legacy')?.closest('details')?.setAttribute('open','');
        el('legacy')?.focus();
      });
      el('drafts')?.addEventListener('change',event=>{
        showDrafts=event.target.checked;
        refresh();
        el('drafts')?.closest('details')?.setAttribute('open','');
        el('drafts')?.focus();
      });
      for(const button of document.querySelectorAll('[data-choice-pack]'))button.addEventListener('click',()=>{
        selected=catalog.find(row=>row.id===button.dataset.choicePack);error='';refresh(true);
      });
      for(const button of document.querySelectorAll('[data-choice-option]')){
        const {decision,revision}=view;
        button.addEventListener('click',()=>{
          if(view.revision!==revision||!revealed||pendingCoach)return;
          const elapsed=performance.now()-openedAt;
          const responseTimeMs=Math.round(Math.max(0,elapsed-backgroundTime));
          const requestId='choice-'+revision;
          const optionId=button.dataset.choiceOption;
          const input={decisionId:decision.id,optionId,inputId:requestId,revision,responseTimeMs};
          const timing={revision,backgroundTimeMs:Math.round(backgroundTime),requestId,bufferEndedAtMs};
          const coachConfig=currentPack.coach||profiles[currentPack.meta.id];
          if(!coachConfig||!activeKb)return settle(input,timing);
          const keyDecision=coachConfig.keyDecisions.includes(decision.id);
          const occurrence=decision.occurrence;
          pendingCoach={input,timing,decisionId:decision.id,optionId,occurrence,keyDecision,
            optionText:decision.options.find(row=>row.id===optionId).text,reason:'',reasonStarted:activeTime(),
            coachRequestId:session.id+'-coach-'+revision,context:root.PocketRagQa.coachContext(currentPack,decision.id,optionId,view.state,coachConfig)};
          if(pendingCoach.context.choiceClass!=='correct'){
            pendingCoach.scene=frames[selected.id]?.decisions[decision.id];
            pendingCoach.followQuestion=pendingCoach.scene?.ask||'再看一次眼前的狀況。你會保留原來的選擇，還是換一個做法？';
          }
          pendingCoach.needsReason=keyDecision||Boolean(pendingCoach.followQuestion);
          if(!pendingCoach.needsReason&&!config[optionalReasonsKey()])void sendReason('not_asked');
          else{refresh();document.querySelector('#choice-coach-reason')?.focus();}
        });
      }
    }
    return {render,bind};
  }
  root.PocketChoiceView={create};
})(globalThis);
