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
