# Project Status & Handoff

## Why a New Session Is Needed
The parent folder was originally named `Ideas 💡`, which caused Gradle's native launcher to fail with:
`Could not set process working directory to '/home/seppe/Projects/Ideas 💡/mobile-terminal': could not convert string to current locale`.

Per the user's request, the folder was renamed from **`/home/seppe/Projects/Ideas 💡/mobile-terminal`** to **`/home/seppe/Projects/Ideas/mobile-terminal`**. Because the previous session's shell working directory remained permanently bound to the deleted emoji path, `run_command` could no longer execute inside it—so we could not run `./gradlew assembleDebug` after the latest code audit fixes. Opening this folder in a new session binds the shell to the clean ASCII path so building and verifying the APK can proceed normally.

## Goal
Portrait-only Android SSH client built in Kotlin + Jetpack Compose with a **command-composer** UX instead of a traditional shrunken terminal.

## Locked-in Requirements
- **Portrait mode only** (no landscape).
- **Command mode only** (no Raw mode toggle).
- **Permanent soft keyboard (Gboard)** occupying ~30–35% bottom; never hidden on Send; autocorrect & personalized learning disabled without breaking Gboard's normal layout or **Send** key.
- **10% swipeable extra-key strip** right above the keyboard:
  - Minimal Page 1 only: sticky/toggleable **`Ctrl`** and **`Alt`**, plus `Esc`, `Tab`, `←`, `↓`, `↑`, `→`.
  - No Page 2 symbol dump and no Page 3 pre-combined `^C` chips.
  - Horizontal swipe container (`HorizontalPager`) kept for future expansion.
- **Process control:** strictly via sticky **`Ctrl` + `C`** (no dedicated Stop button).
- **Shrinking command composer box:** starts at 1 row (output reclaims empty space), grows dynamically up to 4 rows (capped at 20% screen height), then scrolls vertically internally with the cursor pinned on the current row.
- **Smart `sudo` / password mode:** auto-detects password prompts + manual lock toggle, masked `••••`, no command history, no keyboard learning.
- **Output area:** uses all remaining top space, dynamic PTY resize, selectable text, smart auto-scroll with `↓ Latest` pill when scrolled up, and keeps output visible on disconnect with an inline `Reconnect / Hosts` banner.

## Completed Files
- `app/src/main/java/com/seppe/mobileterminal/TerminalApp.kt` (full BouncyCastle provider)
- `app/src/main/java/com/seppe/mobileterminal/MainActivity.kt` (keeps output/screen visible on reconnect)
- `app/src/main/java/com/seppe/mobileterminal/ssh/ConnectionProfile.kt` (`EncryptedSharedPreferences`)
- `app/src/main/java/com/seppe/mobileterminal/ssh/AnsiParser.kt` (`TerminalOutputParser`: CRLF fix, standalone CR overwrites, `ESC[2J`/`3J` clear, `ESC[2K`, bounded 64-char trailing ESC buffer, sudo/password prompt regex)
- `app/src/main/java/com/seppe/mobileterminal/ssh/SshSessionManager.kt` (`sshj`, TOFU host keys, UTF-8 carryover decoder, sequential FIFO `Channel` writer, dynamic PTY resize)
- `app/src/main/java/com/seppe/mobileterminal/ssh/SshForegroundService.kt` (background keep-alive, `stopService()` safe on Android 12+)
- `app/src/main/java/com/seppe/mobileterminal/ui/TerminalViewModel.kt` (sticky `Ctrl`/`Alt` state, password mode, reconnect)
- `app/src/main/java/com/seppe/mobileterminal/ui/TerminalScreen.kt` (native `EditText` for Gboard compatibility & 1→4 row scroll, exact 10% key strip, dynamic PTY sizing, smart auto-scroll, inline reconnect banner)
- `app/src/main/java/com/seppe/mobileterminal/ui/ConnectScreen.kt`
- `app/src/main/java/com/seppe/mobileterminal/ui/theme/Theme.kt`
- `app/build.gradle.kts` (fixed BouncyCastle `META-INF/versions/9/OSGI-INF/MANIFEST.MF` packaging duplicate)

## Local Toolchain (already installed)
- JDK 17: `~/.local/share/jdk-17`
- Gradle 8.9: `~/.local/share/gradle-8.9`
- Android SDK 35: `~/Android/Sdk`
- Gradle wrapper (`gradlew`, `gradle/wrapper`) is already generated in this folder.

## Next Step
Compile and verify the updated code (the previous compile passed `:app:compileDebugKotlin` before the latest audit pass and failed only on the duplicate BouncyCastle manifest, which is now fixed):

```bash
export JAVA_HOME="$HOME/.local/share/jdk-17"
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew assembleDebug --no-daemon
```
Then install and test on an Android device with Gboard:
```bash
~/Android/Sdk/platform-tools/adb install app/build/outputs/apk/debug/app-debug.apk
```
