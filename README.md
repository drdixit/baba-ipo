<img src="website/logo.webp" width="128" alt="BABA IPO logo">

# BABA IPO

A simple Android app for following Indian IPOs. It reads the IPO list from Firebase.

- **IPO list:** Open, Upcoming and Closed. Tap a GMP number to see the websites it came from.
- **IPO details:** GMP and its sources, minimum investment, price and the dates still to come.
- **Light and dark:** a switch at the top. The app remembers the choice, and follows the phone until one is made.
- **Reminders:** a notification up to 3 days before an IPO opens, closes or lists.
- **Updates:** the app updates itself from GitHub releases.

GMP (grey market premium) is not an official price and can be wrong.

## Data flow

T3 scheduled task → MCP → database → this app (read-only)

The app reads one Firestore document, `app/feed`. `parseFeed` in `IpoRepository.kt` shows its format. The scheduled task and MCP server are not built yet.

`firestore.rules` lets anyone read that document and nobody write it.

To build your own copy, add an Android app named `dev.pages.babaipo` to your Firebase project and put its `google-services.json` in `app/`. Git ignores that file. Without it the app builds but cannot load IPOs.

## Run

Open the folder in Android Studio and press Run, or:

```
gradlew installDebug
gradlew testDebugUnitTest
gradlew connectedDebugAndroidTest
```

Built with Kotlin and Jetpack Compose, in an Apple-inspired style. Uses the [Inter](https://rsms.me/inter/) font (SIL Open Font License). Needs Android 8.0 or newer.

## Release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, commit and push.
2. Run `.\release.ps1`. It tests, builds, checks the signature and publishes `baba-ipo.apk`.

Phones check for a new version every 6 hours. Android 12 and newer install it by themselves once the user has allowed installs from the app. Others show an **Update** button.

The signing key is kept outside this project, in `Documents/baba-ipo-android-keys`. Without that exact key, installed apps can never be updated.

## Website

`website/` is a plain HTML page for Cloudflare Pages. No build step.

Its Download button always opens the newest stable GitHub release, so every release must include the APK with the exact name `baba-ipo.apk`. GitHub skips drafts and pre-releases.

## Licence

[MIT](LICENSE). The Inter font keeps its own licence.
