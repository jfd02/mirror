// Run in a fresh Chrome context on the board server, with the published ESM
// supplied by the caller. Nothing from this comparison ships with the board.
export async function compare(moduleURL) {
  const { PerfectCursor } = await import(moduleURL);
  const { connect, interpolate } = await import('/collab/session.js');
  const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
  const frame = () => new Promise(requestAnimationFrame);
  const sender = connect('jetsnack', () => {});
  localStorage.removeItem('dc.identity'); // independent observer, same clock
  let arrivals;
  const observer = connect('jetsnack', (type, id) => {
    if (arrivals && type === 'cursor' && id === sender.me.id) {
      arrivals.push({ ...observer.cursors.get(id).samples.at(-1) });
    }
  });
  const deadline = performance.now() + 5000;
  while (!sender.online || !observer.online) {
    if (performance.now() > deadline) throw Error('Could not start cursor sessions');
    await sleep(10);
  }

  // Record high-rate scripted input before coalescing and after Watch. Each
  // path is in CSS pixels at 1x and starts and ends at a known point.
  const paths = {
    curve: t => [290 - 225*Math.cos(t*2*Math.PI), 115 + 85*Math.sin(t*4*Math.PI)],
    corners: t => [60 + 450*Math.min(1, 3*t, 3*(1-t)), 40 + 150*Math.max(0, Math.min(1, 3*t-1))],
    reversal: t => [60 + 450*Math.min(1, 2.5*t, 2.5*(1-t)), 115],
  };
  const traces = [];
  for (const [name, path] of Object.entries(paths)) {
    const input = [], samples = arrivals = [];
    const start = performance.now();
    for (;;) {
      const time = performance.now() - start;
      const [x, y] = path(Math.min(1, time / 2000));
      input.push({ time, x, y });
      sender.update({ x, y });
      if (time >= 2000) break;
      await sleep(8);
    }
    await sleep(150);
    arrivals = null;
    for (const p of samples) p.time -= start;
    const end = input.at(-1);
    if (samples.length < 30 || samples.at(-1).x !== end.x || samples.at(-1).y !== end.y) {
      throw Error('Incomplete ' + name);
    }
    traces.push({ name, input, samples, frames: [] });
  }

  const canvas = document.createElement('canvas');
  canvas.width = 1200;
  canvas.height = 810;
  document.body.style.background = 'white';
  document.body.replaceChildren(canvas);
  const ctx = canvas.getContext('2d');
  ctx.font = 'bold 18px system-ui';
  ctx.fillText('Board', 20, 25);
  ctx.fillText('perfect-cursors 1.0.5', 620, 25);
  ctx.font = '16px system-ui';
  ctx.fillText('Gray line = sender path     •     One dot per frame     •     Ring = displayed position at 1.5 s', 20, 790);
  for (const [row, trace] of traces.entries()) {
    const { input, samples, frames } = trace;
    const y = 50 + row*250;
    for (const dx of [0, 600]) {
      ctx.fillStyle = '#344557';
      ctx.fillText(trace.name, dx+20, y+8);
      ctx.beginPath();
      for (const p of input) ctx.lineTo(dx+p.x, y+p.y);
      ctx.strokeStyle = '#b4bec8';
      ctx.lineWidth = 3;
      ctx.stroke();
    }
    let spline;
    const pc = new PerfectCursor(([x, y]) => { spline = { x, y }; });
    const buffer = [];
    const start = performance.now();
    for (const p of samples) {
      setTimeout(() => {
        // Both interpolators see the very same arrival, including timer jitter.
        buffer.push({ ...p, time: performance.now() - start });
        if (buffer.length > 6) buffer.shift();
        pc.addPoint([p.x, p.y]);
      }, p.time);
    }
    while (performance.now() - start < input.at(-1).time + 1000) {
      await frame();
      if (buffer.length) {
        const time = performance.now() - start;
        const { x, y: top } = interpolate(buffer, time, false);
        const board = { x, y: top };
        frames.push({ time, board, spline });
        for (const [dx, p] of [[0, board], [600, spline]]) {
          ctx.fillStyle = dx ? '#c44114' : '#1761c4';
          ctx.beginPath();
          ctx.arc(dx+p.x, y+p.y, 3, 0, 2*Math.PI);
          ctx.fill();
        }
      }
      // Register after the library's animation callback for the next frame.
      await sleep(0);
    }
    pc.dispose();
    const marker = frames.find(f => f.time >= 1500);
    for (const [dx, p] of [[0, marker.board], [600, marker.spline]]) {
      ctx.strokeStyle = '#151923';
      ctx.beginPath();
      ctx.arc(dx+p.x, y+p.y, 10, 0, 2*Math.PI);
      ctx.stroke();
    }
  }
  return traces;
}

// Fit a constant delay by least squares. Score the original path at both the
// display time and the fitted time so geometric and timing errors stay visible.
export function score({ input, frames }, key) {
  const distance = (a, b) => Math.hypot(a.x-b.x, a.y-b.y);
  const p95 = a => a.toSorted((a,b) => a-b)[Math.ceil(a.length*.95)-1];
  const truth = time => {
    const i = input.findIndex(p => p.time >= time);
    if (i < 0) return input.at(-1);
    if (i === 0) return input[0];
    const a = input[i-1], b = input[i], t = (time-a.time)/(b.time-a.time);
    return { x:a.x+(b.x-a.x)*t, y:a.y+(b.y-a.y)*t };
  };
  const errors = delay => frames.map(f => distance(f[key], truth(f.time-delay)));
  let lag, best = Infinity;
  for (let ms=0; ms<=1000; ms++) {
    const sum = errors(ms).reduce((s, e) => s+e*e, 0);
    if (sum < best) { best = sum; lag = ms; }
  }
  const steps = frames.slice(1).map((f, i) => distance(f[key], frames[i][key]));
  const changes = steps.slice(1).map((step, i) => Math.abs(step-steps[i]));
  const beyond = axis => {
    const values = input.map(p => p[axis]), displayed = frames.map(f => f[key][axis]);
    return Math.max(0, Math.min(...values)-Math.min(...displayed), Math.max(...displayed)-Math.max(...values));
  };
  return { lag, p95:p95(errors(0)), alignedP95:p95(errors(lag)), stepChangeP95:p95(changes), maxStep:Math.max(...steps),
    overshoot:Math.max(beyond('x'), beyond('y')), finalError:distance(input.at(-1), frames.at(-1)[key]) };
}
