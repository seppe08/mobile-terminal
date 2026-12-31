# PocketSH

A **portrait-only Android SSH client** built around a **command-composer** workflow instead of a cramped, shrunken desktop terminal.

Designed for comfortable one-handed use with your regular soft keyboard (**Gboard**) always open, styled in **Rosé Pine** with **Maple Mono NF** baked in out of the box.

---

## Screenshots

| Hosts Launcher | ANSI Colors & Git Log | `Tab` Path Suggestions |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.jpg" width="230" alt="PocketSH hosts launcher" /> | <img src="docs/screenshots/git-log.jpg" width="230" alt="ANSI colors and git log" /> | <img src="docs/screenshots/tab-complete.jpg" width="230" alt="Tab path suggestions" /> |

| 1→4 Row Dynamic Composer | Rosé Pine & Custom Themes | Maple Mono NF & Font Sizing |
| :---: | :---: | :---: |
| <img src="docs/screenshots/composer.jpg" width="230" alt="4-row command composer" /> | <img src="docs/screenshots/themes.jpg" width="230" alt="Theme picker with ANSI preview" /> | <img src="docs/screenshots/fonts.jpg" width="230" alt="Font picker and column count" /> |

---

## Layout

```text
┌──────────────────────────────────┐
│ ● Fedora : seppe [~/code] [↺][⋮] │  ← Status dot, [Machine] : [user], live cwd, history, menu
├──────────────────────────────────┤
│                                  │
│  ~/code >> ls                    │  ← ANSI color output (Maple Mono NF)
│  src/   README.md   build.gradle │     Exact 8-col tabs, dynamic PTY sizing
│  ...streaming logs...            │     Smooth scrolling + long-press select/copy + ↓ Latest
│                                  │
├──────────────────────────────────┤
│ [dir/] [file.txt]            [×] │  ← Tab path suggestions (shown on multiple matches)
├──────────────────────────────────┤
│ [🔒] Type command...         [➤] │  ← Pill composer (1→4 rows, max 20% height)
├──────────────────────────────────┤
│ Ctrl│Alt│Esc│Tab│←│↓│↑│→         │  ← 2-page swipeable strip (Page 2: custom quick snippets)
│               ── ·               │
├──────────────────────────────────┤
│      [ Permanent Keyboard ]      │  ← Gboard stays open (no autocorrect/learning)
└──────────────────────────────────┘
```

---

## Features

### Terminal & Output
- **Real ANSI color rendering:** 16/bright, 256-color, and 24-bit truecolor plus bold, dim, italic, underline, and inverse styles. Re-colors live when switching themes.
- **Built-in `Maple Mono NF`:** Regular and SemiBold weights bundled in `res/font/` for crisp Nerd Font icons, aligned bold output (`ls`, `git`, tables), and exact fixed-width PTY column calculation — zero system proportional font substitution.
- **Custom font import:** Open **`⋮ → Font`** to adjust font size (`10–18sp`) or import any `.ttf` / `.otf` font file (copied safely into app storage with live preview and automatic PTY resize).
- **Smooth scrolling + text selection & copy:** Long-press anywhere in terminal output for native Android selection handles and Copy, plus a **`Copy all output`** action in `⋮`.
- **Clean prompt & tab stops:** Top bar shows `[Machine] : [user]` alongside a live `cwd` chip (and hides redundant leading `<user>@<host>` prefixes on shell prompts). Literal tabs (`\t`) expand to exact 8-column terminal tab stops.

### Themes
- **Rosé Pine** is the single built-in theme (matching the adaptive vector `>_` app icon and launch window).
- **Custom theme JSON import & demo export:** Open **`⋮ → Theme`** (or the palette icon on the Connect screen):
  - **`Demo file`** saves an editable `rose-pine-demo-theme.json` template anywhere on your device.
  - **`Import theme`** installs any `.json` theme file, validates every hex color + `ansi` array (8 or 16 colors), saves it across restarts, and lets you delete imported themes anytime.

