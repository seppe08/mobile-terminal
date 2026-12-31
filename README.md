# Mobile Terminal

A **portrait-only Android SSH client** built around a **command-composer** workflow instead of a cramped, shrunken desktop terminal.

Designed for comfortable one-handed use with your regular soft keyboard (**Gboard**) always open.

---

## Why?

Traditional mobile SSH apps try to squeeze a full desktop terminal onto a phone screen. Typing long commands, fixing typos, fighting autocorrect, hunting for `Ctrl`/`Esc`/`Tab`/arrow keys, and entering `sudo` passwords with one thumb is frustrating.

Mobile Terminal splits the screen into clear, ergonomic zones—closer to a messaging app than a raw terminal emulator:

```text
┌──────────────────────────┐
│  ● pc-name       [x] [↗] │  ← Status bar (connection dot, host, clear, disconnect)
├──────────────────────────┤
│                          │
│  $ docker compose up     │
│  [+] Running 3/3         │  ← Scrollable output area
│  ...streaming logs...    │     Smart auto-scroll + "↓ Latest" pill
│                          │
├──────────────────────────┤
│ [dir/] [file.txt]    [×] │  ← Tab path suggestions (only shown on multiple matches)
├──────────────────────────┤
│ [🔒] Type command... [➤] │  ← Command composer (1→4 rows, max 20% height)
├──────────────────────────┤
│ Ctrl│Alt│Esc│Tab│←│↓│↑│→ │  ← Compact extra-key strip (~5.5% height)
├──────────────────────────┤
│   [ Permanent Keyboard ] │  ← Gboard stays open (no autocorrect/learning)
└──────────────────────────┘
```

---

## Features

- **Portrait-only, keyboard-first UX:** Kotlin + Jetpack Compose with a native `EditText` composer that stays focused after pressing **Send** (`adjustResize` + `imePadding()`).
- **Dynamic shrinking composer:** Starts at 1 row so output gets maximum reading space, expands smoothly up to 4 rows (capped at 20% screen height), then scrolls internally.
- **Compact proportional extra-key strip:** Fits all 8 essential keys (`Ctrl`, `Alt`, `Esc`, `Tab`, `←`, `↓`, `↑`, `→`) evenly across the screen height (~5.5%, `40–50dp`) inside a swipeable `HorizontalPager` ready for future pages.
- **Sticky `Ctrl` / `Alt` combos:** Tap `Ctrl`, then tap `c` on Gboard to send `Ctrl+C` (`0x03`) immediately without clearing text already typed in the box.
- **Remote `Tab` path suggestions:** Runs lightweight, non-intrusive path completion over a multiplexed SSH `exec` channel (POSIX `sh`, tracks simple `cd` commands, handles `~/`, `/`, `../`, spaces, and dotfiles):
  - Single match auto-completes directly into the composer.
  - Multiple matches fill the shared prefix and show tappable suggestion chips above the composer.
  - Falls back to raw `\t` when the composer is empty, in password mode, or holding `Alt`.
- **Smart `sudo` / password mode:** Auto-detects password prompts (plus a manual lock toggle), masks input (`••••`), disables keyboard learning, and excludes passwords from history.
- **Gboard-friendly input:** Disables autocorrect, auto-spacing, and personalized learning while keeping Gboard's normal layout, numbers row, symbols, and **Send** key.
- **Real SSH & persistence:** `sshj` + BouncyCastle (password & OpenSSH private key auth, Ed25519), TOFU host-key verification, `EncryptedSharedPreferences` for saved hosts, dynamic PTY sizing, ANSI/CR/UTF-8 carryover parsing, foreground keep-alive service (`dataSync`), and an inline reconnect banner that preserves output on network drops.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, native Android `EditText` composer
- **SSH & Crypto:** `sshj` + BouncyCastle
- **Storage:** `EncryptedSharedPreferences` (AndroidX Security Crypto)
- **Background persistence:** Foreground Service (`dataSync`)
- **SDKs:** `minSdk 26` (Android 8.0), `targetSdk` / `compileSdk 35`, **JDK 17**, **Gradle 8.9**

---

## Building & Installing

### Prerequisites
- **JDK 17**
- **Android SDK 35**

### Build the debug APK

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=$HOME/Android/Sdk

./gradlew assembleDebug
```

The APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Install on your Android phone

**Via USB debugging:**
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**Via Wireless debugging (Android 11+):**
```bash
adb pair <PHONE_IP>:<PAIRING_PORT>
adb connect <PHONE_IP>:<CONNECT_PORT>
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Connecting to Your PC

1. Enable and start OpenSSH on your host machine (e.g., Linux):
   ```bash
   sudo systemctl enable --now sshd
   ```
2. Connect on the same Wi-Fi using your PC's LAN IP, or pair both devices with **Tailscale** / **WireGuard** to reach your PC securely over 4G/5G.
3. On first connection, Mobile Terminal saves the host's SSH key fingerprint using Trust-On-First-Use (TOFU).

---

## Known Limitations (v0.1)

- Designed for **command-composer** workflows rather than full-screen TUI apps (such as `nvim`, `htop`, or `less`).
- Plain-text output (ANSI escape codes are stripped rather than color-rendered).
- Single active SSH session at a time.

---

## Project Idea & Roadmap

See [IDEA.md](IDEA.md) for the original design notes and planned v2 ideas (quick-snippet swipe page, history browser, ANSI colors, multiple tabs / `tmux` switcher, built-in SFTP, Mosh).
