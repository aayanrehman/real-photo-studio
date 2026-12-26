// Measures how far each part of a picture is, with Depth Anything V2 Small. It runs one time for each new pose, beside the screen.
// ONNX Runtime 1.20.1 on purpose: later versions use too much memory on iOS 26.
const at = path => new URL(`../vendor/${path}`, import.meta.url).href;
const load = self.fetch.bind(self);
self.fetch = (what, options) => new URL(what?.url || what, self.location.href).origin === self.location.origin ? load(what, options) : Promise.reject(new TypeError('Blocked'));

// The library asks for 4 GB of address space. An iPhone can refuse that, so this asks for less when necessary.
const Real = WebAssembly.Memory;
WebAssembly.Memory = function (wish) {
  if (!wish.maximum) return new Real(wish);
  let problem;
  for (const maximum of [24576, 16384, 12288]) try { return new Real({ ...wish, maximum: Math.min(wish.maximum, maximum) }); } catch (error) { problem = error; }
  throw problem;
};
WebAssembly.Memory.prototype = Real.prototype;

async function bytes(address) {
  const answer = await fetch(address), total = +answer.headers.get('content-length') || 27258801, reader = answer.body?.getReader();
  if (!answer.ok) throw new Error('No model');
  if (!reader) return new Uint8Array(await answer.arrayBuffer());
  const parts = [];
  let size = 0, told = -1;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    parts.push(value);
    size += value.length;
    const percent = Math.min(100, Math.round(size / total * 100));
    if (percent >= told + 5) { told = percent; self.postMessage({ percent }); }
  }
  const all = new Uint8Array(size);
  let place = 0;
  for (const it of parts) { all.set(it, place); place += it.length; }
  return all;
}

self.onmessage = async ({ data: { image } }) => {
  try {
    const ort = await import(at('onnxruntime-1.20.1/ort.wasm.min.mjs'));
    ort.env.wasm.numThreads = 1;
    ort.env.wasm.wasmPaths = at('onnxruntime-1.20.1/');
    const session = await ort.InferenceSession.create(await bytes(at('models/depth_anything_v2_small_q8.onnx')), { executionProviders: ['wasm'], enableCpuMemArena: false, enableMemPattern: false });
    self.postMessage({ percent: 100 });
    const { width, height, data } = image, size = width * height, values = new Float32Array(size * 3);
    const mean = [0.485, 0.456, 0.406], spread = [0.229, 0.224, 0.225];
    for (let i = 0; i < size; i++) for (let c = 0; c < 3; c++) values[c * size + i] = (data[i * 4 + c] / 255 - mean[c]) / spread[c];
    const result = await session.run({ [session.inputNames[0]]: new ort.Tensor('float32', values, [1, 3, height, width]) });
    const out = result[session.outputNames[0]], [h, w] = out.dims.slice(-2);
    self.postMessage({ result: { width: w, height: h, values: new Float32Array(out.data) } });
  } catch (error) {
    self.postMessage({ error: String(error?.message || error) });
  }
};
