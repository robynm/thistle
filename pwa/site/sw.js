// Retires the old Thistle web app. Browsers that installed it keep checking this path
// for an update to its service worker. This version deletes the old app's caches,
// unregisters itself and reloads open pages, so they show the splash page instead of
// the cached app. The page itself never registers a service worker.
self.addEventListener("install", () => self.skipWaiting());

self.addEventListener("activate", (event) => {
  event.waitUntil((async () => {
    for (const key of await caches.keys()) await caches.delete(key);
    await self.registration.unregister();
    for (const client of await self.clients.matchAll({ type: "window" })) client.navigate(client.url);
  })());
});
