const CACHE_NAME = 'daymark-shell-v3.0.0';
const SHELL_ASSETS = [
  '/',
  '/index.html',
  '/manifest.webmanifest',
  '/styles.css',
  '/js/main.js',
  '/fonts/fraunces-latin.woff2',
  '/fonts/plus-jakarta-sans-latin.woff2',
  '/fonts/dm-mono-latin-400.woff2',
  '/fonts/dm-mono-latin-500.woff2',
  '/privacy/en.html',
  '/privacy/fr.html',
  '/privacy/es.html',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(SHELL_ASSETS))
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url);

  // Only handle same-origin GET requests; let the browser deal with the rest
  if (event.request.method !== 'GET' || url.origin !== self.location.origin) {
    return;
  }

  // Never cache live weather, air quality, or geocoding responses
  if (url.hostname.endsWith('open-meteo.com')) {
    return;
  }

  if (event.request.mode === 'navigate') {
    event.respondWith(
      fetch(event.request).catch(() =>
        caches.match(event.request).then((cached) => cached || caches.match('/index.html'))
      )
    );
    return;
  }

  event.respondWith(
    caches.match(event.request).then((cached) => cached || fetch(event.request))
  );
});
