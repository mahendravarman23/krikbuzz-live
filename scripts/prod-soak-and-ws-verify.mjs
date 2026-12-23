#!/usr/bin/env node
/**
 * Production 50-client WebSocket & AI commentary soak verification script.
 * Usage:
 *   node scripts/prod-soak-and-ws-verify.mjs --url https://your-backend.up.railway.app --clients 50 --deliveries 20 --soakSeconds 900
 */

function parseArg(name, fallback) {
  const idx = process.argv.indexOf(`--${name}`);
  return idx !== -1 && process.argv[idx + 1] ? process.argv[idx + 1] : fallback;
}

const baseUrl = parseArg('url', 'http://localhost:8080').replace(/\/+$/, '');
const clientCount = Number(parseArg('clients', '50'));
const targetDeliveries = Number(parseArg('deliveries', '20'));
const soakSeconds = Number(parseArg('soakSeconds', '60'));

const wsBase = baseUrl.startsWith('https://')
  ? 'wss://' + baseUrl.slice('https://'.length)
  : 'ws://' + baseUrl.replace(/^http:\/\//, '');

const health = await fetch(`${baseUrl}/api/health`);
if (!health.ok) {
  throw new Error(`Health check failed: ${health.status}`);
}
console.log(`HEALTH_OK: ${baseUrl}/api/health`);

const detail = await (await fetch(`${baseUrl}/api/matches/demo`)).json();
const startSeq = detail.lastSeq || 0;
const targetEndSeq = startSeq + targetDeliveries;
const wsUrl = `${wsBase}/ws?matchId=demo&since=${startSeq}`;

const perClient = Array.from({ length: clientCount }, () => []);
const latencies = [];
let duplicates = 0;
let outOfOrder = 0;

const sockets = await Promise.all(
  Array.from({ length: clientCount }, (_, idx) =>
    new Promise((resolve, reject) => {
      const ws = new WebSocket(wsUrl);
      const seen = new Set();
      let lastSeq = startSeq;
      ws.addEventListener('message', (ev) => {
        const recvMs = Date.now();
        try {
          const msg = JSON.parse(ev.data);
          if (msg.type === 'ball') {
            if (seen.has(msg.seq)) {
              duplicates++;
              return;
            }
            seen.add(msg.seq);
            if (msg.seq <= lastSeq) outOfOrder++;
            lastSeq = msg.seq;
            perClient[idx].push(msg.seq);
            const createdMs = Date.parse(msg.createdAt);
            if (!Number.isNaN(createdMs)) {
              latencies.push(Math.max(0, recvMs - createdMs));
            }
          }
        } catch {
          // ignore
        }
      });
      const t = setTimeout(() => reject(new Error(`Client ${idx} open timeout`)), 10000);
      ws.addEventListener('open', () => { clearTimeout(t); resolve(ws); });
      ws.addEventListener('error', () => { clearTimeout(t); reject(new Error(`Client ${idx} error`)); });
    }),
  ),
);

console.log(`WS_CONNECTED: ${sockets.length}/${clientCount} at ${wsUrl}`);

const deadline = Date.now() + Math.max(targetDeliveries * 3500, soakSeconds * 1000);
while (Date.now() < deadline) {
  const reached = perClient.every(
    (arr) => arr.length >= targetDeliveries && arr[arr.length - 1] >= targetEndSeq,
  );
  if (reached && Date.now() >= deadline - Math.max(0, targetDeliveries * 3500 - soakSeconds * 1000)) {
    break;
  }
  await new Promise((r) => setTimeout(r, 1000));
}

for (const ws of sockets) ws.close();

const receivedCount = perClient.reduce(
  (sum, arr) => sum + arr.filter((s) => s > startSeq && s <= targetEndSeq).length,
  0,
);
const expectedCount = clientCount * targetDeliveries;
latencies.sort((a, b) => a - b);
const pct = (p) =>
  latencies.length
    ? latencies[Math.min(latencies.length - 1, Math.floor((p / 100) * latencies.length))]
    : 0;

console.log(
  `WS_LOAD_RESULT: expected=${expectedCount}, received=${receivedCount}, missing=${expectedCount - receivedCount}, duplicates=${duplicates}, outOfOrder=${outOfOrder}, p50Ms=${pct(50)}, p95Ms=${pct(95)}, p99Ms=${pct(99)}, maxMs=${pct(100)}`,
);

const replay = await (await fetch(`${baseUrl}/api/matches/demo/balls?since=${startSeq}`)).json();
const balls = replay.balls || [];
const ready = balls.filter((b) => b.commentaryStatus === 'READY').length;
const pending = balls.filter((b) => b.commentaryStatus === 'PENDING').length;
const failed = balls.filter((b) => b.commentaryStatus === 'FAILED').length;
console.log(`AI_COMMENTARY_SOAK: balls=${balls.length}, ready=${ready}, pending=${pending}, failed=${failed}`);
