# High FEST — 2050 × 2090 Futuristic Local Music Player

**High FEST** (`com.highfest.music`) is an offline-first, Spotify-style Android music player built with **Kotlin**, **Jetpack Compose**, and **Jetpack Media3**, paired with a live in-app **Design Studio** and an optional **Node.js + MongoDB Atlas** cloud sync backend.

## Highlights

- **Interactive 2050/2090 Design Studio**: Live-edit colors, neon glow, glass opacity, brushed titanium bezels, corner radius (`4–32dp`), typography, navigation dock style, and reorder/hide Now Playing modules.
- **5 Built-In Futuristic Skins**: `High FEST Fusion` (Orbital Glass × Solar-Synth Titanium), `Orbital Glass 2090`, `Solar-Synth Titanium 2050`, `Cyber Telemetry`, and `Liquid Holo`.
- **4 Live Canvas Visualizers**: `Solar Rotary`, `Plasma Wave`, `Quantum Orb`, and `Tactical Bars`.
- **100% Local Audio Playback (Zero Scraping)**: Scans your device's `MediaStore` (`Download`, `Music`, etc.) for `MP3`, `FLAC`, `WAV`, `AAC`, `M4A`, `OGG`, and `OPUS`, plus an Android file-picker fallback.
- **Interactive Home Screen Widget (`4×1` & `4×2`)**: Resizable Spotify-style home screen widget synced live with active playback, favorites, queue, and your Design Studio theme colors, plus cold-start background resume.
- **SONIX App Logo & Adaptive Icons**: Custom neon play-note/orbital emblem across Android adaptive/monochrome launcher icons and the Home header.
- **Media3 Background Audio, Auto-Play Next & 5-Band EQ**: Lock-screen/notification controls, queue management, automatic next-track playback, shuffle/repeat, playback speed (`0.75x–1.5x`), sleep timer, and 5-band Equalizer + Bass Boost.
- **MongoDB Atlas Cloud Sync Backend (`backend/`)**: Sync custom Design Studio presets, playlists, and listening telemetry safely via HTTPS without embedding database secrets inside the APK.

## Downloads & Live Page

- **APK Release**: [`HighFEST-v1.1.0.apk`](releases/HighFEST-v1.1.0.apk) (also attached on [GitHub Releases](https://github.com/narendraborhade-creator/MY-MUSIC/releases))
- **Showcase Page Source**: [`docs/`](docs/index.html)

## Building & Testing

### Android App
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

### MongoDB Atlas Backend API
```powershell
cd backend
Copy-Item .env.example .env
# Add your rotated MONGODB_URI in .env
npm install
npm test
npm start
```
