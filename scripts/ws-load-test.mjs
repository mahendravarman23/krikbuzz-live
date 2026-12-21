#!/usr/bin/env node
/**
 * 50-client native WebSocket load & reconnect verification script for Krikbuzz Live.
 * Requires Node.js 22+ (global WebSocket & fetch).
 *
 * Usage:
 *   node scripts/ws-load-test.mjs --url http://localhost:8080 --clients 50 --deliveries 20
 */

function parseArgs(argv) {
  const opts = {
    url: process.env.BACKEND_URL || 'http://localhost:8080',
    clients: Number(process.env.LOAD_CLIENTS || 50),
    deliveries: Number(process.env.LOAD_DELIVERIES || 20),
    matchId: process.env.LOAD_MATCH_ID || 'demo',
  };
  for (let i = 2; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--url' && argv[i + 1]) opts.url = argv[++i];
    else if (arg === '--clients' && argv[i + 1]) opts.clients = Number(argv[++i]);
    else if (arg === '--deliveries' && argv[i + 1]) opts.deliveries = Number(argv[++i]);
    else if (arg === '--matchId' && argv[i + 1]) opts.matchId = argv[++i];
  }
  return opts;
}

function toWsBase(httpUrl) {
  const clean = httpUrl.replace(/\/+$/, '');
  if (clean.startsWith('https://')) return 'wss://' + clean.slice(8);
  if (clean.startsWith('http://')) return 'ws://' + clean.slice(7);
  return clean;
}

function percentile(sorted, p) {
  if (sorted.length === 0) return 0;
  const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
  return sorted[Math.max(0, idx)];
}

async function fetchHeadSeq(baseUrl, matchId) {
  const res = await fetch(`${baseUrl}/api/matches/${encodeURIComponent(matchId)}`);
  if (!res.ok) {
    throw new Error(`Failed to fetch match ${matchId}: HTTP ${res.status}`);
  }
  const data = await res.json();
  return data.lastSeq;
}

function openClient(wsUrl) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(wsUrl);
    const timer = setTimeout(() => {
      ws.close();
      reject(new Error(`Connect timeout: ${wsUrl}`));
    }, 8000);
    ws.onopen = () => {
      clearTimeout(timer);
      resolve(ws);
    };
    ws.onerror = () => {
      clearTimeout(timer);
      reject(new Error(`WebSocket error connecting to ${wsUrl}`));
    };
  });
}

async function runBroadcastLoadTest(opts) {
  const wsBase = toWsBase(opts.url);
  const startSeq = await fetchHeadSeq(opts.url, opts.matchId);
  const targetEndSeq = startSeq + opts.deliveries;

  console.log(`\n=== Phase 1: ${opts.clients}-Client Broadcast Load Test ===`);
  console.log(`Target: ${opts.url} | matchId=${opts.matchId} | startSeq=${startSeq} | observing ${opts.deliveries} deliveries (${startSeq + 1}..${targetEndSeq})`);

  const clients = [];
  for (let i = 0; i < opts.clients; i += 1) {
    const ws = await openClient(`${wsBase}/ws?matchId=${encodeURIComponent(opts.matchId)}&since=${startSeq}`);
    const state = {
      id: i,
      ws,
      seqs: [],
      seen: new Set(),
      duplicates: 0,
      outOfOrder: 0,
      latenciesMs: [],
      lastSeq: startSeq,
    };
    ws.onmessage = (event) => {
      const receivedAt = Date.now();
      const msg = JSON.parse(String(event.data));
      if (msg.type !== 'ball' || typeof msg.seq !== 'number') return;
      if (msg.seq <= startSeq || msg.seq > targetEndSeq) return;

      if (state.seen.has(msg.seq)) {
        state.duplicates += 1;
      } else {
        state.seen.add(msg.seq);
      }
      if (msg.seq <= state.lastSeq) {
        state.outOfOrder += 1;
      }
      state.lastSeq = Math.max(state.lastSeq, msg.seq);
      state.seqs.push(msg.seq);

      if (msg.createdAt) {
        const latency = Math.max(0, receivedAt - Date.parse(msg.createdAt));
        state.latenciesMs.push(latency);
      }
    };
    clients.push(state);
  }

  console.log(`Connected ${clients.length}/${opts.clients} clients. Waiting for ${opts.deliveries} deliveries...`);

  const deadline = Date.now() + Math.max(30000, opts.deliveries * 4000);
  while (Date.now() < deadline) {
    const allDone = clients.every((c) => c.seen.size >= opts.deliveries);
    if (allDone) break;
    await new Promise((r) => setTimeout(r, 250));
  }

  for (const c of clients) {
    c.ws.close();
  }

  const totalExpected = opts.clients * opts.deliveries;
  let totalReceived = 0;
  let missing = 0;
  let duplicates = 0;
  let outOfOrder = 0;
  const allLatencies = [];

  for (const c of clients) {
    totalReceived += c.seqs.length;
    duplicates += c.duplicates;
    outOfOrder += c.outOfOrder;
    for (let s = startSeq + 1; s <= targetEndSeq; s += 1) {
      if (!c.seen.has(s)) missing += 1;
    }
    allLatencies.push(...c.latenciesMs);
  }

  allLatencies.sort((a, b) => a - b);
  const p50 = percentile(allLatencies, 50);
  const p95 = percentile(allLatencies, 95);
  const p99 = percentile(allLatencies, 99);
  const maxLatency = allLatencies.length ? allLatencies[allLatencies.length - 1] : 0;
  const over1000 = allLatencies.filter((l) => l > 1000).length;

  console.log('\n--- Broadcast Results ---');
  console.log(`Clients connected:        ${clients.length}/${opts.clients}`);
  console.log(`Expected per client:      ${opts.deliveries}`);
  console.log(`Total expected receipts:  ${totalExpected}`);
  console.log(`Total received receipts:  ${totalReceived}`);
  console.log(`Missing deliveries:       ${missing}`);
  console.log(`Duplicate deliveries:     ${duplicates}`);
  console.log(`Out-of-order deliveries:  ${outOfOrder}`);
  console.log(`Latency p50 / p95 / p99:  ${p50} ms / ${p95} ms / ${p99} ms`);
  console.log(`Max latency:              ${maxLatency} ms`);
  console.log(`Deliveries > 1000 ms:     ${over1000}`);

  const passed =
    clients.length === opts.clients &&
    totalReceived === totalExpected &&
    missing === 0 &&
    duplicates === 0 &&
    outOfOrder === 0 &&
    over1000 === 0;

  return passed;
}

