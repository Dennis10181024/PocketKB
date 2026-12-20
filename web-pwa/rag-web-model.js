(function publish(root) {
  'use strict';

  const file = 'gemma-4-E2B-it-web.litertlm';
  const revision = '73d35ec36cf24347ab4eec1a46f0aafbb9c3a89d';
  const bytes = 2008432640;
  const modelUrl = `https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/${revision}/${file}`;
  const sdk = './vendor/rag-sdk/';
  const cacheName = 'pocketkb-rag-sdk-0.20.1';
  const storedName = revision + '-' + file;
  const version = `${file}@${revision} (LiteRT-LM Web 0.20.1)`;
  let engine = null;
  let preparing = null;
  let conversation = null;
  let sdkReady = null;
  let deviceSupport = null;

  async function storage() {
    return root.navigator.storage.getDirectory();
  }

  async function cachedFile(directory) {
    try {
      const result = await (await directory.getFileHandle(storedName)).getFile();
      return result.size === bytes ? result : null;
    } catch (error) {
      if (error.name !== 'NotFoundError') throw error;
      return null;
    }
  }

  async function availability() {
    if (engine) return 'ready';
    if (!await support()) return 'unsupported';
    return await cachedFile(await storage()) ? 'cached' : 'not_downloaded';
  }

  async function support() {
    deviceSupport ??= (async () => {
      try {
        if (!root.navigator.storage?.getDirectory) return false;
        const adapter = await root.navigator.gpu?.requestAdapter();
        return !!adapter?.features.has('shader-f16');
      } catch { return false; }
    })();
    return deviceSupport;
  }

  function failureReason(error) {
    return error?.name === 'GPUOutOfMemoryError' ||
      /out of memory|failed to allocate|insufficient (?:device |gpu )?memory|memory allocation failed/i.test(error?.message ?? '')
      ? 'model_memory' : 'model_error';
  }

  async function cacheSdk() {
    const cache = await caches.open(cacheName);
    const path = sdk + 'manifest.json';
    if (await cache.match(path)) return;
    const response = await fetch(path);
    if (!response.ok) throw new Error('sdk_missing');
    const manifest = await response.clone().json();
    if (manifest.version !== '0.20.1' || !manifest.files?.includes('core/dist/index.js') ||
        manifest.files.some(name => !/^(?:core\/(?:dist|wasm)|utils)\/(?:[a-z_-]+\/)*[a-z_-]+\.(?:js|wasm)$/.test(name))) throw new Error('sdk_invalid');
    // Pin the complete local runtime before marking it ready for offline reload.
    for (const asset of manifest.files) await cache.add(sdk + asset);
    await cache.put(path, response);
  }

  async function prepare({ download = false, update = () => {} } = {}) {
    if (engine) return 'ready';
    if (preparing) return preparing;
    preparing = (async () => {
      if (!await support()) return 'unsupported';
      const directory = await storage();
      let model = await cachedFile(directory);
      if (!model && !download) return 'not_downloaded';
      await cacheSdk();
      if (!model) {
        await root.navigator.storage.persist?.().catch(() => {});
        const usage = await root.navigator.storage.estimate?.();
        if (usage?.quota && usage.quota - (usage.usage ?? 0) < bytes) throw new Error('storage_full');
        const response = await fetch(modelUrl, { credentials:'omit', referrerPolicy:'no-referrer' });
        if (!response.ok || !response.body) throw new Error('download_failed');
        let received = 0;
        let previous = -1;
        const meter = new TransformStream({ transform(chunk, controller) {
          received += chunk.byteLength;
          if (received > bytes) throw new Error('wrong_size');
          const percent = Math.floor(received * 100 / bytes);
          if (percent !== previous) {
            previous = percent;
            update(percent === 100 ? '正在將模型存入 Chrome…' : '模型下載 '+percent+'%');
          }
          controller.enqueue(chunk);
        } });
        const handle = await directory.getFileHandle(storedName, { create:true });
        await response.body.pipeThrough(meter).pipeTo(await handle.createWritable());
        model = await cachedFile(directory);
        if (!model) throw new Error('wrong_size');
      }
      update('正在載入已下載的模型…');
      const module = await import(sdk + 'core/dist/index.js');
      sdkReady ??= module.loadLiteRtLm(new URL(sdk + 'core/wasm/', location.href).href).catch(error => { sdkReady = null; throw error; });
      await sdkReady;
      engine = await module.Engine.create({ model, benchmarkEnabled: true, mainExecutorSettings: { maxNumTokens: 2048 } });
      return 'ready';
    })().finally(() => { preparing = null; });
    return preparing;
  }

  async function generate(prompt, maxTokens = 256) {
    if (!engine) return null;
    const chat = await engine.createConversation({ sessionConfig: { maxOutputTokens: maxTokens } });
    conversation = chat;
    const started = performance.now();
    let text = '';
    let first = null;
    try {
      for await (const chunk of chat.sendMessageStreaming(prompt)) {
        for (const part of chunk.content ?? []) if (part.type === 'text' && part.text) {
          first ??= performance.now() - started;
          text += part.text;
        }
        if (text.length > 4096) break;
      }
      let metrics = null;
      try { metrics = await chat.getBenchmarkInfo(); } catch { /* Nullable telemetry. */ }
      return { text, ttftMs: metrics?.timeToFirstTokenInSecond > 0 ? metrics.timeToFirstTokenInSecond * 1000 : first,
        tokensPerSecond: metrics?.lastDecodeTokensPerSecond > 0 ? metrics.lastDecodeTokensPerSecond : null };
    } finally {
      if (conversation === chat) conversation = null;
      await chat.delete();
    }
  }

  root.PocketRagWebModel = { support, availability, prepare, version, generate, failureReason, cancel: () => conversation?.cancel() };
})(globalThis);
