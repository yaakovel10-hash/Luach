// לוח שנה – שומר את האפליקציה בטלפון כדי שתיפתח מיד, גם בלי אינטרנט.
// האירועים עצמם נשמרים בזיכרון של הדפדפן (localStorage), לא כאן.
const CACHE = "luach-v47";
const SHELL = [
  "./", "./index.html", "./manifest.json", "./icon-192.png", "./icon-512.png", "./icon-180.png",
  "./wc/2.jpg", "./wc/4.jpg", "./wc/5.jpg", "./wc/6.jpg", "./wc/7.jpg", "./wc/9.jpg", "./wc/10.jpg", "./wc/11.jpg",
  "https://www.gstatic.com/firebasejs/10.12.2/firebase-app-compat.js",
  "https://www.gstatic.com/firebasejs/10.12.2/firebase-auth-compat.js",
  "https://www.gstatic.com/firebasejs/10.12.2/firebase-messaging-compat.js",
  "https://fonts.googleapis.com/css2?family=Playpen+Sans+Hebrew:wght@400;600&display=swap",
  "https://fonts.googleapis.com/css2?family=Amatic+SC:wght@700&family=Frank+Ruhl+Libre:wght@900&family=Rubik:wght@400;500;600;700;900&display=swap",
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

// ---------- התראת התאריך העברי: סמל קטן בשורה העליונה, מתחלף בשקיעה ----------
const HD_GEM = n => { const L = [[400,'ת'],[300,'ש'],[200,'ר'],[100,'ק'],[90,'צ'],[80,'פ'],[70,'ע'],[60,'ס'],[50,'נ'],[40,'מ'],[30,'ל'],[20,'כ'],[10,'י'],[9,'ט'],[8,'ח'],[7,'ז'],[6,'ו'],[5,'ה'],[4,'ד'],[3,'ג'],[2,'ב'],[1,'א']]; let s = ''; n %= 1000;
  while (n > 0) { if (n === 15) { s += 'טו'; break } if (n === 16) { s += 'טז'; break } for (const [v, c] of L) if (n >= v) { s += c; n -= v; break } } return s; };
const HD_Q = s => s.length > 1 ? s.slice(0, -1) + '״' + s.slice(-1) : s + '׳';
// שעת השקיעה בירושלים (בדקות UTC), לפי נוסחת NOAA המקוצרת
function hdSunsetUTC(d) {
  const lat = 31.778, lon = 35.235, rad = Math.PI / 180;
  const N = Math.floor((Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate()) - Date.UTC(d.getUTCFullYear(), 0, 0)) / 864e5);
  const g = 2 * Math.PI / 365 * (N - 1);
  const eq = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g) - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
  const dec = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g) - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
  const ha = Math.acos(Math.cos(90.833 * rad) / (Math.cos(lat * rad) * Math.cos(dec)) - Math.tan(lat * rad) * Math.tan(dec)) / rad;
  return 720 - 4 * (lon - ha) - eq;
}
function hdNow(now = new Date()) {
  const min = now.getUTCHours() * 60 + now.getUTCMinutes(), night = min >= hdSunsetUTC(now);
  const day = night ? new Date(now.getTime() + 864e5) : now;
  const d = +new Intl.DateTimeFormat('en-u-ca-hebrew', { timeZone: 'Asia/Jerusalem', day: 'numeric' }).format(day).replace(/\D/g, '');
  const y = +(new Intl.DateTimeFormat('en-u-ca-hebrew', { timeZone: 'Asia/Jerusalem', year: 'numeric' }).formatToParts(day).find(p => p.type === 'year') || {}).value;
  const m = new Intl.DateTimeFormat('he-u-ca-hebrew', { timeZone: 'Asia/Jerusalem', month: 'long' }).format(day);
  const W = ['ראשון', 'שני', 'שלישי', 'רביעי', 'חמישי', 'שישי', 'שבת'];
  const wd = new Date(new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Jerusalem' }).format(day) + 'T12:00Z').getUTCDay();
  const dn = HD_GEM(d);
  const greg = new Intl.DateTimeFormat('he-IL', { timeZone: 'Asia/Jerusalem', day: 'numeric', month: 'long' }).format(now);
  return { short: dn, month: m, title: HD_Q(dn) + ' ' + m, sub: (night ? 'ליל ' + W[wd] : (wd === 6 ? 'שבת' : 'יום ' + W[wd])) + ' · ' + HD_Q(HD_GEM(y)) + ' · ' + greg, key: dn + m + y };
}
async function hdBadge(t, mo) {
  // הסמל בשורה העליונה, כמו באפליקציות לוח עבריות: היום גדול וממלא את רוב הגובה, ומתחתיו החודש לכל הרוחב
  const S = 96, c = new OffscreenCanvas(S, S), x = c.getContext('2d');
  x.fillStyle = '#fff'; x.textAlign = 'center'; x.textBaseline = 'alphabetic'; x.direction = 'rtl';
  const F = (wt, f) => wt + ' ' + f + 'px "Rubik","Noto Sans Hebrew",sans-serif';
  const draw = (str, f, wt, base, maxW, stretch) => {
    x.font = F(wt, f); const w = x.measureText(str).width; let sx = 1;
    if (w > maxW) sx = maxW / w; else if (stretch) sx = Math.min(maxW / w, 1.6);
    x.save(); x.translate(S / 2, base); x.scale(sx, 1); x.fillText(str, 0, 0); x.restore();
  };
  if (mo) { draw(t, 74, '900', 62, S - 2, false); draw(mo, 38, '800', 94, S, true); }
  else draw(t, 96, '900', 82, S - 2, false);
  const b = new Uint8Array(await (await c.convertToBlob({ type: 'image/png' })).arrayBuffer()); let s = '';
  for (let i = 0; i < b.length; i += 8192) s += String.fromCharCode.apply(null, b.subarray(i, i + 8192));
  return 'data:image/png;base64,' + btoa(s);
}
async function hdShow(force) {
  const h = hdNow(), old = (await self.registration.getNotifications({ tag: 'hebdate' }))[0];
  if (!force && old && old.data && old.data.key === h.key + h.sub) return;
  let badge; try { badge = await hdBadge(h.short, h.month); } catch (_) { badge = './icon-192.png'; }
  await self.registration.showNotification(h.title, { tag: 'hebdate', body: h.sub, badge, icon: './icon-192.png', silent: true, renotify: false, requireInteraction: true, data: { key: h.key + h.sub + 'v3', hd: 1, v: 3 } });
}
self.addEventListener('push', e => {
  let d = {}; try { d = e.data ? e.data.json() : {}; } catch (_) {}
  const t = (d.data && d.data.t) || d.t;
  if (t === 'hdoff') return;
  e.waitUntil(hdShow(true));
});
self.addEventListener('periodicsync', e => { if (e.tag === 'hebdate') e.waitUntil(hdShow(false)); });
self.addEventListener('message', e => {
  if (e.data && e.data.type === 'hdshow') e.waitUntil(hdShow(true));
  if (e.data && e.data.type === 'hdhide') e.waitUntil(self.registration.getNotifications({ tag: 'hebdate' }).then(a => a.forEach(n => n.close())));
});
self.addEventListener('notificationclick', e => {
  e.notification.close();
  if (e.notification.data && e.notification.data.hd) e.waitUntil(hdShow(true)); // לחיצה פותחת את הלוח, וההתראה נשארת
  e.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(a => a.length ? a[0].focus() : self.clients.openWindow('./')));
});
