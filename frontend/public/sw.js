const CACHE_VERSION = '__CACHE_VERSION__';
const STATIC_CACHE = `krikbuzz-static-${CACHE_VERSION}`;
const SCORECARD_CACHE = `krikbuzz-scorecard-${CACHE_VERSION}`;
const PRECACHE_ASSETS = __PRECACHE_ASSETS__;

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(STATIC_CACHE)
      .then((cache) =>
        Promise.all(
          PRECACHE_ASSETS.map((assetUrl) =>
            cache.add(new Request(assetUrl, { cache: 'reload' })).catch(() => undefined)
          )
        )
      )
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key !== STATIC_CACHE && key !== SCORECARD_CACHE)
            .map((key) => caches.delete(key))
        )
      )
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;
  if (request.headers.has('Authorization')) return;

  const url = new URL(request.url);
  if (url.origin !== self.location.origin && url.pathname.startsWith('/api/') === false) {
    return;
  }

  // Never cache authentication, user-private data, chat, predictions, or AI Ask
  if (
    url.pathname.startsWith('/api/auth') ||
    url.pathname.includes('/chat') ||
    url.pathname.includes('/ask') ||
    url.pathname.includes('/predictions')
  ) {
    return;
  }

  // Public match scorecard: network-first, cache latest public snapshot for offline view
  if (url.pathname === '/api/matches/demo') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (response.ok) {
            const copy = response.clone();
            caches.open(SCORECARD_CACHE).then((cache) => cache.put('/api/matches/demo', copy));
          }
          return response;
        })
        .catch(() =>
          caches.match('/api/matches/demo', { ignoreSearch: true }).then((cached) => {
            if (cached) return cached;
            return new Response(JSON.stringify({ error: 'Offline' }), {
              status: 503,
              headers: { 'Content-Type': 'application/json' },
            });
          })
        )
    );
    return;
  }

  // Do not intercept other API calls with HTML fallback
  if (url.pathname.startsWith('/api/') || url.pathname.startsWith('/ws')) {
    return;
  }

  // SPA Navigation requests (handles URLs with query parameters offline)
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (response.ok) {
            const copy = response.clone();
            caches.open(STATIC_CACHE).then((cache) => cache.put('/index.html', copy));
          }
          return response;
        })
        .catch(() =>
          caches
            .match('/index.html', { ignoreSearch: true })
            .then((cached) => cached || caches.match('/', { ignoreSearch: true }))
        )
    );
    return;
  }

  // Static JS, CSS, manifest, and icon assets: cache-first with network fallback
  if (url.origin === self.location.origin) {
    event.respondWith(
      caches.match(request, { ignoreSearch: true }).then((cached) => {
        if (cached) {
          return cached;
        }
        return fetch(request).then((response) => {
          if (
            response.ok &&
            (url.pathname.startsWith('/assets/') || PRECACHE_ASSETS.includes(url.pathname))
          ) {
            const copy = response.clone();
            caches.open(STATIC_CACHE).then((cache) => cache.put(request, copy));
          }
          return response;
        });
      })
    );
  }
});
