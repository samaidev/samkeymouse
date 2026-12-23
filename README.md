# SamKeyMouse

[简体中文](README_cn.md)

Turn an Android phone into a wireless remote for a computer / TV box: **Bluetooth HID keyboard & mouse**, plus a LAN speaker and a wireless microphone. The phone appears as a standard Bluetooth HID device — the peer needs no companion server app. All features are unlocked, with no Pro paywall or ads.

## Screenshots

| Connect | Touchpad | Settings |
|:---:|:---:|:---:|
| ![Connect](docs/screenshots/home_en.jpg) | ![Touchpad](docs/screenshots/touchpad_en.jpg) | ![Settings](docs/screenshots/settings_en.jpg) |

## Features

| Page | Function |
|---|---|
| Connect | Add a device over LAN / Bluetooth, paired list, reconnect, forget device; the paired-row button shows the connected state as the only status entry |
| Touchpad | One-finger drag moves the pointer; one-finger tap = left click; two-finger tap = right click; two-finger swipe = scroll; side scroll bar; air mouse; pointer / scroll / air-mouse speed and scroll inversion |
| Keyboard | Live typing, F1–F12, 13 shortcuts (Windows/Linux & Mac layouts), one-shot batch text send, password mode, paste from clipboard, modifiers Ctrl / Opt / Shift / Cmd, common navigation keys |
| Media | Previous, play / pause, next, volume up / down, mute |
| Speaker | LAN speaker: receive peer audio over UDP and play locally, volume / mute |
| Mic | Wireless microphone: capture local mic, stream over UDP to the peer, input level meter |
| Settings | Device type (Mac / Windows·Linux), keyboard layout, touchpad speeds, volume-key mapping (phone / PC / page / arrow), typing speed, scanner auto-Enter, auto-reconnect, key vibration, keep-awake, language (system / 中文 / English) |

## Channels

| Channel | Transport | Port | Direction | Notes |
|---|---|---|---|---|
| HID keyboard/mouse | Bluetooth HID (profile 19) | — | Phone → peer | Standard HID Device; peer Host pairs normally, no server app |
| Control (legacy) | LAN TCP / Bluetooth SPP (RFCOMM) | TCP 5555 | Phone → peer | Mouse / keyboard / media-key commands, one JSON frame per line |
| Speaker | LAN UDP | 5556 | Peer → phone | PCM16 mono 16 kHz, played via AudioTrack |
| Mic | LAN UDP | 5557 | Phone → peer | PCM16 mono 16 kHz, peer plays or routes to a virtual mic |

### Control frame format (JSON, newline-separated)

```json
{"type":"pointer","dx":12.5,"dy":-3.0}
{"type":"scroll","dx":0,"dy":-4}
{"type":"click","button":"left","action":"click"}
{"type":"key","code":"enter","action":"click"}
{"type":"modifier","mod":"ctrl","locked":false}
{"type":"text","text":"hello"}
{"type":"shortcut","mods":["ctrl"],"usage":6}
{"type":"media","key":"playpause"}
```

- `button`: left / middle / right; `action`: down / up / click; `mod`: ctrl / opt / shift / cmd
- `shortcut`: `mods` = modifier names, `usage` = HID Usage ID (0 = modifier-only key, e.g. the Win key)
- `media`: playpause / next / prev / volup / voldown / mute

## Project layout

```
Keymote-Android/
├── app/
│   └── src/main/java/com/keymote/remote/
│       ├── ui/          # Main shell + Touchpad / Keyboard / Media / Speaker / Mic / Settings
│       ├── transport/    # HID Device controller, descriptors, key maps, SPP / TCP, device store
│       ├── audio/       # Speaker receiver, mic capture and foreground services
│       └── model/       # State, settings, frame builder
├── server/              # Peer-side (PC / box) companion scripts
│   ├── keymote_server.py
│   ├── mic_receiver.py
│   ├── speaker_sender.py
│   └── requirements.txt
└── README.md
```

## Build

### Android Studio (recommended)
1. Open this directory in Android Studio (Hedgehog or later, bundled JDK 17).
2. Let Gradle sync finish (Gradle 8.7, Kotlin 1.9.24).
3. Connect an Android phone (USB debugging) or build the APK: `Build → Build APK(s)`.

### Command line

```bash
# Requires JDK 17, Android SDK (compileSdk 34)
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/SamKeyMouse-debug.apk
```

Config: minSdk 28 / targetSdk 34, Kotlin 1.9.24, AGP 8.5.2, Jetpack Compose BOM 2024.06.00.

## Release

Pushing a `v*` tag (e.g. `v1.0.1`) triggers the Release CI: it reads the version name from the tag, derives `versionCode` from the commit count, builds a signed release APK, and attaches it to a GitHub Release.

```bash
git tag v1.0.1
git push origin v1.0.1
```

## Peer-side setup

```bash
cd server
pip install -r requirements.txt

# 1. Control receiver (mouse / keyboard / media keys), 0.0.0.0:5555 by default
python keymote_server.py

# 2. Wireless mic receiver (plays sound sent from the phone), UDP 5557
python mic_receiver.py

# 3. Speaker sender (PC audio → phone Speaker page); replace 192.168.1.20 with the phone IP
python speaker_sender.py 192.168.1.20
```

### Connect steps
1. Put phone and computer on the same LAN.
2. For the HID path, pair the phone in the system Bluetooth settings first, then pick it from the paired list.
3. For the legacy LAN path, start `keymote_server.py` on the computer, then enter the computer IP (e.g. `192.168.1.20:5555`) in Connect.

## Bluetooth capability limits (important)

The following are hard limits imposed by the closed Android Bluetooth stack; a non-rooted third-party app cannot implement them, and this project does not ship fake features:

| Request | Feasible without Root | Reason / alternative |
|---|---|---|
| Phone as a Bluetooth A2DP Sink (headphones / speaker, receiving peer music) | ❌ No | A2DP Sink is a system `@hide` privileged service; decoded audio is not exposed to third parties. Requires firmware / stack support, usually Root + Magisk or a custom ROM |
| Phone as a Bluetooth HFP mic (send local mic over Bluetooth voice protocol to peer) | ❌ No | SCO/HFP audio belongs to the system Bluetooth stack and audio framework; a third party can only capture from a headset, not push local mic over Bluetooth voice. Requires Root/ROM |
| Phone as LAN speaker / wireless mic | ✅ Possible | Goes over WiFi/UDP data channel, no Root; same approach as WO Mic, AudioRelay, SoundWire |

> If the device is rooted and A2DP Sink / HFP roles are enabled, pair directly in system Bluetooth settings — this app is not involved.

## Platform notes

- **Linux**: pynput injection depends on an X11 environment; mouse/keyboard simulation may be limited under Wayland.
- **macOS**: on first run, allow Python under System Settings → Privacy & Security → Accessibility / Input Monitoring.
- **Windows**: `speaker_sender.py` needs "Stereo Mix" or a virtual loopback device such as VB-Cable to capture system audio.
- Audio is 16 kHz mono PCM to prioritize low latency and low bandwidth; raise the sample rate on both ends for higher quality.
- Mic / speaker are LAN-direct; do not expose ports 5556/5557 on public networks.
