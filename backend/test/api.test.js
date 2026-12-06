import assert from 'node:assert/strict';
import test from 'node:test';
import { createHighFestApp } from '../src/app.js';
import { InMemoryHighFestStore } from '../src/db/store.js';

async function withServer(fn) {
  const store = new InMemoryHighFestStore();
  const app = createHighFestApp({ store });
  const server = await new Promise((resolve) => {
    const s = app.listen(0, '127.0.0.1', () => resolve(s));
  });
  const address = server.address();
  const baseUrl = `http://127.0.0.1:${address.port}`;
  try {
    await fn(baseUrl, store);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
}

test('GET /health returns ok status', async () => {
  await withServer(async (baseUrl) => {
    const res = await fetch(`${baseUrl}/health`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.status, 'ok');
    assert.equal(body.service, 'highfest-backend');
  });
});

test('POST /api/presets, GET /api/presets, and DELETE /api/presets/:id round-trip', async () => {
  await withServer(async (baseUrl) => {
    const createRes = await fetch(`${baseUrl}/api/presets`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        id: 'cyber-test-1',
        userId: 'pixel-9',
        name: 'Cyber Fusion 2090',
        eraTag: '2090',
        isPublic: true,
        config: { presetId: 'cyber-test-1', cornerRadiusDp: 18 }
      })
    });
    assert.equal(createRes.status, 201);

    const listRes = await fetch(`${baseUrl}/api/presets?userId=pixel-9`);
    assert.equal(listRes.status, 200);
    const listBody = await listRes.json();
    assert.equal(listBody.presets.length, 1);
    assert.equal(listBody.presets[0].name, 'Cyber Fusion 2090');

    const delRes = await fetch(`${baseUrl}/api/presets/cyber-test-1?userId=pixel-9`, {
      method: 'DELETE'
    });
    assert.equal(delRes.status, 200);
  });
});

test('PUT /api/playlists/:id and GET /api/playlists sync playlists', async () => {
  await withServer(async (baseUrl) => {
    const putRes = await fetch(`${baseUrl}/api/playlists/pl-1`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        userId: 'pixel-9',
        name: 'Night Telemetry Mix',
        trackIds: [101, 202, 303]
      })
    });
    assert.equal(putRes.status, 200);

    const getRes = await fetch(`${baseUrl}/api/playlists?userId=pixel-9`);
    assert.equal(getRes.status, 200);
    const body = await getRes.json();
    assert.equal(body.playlists.length, 1);
    assert.deepEqual(body.playlists[0].trackIds, [101, 202, 303]);
  });
});

test('POST /api/telemetry/plays aggregates play counts in summary', async () => {
  await withServer(async (baseUrl) => {
    await fetch(`${baseUrl}/api/telemetry/plays`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        userId: 'pixel-9',
        trackTitle: 'Orbital Horizon',
        artist: 'Chrono Synth',
        formatBadge: 'FLAC',
        durationMs: 215000
      })
    });
    await fetch(`${baseUrl}/api/telemetry/plays`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        userId: 'pixel-9',
        trackTitle: 'Orbital Horizon',
        artist: 'Chrono Synth',
        formatBadge: 'FLAC',
        durationMs: 215000
      })
    });

    const summaryRes = await fetch(`${baseUrl}/api/telemetry/summary?userId=pixel-9`);
    assert.equal(summaryRes.status, 200);
    const summary = await summaryRes.json();
    assert.equal(summary.totalPlays, 2);
    assert.equal(summary.topTracks[0].playCount, 2);
    assert.equal(summary.topTracks[0].trackTitle, 'Orbital Horizon');
  });
});
