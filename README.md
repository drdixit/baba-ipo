# Baba IPO

A simple Android app for following Indian IPOs. **This version is the UI only. The companies in it are placeholders.**

- **IPO list:** Open, Upcoming and Closed. Tap a GMP number to see the websites it came from.
- **IPO details:** GMP and its sources, minimum investment, price and the dates still to come.
- **Light and dark:** a switch at the top. The app remembers the choice, and follows the phone until one is made.
- **Alerts:** choose IPOs and 3-day reminders. Choices are saved, but no notifications are sent yet.

GMP (grey market premium) is not an official price and can be wrong.

## Planned data flow

T3 scheduled task → MCP → database → this app (read-only)

To connect real data, add an `IpoRepository` that reads the database and use it in `AppViewModel` in place of `SampleIpoRepository`.

## Run

Open the folder in Android Studio and press Run, or:

```
gradlew installDebug
gradlew testDebugUnitTest
gradlew connectedDebugAndroidTest
```

Built with Kotlin and Jetpack Compose, in an Apple-inspired style. Uses the [Inter](https://rsms.me/inter/) font (SIL Open Font License). Needs Android 8.0 or newer.

## Website

`website/` is a plain HTML page for Cloudflare Pages. No build step.

Its Download button always opens the newest stable GitHub release, so every release must include the APK with the exact name `baba-ipo.apk`. GitHub skips drafts and pre-releases.

## Licence

[MIT](LICENSE). The Inter font keeps its own licence.
