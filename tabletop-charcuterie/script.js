(() => {
  // Mobile menu
  const toggle = document.querySelector('.nav-toggle');
  const nav = document.getElementById('site-nav');
  const setOpen = (open) => {
    nav.classList.toggle('open', open);
    toggle.setAttribute('aria-expanded', String(open));
  };
  const isOpen = () => nav.classList.contains('open');

  toggle.addEventListener('click', () => setOpen(!isOpen()));
  nav.addEventListener('click', (e) => { if (e.target.closest('a')) setOpen(false); });
  document.addEventListener('click', (e) => {
    if (isOpen() && !e.target.closest('.site-header')) setOpen(false);
  });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && isOpen()) { setOpen(false); toggle.focus(); }
  });

  // Photo galleries: swiping works without this; it adds buttons and a counter
  const arrow = (d) => `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg>`;
  const calm = matchMedia('(prefers-reduced-motion: reduce)');

  document.querySelectorAll('.gallery').forEach((gallery) => {
    const track = gallery.querySelector('.track');
    const total = track.children.length;
    if (total < 2) return;

    const bar = document.createElement('div');
    bar.className = 'gallery-bar';
    bar.innerHTML =
      `<button type="button" aria-label="Previous photo">${arrow('M15 5l-7 7 7 7')}</button>` +
      `<span aria-live="polite">1 / ${total}</span>` +
      `<button type="button" aria-label="Next photo">${arrow('M9 5l7 7-7 7')}</button>`;
    gallery.append(bar);

    const [prev, next] = bar.querySelectorAll('button');
    const count = bar.querySelector('span');
    let current = 0;

    const show = (i) => {
      current = i;
      const text = `${i + 1} / ${total}`;
      if (count.textContent !== text) count.textContent = text;
    };
    const go = (i) => {
      const target = (i + total) % total;
      show(target);
      track.scrollTo({ left: target * track.clientWidth, behavior: calm.matches ? 'auto' : 'smooth' });
    };
    prev.addEventListener('click', () => go(current - 1));
    next.addEventListener('click', () => go(current + 1));

    // Update the counter once scrolling settles, so quick clicks are not lost
    let timer;
    track.addEventListener('scroll', () => {
      clearTimeout(timer);
      timer = setTimeout(() => show(Math.round(track.scrollLeft / track.clientWidth)), 120);
    }, { passive: true });
  });
})();
