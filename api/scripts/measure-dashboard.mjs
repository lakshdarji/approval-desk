// Times GET /api/dashboard, one call after another. Usage: node scripts/measure-dashboard.mjs [address] [password]
const [address = 'http://localhost:8080', password = 'approve-me-123'] = process.argv.slice(2);
const { token } = await (await fetch(`${address}/api/auth/login`, {
  method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: 'maya@birch.example', password }),
})).json();
const times = [];
for (let i = 0; i < 350; i++) {
  const start = performance.now();
  const response = await fetch(`${address}/api/dashboard`, { headers: { Authorization: `Bearer ${token}` } });
  await response.text();
  if (!response.ok) throw new Error(`The API answered ${response.status}`);
  if (i >= 50) times.push(performance.now() - start); // the first 50 calls warm up the JVM
}
times.sort((a, b) => a - b);
console.log(`300 calls: median ${times[150].toFixed(1)} ms, 95th percentile ${times[285].toFixed(1)} ms`);
