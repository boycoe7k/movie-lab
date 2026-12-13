# Movie Lab Android 1.2

Native Kotlin + Jetpack Compose app for Movie Lab.

## v1.2 changes
- Responsive poster cards and consistent poster cropping to prevent cards from being clipped in three-column grids.
- Genre/category chips: Action, Horror, Anime, Cartoons, K-Drama, Comedy, Romance, Thriller and Sci-Fi.
- Categories filter the genres available in the current home catalogue response. A category will show no results if the current response does not include matching genre metadata; dedicated genre discovery endpoints can be connected when their exact API contract is available.
- Persistent on-device Watchlist, with add/remove controls on cards and title details.
- Floating rounded bottom navigation.
- Movie Lab adaptive launcher icon and legacy launcher assets.

## Build
Upload the contents of this folder to the `movie-lab-android` GitHub repository. The GitHub Actions workflow builds the debug APK and uploads it as an artifact.

## Notes
The app uses Movie Lab branding only. Backend provider branding is not displayed in the UI.
