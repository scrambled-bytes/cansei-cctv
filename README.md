# Cansei CCTV

A local-first Android app for watching live cameras and reviewing recorded footage from a DVR on your own network. Built with Kotlin, Jetpack Compose and Media3 (ExoPlayer).

## Features

- **Live view** — channel wall, single-camera player, Main/Sub stream switch, fullscreen landscape, snapshots saved to `Pictures/Cansei CCTV`.
- **Recorded playback** — date picker, recording timeline, clip list, scrub/jump, pause, replay and frame capture.
- **Supported recorders**
  - **Hikvision / ISAPI** — live RTSP, recording search over ISAPI, RTSP playback, snapshots.
  - **Dahua / CGI** — live RTSP, recording search over CGI, RTSP playback, snapshots.
  - **Xiongmai / XMeye (DVRIP)** — live RTSP, binary DVRIP login/search on TCP 34567, time-windowed clip download + local MP4 remux playback with prefetch.
  - **Generic RTSP** — live view with any custom URL template; recording playback is also attempted over XMeye/DVRIP when credentials are present (port 34567 by default).
  - **Auto-detect** — tries Hikvision, Dahua, then XMeye/DVRIP.
- **Demo mode** — bundled sample footage when no DVR is reachable.
- **Local & private** — credentials are stored encrypted with Android Keystore; no cloud service is used.

## Build

Requires Android SDK (compileSdk 35), JDK 17 and the Android Gradle wrapper:

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## XMeye / DVRIP notes

Many Xiongmai / XMeye / Langtao OEM recorders use a 20-byte little-endian binary DVRIP header on TCP 34567. JSON logins are rejected with status `205`; the working login is a 72-byte binary payload:

- `char[32]` username (null-padded)
- `char[32]` Sofia hash of the password (8 chars + padding)
- `int32` login type `1`
- `int32` client type `2`

Recorded files are searched with message `1440` (response `1441`). On this firmware the channel index sits at wire offset `12` of the 140-byte search request, and each 184-byte record starts at offset `20`: `channel`, `reserved`, `size_kb`, 108-byte path, then two 32-byte time blocks (`year, month, day, ?, hour, minute, second, ?`).

Downloads use a dual-socket handshake: claim `1424` on a second connection, start `1420` on the control connection, then raw H.264 Annex-B data in `1426` chunks while keepalives (`1006`) keep the control session alive. The start/end blocks in the claim can narrow a single recording to an arbitrary time range. Cansei requests 30-second windows around the selected moment, losslessly remuxes each to MP4 with `MediaMuxer`, plays them locally, and prefetches the next window while the current one plays. This avoids keeping the DVR's single playback slot open and avoids downloading hour-long segments.
