# Movie Lab Android 1.9 — Offline catalogue cache

This release adds offline-first catalogue and poster caching.

How it works:
- On a successful online home load, the app stores the catalogue metadata locally.
- Search results are also cached per query after a successful response.
- Coil uses a persistent 300 MB disk cache in app-private storage for poster images.
- On later launches without data, the app immediately shows the previously cached catalogue and poster artwork.
- A small offline-mode notice explains that saved catalogue data is being shown.
- If the app has never successfully loaded while online, it cannot have the live catalogue or its real poster images yet; connect once to seed the cache.

No poster artwork is bundled from third-party copyrighted titles. Actual poster images are cached from the catalogue image URLs after the first online load.
