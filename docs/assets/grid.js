// The grid behind the first screen. A pointer pulls it, a press sends a ring through it, and it draws only while
// something moves. grid(box) fills the box and listens on its parent; grid(box, true) is still. The result redraws.
export function grid(box, still) {
  const canvas = box.appendChild(document.createElement('canvas')), pen = canvas.getContext('2d');
  const calm = matchMedia('(prefers-reduced-motion: reduce)'), hero = box.parentElement;
  const at = { x: 0, y: 0, s: 0 }, to = { ...at }, go = { ...at }; // pointer on springs: place and strength
  let w, h, dpr, cell, xs, ys, deep, wire, waves = [], frame = 0, last = 0, seen = true;

  // Where the point at rest (px, py) is now, and how bright (0 to 1)
  function move(px, py, now) {
    let x = px, y = py, lit = 0, dx = at.x - px, dy = at.y - py, d = Math.hypot(dx, dy);
    if (at.s && d < 240) { // pulls up to 20px
      const near = (1 - (d / 240) ** 2) ** 2, m = 20 * at.s * near * Math.min(1, d / 60) / (d || 1);
      x += dx * m; y += dy * m; lit = Math.max(0, at.s * near);
    }
    for (const v of waves) { // 900px/s for 1.2s, up to 16px
      const age = (now - (v.start || now)) / 1000;
      dx = px - v.x; dy = py - v.y; d = Math.hypot(dx, dy);
      const q = (d - 900 * age) / 60;
      if (!v.start || age >= 1.2 || Math.abs(q) > 2.5) continue;
      const ring = Math.exp(-q * q) * (1 - age / 1.2), m = 16 * ring * Math.min(1, d / 40) / (d || 1);
      x += dx * m; y += dy * m; lit = Math.max(lit, Math.min(1, ring * 1.4));
    }
    return [x, y, lit];
  }

  function draw(now = performance.now()) {
    const lines = new Path2D(), marks = new Path2D(), litLines = [], litMarks = [], step = cell / 4;
    const join = (p, a, b) => { p.moveTo(a[0], a[1]); p.lineTo(b[0], b[1]); };
    const plus = (p, [x, y]) => { join(p, [x - 4.5, y], [x + 4.5, y]); join(p, [x, y - 4.5], [x, y + 4.5]); };
    // Brightness goes in 8 shades, one path each. Lines start on a crossing, so they bend through the marks
    const line = (length, point) => {
      for (let i = -1, a; i * step <= length; i++) {
        const b = move(...point(i * step), now);
        if (a) {
          join(lines, a, b);
          const n = Math.round((a[2] + b[2]) * 4);
          if (n) join(litLines[n] ||= new Path2D(), a, b);
        }
        a = b;
      }
    };
    for (const x of xs) line(h - 2 * ys[0], t => [x, ys[0] + t]);
    for (const y of ys) line(w - 2 * xs[0], t => [xs[0] + t, y]);
    for (const x of xs) for (const y of ys) {
      const p = move(x, y, now), n = Math.round(p[2] * 8);
      plus(marks, p);
      if (n) plus(litMarks[n] ||= new Path2D(), p);
    }
    const stroke = (path, colour, alpha) => { pen.strokeStyle = colour; pen.globalAlpha = alpha; pen.stroke(path); };
    pen.setTransform(dpr, 0, 0, dpr, 0, 0);
    pen.clearRect(0, 0, w, h);
    pen.lineWidth = Math.max(1, Math.round(dpr)) / dpr;
    stroke(lines, deep, 1);
    litLines.forEach((p, n) => stroke(p, wire, n / 8));
    stroke(marks, wire, .5);
    litMarks.forEach((p, n) => stroke(p, wire, n / 8));
  }

  function tick(now) {
    const dt = Math.min((now - (last || now - 16)) / 1000, 1 / 30);
    let moving = false;
    last = now; frame = 0;
    for (const k in at) {
      go[k] += ((to[k] - at[k]) * 140 - go[k] * (k === 's' ? 14 : 19)) * dt;
      at[k] += go[k] * dt;
      const small = k === 's' ? .003 : .15;
      if (Math.abs(to[k] - at[k]) > small || Math.abs(go[k]) > small * 10) moving = true;
      else { at[k] = to[k]; go[k] = 0; }
    }
    for (const v of waves) v.start ||= now;
    waves = waves.filter(v => now - v.start < 1200);
    draw(now);
    if (moving || waves.length) run(); else last = 0;
  }
  function run() { if (!frame && seen && !document.hidden) frame = requestAnimationFrame(tick); }
  function halt() { cancelAnimationFrame(frame); frame = last = 0; }

  function read() {
    const ink = getComputedStyle(box);
    deep = ink.getPropertyValue('--deep').trim(); wire = ink.getPropertyValue('--wire').trim();
    draw();
  }
  function size() {
    w = box.clientWidth; h = box.clientHeight; dpr = Math.min(devicePixelRatio || 1, 2);
    canvas.width = Math.round(w * dpr); canvas.height = Math.round(h * dpr);
    cell = innerWidth < 760 ? 56 : 72;
    const half = Math.max(1, Math.round(dpr)) / 2; // lines sit on whole device pixels, symmetric around the centre
    const places = length => {
      const out = [], n = Math.ceil(length / 2 / cell) + 1;
      for (let i = -n; i < n; i++) out.push((Math.round((length / 2 + (i + .5) * cell) * dpr - half) + half) / dpr);
      return out;
    };
    xs = places(w); ys = places(h);
    read();
  }
  new ResizeObserver(size).observe(box);
  size();
  if (still) return read;

  const spot = (x, y, o = box.getBoundingClientRect()) => ({ x: x - o.left, y: y - o.top });
  const wave = (x, y) => { waves = [...waves.slice(-3), { ...spot(x, y), start: 0 }]; run(); };
  hero.addEventListener('pointermove', e => {
    if (calm.matches || e.pointerType === 'touch') return;
    Object.assign(to, spot(e.clientX, e.clientY), { s: 1 });
    if (!at.s) Object.assign(at, { x: to.x, y: to.y });
    run();
  });
  hero.addEventListener('pointerleave', () => { to.s = 0; if (!calm.matches) run(); });
  // A click is also a tap, and a swipe that scrolls is not one
  hero.addEventListener('click', e => { if (!calm.matches && !e.target.closest('a,button,input,label')) wave(e.clientX, e.clientY); });
  new IntersectionObserver(([it]) => { seen = it.isIntersecting; seen ? run() : halt(); }).observe(box);
  document.addEventListener('visibilitychange', () => document.hidden ? halt() : run());
  calm.addEventListener('change', () => { halt(); waves = []; at.s = to.s = go.s = 0; draw(); });

  const photo = hero.querySelector('.photo')?.getBoundingClientRect(); // one wave from the photo, once
  if (photo && !calm.matches) wave(photo.left + photo.width / 2, photo.top + photo.height / 2);
  return read;
}
