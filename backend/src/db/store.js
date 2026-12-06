/**
 * Storage abstraction backed by MongoDB Atlas collections in production
 * and an in-memory store for isolated unit/HTTP tests.
 */
export class MongoHighFestStore {
  constructor(db) {
    this.db = db;
  }

  async health() {
    await this.db.command({ ping: 1 });
    return { ok: true, backend: 'mongodb-atlas' };
  }

  async listPresets({ userId, includePublic = true }) {
    const filters = [];
    if (userId) filters.push({ userId });
    if (includePublic) filters.push({ isPublic: true });
    const query = filters.length > 0 ? { $or: filters } : {};
    return this.db
      .collection('presets')
      .find(query, { projection: { _id: 0 } })
      .sort({ updatedAt: -1 })
      .limit(100)
      .toArray();
  }

  async upsertPreset(preset) {
    const now = new Date();
    const doc = {
      ...preset,
      schemaVersion: 1,
      updatedAt: now
    };
    await this.db.collection('presets').updateOne(
      { id: doc.id },
      {
        $set: doc,
        $setOnInsert: { createdAt: now }
      },
      { upsert: true }
    );
    return doc;
  }

  async deletePreset(id, userId) {
    const filter = userId ? { id, userId } : { id };
    const result = await this.db.collection('presets').deleteOne(filter);
    return result.deletedCount > 0;
  }

  async listPlaylists(userId) {
    return this.db
      .collection('playlists')
      .find({ userId }, { projection: { _id: 0 } })
      .sort({ updatedAt: -1 })
      .limit(200)
      .toArray();
  }

  async upsertPlaylist(playlist) {
    const now = new Date();
    const doc = {
      ...playlist,
      schemaVersion: 1,
      updatedAt: now
    };
    await this.db.collection('playlists').updateOne(
      { userId: doc.userId, id: doc.id },
      {
        $set: doc,
        $setOnInsert: { createdAt: now }
      },
      { upsert: true }
    );
    return doc;
  }

  async deletePlaylist(id, userId) {
    const result = await this.db.collection('playlists').deleteOne({ id, userId });
    return result.deletedCount > 0;
  }

  async recordPlayEvent(event) {
    const doc = {
      ...event,
      schemaVersion: 1,
      playedAt: event.playedAt ? new Date(event.playedAt) : new Date()
    };
    await this.db.collection('play_events').insertOne(doc);
    return doc;
  }

  async getTelemetrySummary(userId) {
    const match = userId ? { userId } : {};
    const pipeline = [
      { $match: match },
      {
        $group: {
          _id: { title: '$trackTitle', artist: '$artist', formatBadge: '$formatBadge' },
          playCount: { $sum: 1 },
          lastPlayedAt: { $max: '$playedAt' }
        }
      },
      { $sort: { playCount: -1, lastPlayedAt: -1 } },
      { $limit: 20 },
      {
        $project: {
          _id: 0,
          trackTitle: '$_id.title',
          artist: '$_id.artist',
          formatBadge: '$_id.formatBadge',
          playCount: 1,
          lastPlayedAt: 1
        }
      }
    ];
    const topTracks = await this.db.collection('play_events').aggregate(pipeline).toArray();
    const totalPlays = await this.db.collection('play_events').countDocuments(match);
    return { totalPlays, topTracks };
  }

  async searchCatalog(query) {
    const clean = (query || '').trim();
    if (!clean) return [];
    return this.db
      .collection('catalog_tracks')
      .find({ $text: { $search: clean } }, { projection: { _id: 0 } })
      .limit(25)
      .toArray();
  }
}

export class InMemoryHighFestStore {
  constructor() {
    this.presets = new Map();
    this.playlists = new Map();
    this.playEvents = [];
    this.catalog = [];
  }

  async health() {
    return { ok: true, backend: 'memory' };
  }

  async listPresets({ userId, includePublic = true }) {
    return [...this.presets.values()]
      .filter((p) => (userId && p.userId === userId) || (includePublic && p.isPublic))
      .sort((a, b) => new Date(b.updatedAt) - new Date(a.updatedAt));
  }

  async upsertPreset(preset) {
    const now = new Date().toISOString();
    const existing = this.presets.get(preset.id);
    const doc = {
      ...preset,
      schemaVersion: 1,
      createdAt: existing?.createdAt ?? now,
      updatedAt: now
    };
    this.presets.set(doc.id, doc);
    return doc;
  }

  async deletePreset(id, userId) {
    const existing = this.presets.get(id);
    if (!existing) return false;
    if (userId && existing.userId !== userId) return false;
    return this.presets.delete(id);
  }

  async listPlaylists(userId) {
    return [...this.playlists.values()]
      .filter((p) => p.userId === userId)
      .sort((a, b) => new Date(b.updatedAt) - new Date(a.updatedAt));
  }

  async upsertPlaylist(playlist) {
    const key = `${playlist.userId}:${playlist.id}`;
    const now = new Date().toISOString();
    const existing = this.playlists.get(key);
    const doc = {
      ...playlist,
      schemaVersion: 1,
      createdAt: existing?.createdAt ?? now,
      updatedAt: now
    };
    this.playlists.set(key, doc);
    return doc;
  }

  async deletePlaylist(id, userId) {
    return this.playlists.delete(`${userId}:${id}`);
  }

  async recordPlayEvent(event) {
    const doc = {
      ...event,
      schemaVersion: 1,
      playedAt: event.playedAt ?? new Date().toISOString()
    };
    this.playEvents.push(doc);
    return doc;
  }

  async getTelemetrySummary(userId) {
    const filtered = userId
      ? this.playEvents.filter((e) => e.userId === userId)
      : this.playEvents;
    const grouped = new Map();
    for (const ev of filtered) {
      const k = `${ev.trackTitle}|${ev.artist}|${ev.formatBadge}`;
      const prev = grouped.get(k) || {
        trackTitle: ev.trackTitle,
        artist: ev.artist,
        formatBadge: ev.formatBadge,
        playCount: 0,
        lastPlayedAt: ev.playedAt
      };
      prev.playCount += 1;
      if (ev.playedAt > prev.lastPlayedAt) prev.lastPlayedAt = ev.playedAt;
      grouped.set(k, prev);
    }
    const topTracks = [...grouped.values()]
      .sort((a, b) => b.playCount - a.playCount)
      .slice(0, 20);
    return { totalPlays: filtered.length, topTracks };
  }

  async searchCatalog(query) {
    const q = (query || '').trim().toLowerCase();
    if (!q) return [];
    return this.catalog.filter(
      (item) =>
        item.title?.toLowerCase().includes(q) ||
        item.artist?.toLowerCase().includes(q) ||
        item.album?.toLowerCase().includes(q)
    );
  }
}
