# Contributing to PocketSH

Thanks for your interest in contributing! PocketSH aims to stay **fast, portrait-only, and uncluttered** — built around a one-handed command-composer workflow.

## Branch Flow

- `development` — active work, bug fixes, and UI/UX experiments.
- `master` — stable, tested production releases.

Please open pull requests against **`development`**.

## Local Setup

### Prerequisites
- **JDK 17**
- **Android SDK 35** (`minSdk = 26`)

### Build the debug APK

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=$HOME/Android/Sdk

./gradlew assembleDebug
```

Install on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Design Principles

When proposing changes, keep these core constraints in mind:
1. **Portrait-only & keyboard-first:** Keep Gboard responsive and visible after sending.
2. **Work *with* native Android input:** Preserve native `EditText` selection, Cut/Copy/Paste, and `Tab` path completion.
3. **Minimal, purposeful chrome:** Avoid cluttering the output pane or extra-key strip.

## Sharing Custom Themes

Open **`⋮ → Theme → Demo file`** in PocketSH to export the exact JSON schema. Feel free to share custom palettes in issues or discussions!
