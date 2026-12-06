(function publish(root) {
  'use strict';

  const normalize = text => text.normalize('NFKC').toLowerCase().replace(/[\s\p{P}]/gu, '');
  const checkQuestion = (kb, text) => text.trim().slice(0, kb.maxQuestion);

  function retrieve(kb, question) {
    const query = normalize(question);
    return kb.passages.map((passage, index) => ({ passage, index,
      score: passage.terms.reduce((total, term) => total + (query.includes(normalize(term)) ? normalize(term).length : 0), 0)
    })).filter(row => row.score > 0).sort((a, b) => b.score - a.score || a.index - b.index).slice(0, 3).map(row => row.passage);
  }

  function suggestions(kb, mistakes) {
    const related = mistakes.flatMap(id => kb.passages.filter(passage => passage.mistakes.includes(id)).map(passage => passage.id));
    return [...new Set([...related, ...kb.defaults])].slice(0, 3).map(id => kb.passages.find(row => row.id === id).question);
  }

  function prompt(kb, question, passages) {
    return [kb.prompt, ...passages.map((passage, i) => `[${i + 1}] ${passage.title}\n${passage.excerpt}`),
      `問題（JSON 字串）：${JSON.stringify(question)}`].join('\n\n');
  }

  function validate(kb, answer, passages) {
    if (answer === kb.unknown) return 'model_no_answer';
    if (answer.length > kb.maxAnswer) return 'too_long';
    if ([...answer].some(c => kb.simplified.includes(c))) return 'simplified';
    const pattern = /([^。！？\[\]\r\n]+[。！？])((?:\[\d+\])+)/gu;
    const sentences = [...answer.matchAll(pattern)];
    if (sentences.length < 2 || sentences.length > 4 || answer.replace(pattern, '').trim()) return 'format';
    const before = new RegExp(kb.negativeBefore, 'u');
    const after = new RegExp(kb.negativeAfter, 'u');
    const restrictions = kb.passages.flatMap(passage => passage.forbid);
    for (const [, sentence, citations] of sentences) {
      const ids = [...citations.matchAll(/\[(\d+)\]/gu)].map(match => Number(match[1]));
      if (ids.some(id => !passages[id - 1])) return 'bad_citation';
      if (restrictions.some(source => [...sentence.matchAll(new RegExp(source, 'gu'))].some(match =>
        !before.test(sentence.slice(0, match.index)) && !after.test(sentence.slice(match.index + match[0].length))))) return 'contradiction';
      if (ids.some(id => !passages[id - 1].evidence.some(term => normalize(sentence).includes(normalize(term))))) return 'unsupported';
    }
    return 'pass';
  }

  async function answerQuestion(kb, input, suggested, model, now = () => performance.now()) {
    const started = now();
    const question = checkQuestion(kb, input);
    const passages = retrieve(kb, question);
    let generation = null;
    let validation = passages.length ? 'model_unavailable' : 'no_match';
    if (passages.length && model?.generate) {
      try {
        generation = await model.generate(prompt(kb, question, passages));
        if (generation) validation = validate(kb, generation.text.trim(), passages);
      } catch { validation = 'model_error'; }
    }
    const fallback = passages.length > 0 && validation !== 'pass';
    return { passages, answer: validation === 'pass' ? generation.text.trim() : passages.length ? null : kb.unknown,
      record: { eventType:'rag_qa', kbVersion:kb.version, question, suggested, passageIds:passages.map(p => p.id),
        modelAnswer:generation?.text ?? null, validation, fallback, ttftMs:generation?.ttftMs ?? null,
        tokensPerSecond:generation?.tokensPerSecond ?? null, totalMs:Math.round(now() - started),
        modelVersion:generation ? model.version : null } };
  }

  const api = { retrieve, suggestions, prompt, validate, answerQuestion };
  if (typeof module === 'object' && module.exports) module.exports = api;
  else root.PocketRagQa = api;
})(globalThis);