async function runReconnectTest(opts) {
  const wsBase = toWsBase(opts.url);
  const reconnectCount = 5;
  const startSeq = await fetchHeadSeq(opts.url, opts.matchId);

  console.log(`\n=== Phase 2: ${reconnectCount}-Client Reconnect Replay Test ===`);
  const clients = [];
  for (let i = 0; i < reconnectCount; i += 1) {
    const ws = await openClient(`${wsBase}/ws?matchId=${encodeURIComponent(opts.matchId)}&since=${startSeq}`);
    const state = { id: i, ws, lastSeq: startSeq, seqs: [] };
    ws.onmessage = (e) => {
      const msg = JSON.parse(String(e.data));
      if (msg.type === 'ball') {
        state.seqs.push(msg.seq);
        state.lastSeq = Math.max(state.lastSeq, msg.seq);
      }
    };
    clients.push(state);
  }

  // Wait for 1 live ball, then disconnect
  await new Promise((r) => setTimeout(r, 3000));
  const disconnectCursors = clients.map((c) => {
    c.ws.close();
    return c.lastSeq;
  });
  console.log(`Disconnected ${reconnectCount} clients at cursors: [${disconnectCursors.join(', ')}]`);

  // Allow ~3 balls to be committed while disconnected
  await new Promise((r) => setTimeout(r, 6500));
  const headAfterGap = await fetchHeadSeq(opts.url, opts.matchId);
  console.log(`Match head after disconnect window: ${headAfterGap}`);

  // Reconnect and observe 2 more live balls
  const targetSeq = headAfterGap + 2;
  const reconnected = [];
  for (let i = 0; i < reconnectCount; i += 1) {
    const cursor = disconnectCursors[i];
    const ws = await openClient(`${wsBase}/ws?matchId=${encodeURIComponent(opts.matchId)}&since=${cursor}`);
    const state = { cursor, ws, seqs: [], duplicates: 0, outOfOrder: 0, lastSeen: cursor, seen: new Set() };
    ws.onmessage = (e) => {
      const msg = JSON.parse(String(e.data));
      if (msg.type !== 'ball') return;
      if (state.seen.has(msg.seq)) state.duplicates += 1;
      state.seen.add(msg.seq);
      if (msg.seq <= state.lastSeen) state.outOfOrder += 1;
      state.lastSeen = Math.max(state.lastSeen, msg.seq);
      state.seqs.push(msg.seq);
    };
    reconnected.push(state);
  }

  const deadline = Date.now() + 20000;
  while (Date.now() < deadline) {
    if (reconnected.every((r) => r.lastSeen >= targetSeq)) break;
    await new Promise((r) => setTimeout(r, 250));
  }

  for (const r of reconnected) r.ws.close();

  let missing = 0;
  let duplicates = 0;
  let outOfOrder = 0;
  for (const r of reconnected) {
    duplicates += r.duplicates;
    outOfOrder += r.outOfOrder;
    for (let s = r.cursor + 1; s <= targetSeq; s += 1) {
      if (!r.seen.has(s)) missing += 1;
    }
  }

  console.log('\n--- Reconnect Results ---');
  console.log(`Reconnected clients:      ${reconnected.length}/${reconnectCount}`);
  console.log(`Missing missed/live seqs: ${missing}`);
  console.log(`Duplicate deliveries:     ${duplicates}`);
  console.log(`Out-of-order deliveries:  ${outOfOrder}`);

  return missing === 0 && duplicates === 0 && outOfOrder === 0;
}

async function main() {
  const opts = parseArgs(process.argv);
  const broadcastOk = await runBroadcastLoadTest(opts);
  const reconnectOk = await runReconnectTest(opts);

  if (!broadcastOk || !reconnectOk) {
    console.error('\nLOAD TEST FAILED');
    process.exit(1);
  }
  console.log('\nLOAD TEST PASSED');
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
