# Thistle splash page

The page at https://thistle.robynm.net. Thistle used to be a web app here; it's now an Android app (see [android/README.md](../android/README.md)), and this page just shows its icon, name and what it does.

```
pwa/site/
├── index.html     ← the page: plain HTML and CSS, light and dark themes
├── icon-512.png   ← the app icon, shown on the page
├── icon-192.png   ← favicon and home-screen icon
├── sw.js          ← retires the old web app's service worker (see below)
└── CNAME          ← the custom domain for GitHub Pages
```

There's no build step. `.github/workflows/deploy.yml` publishes `pwa/site/` as it is on every push to `main`. To look at it locally, open `index.html` in a browser, or run `python3 -m http.server -d pwa/site`.

## Retiring the old web app

Phones and browsers that installed the old app have its service worker, which serves the cached app offline. They check `/sw.js` for updates. The `sw.js` here deletes the old caches, unregisters itself and reloads the page, so those devices switch to this page the next time they open the site. Keep it in place for as long as old installs might still be around.

The old app's data (timers, History, counters) stays in each browser's localStorage. This page doesn't read or export it.

The old app's code is in git history, up to the commit that replaced it with this page.
