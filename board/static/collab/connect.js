// Connect JSON. A Watch response is a sequence of 5-byte headers and
// length-delimited JSON payloads, independent of HTTP chunk boundaries.
const service = '/designcanvas.v1.CanvasService/';

async function post(method, type, body, signal) {
  const res = await fetch(service + method, {
    method: 'POST', signal, body,
    headers: { 'Content-Type': 'application/' + type, 'Connect-Protocol-Version': '1' },
  });
  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw Object.assign(new Error(err.message || res.statusText), { code: err.code });
  }
  return res;
}

export async function unary(method, message, signal) {
  const timeout = AbortSignal.timeout(5000);
  const res = await post(method, 'json', JSON.stringify(message),
    signal ? AbortSignal.any([signal, timeout]) : timeout);
  return res.json();
}

export async function* watch(session, signal) {
  const payload = new TextEncoder().encode(JSON.stringify({ session }));
  const frame = new Uint8Array(5 + payload.length);
  new DataView(frame.buffer).setUint32(1, payload.length);
  frame.set(payload, 5);
  const res = await post('Watch', 'connect+json', frame, signal);
  yield* events(res.body);
}

export async function* events(body) {
  const decoder = new TextDecoder();
  const header = new Uint8Array(5);
  let buffer = header, used = 0;
  for await (const chunk of body) {
    let start = 0;
    while (start < chunk.length) {
      const n = Math.min(buffer.length - used, chunk.length - start);
      buffer.set(chunk.subarray(start, start + n), used);
      start += n;
      used += n;
      if (used !== buffer.length) continue;
      used = 0;
      if (buffer === header) {
        const length = new DataView(header.buffer).getUint32(1);
        if ((header[0] & ~2) || !length || length > 32 * 1024 * 1024) throw new Error('Invalid Watch frame');
        buffer = new Uint8Array(length);
        continue;
      }
      const data = JSON.parse(decoder.decode(buffer));
      if (header[0] === 2) {
        if (data.error) throw Object.assign(new Error(data.error.message), { code: data.error.code });
        return;
      }
      buffer = header;
      yield data;
    }
  }
  throw new Error('Watch closed unexpectedly');
}
