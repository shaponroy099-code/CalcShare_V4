# CALCULATOR — Local WiFi Screen Share Pro

**Package Name:** `com.shapon.calculator`  
**Developer:** `SHAPON`  
**Stack:** Kotlin · Jetpack Compose · Material 3 · MediaProjection · Hardware MediaCodec (H.264) · Local TCP + NSD (mDNS)

---

## 1. Overview

**CALCULATOR** is a modern dark-themed Android calculator (100% offline) paired with a clearly disclosed, owner-PIN-protected **Local WiFi Screen Sharing Pro** module. The exact same APK runs on two Android devices (Android 8.0+ / API 26–35) over the same WiFi router or Android Mobile Hotspot—with **zero cloud servers, zero external STUN/TURN servers, and no internet requirement**.

### Ethical & Consent Guarantees
- Screen sharing is **never hidden or disguised**. An active persistent notification with an immediate **Stop** button is always shown.
- Every new screen-capture session requires fresh Android **`MediaProjection`** permission (`createScreenCaptureIntent()`).
- Receivers **cannot** view a sender's screen until the sender explicitly taps **Approve**.
- Neither `ScreenShareService` nor `NetworkWaitingService` restarts silently after device reboot.

---

## 2. Streaming & Network Architecture (Why Local TCP + H.264 MediaCodec)

Rather than bundling WebRTC (`org.webrtc`, which often depends on ICE/STUN host-candidate resolution quirks across Android hotspot interfaces), this project implements a **100% self-contained local streaming pipeline** using native Android SDK APIs:

1. **Screen Capture & Hardware Encoding (`ScreenStreamEncoder.kt`)**:
   - Uses `MediaProjection` + `VirtualDisplay` rendering directly to a hardware `MediaCodec` (`video/avc` H.264) surface.
   - `EncoderCapabilityChecker.kt` queries `MediaCodecList` (`VideoCapabilities.areSizeAndRateSupported`) for 480p / 720p / 1080p at 10–60 FPS. If 60 FPS is not supported by a phone's hardware encoder at the selected resolution, it automatically falls back to the highest stable supported FPS and notifies the user.
   - Supports live adaptive bitrate stepping (`500 Kbps` ↔ `1 Mbps` ↔ `2 Mbps` ↔ `4 Mbps`) via `MediaCodec.PARAMETER_KEY_VIDEO_BITRATE`.
2. **Local Signaling, Discovery & Transport (`StreamProtocol.kt`, `ScreenShareManager.kt`, `NsdDiscoveryManager.kt`)**:
   - **Discovery**: Uses Android `NsdManager` (`_shaponcalc._tcp.`) for zero-config LAN discovery alongside manual IP + Port entry (default `8989`).
   - **Authentication & Consent**: Receiver opens a TCP socket and sends `TYPE_PAIR_REQUEST`; Sender queues the device in **Pending Approval Requests** and streams frames only after explicit Sender approval (`TYPE_AUTH_APPROVED`).
   - **Decoding (`ScreenStreamDecoder.kt`)**: Receiver decodes incoming H.264 NAL frames directly onto a `SurfaceView` via hardware `MediaCodec` and measures real decoded FPS.
3. **Separate Foreground Services (`NetworkWaitingService.kt` & `ScreenShareService.kt`)**:
   - `NetworkWaitingService` (`connectedDevice` foreground service) monitors WiFi & Android Hotspot interfaces (`wlan*`, `ap*`, `swlan*`), tracks IP changes, enforces configurable durations (`15m`, `30m`, `1h`, `3h`, `6h`, `12h`, `24h`, `Unlimited`, `Custom`), and posts local connection/disconnection alerts.
   - `ScreenShareService` (`mediaProjection` foreground service) runs only while actively capturing and stops cleanly if WiFi/Hotspot disconnects.

---

## 3. Screens Included

