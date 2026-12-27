<img src="website/logo.webp" width="128" alt="BABA IPO logo">

# BABA IPO

A simple Android app for following Indian IPOs. It reads the IPO list from Firebase.

- **IPO list:** Open, Upcoming, Closed and Listed. Tap a GMP number to see the websites it came from, and tap a website to open its page about that IPO.
- **IPO details:** GMP and the history of every website it came from, minimum investment, price, the dates still to come, the listing price, and the NSE and BSE pages.
- **Light and dark:** a switch at the top. The app remembers the choice, and follows the phone until one is made.
- **Reminders:** a notification 3 days before an IPO opens or lists, and 1 day before it closes.
- **Updates:** the app updates itself from GitHub releases.

GMP (grey market premium) is not an official price and can be wrong.

## Data flow

T3 scheduled task → MCP → database → this app (read-only)

The app reads the list from one Firestore document, `app/feed`, and the GMP history of an IPO from `gmp/ID` when someone opens it. `parseFeed` and `parseGmpHistory` in `IpoRepository.kt` show their format. The scheduled task runs every 3 hours.

`firestore.rules` lets anyone read those documents and nobody write them.

To build your own copy, add an Android app named `dev.pages.babaipo` to your Firebase project and put its `google-services.json` in `app/`. Git ignores that file. Without it the app builds but cannot load IPOs.

## MCP server

`mcp/` is a small TypeScript server that lets an AI save IPOs. It needs Node.js 24.

- `check_websites` reads the websites, compares them and saves only what passes every check. No AI types the numbers.
- `get_ipos` shows what is saved, `save_ipos` makes a correction by hand, `get_history` shows every change with its time and website.
- It refuses broken data, such as a closing date before the opening date or a GMP without a link. It cannot delete.
- `mcp/websites.md` has the steps and rules for the scheduled task, and lists what the server checks.

```
cd mcp
npm install
npm test
npm run test:db
```

Start it with `node mcp/server.ts`. `GOOGLE_APPLICATION_CREDENTIALS` must name a Firebase key file, kept outside this folder.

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
