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

  // Highlight the section being read in the main menu
  const links = new Map([...nav.querySelectorAll('a')].map((a) => [a.hash.slice(1), a]));
  const spy = new IntersectionObserver((entries) => {
    entries.forEach((e) => {
      const link = links.get(e.target.id);
      if (e.isIntersecting) link.setAttribute('aria-current', 'true');
      else link.removeAttribute('aria-current');
    });
  }, { rootMargin: '-45% 0px -54% 0px' });
  links.forEach((_, id) => spy.observe(document.getElementById(id)));

  // Hero platter and loose ingredients: each gets --s, its scroll offset in pixels.
  // The hero counts from the top of the page, the others from mid-screen.
  const header = document.querySelector('.site-header');
  const platter = document.querySelector('.platter');
  const strays = [...document.querySelectorAll('.stray')].map((el) => ({ el, home: 0 }));
  let queued = false;

  const measure = () => {
    strays.forEach((s) => {
      s.home = s.el.parentElement.getBoundingClientRect().top + scrollY - innerHeight / 2;
    });
  };
  const paint = () => {
    queued = false;
    header.classList.toggle('scrolled', scrollY > 8);
    if (calm.matches) return;
    if (platter && scrollY < innerHeight * 1.6) platter.style.setProperty('--s', Math.max(0, Math.round(scrollY)));
    strays.forEach((s) => {
      const offset = Math.round(scrollY - s.home);
      if (Math.abs(offset) < innerHeight) s.el.style.setProperty('--s', offset);
    });
  };
  const queue = () => {
    if (!queued) { queued = true; requestAnimationFrame(paint); }
  };
  addEventListener('scroll', queue, { passive: true });
  new ResizeObserver(() => { measure(); queue(); }).observe(document.body);
  calm.addEventListener('change', () => {
    if (calm.matches) document.querySelectorAll('.platter, .stray').forEach((el) => el.style.removeProperty('--s'));
    queue();
  });

  // Reveal content as it arrives. Only what is still below the screen is armed.
  if (!calm.matches) {
    const kinds = {
      rise: 'main h2, .product-head h3, .product > p:not(.price), .facts, .lead, .grazing-intro p:not(.lead), .styles h3, .styles > p, .addons h3, body:not(.layout-b) .quotes figure, .layout-b .quotes, .story p:not(.lead), .order .actions',
      photo: '.gallery, .mosaic img, .large > img, .addons img, .about img',
      slide: '.price-list li, tbody tr, details',
      pop: '.price',
    };
    const reveal = (el) => {
      seen.unobserve(el);
      el.classList.remove('wait');
      const done = () => {
        el.classList.remove('reveal', 'rise', 'photo', 'slide', 'pop');
        el.style.removeProperty('--d');
      };
      setTimeout(done, 1600);
    };
    const seen = new IntersectionObserver((entries) => {
      entries.filter((e) => e.isIntersecting).forEach((e, i) => {
        e.target.style.setProperty('--d', Math.min(i, 5));
        reveal(e.target);
      });
    }, { rootMargin: '0px 0px -8% 0px' });

    Object.entries(kinds).forEach(([kind, selector]) => {
      document.querySelectorAll(selector).forEach((el) => {
        if (el.getBoundingClientRect().top < innerHeight) return;
        el.classList.add('reveal', kind, 'wait');
        seen.observe(el);
      });
    });
    const showAll = () => document.querySelectorAll('.wait').forEach(reveal);
    addEventListener('beforeprint', showAll);
    calm.addEventListener('change', showAll);
  }
})();
