# GitHub Commits Android Widget

A native Android home screen widget (Kotlin + Jetpack Glance + Material 3 + WorkManager) that displays your public GitHub contribution graph without needing an API token.

## Features
- **Public GitHub contributions**: Fetches `https://github.com/users/<username>/contributions` directly using just your GitHub username.
- **Detailed stats strip**: Shows **Current Streak** (with longest streak), **Today's Commits**, **Most Active Day** (count + date), and **Yearly Total** (with active days).
- **Responsive home screen sizes**: Adapts between `4×2` (compact) and `4×3` (detailed with month & weekday labels and subtitles).
- **Custom themes & appearance**: 4 color palettes (`GitHub Green`, `Ocean Blue`, `Purple Glow`, `Amber Glow`), `Auto` / `Dark` / `Light` appearance, and `16 / 20 / 26` week history window.
- **Auto & manual refresh**: Syncs automatically every 3 hours via WorkManager (when connected) plus a tap-to-refresh button in the widget header.
- **One-tap pinning**: Configure your username with a live in-app preview and pin the widget straight to your home screen.

## Build & Install

```bash
# Run JVM unit tests
gradle testDebugUnitTest

# Build debug APK
gradle assembleDebug

# Install on a connected Android phone (USB debugging enabled)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

You can also open this folder directly in **Android Studio** and click **Run**.
