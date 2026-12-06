# High FEST Backend API (MongoDB Atlas)

Lightweight Node.js + Express API connecting the **High FEST** Android app to your MongoDB Atlas cluster without embedding database credentials in the APK.

## 1. Rotate Password & Configure `.env`
1. Rotate the database user password in MongoDB Atlas.
2. Copy `.env.example` to `.env`:
   ```powershell
   Copy-Item .env.example .env
   ```
3. Set `MONGODB_URI` in `.env` with your Atlas username, rotated password, and cluster (`awd.2vspnot.mongodb.net`).

## 2. Install & Run
```powershell
npm install
npm start
```
The server listens on `http://0.0.0.0:4000` (accessible from the Android Emulator at `http://10.0.2.2:4000`, or from a physical phone over your LAN/HTTPS tunnel).

## 3. Endpoints
- `GET /health` — Server + MongoDB Atlas ping status
- `GET /api/presets` / `POST /api/presets` / `DELETE /api/presets/:id` — Sync Design Studio 2050/2090 themes & layouts
- `GET /api/playlists` / `PUT /api/playlists/:id` / `DELETE /api/playlists/:id` — Backup & restore local playlists
- `POST /api/telemetry/plays` / `GET /api/telemetry/summary` — Play telemetry aggregation
- `GET /api/catalog/search?q=...` — Future online/YouTube search catalog hook
