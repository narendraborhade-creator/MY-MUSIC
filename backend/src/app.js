import cors from 'cors';
import express from 'express';

export function createHighFestApp({ store, corsOrigin = '*' }) {
  const app = express();
  app.use(cors({ origin: corsOrigin }));
  app.use(express.json({ limit: '1mb' }));

  app.get('/health', async (_req, res) => {
    try {
      const status = await store.health();
      res.json({ status: 'ok', service: 'highfest-backend', ...status });
    } catch (error) {
      res.status(503).json({
        status: 'degraded',
        service: 'highfest-backend',
        error: error.message
      });
    }
  });

  // --- Design Studio Presets ---
  app.get('/api/presets', async (req, res, next) => {
    try {
      const userId = typeof req.query.userId === 'string' ? req.query.userId.trim() : '';
      const includePublic = req.query.includePublic !== 'false';
      const presets = await store.listPresets({ userId, includePublic });
      res.json({ presets });
    } catch (err) {
      next(err);
    }
  });

  app.post('/api/presets', async (req, res, next) => {
    try {
      const body = req.body || {};
      if (!body.id || !body.name || typeof body.config !== 'object' || body.config === null) {
        return res.status(400).json({ error: 'id, name, and config object are required' });
      }
      const preset = {
        id: String(body.id).slice(0, 80),
        userId: String(body.userId || 'default-device').slice(0, 80),
        name: String(body.name).trim().slice(0, 80),
        eraTag: String(body.eraTag || 'CUSTOM').slice(0, 24),
        description: String(body.description || 'Synced High FEST Design Studio preset').slice(0, 240),
        isPublic: Boolean(body.isPublic ?? true),
        config: body.config
      };
      const saved = await store.upsertPreset(preset);
      res.status(201).json({ preset: saved });
    } catch (err) {
      next(err);
    }
  });

  app.delete('/api/presets/:id', async (req, res, next) => {
    try {
      const userId = typeof req.query.userId === 'string' ? req.query.userId.trim() : '';
      const deleted = await store.deletePreset(req.params.id, userId || undefined);
      if (!deleted) {
        return res.status(404).json({ error: 'Preset not found' });
      }
      res.json({ deleted: true, id: req.params.id });
    } catch (err) {
      next(err);
    }
  });

  // --- Local Playlist Metadata Sync ---
  app.get('/api/playlists', async (req, res, next) => {
    try {
      const userId = String(req.query.userId || 'default-device').trim();
      const playlists = await store.listPlaylists(userId);
      res.json({ playlists });
    } catch (err) {
      next(err);
    }
  });

  app.put('/api/playlists/:id', async (req, res, next) => {
    try {
      const body = req.body || {};
      if (!body.name || !Array.isArray(body.trackIds)) {
        return res.status(400).json({ error: 'name and trackIds array are required' });
      }
      const playlist = {
        id: String(req.params.id).slice(0, 80),
        userId: String(body.userId || 'default-device').slice(0, 80),
        name: String(body.name).trim().slice(0, 120),
        trackIds: body.trackIds.map((id) => Number(id)).filter(Number.isFinite),
        trackSummaries: Array.isArray(body.trackSummaries) ? body.trackSummaries.slice(0, 500) : [],
        createdAtMs: Number(body.createdAtMs || Date.now())
      };
      const saved = await store.upsertPlaylist(playlist);
      res.json({ playlist: saved });
    } catch (err) {
      next(err);
    }
  });

  app.delete('/api/playlists/:id', async (req, res, next) => {
    try {
      const userId = String(req.query.userId || 'default-device').trim();
      const deleted = await store.deletePlaylist(req.params.id, userId);
      if (!deleted) {
        return res.status(404).json({ error: 'Playlist not found' });
      }
      res.json({ deleted: true, id: req.params.id });
    } catch (err) {
      next(err);
    }
  });

  // --- Listening Telemetry ---
  app.post('/api/telemetry/plays', async (req, res, next) => {
    try {
      const body = req.body || {};
      if (!body.trackTitle) {
        return res.status(400).json({ error: 'trackTitle is required' });
      }
      const event = await store.recordPlayEvent({
        userId: String(body.userId || 'default-device').slice(0, 80),
        trackTitle: String(body.trackTitle).slice(0, 160),
        artist: String(body.artist || 'Unknown Artist').slice(0, 120),
        formatBadge: String(body.formatBadge || 'AUDIO').slice(0, 20),
        durationMs: Number(body.durationMs || 0)
      });
      res.status(201).json({ event });
    } catch (err) {
      next(err);
    }
  });

  app.get('/api/telemetry/summary', async (req, res, next) => {
    try {
      const userId = typeof req.query.userId === 'string' ? req.query.userId.trim() : '';
      const summary = await store.getTelemetrySummary(userId || undefined);
      res.json(summary);
    } catch (err) {
      next(err);
    }
  });

  // --- Future Online Catalog Hook ---
  app.get('/api/catalog/search', async (req, res, next) => {
    try {
      const q = typeof req.query.q === 'string' ? req.query.q : '';
      const tracks = await store.searchCatalog(q);
      res.json({ tracks });
    } catch (err) {
      next(err);
    }
  });

  app.use((err, _req, res, _next) => {
    console.error('[highfest-backend] error:', err);
    res.status(500).json({ error: 'Internal server error' });
  });

  return app;
}
