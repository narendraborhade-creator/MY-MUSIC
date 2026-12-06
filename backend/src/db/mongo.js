import { MongoClient } from 'mongodb';

let client = null;
let database = null;

/**
 * Creates or returns the singleton MongoClient configured for a long-running
 * async Node.js API talking to MongoDB Atlas.
 */
export async function connectToAtlas(uri, dbName = 'highfest') {
  if (!uri || !uri.trim()) {
    throw new Error('MONGODB_URI is not set');
  }
  if (database) {
    return { client, db: database };
  }

  client = new MongoClient(uri, {
    // Async Node driver: 20 connections gives ample concurrency while staying friendly to M0/M10 limits.
    maxPoolSize: 20,
    // Keep 2 warm sockets ready to eliminate cold TLS handshake latency on idle bursts.
    minPoolSize: 2,
    // Prune unused connections after 5 minutes of inactivity.
    maxIdleTimeMS: 300_000,
    // Fail fast if Atlas IP allowlist / DNS SRV cannot be reached.
    connectTimeoutMS: 5_000,
    // Prevent runaway aggregation/find queries from holding sockets indefinitely.
    socketTimeoutMS: 30_000,
    // Quick primary/replica-set discovery & failover.
    serverSelectionTimeoutMS: 5_000,
    retryWrites: true
  });

  await client.connect();
  database = client.db(dbName);
  await ensureIndexesAndValidation(database);
  return { client, db: database };
}

export async function pingAtlas() {
  if (!database) return false;
  await database.command({ ping: 1 });
  return true;
}

export async function closeAtlasConnection() {
  if (client) {
    await client.close();
    client = null;
    database = null;
  }
}

async function ensureIndexesAndValidation(db) {
  await ensureCollectionWithValidator(db, 'presets', {
    $jsonSchema: {
      bsonType: 'object',
      required: ['id', 'userId', 'name', 'config', 'schemaVersion'],
      properties: {
        id: { bsonType: 'string' },
        userId: { bsonType: 'string' },
        name: { bsonType: 'string', minLength: 1, maxLength: 80 },
        eraTag: { bsonType: 'string' },
        description: { bsonType: 'string' },
        isPublic: { bsonType: 'bool' },
        schemaVersion: { bsonType: 'int' },
        config: { bsonType: 'object' }
      }
    }
  });

  await ensureCollectionWithValidator(db, 'playlists', {
    $jsonSchema: {
      bsonType: 'object',
      required: ['id', 'userId', 'name', 'trackIds', 'schemaVersion'],
      properties: {
        id: { bsonType: 'string' },
        userId: { bsonType: 'string' },
        name: { bsonType: 'string', minLength: 1, maxLength: 120 },
        trackIds: { bsonType: 'array' },
        schemaVersion: { bsonType: 'int' }
      }
    }
  });

  await db.collection('presets').createIndex({ id: 1 }, { unique: true });
  await db.collection('presets').createIndex({ userId: 1, updatedAt: -1 });
  await db.collection('presets').createIndex({ isPublic: 1, updatedAt: -1 });

  await db.collection('playlists').createIndex({ userId: 1, id: 1 }, { unique: true });
  await db.collection('playlists').createIndex({ userId: 1, updatedAt: -1 });

  await db.collection('play_events').createIndex({ userId: 1, playedAt: -1 });
  await db.collection('catalog_tracks').createIndex({ title: 'text', artist: 'text', album: 'text' });
}

async function ensureCollectionWithValidator(db, name, validator) {
  const existing = await db.listCollections({ name }).toArray();
  if (existing.length === 0) {
    await db.createCollection(name, {
      validator,
      validationLevel: 'moderate',
      validationAction: 'warn'
    });
  }
}
