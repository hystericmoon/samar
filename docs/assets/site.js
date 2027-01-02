(() => {
  const all = s => [...document.querySelectorAll(s)], calm = matchMedia('(prefers-reduced-motion: reduce)');
  const tell = {
    blur: 'Soft, and good for most photos.', glass: 'A blur with a light white tint.',
    smear: 'As if the head shook. Nice to see, but not the safest.', pixel: 'Big blocks. Hides more than Smear.',
    solid: 'Covers the face fully. Choose this when it matters.'
  };
  const faces = all('.face'), covers = all('img[data-look]'), count = document.querySelector('[data-count]');
  const words = n => n === 0 ? 'No face hidden' : n === 1 ? '1 face hidden' : `${n} faces hidden`;
  faces.forEach((f, i) => f.addEventListener('click', () => {
    const on = f.getAttribute('aria-pressed') !== 'true';
    f.setAttribute('aria-pressed', on); covers[i].hidden = !on;
    count.textContent = words(faces.filter(x => x.getAttribute('aria-pressed') === 'true').length);
  }));
  const say = id => { document.querySelector('[data-tell]').textContent = tell[id]; };
  all('input[name=look]').forEach(r => r.addEventListener('change', () => { covers.forEach(c => { c.src = `assets/img/three-${r.value}.webp`; }); say(r.value); }));
  say((all('input[name=look]').find(r => r.checked) || { value: 'blur' }).value);

  // The light comes after the page, so nothing waits for it
  let light;
  import('./grain.js').then(m => m.grain(document.querySelector('.grain'))).then(f => { light = f; }).catch(() => {});

  // A theme starts as a circle at the block you press, as in the app
  const root = document.documentElement, app = document.querySelector('[data-app]');
  all('input[name=theme]').forEach(r => r.addEventListener('change', async () => {
    const pic = new Image(); pic.src = `assets/img/home-${r.value}.webp`; await pic.decode().catch(() => {});
    if (!r.checked) return;
    const paint = () => {
      root.dataset.brand = r.value; app.src = pic.src; light?.();
      document.querySelector('meta[name=theme-color]').content = getComputedStyle(root).getPropertyValue('--night').trim();
    };
    if (calm.matches || !document.startViewTransition) return paint();
    const b = r.getBoundingClientRect(), x = b.left + b.width / 2, y = b.top + b.height / 2;
    const end = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
    document.startViewTransition(paint).ready.then(() => root.animate(
      { clipPath: [`circle(0 at ${x}px ${y}px)`, `circle(${end}px at ${x}px ${y}px)`] },
      { duration: 540, easing: 'cubic-bezier(.16,1,.3,1)', pseudoElement: '::view-transition-new(root)' }), () => {});
  }));
})();