1. **Calculator Home** — Pure `#000000` UI, `#151515` rounded keys, `#4169FF` blue accents, `AC`, `DEL`, `+/-`, `÷`, `×`, `-`, `+`, `%`, `.`, `0–9`, `=`, live preview, clipboard copy.
2. **Calculator History** — Persistent offline history with reuse, copy, and delete.
3. **Scientific Calculator** — `sin`, `cos`, `tan`, `asin`, `acos`, `atan`, `ln`, `log`, `√`, `x²`, `xʸ`, `!`, `(`, `)`, `π`, `e`, `DEG/RAD`.
4. **Screen Share Access** — Owner PIN creation/verification + transparent disclosure.
5. **Screen Share & Network Dashboard** — Live 10-point status board (Service Active/Stopped, Network Connected/Disconnected, Type WiFi/Hotspot, IP, Port, Devices, Share Status, FPS, Resolution, Remaining Time).
6. **Sender Setup** — Local IP/Port, MediaProjection start/stop, Pending Approvals, Connected Receivers.
7. **Receiver Setup** — Manual IP/Port entry, NSD scan, Paired devices quick reconnect, Connect/Disconnect.
8. **Live Screen Viewer** — Hardware-decoded `SurfaceView`, fullscreen toggle, live FPS/Res/RTT HUD, Reconnect/Disconnect.
9. **Video Quality Settings** — `480p`/`720p`/`1080p`, `10`/`15`/`24`/`30`/`45`/`60` FPS, `500 Kbps`–`4 Mbps`, Adaptive Bitrate, real hardware capability report.
10. **Network Settings** — Service duration (`15m`–`24h`, `Unlimited`, `Custom`), Auto Reconnect, Network Monitoring, FPS/Res/Bitrate, Battery Optimization settings shortcut.
11. **Network Information** — Active IPv4 interfaces, Hotspot/WiFi status, NSD state, architecture overview.
12. **App Settings** — Calculator haptics/precision/DEG-RAD, device name, Change Screen Share PIN.
13. **About App** — Branding (`CALCULATOR` / `SHAPON`) and explicit consent policy.

---

## 4. Building the APK

### Option A: GitHub Actions (Recommended, Works from Termux Uploads)
1. Push this repository to GitHub (from Android Studio or **Android Termux**):
   ```bash
   git init
   git add .
   git commit -m "Initial CALCULATOR Pro project"
   git branch -M main
   git remote add origin https://github.com/<your-user>/<your-repo>.git
   git push -u origin main
   ```
2. GitHub Actions automatically runs `.github/workflows/build-apk.yml` using **JDK 17** and **Gradle 8.9** (with no Termux-specific paths).
3. Download **`calculator-pro-debug-apk`** or **`calculator-pro-release-apk`** from the **Actions** tab → Workflow Run → **Artifacts**.

### Option B: Android Studio
1. Open the project folder in **Android Studio Ladybug+** (JDK 17).
2. Let Gradle sync (`compileSdk 35`, `minSdk 26`).
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

---

## 5. Verification Checklist (Two Physical Android Phones)
- [ ] Same WiFi network: Sender starts sharing, Receiver connects by IP/NSD, Sender approves, live screen renders.
- [ ] Mobile Hotspot: Phone A enables Android Hotspot, Phone B joins Hotspot, both detect Hotspot/WiFi IPs and stream without internet.
- [ ] WiFi Disconnection & Reconnection: Disconnecting WiFi marks active stream disconnected, stops capture without silent restart, and notifies user.
- [ ] IP Address Change: Switching networks refreshes local IP in Network Info & Dashboard.
- [ ] Timer Expiration & Unlimited Mode: `NetworkWaitingService` counts down in notification and stops cleanly at `00:00:00` (or stays active in Unlimited mode).
- [ ] 60 FPS Capability Fallback: Selecting 1080p + 60 FPS on a 30 FPS hardware encoder automatically steps down to 30 FPS with a clear notice.
# CalcShare


## Persistent local network service

- The Network Waiting foreground service remains active when the app screen is closed or the recent-app task is removed.
- WiFi/Hotspot loss does not stop the service; it waits and refreshes local network information.
- When the network returns or its IP changes, the current local IP is refreshed and shown in the app/ongoing notification. Enter the new IP manually on the receiver phone.
- The service stops when the user selects **Stop Service** in the app or its ongoing notification.
- Android and device-vendor force-stop/battery policies can still terminate any app. For best reliability, set the app battery use to **Unrestricted** and do not use Android **Force stop**.
- Screen capture remains subject to Android's user consent and MediaProjection lifecycle.


## CalcShare V3 update (2.1.0-pro)

- The sender can start while offline. The TCP listener binds to `0.0.0.0`, so it is reachable on `127.0.0.1` locally and on the current Wi-Fi/Hotspot address when a network becomes available.
- The foreground network service remains active until the user stops it. Wi-Fi/Hotspot reconnect and IP changes refresh service discovery without requiring the sender to restart the app.
- Incoming receiver connections are automatically accepted while sharing is active. Use this only on a trusted Wi-Fi/Hotspot because devices on that local network can view the shared screen.
- Bitrate presets now extend to 20 Mbps. The receiver screen also has a bitrate slider that requests a new sender bitrate.
- Playback audio capture is attempted for apps that allow Android playback capture (Android 10+). The app requests the Android audio permission; some apps, protected media, calls, and secure audio may block capture. Screen sharing continues if audio capture is unavailable.
