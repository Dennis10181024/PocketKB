(function publish(root) {
  'use strict';

  const normalize = text => text.normalize('NFKC').toLowerCase().replace(/[\p{White_Space}\p{P}]/gu, '');
  const reasonLength = text => [...normalize(text)].length;
  const citationIds = text => [...new Set([...text.matchAll(/\[(\d+)\]/gu)].map(match => Number(match[1])))];

  function retrieve(kb, question, k = 3) {
    const query = normalize(question);
    return kb.passages.map((passage, index) => ({ passage, index,
      score: passage.terms.reduce((total, term) => total + (query.includes(normalize(term)) ? normalize(term).length : 0), 0)
    })).filter(row => row.score > 0).sort((a, b) => b.score - a.score || a.index - b.index).slice(0, k).map(row => row.passage);
  }
  const publicPassage = ({id,title,url,excerpt}) => ({id,title,sourceUrl:url,text:excerpt});
  function knowledgeProvider(kb) {
    return { retrieve(query, hazard, k = 3) {
      return hazard === 'fire' ? retrieve(kb, query, k).map(publicPassage) : [];
    } };
  }

  function suggestions(kb, mistakes) {
    const related = mistakes.flatMap(id => kb.passages.filter(passage => passage.mistakes.includes(id)).map(passage => passage.id));
    return [...new Set([...related, ...kb.defaults])].slice(0, 3).map(id => kb.passages.find(row => row.id === id).question);
  }

  function prompt(kb, question) {
    return kb.prompt+'\n\n問題（JSON 字串）：'+JSON.stringify(question);
  }

  function validate(kb, answer, passages, {type = 'qa', spoilers = [], choiceClass} = {}) {
    if (!normalize(answer.replace(/\[\d+\]/gu,'')) || answer === kb.unknown) return 'model_no_answer';
    if (answer.length > (type === 'coach' ? 80 : kb.maxAnswer)) return 'too_long';
    if ([...answer].some(c => kb.simplified.includes(c))) return 'simplified';
    const refs = citationIds(answer);
    if (refs.some(id => !passages[id-1])) return 'bad_citation';
    if (type === 'qa' && !refs.length) return 'missing_citation';
    const plain = answer.replace(/\[\d+\]/gu, '');
    if (type === 'coach' && (new RegExp(kb.outputRules.prediction,'u').test(plain) || spoilers.some(term=>plain.includes(term))))
      return 'spoiler';
    if (type === 'coach' && kb.outputRules.insults.some(term=>plain.includes(term))) return 'personal_attack';
    if (type === 'coach' && ['misconception','risk_or_delay'].includes(choiceClass) &&
      new RegExp(kb.outputRules.wrongChoiceApproval,'u').test(plain)) return 'wrong_choice_approval';
    const before = new RegExp(kb.negativeBefore, 'u');
    const after = new RegExp(kb.negativeAfter, 'u');
    const restrictions = [...kb.passages.flatMap(passage=>passage.forbid), ...kb.outputRules.danger];
    for (const sentence of plain.split(/[。！？；\n]/u)) {
      if (restrictions.some(source => [...sentence.matchAll(new RegExp(source, 'gu'))].some(match =>
        !before.test(sentence.slice(0, match.index)) && !after.test(sentence.slice(match.index + match[0].length)))))
        return 'contradiction';
      if (kb.outputRules.facts.some(rule => passages.some(passage => rule.ids.includes(passage.id)) &&
        new RegExp(rule.pattern,'u').test(sentence))) return 'fact_conflict';
    }
    return 'pass';
  }

  function localAiService(backend, now = () => performance.now()) {
    const requests = new Map();
    let queue = Promise.resolve();
    return {
      status: () => backend?.availability?.() ?? 'unavailable',
      cancel(requestId) {
        const entry=requests.get(requestId);
        if(entry){entry.cancelled=true;if(entry.streaming)backend.cancel?.();}
      },
      async generate({type, prompt: input, passages, maxTokens, timeoutMs, requestId}) {
        if(!backend?.generate) return {failureReason:'model_unavailable'};
        if(requests.has(requestId)) return {failureReason:'duplicate_request'};
        const start=now();
        const entry={cancelled:false,streaming:false};
        requests.set(requestId,entry);
        const work=queue.then(async()=>{
          const result=failureReason=>({failureReason,latencyMs:Math.round(now()-start)});
          try {
            if(entry.cancelled)return result('cancelled');
            if(backend.prepare && await backend.prepare({download:false})!=='ready') return result('model_unavailable');
            if(entry.cancelled)return result('cancelled');
            entry.streaming=true;
            const context=passages.map((p,i)=>'['+(i+1)+'] '+p.title+'\n'+p.text).join('\n\n');
            const sources=context ? '官方資料：\n'+context+'\n\n' : '';
            const generated=await backend.generate(type==='coach' ? sources+input :
              context ? input+'\n\n官方資料：\n'+context : input,maxTokens);
            if(entry.cancelled)return result('cancelled');
            if(!generated)return result('model_unavailable');
            return {text:generated.text,citations:citationIds(generated.text),ttftMs:generated.ttftMs??null,
              latencyMs:Math.round(now()-start),tokensPerSec:generated.tokensPerSecond??null,model:backend.version,failureReason:null};
          }catch{return result(entry.cancelled?'cancelled':'model_error');}
          finally{requests.delete(requestId);}
        });
        queue=work;
        let timer;
        try {
          return await Promise.race([work,new Promise(resolve=>{
            timer=setTimeout(()=>resolve({failureReason:'timeout',latencyMs:Math.round(now()-start),late:work}),timeoutMs);
          })]);
        }finally{clearTimeout(timer);}
      }
    };
  }

  async function answerQuestion(kb, input, suggested, service, now = () => performance.now(), requestId = 'qa',
    provider = knowledgeProvider(kb)) {
    const started = now();
    const question = input.trim().slice(0, kb.maxQuestion);
    const passages = await provider.retrieve(question,'fire',3);
    const generation = passages.length ? await service.generate({type:'qa', prompt:prompt(kb,question),
      passages, maxTokens:256, timeoutMs:40000, requestId}) : null;
    const validation = !generation ? 'no_match' : generation.failureReason || validate(kb,generation.text.trim(),passages);
    return { passages:passages.map(p=>({...p,url:p.sourceUrl,excerpt:p.text})),
      answer: validation === 'pass' ? generation.text.trim() : passages.length ? null : kb.unknown,
      record: { eventType:'rag_qa', kbVersion:kb.version, question, suggested, passageIds:passages.map(p => p.id),
        modelAnswer:generation?.text ?? null, validation, fallback:passages.length > 0 && validation !== 'pass',
        ttftMs:generation?.ttftMs ?? null, tokensPerSecond:generation?.tokensPerSec ?? null, totalMs:Math.round(now() - started),
        modelVersion:generation?.model ?? null } };
  }

  function coachContext(pack, decisionId, optionId, state) {
    const decision=pack.decisions.find(row=>row.id===decisionId);
    const selected=decision.options.find(row=>row.id===optionId);
    const correct=decision.options.find(row=>row.class==='correct');
    const principles=correct.steps.filter(step=>step.kind==='principle').flatMap(step=>
      pack.catalog.principles.filter(item=>item.id===step.id).map(item=>item.review.tip));
    const spoilers=pack.coach.spoilers.filter(rule=>
      rule.beat ? !state.beats.some(beat=>beat.id===rule.beat) :
      rule.event ? !state.events.some(event=>event.id===rule.event) :
      rule.hazard ? state.downhill?.hazardId!==rule.hazard : !state.ending).flatMap(rule=>rule.terms);
    return {decisionId,fixed:pack.coach.feedback[optionId], spoilers, choiceClass:selected.class,
      saferOptionText:selected.class==='correct'?null:correct.text,
      input:{question:decision.prompt,options:decision.options.map(row=>({text:row.text,classification:row.class})),
        choice:{text:selected.text,classification:selected.class},why:decision.review.why,tip:principles,
        ...(decision.review.mistakes[optionId]??{})} };
  }

  async function coach(kb,{context,reason,skipped,requestId,timeoutMs=8000},service,provider=knowledgeProvider(kb)) {
    if(skipped!==null)return {text:context.fixed,validation:skipped,fallback:true,generation:null,passages:[]};
    const input={...context.input,reason};
    const relevant=await provider.retrieve([input.question,input.choice.text,input.why,...input.tip].join(' '),'fire',3);
    const passages=relevant.length ? relevant : kb.defaults.slice(0,1).map(id=>publicPassage(kb.passages.find(row=>row.id===id)));
    const coachInput={...input,tip:[...input.tip,...(kb.coachTips[context.decisionId]??[])]};
    const generation=await service.generate({type:'coach',prompt:kb.coachPrompt+'\n\n'+JSON.stringify(coachInput)+
      '\n\n用「你」直接回應 reason 裡的理由，必要時說清哪個想法有誤。只給兩句，合計 65 字以內。',
      passages,maxTokens:160,timeoutMs,requestId});
    const validation=generation.failureReason || validate(kb,generation.text.trim(),passages,{type:'coach',
      spoilers:context.spoilers,choiceClass:context.choiceClass});
    return {text:validation==='pass'?generation.text.trim():context.fixed,
      saferOptionText:validation==='pass'?context.saferOptionText:null,
      validation,fallback:validation!=='pass',generation,passages};
  }

  const api = { retrieve, knowledgeProvider, localAiService, suggestions, prompt, validate, answerQuestion, reasonLength, coachContext, coach };
  if (typeof module === 'object' && module.exports) module.exports = api;
  else root.PocketRagQa = api;
})(globalThis);
