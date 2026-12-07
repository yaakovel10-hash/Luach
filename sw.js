// לוח שנה – שומר את האפליקציה בטלפון כדי שתיפתח מיד, גם בלי אינטרנט.
// האירועים עצמם נשמרים בזיכרון של הדפדפן (localStorage), לא כאן.
const CACHE = "luach-v17";
const SHELL = [
  "./", "./index.html", "./manifest.json", "./icon-192.png", "./icon-512.png", "./icon-180.png",
  "https://www.gstatic.com/firebasejs/10.12.2/firebase-app-compat.js",
  "https://www.gstatic.com/firebasejs/10.12.2/firebase-auth-compat.js",
  "https://fonts.googleapis.com/css2?family=Frank+Ruhl+Libre:wght@900&family=Rubik:wght@400;500;600;700;900&display=swap",
];
const CACHEABLE = ["https://www.gstatic.com/firebasejs/", "https://fonts.googleapis.com/", "https://fonts.gstatic.com/"];

self.addEventListener("install", e => {
  e.waitUntil(caches.open(CACHE).then(c => Promise.all(SHELL.map(u => c.add(new Request(u, { cache: "reload" })).catch(() => null)))).then(() => self.skipWaiting()));
});
self.addEventListener("activate", e => {
  e.waitUntil(caches.keys().then(k => Promise.all(k.filter(n => n.startsWith("luach-") && n !== CACHE).map(n => caches.delete(n)))).then(() => self.clients.claim()));
});
self.addEventListener("fetch", e => {
  const req = e.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);
  const same = url.origin === self.location.origin;
  const mine = same && url.pathname.startsWith(new URL(self.registration.scope).pathname);
  // the page: opens instantly from the saved copy; a newer version is fetched in the background
  if (req.mode === "navigate" || (mine && /\/(index\.html)?$/.test(url.pathname))) {
    e.respondWith((async () => {
      const hit = await caches.match("./index.html");
      const hitCopy = hit ? hit.clone() : null; // kept for comparing with the new version
      const net = fetch(new Request(url.origin + url.pathname, { cache: "no-cache", credentials: "same-origin" })).then(async res => {
        if (res.ok) {
          const fresh = await res.clone().text();
          const old = hitCopy ? await hitCopy.text() : null;
          const c = await caches.open(CACHE);
          await c.put("./index.html", res.clone());
          if (old !== null && old !== fresh) {
            // tell the page that is opening now (wait until it exists), and any other open window
            for (let i = 0; i < 20; i++) {
              const cl = e.resultingClientId && await self.clients.get(e.resultingClientId);
              if (cl) { cl.postMessage({ type: "updated" }); break; }
              await new Promise(r => setTimeout(r, 250));
            }
            for (const cl of await self.clients.matchAll({ type: "window" })) if (cl.id !== e.resultingClientId) cl.postMessage({ type: "updated" });
          }
        }
        return res;
      });
      if (hit) { e.waitUntil(net.catch(() => null)); return hit; }
      try { return await net; } catch (_) { return (await caches.match("./")) || Response.error(); }
    })());
    return;
  }
  // icons, libraries, fonts: the saved copy, refreshed in the background
  if (mine || CACHEABLE.some(p => req.url.startsWith(p))) {
    e.respondWith(caches.match(req).then(hit => {
      const net = fetch(req).then(res => {
        if (res && (res.ok || res.type === "opaque")) { const copy = res.clone(); caches.open(CACHE).then(c => c.put(req, copy)); }
        return res;
      }).catch(() => hit);
      return hit || net;
    }));
  }
});
