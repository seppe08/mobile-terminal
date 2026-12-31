# Mobile Terminal — Project Idea

## The Problem
Traditional mobile SSH apps try to shrink a desktop terminal onto a tiny phone screen. Typing complex commands, editing typos, dealing with autocorrect, hunting for `Ctrl`/`Esc`/`Tab`/arrow keys, and entering `sudo` passwords with one thumb feels cramped and frustrating.

## The Core Idea
Build a **portrait-only Android SSH app** designed around a **command-composer box**—closer to a messaging app than a classic desktop terminal—so you can control your computer comfortably one-handed from your phone.

Instead of fighting a raw full-screen terminal grid, the screen is split into clear, ergonomic zones with your **default keyboard (Gboard) always open**.

---

## Portrait Layout

```text
┌──────────────────────────┐
│  ● pc-name       [x] [↗] │  ← Minimal status bar (host, clear, disconnect)
├──────────────────────────┤
│                          │
│  $ docker compose up     │
│  [+] Running 3/3         │  ← Output area (~35–50%+)
│  ...streaming logs...    │     Reclaims unused space when input is 1 row.
│                          │     Smart auto-scroll (pauses when reading up).
│                          │
├──────────────────────────┤
│ [🔒] Type command... [➤] │  ← Command composer (1→4 rows, max 20% height)
│                          │     Scrolls internally after row 4; cursor stays
│                          │     on the current row.
├──────────────────────────┤
│ Ctrl │ Alt │Esc│Tab│←│↓│↑│→│  ← 10% Swipeable extra-key strip
│                          │     Sticky Ctrl/Alt work directly with Gboard.
├──────────────────────────┤
│                          │
│   [ Permanent Keyboard ] │  ← ~30–35% Soft keyboard (always portrait)
│                          │
└──────────────────────────┘
```

---

## Key UX Principles

1. **Portrait-only, keyboard-first:** No landscape mode needed. The keyboard stays open permanently (`adjustResize` + `imePadding()`), even right after pressing **Send**.
2. **Shrinking command composer:** Starts at 1 row so the output area gets maximum reading room; grows smoothly up to 4 rows (capped at 20% screen height), then scrolls internally while keeping the cursor pinned to the active row.
3. **Minimal 10% swipeable key strip:** Only the keys mobile keyboards lack—sticky/toggleable **`Ctrl`** and **`Alt`**, plus `Esc`, `Tab`, and arrow keys—inside a swipeable strip so extra pages can be added later without clutter.
4. **Works *with* Gboard, not against it:** Uses a native `EditText` configured to kill autocorrect, auto-spacing, and personalized learning while keeping Gboard's normal layout, numbers, symbols, and **Send** key.
5. **Sticky `Ctrl` / `Alt` combos:** Tap `Ctrl` once, then tap `c` on Gboard → sends `Ctrl+C` (`0x03`) immediately without erasing anything already typed in the box.
6. **Smart `sudo` / password mode:** Auto-detects password prompts (plus a manual lock toggle), masks input (`••••`), disables keyboard learning, and keeps passwords out of command history.
7. **Simple by design:**
   - **Command mode only** (no Raw mode toggle).
   - **No separate Stop button**—running commands are stopped strictly via `Ctrl` + `C`.
   - **No symbol dump or pre-combined `^C` pages**—Gboard already has symbols, and sticky `Ctrl` handles combos naturally.
8. **Built for real SSH & long-running work:** Direct SSH connection (`sshj`), TOFU host-key verification, encrypted saved hosts, foreground keep-alive service, dynamic PTY sizing, and an inline reconnect banner that preserves output if your network drops. Pair with **Tailscale** or **WireGuard** to reach your PC securely from anywhere.

---

## Possible Future Ideas (v2+)
- Optional second swipe page on the 10% strip for user-defined quick snippets (e.g., `tmux attach`, `agy`, custom scripts).
- Command history browser / tap-to-reuse previous commands.
- Multiple concurrent SSH tabs / `tmux` session switcher.
- Built-in SFTP file browser over the same SSH connection.
- Optional ANSI color rendering in the output pane.
- Mosh support for seamless Wi-Fi ↔ cellular roaming.

---

## Tech Stack
- **Platform:** Android only (Kotlin + Jetpack Compose + native `EditText` composer)
- **SSH:** `sshj` + BouncyCastle (password & OpenSSH private key auth, Ed25519)
- **Storage:** `EncryptedSharedPreferences` for saved host credentials
- **Persistence:** Android Foreground Service (`dataSync`)
- **Min SDK:** Android 8.0 (`minSdk 26`), Target/Compile SDK: 35