```json
{
  "id": "my_custom_theme",
  "name": "My Custom Theme",
  "background": "#191724",
  "surface": "#1F1D2E",
  "surfaceElevated": "#26233A",
  "border": "#403D52",
  "textPrimary": "#E0DEF4",
  "textSecondary": "#908CAA",
  "accent": "#9CCFD8",
  "accentContainer": "#293A45",
  "success": "#31748F",
  "warning": "#F6C177",
  "error": "#EB6F92",
  "ansi": [
    "#26233A", "#EB6F92", "#31748F", "#F6C177",
    "#9CCFD8", "#C4A7E7", "#EBBCBA", "#E0DEF4",
    "#6E6A86", "#EB6F92", "#31748F", "#F6C177",
    "#9CCFD8", "#C4A7E7", "#EBBCBA", "#E0DEF4"
  ]
}
```

### Composer, Input & SSH
- **Portrait-only, keyboard-first UX:** Kotlin + Jetpack Compose with a native `EditText` composer that stays focused after pressing **Send** and clears composing spans cleanly every time.
- **Dynamic shrinking composer:** Starts at 1 row, expands up to 4 rows (capped at 20% screen height), then scrolls internally.
- **2-page swipeable extra-key strip (~5.5% height):**
  - **Page 1:** Sticky `Ctrl`/`Alt`, `Esc`, `Tab`, `←`, `↓`, `↑`, `→` evenly scaled to screen width with haptic feedback.
  - **Page 2:** Customizable 1-tap quick-snippet chips (`ls -la`, `git status`, `git diff`, `docker ps`, `tmux attach`, `pwd`, `clear`, plus `+` to add/remove your own).
- **Remote `Tab` path suggestions:** Runs lightweight completion over a multiplexed SSH `exec` channel (POSIX `sh`, tracks simple `cd`, handles `~/`, `/`, `../`, spaces, and dotfiles). Auto-completes single matches; shows tappable chips on multiple matches.
- **Command history sheet:** Tap the history icon in the top bar to search and tap past commands (persisted across restarts, passwords excluded).
- **Smart `sudo` / password mode:** Auto-detects password prompts (plus a manual lock toggle), masks input (`••••`), disables keyboard learning, and never saves passwords to history.
- **Direct SSH & persistence:** `sshj` + BouncyCastle (password & OpenSSH private key auth, Ed25519), TOFU host-key verification, `EncryptedSharedPreferences` for saved hosts, dynamic PTY sizing, ANSI/CR/UTF-8 carryover parsing, foreground keep-alive service (`dataSync`), and an inline reconnect banner that keeps output visible on network drops.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, native Android `EditText` composer
- **Typography & Theme:** Bundled **Maple Mono NF** (Regular + SemiBold) + **Rosé Pine**
- **SSH & Crypto:** `sshj` + BouncyCastle
- **Storage:** `EncryptedSharedPreferences` (credentials) & `SharedPreferences` (themes, fonts, snippets, history)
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
3. On first connection, PocketSH saves the host's SSH key fingerprint using Trust-On-First-Use (TOFU).

---

## Known Limitations

- Designed for **command-composer** workflows rather than full-screen TUI apps (such as `nvim`, `htop`, or `less`).
- Single active SSH session at a time.

---

## Roadmap

- Multiple concurrent SSH tabs / `tmux` session switcher
- Built-in SFTP file browser over the active SSH connection
- Optional biometric lock for saved host credentials
- Mosh support for seamless Wi-Fi ↔ cellular roaming

## Security

- **Interactive host-key verification (TOFU):** PocketSH prompts you with the server's **SHA-256 fingerprint** on first connect and shows a prominent warning if a saved host key ever changes.
- **Encrypted storage:** Saved host credentials are encrypted on-device with `EncryptedSharedPreferences` backed by the Android Keystore.
- **No password history or learning:** Smart password mode disables keyboard learning and excludes entered passwords from command history.

## Contributing & License

- Contributions welcome — see [CONTRIBUTING.md](CONTRIBUTING.md) (`development` → `master` branch flow).
- Licensed under the [MIT License](LICENSE).
- Third-party credits (including **Maple Mono NF** under SIL OFL 1.1 and **Rosé Pine** under MIT) are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
