# Baba IPO

A simple Android app for following Indian IPOs. **This version is the UI only and shows made-up sample data.**

- **IPO list:** Open, Upcoming and Past. Tap a GMP number to see the websites it came from.
- **IPO details:** minimum investment, GMP, dates and issue size.
- **Alerts:** choose IPOs and 3-day reminders. Choices are saved, but no notifications are sent yet.

GMP (grey market premium) is unofficial and unverified.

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

Built with Kotlin and Jetpack Compose. Needs Android 8.0 or newer.
