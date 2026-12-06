import 'dotenv/config';
import { createHighFestApp } from './app.js';
import { closeAtlasConnection, connectToAtlas } from './db/mongo.js';
import { InMemoryHighFestStore, MongoHighFestStore } from './db/store.js';

const PORT = Number(process.env.PORT || 4000);
const DB_NAME = process.env.MONGODB_DB_NAME || 'highfest';
const CORS_ORIGIN = process.env.CORS_ORIGIN || '*';
const MONGODB_URI = process.env.MONGODB_URI;

async function start() {
  let store;
  if (MONGODB_URI && !MONGODB_URI.includes('<db_password>')) {
    const { db } = await connectToAtlas(MONGODB_URI, DB_NAME);
    store = new MongoHighFestStore(db);
    console.log(`[highfest-backend] Connected to MongoDB Atlas database "${DB_NAME}"`);
  } else {
    store = new InMemoryHighFestStore();
    console.warn(
      '[highfest-backend] MONGODB_URI not configured; running with InMemoryHighFestStore fallback. Copy .env.example to .env to connect to Atlas.'
    );
  }

  const app = createHighFestApp({ store, corsOrigin: CORS_ORIGIN });
  const server = app.listen(PORT, '0.0.0.0', () => {
    console.log(`[highfest-backend] Listening on http://0.0.0.0:${PORT}`);
  });

  const shutdown = async () => {
    console.log('[highfest-backend] Shutting down gracefully...');
    server.close();
    await closeAtlasConnection();
    process.exit(0);
  };

  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}

start().catch((err) => {
  console.error('[highfest-backend] Fatal startup error:', err);
  process.exit(1);
});
