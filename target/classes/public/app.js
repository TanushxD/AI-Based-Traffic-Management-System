const fmtPct = (x) => `${(x * 100).toFixed(1)}%`;

let vehiclesChart, waitChart;
let lastIntersections = [];

async function fetchJson(url) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`${url} -> ${r.status}`);
  return r.json();
}

async function postJson(url, body) {
  const r = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body || {}) });
  if (!r.ok) throw new Error(`${url} -> ${r.status}`);
  return r.json();
}

function statusBadge(running) {
  return running ? '<span class="badge green">RUNNING</span>' : '<span class="badge red">STOPPED</span>';
}

function congestionBadge(level) {
  const l = (level || '').toLowerCase();
  if (l.includes('high')) return '<span class="badge red">High</span>';
  if (l.includes('moderate')) return '<span class="badge yellow">Moderate</span>';
  return '<span class="badge green">Free</span>';
}

function renderKPIs(status, metrics) {
  document.getElementById('kpiStatus').innerHTML = statusBadge(status.running);
  document.getElementById('kpiIntersections').textContent = `${status.controlledIntersections}/${status.totalIntersections}`;
  document.getElementById('kpiSensors').textContent = status.activeSensors ?? '0';
  document.getElementById('kpiVehicles').textContent = metrics.totalVehiclesInSystem ?? '0';
  document.getElementById('kpiAvgWait').textContent = (metrics.averageWaitTime || 0).toFixed(1);
  document.getElementById('kpiEfficiency').textContent = fmtPct(metrics.systemEfficiency || 0);
}

function renderIntersectionsTable(list) {
  lastIntersections = list;
  const tbody = document.getElementById('intersectionsBody');
  tbody.innerHTML = '';
  for (const it of list) {
    const lights = Object.entries(it.lights || {})
      .map(([d, s]) => `${d}: ${s}`)
      .join('<br/>');
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td>${it.id}</td>
      <td>${it.name}</td>
      <td>${it.type}</td>
      <td>${it.priority}</td>
      <td>${it.totalVehicles}</td>
      <td>${(it.avgWaitTime || 0).toFixed(1)}</td>
      <td>${congestionBadge(it.congestion)}</td>
      <td>${lights}</td>
    `;
    tbody.appendChild(tr);
  }
}

function renderCharts(list) {
  const labels = list.map(x => x.id);
  const vehicles = list.map(x => x.totalVehicles);
  const waits = list.map(x => +(x.avgWaitTime || 0).toFixed(1));

  const ctx1 = document.getElementById('vehiclesChart');
  const ctx2 = document.getElementById('waitChart');

  if (vehiclesChart) vehiclesChart.destroy();
  if (waitChart) waitChart.destroy();

  vehiclesChart = new Chart(ctx1, {
    type: 'bar',
    data: { labels, datasets: [{ label: 'Vehicles', data: vehicles, backgroundColor: '#60a5fa' }] },
    options: { responsive: true, scales: { y: { beginAtZero: true } } }
  });

  waitChart = new Chart(ctx2, {
    type: 'bar',
    data: { labels, datasets: [{ label: 'Avg Wait (s)', data: waits, backgroundColor: '#f59e0b' }] },
    options: { responsive: true, scales: { y: { beginAtZero: true } } }
  });
}

function setTheme(dark) {
  const root = document.documentElement;
  if (dark) root.classList.add('dark'); else root.classList.remove('dark');
  localStorage.setItem('theme', dark ? 'dark' : 'light');
}

function toggleTheme() {
  const isDark = document.documentElement.classList.contains('dark');
  setTheme(!isDark);
}

async function refresh() {
  const [status, metrics, intersections] = await Promise.all([
    fetchJson('/api/status'),
    fetchJson('/api/metrics'),
    fetchJson('/api/intersections'),
  ]);
  renderKPIs(status, metrics);
  renderIntersectionsTable(intersections);
  renderCharts(intersections);
  // populate modal intersection select
  const sel = document.getElementById('emgIntersection');
  sel.innerHTML = '';
  intersections.forEach(it => {
    const opt = document.createElement('option');
    opt.value = it.id; opt.textContent = `${it.id} — ${it.name}`;
    sel.appendChild(opt);
  });
}

function showModal() {
  document.getElementById('emergencyModal').classList.add('show');
}
function hideModal() {
  document.getElementById('emergencyModal').classList.remove('show');
}

window.addEventListener('load', () => {
  // theme
  setTheme(localStorage.getItem('theme') === 'dark');
  document.getElementById('themeToggle').addEventListener('click', toggleTheme);

  // actions
  document.getElementById('refreshBtn').addEventListener('click', (e) => { e.preventDefault(); refresh(); });
  document.getElementById('addTrafficBtn').addEventListener('click', async () => { await postJson('/api/traffic/random', { count: 12 }); refresh(); });
  document.getElementById('simulateBtn').addEventListener('click', async () => { await postJson('/api/simulate', { steps: 6 }); refresh(); });
  document.getElementById('emergencyBtn').addEventListener('click', () => { showModal(); });
  document.getElementById('modalClose').addEventListener('click', () => { hideModal(); });
  document.getElementById('emgSubmit').addEventListener('click', async () => {
    const intersectionId = document.getElementById('emgIntersection').value;
    const direction = document.getElementById('emgDirection').value;
    const type = document.getElementById('emgType').value;
    await postJson('/api/traffic/emergency', { intersectionId, direction, type });
    hideModal();
    refresh();
  });

  refresh();
  setInterval(refresh, 3000);
});
