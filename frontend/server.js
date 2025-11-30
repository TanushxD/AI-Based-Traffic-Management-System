'use strict';
const express = require('express');
const path = require('path');

const app = express();
app.use(express.json());

const pubDir = path.join(__dirname, 'public');
app.use(express.static(pubDir));

const directions = ['NORTH', 'SOUTH', 'EAST', 'WEST'];

function makeLights(greenDir) {
  const obj = { NORTH: 'Red', SOUTH: 'Red', EAST: 'Red', WEST: 'Red' };
  if (greenDir && obj.hasOwnProperty(greenDir)) obj[greenDir] = 'Green';
  return obj;
}

let intersections = [
  { id: 'INT001', name: 'Main St & Oak Ave', type: 'Standard', priority: 8, totalVehicles: 14, avgWaitTime: 22.4, congestion: 'Moderate', lights: makeLights('SOUTH') },
  { id: 'INT002', name: 'Broadway & 5th St', type: 'Standard', priority: 7, totalVehicles: 9,  avgWaitTime: 18.7, congestion: 'Free Flow', lights: makeLights('EAST') },
  { id: 'INT003', name: 'Park Ave & Center St', type: 'Hospital Zone', priority: 9, totalVehicles: 17, avgWaitTime: 28.9, congestion: 'High', lights: makeLights('NORTH') },
  { id: 'INT004', name: 'Highway 101 & Industrial Blvd', type: 'Highway Interchange', priority: 6, totalVehicles: 12, avgWaitTime: 16.2, congestion: 'Moderate', lights: makeLights('WEST') }
];

function pick(arr) { return arr[Math.floor(Math.random() * arr.length)]; }
function clamp(n, min, max) { return Math.max(min, Math.min(max, n)); }
function rand(min, max) { return Math.random() * (max - min) + min; }

function computeMetrics() {
  const totalVehiclesInSystem = intersections.reduce((a, x) => a + (x.totalVehicles || 0), 0);
  const avgWait = intersections.length ? intersections.reduce((a, x) => a + (x.avgWaitTime || 0), 0) / intersections.length : 0;
  const systemEfficiency = clamp(0.95 - avgWait / 300 + Math.random() * 0.05, 0.55, 0.99);
  return {
    totalVehiclesInSystem,
    averageWaitTime: +avgWait.toFixed(1),
    systemEfficiency: +systemEfficiency.toFixed(3),
  };
}

app.get('/api/status', (req, res) => {
  res.json({
    systemName: 'AI Traffic Management (Mock)',
    version: '1.0',
    running: true,
    totalIntersections: intersections.length,
    controlledIntersections: intersections.length,
    activeSensors: 32,
    monitoringActive: true,
  });
});

app.get('/api/metrics', (req, res) => {
  res.json(computeMetrics());
});

app.get('/api/intersections', (req, res) => {
  res.json(intersections);
});

app.post('/api/traffic/random', (req, res) => {
  const body = req.body || {};
  const count = clamp(Number(body.count) || 10, 1, 100);
  for (let i = 0; i < count; i++) {
    const it = pick(intersections);
    it.totalVehicles += 1;
    it.avgWaitTime = clamp(it.avgWaitTime + rand(0.2, 2.2), 0, 180);
    if (Math.random() < 0.25) {
      const dir = pick(directions);
      directions.forEach(d => it.lights[d] = d === dir ? 'Green' : (Math.random() < 0.15 ? 'Yellow' : 'Red'));
    }
  }
  res.json({ status: 'ok', added: count });
});

app.post('/api/traffic/emergency', (req, res) => {
  const body = req.body || {};
  const intersectionId = String(body.intersectionId || 'INT001').toUpperCase();
  const direction = String(body.direction || 'NORTH').toUpperCase();
  const type = String(body.type || 'AMBULANCE').toUpperCase();
  const it = intersections.find(x => x.id === intersectionId) || intersections[0];
  directions.forEach(d => it.lights[d] = d === direction ? 'Green' : 'Red');
  it.avgWaitTime = clamp(it.avgWaitTime - 4, 0, 180);
  res.json({ status: 'ok', vehicleId: 'EMG' + (Date.now() % 100000), intersectionId: it.id, type });
});

app.post('/api/simulate', (req, res) => {
  const body = req.body || {};
  const steps = clamp(Number(body.steps) || 6, 1, 120);
  for (let s = 0; s < steps; s++) {
    intersections.forEach(it => {
      const passed = Math.floor(Math.random() * Math.min(3, it.totalVehicles));
      it.totalVehicles = clamp(it.totalVehicles - passed, 0, 100000);
      it.avgWaitTime = clamp(it.avgWaitTime + rand(-1.2, 1.2), 0, 180);
      if (Math.random() < 0.35) {
        const gd = pick(directions);
        directions.forEach(d => it.lights[d] = d === gd ? 'Green' : (Math.random() < 0.1 ? 'Yellow' : 'Red'));
      }
    });
  }
  res.json({ status: 'ok', steps });
});

// Fallback to SPA
app.get('*', (req, res) => {
  res.sendFile(path.join(pubDir, 'index.html'));
});

const PORT = process.env.PORT || 3000;
app.listen(PORT, () => {
  console.log(`\nFrontend server listening on http://localhost:${PORT}`);
});
