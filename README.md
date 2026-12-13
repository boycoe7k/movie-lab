# Movie Lab Android

Native Android starter for Movie Lab. The app branding contains no third-party API provider name.

## Build with GitHub Actions
1. Upload the contents of this folder to your GitHub repository.
2. Open the **Actions** tab.
3. Run **Build Movie Lab Android** (or push to `main`).
4. Download the `movie-lab-debug-apk` artifact from the completed workflow.

## Current build
- Native Kotlin + Jetpack Compose interface
- Movie Lab dark interface with emerald accents
- Home catalogue request
- Keyword search
- Poster loading and basic title cards
- Package: `com.movielab.app`

The service host and endpoint paths are kept in `MovieApi.kt`, not displayed in the app UI. The home and search response parser is intentionally tolerant of common response shapes; it may need a small adjustment if the live API returns a different structure.

## Next milestone
Add full title details, season/episode selection, and playback for content the service is authorized to provide.
