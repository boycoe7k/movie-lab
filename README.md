# Movie Lab Android 2.2

## Native movie details
- Loads real detail metadata from Movie Lab's own public endpoint:
  `https://movie-lab.zone.id/api-metadata/detail`
- Uses `detailPath` when available, otherwise `subjectId`.
- Parses title, synopsis, rating, release year, genres, backdrop, cast, cast portraits, audio/dub labels, trailer URL, seasons and episode counts.
- Recreates the supplied native detail layout: cinematic hero, metadata chips, watchlist/share/trailer actions, audio options, synopsis, cast carousel, season selector, two-column episode cards, and recommendations.
- Detail requests are loaded asynchronously and show loading/unavailable states.
- No provider branding is shown in the app.

## Data accuracy
- Episode cards are populated from the season episode counts returned by the metadata response. They are informational cards; playback/download actions are not fabricated.
- Audio/dub labels are displayed from metadata. Selecting a label changes the selected UI state only; it does not claim to switch a media stream.
- Trailer opens only when the metadata response provides a valid URL.
- Missing synopsis/cast/season data is shown as unavailable rather than invented.

Build using the included GitHub Actions workflow.


## v2.3 home and downloads refresh
- Removed the visible offline-cache notice; cached catalogues now appear silently.
- Expanded genre/category chips and added additional scrolling home shelves based on the catalogue metadata actually returned by the API.
- Rebuilt Downloads to match the supplied reference: Downloaded header, available storage, MovieBox / Local files / Received tabs, and a compact empty state.
- Local files tab lists files in Movie Lab's app-specific Movies/downloads folders.
- Category shelves are generated from available title, genre and type metadata; shelves with no matching data are hidden rather than populated with made-up titles.


## Version 2.4
- Compact cinematic detail preview with play affordance.
- Audio language dropdown.
- Season dropdown with quality picker alongside it for series.
- Updated launcher icon with emerald background and white Movie Lab mark.
- Quality choice is a UI preference; actual available stream qualities depend on the media source.


## Version 2.5.0 — Downloads, transfer and in-app playback
- Renamed the downloads source tab to **Movie Lab** (not MovieBox).
- Added a Local videos tab that requests Android video-library permission and lists device videos.
- Added a Media3/ExoPlayer in-app video player for local and received video files.
- Added Android share-sheet sending and a Movie Lab receive target for shared video files.
- Added Android 13+ notification permission request when opening Downloads.
- Added Media3 ExoPlayer dependencies.


## Movie Lab 2.6 — Me & Personalization

- Rebuilt the Me page around My List, Watch History and Settings.
- Watch History is stored locally and keeps the latest 40 opened titles.
- Personalization includes system/light/dark theme, a multi-colour accent palette and custom hex colour.
- UI styles: Classic, Liquid Glass, Neumorphism, Blurry Glass, Minimal, AMOLED, Aurora and Gradient.
- Ambient effects: Snow, Flowers, Stars, Bubbles and Rain.
- Bottom navigation and search-bar style selectors.
- Download preferences: streaming quality defaults to 480p, download quality, Wi-Fi-only and a speed preference.
- Player preferences: auto-play, subtitles, keep-screen-on and data saver.
- Reset all settings restores the defaults.

Note: quality and speed preferences are applied only where the media source/download implementation supports them. The speed control is a preference and cannot exceed the network or server's actual throughput. Glass/blur appearance varies with device and Android rendering support.


## 2.7 Liquid Glass polish
- Added layered translucent gradients and reflective edge treatment.
- Applied Liquid Glass material to bottom navigation, search, settings cards and Me page cards.
- Other UI styles and the default Classic appearance remain unchanged.
- Uses Compose gradients and borders rather than unsupported system-wide backdrop blur.


## Movie Lab 2.9.2 — Cinematic Home Layout
- Moved the single unified category navigation onto the top of the featured hero artwork.
- Preserved the requested category order: All, Movies, Live, Trending, TV, Action, Horror, Anime, Cartoons, K-Drama, Comedy, Thriller, Romance, Sci-Fi, Documentary, More.
- More expands additional categories in a second overlay row.
- Kept the compact search header and existing bottom navigation implementation unchanged.
- Reworked the featured hero into a cinematic background with title/metadata, carousel indicators and a horizontal featured-title card strip integrated at the bottom.
- Retained metadata-driven vertical shelves; genre shelves with no matching catalogue titles remain hidden.
