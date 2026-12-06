const canvas = document.getElementById('visualizer-canvas');
const ctx = canvas.getContext('2d');
const playBtn = document.getElementById('toggle-demo-play');
const scrubber = document.getElementById('demo-scrubber');
const demoTime = document.getElementById('demo-time');
const presetLabel = document.getElementById('active-preset-label');

const themeNames = {
  fusion: 'High FEST Fusion',
  orbital: 'Orbital Glass 2090',
  solar: 'Solar-Synth Titanium',
  cyber: 'Cyber Telemetry',
  holo: 'Liquid Holo'
};

const vizNames = {
  rotary: 'Solar Rotary',
  plasma: 'Plasma Wave',
  orb: 'Quantum Orb',
  bars: 'Tactical Bars'
};

let currentTheme = 'fusion';
let currentViz = 'rotary';
let isPlaying = true;
let phase = 0;

function readCssVar(name) {
  return getComputedStyle(document.body).getPropertyValue(name).trim() || '#00f0ff';
}

function updateLabel() {
  presetLabel.textContent = `${themeNames[currentTheme]} • ${vizNames[currentViz]}`;
}

document.getElementById('theme-chips').addEventListener('click', (e) => {
  const btn = e.target.closest('[data-theme]');
  if (!btn) return;
  currentTheme = btn.dataset.theme;
  document.body.setAttribute('data-theme', currentTheme);
  document.querySelectorAll('#theme-chips .chip').forEach((c) => c.classList.remove('active'));
  btn.classList.add('active');
  updateLabel();
});

document.getElementById('viz-chips').addEventListener('click', (e) => {
  const btn = e.target.closest('[data-viz]');
  if (!btn) return;
  currentViz = btn.dataset.viz;
  document.querySelectorAll('#viz-chips .chip').forEach((c) => c.classList.remove('active'));
  btn.classList.add('active');
  updateLabel();
});

playBtn.addEventListener('click', () => {
  isPlaying = !isPlaying;
  playBtn.textContent = isPlaying ? '❚❚' : '▶';
});

scrubber.addEventListener('input', () => {
  const totalSec = 225;
  const sec = Math.round((Number(scrubber.value) / 100) * totalSec);
  const mm = String(Math.floor(sec / 60)).padStart(2, '0');
  const ss = String(sec % 60).padStart(2, '0');
  demoTime.textContent = `${mm}:${ss}`;
});

function render() {
  const w = canvas.width;
  const h = canvas.height;
  const primary = readCssVar('--primary');
  const secondary = readCssVar('--secondary');
  const tertiary = readCssVar('--tertiary');
  const progress = Number(scrubber.value) / 100;

  if (isPlaying) phase += 0.045;

  ctx.clearRect(0, 0, w, h);

  if (currentViz === 'rotary') {
    const cx = w / 2;
    const cy = h / 2;
    const r = Math.min(w, h) * 0.34;
    ctx.strokeStyle = 'rgba(255,255,255,0.12)';
    ctx.lineWidth = 10;
    ctx.beginPath();
    ctx.arc(cx, cy, r, 0, Math.PI * 2);
    ctx.stroke();

    const grad = ctx.createLinearGradient(cx - r, cy, cx + r, cy);
    grad.addColorStop(0, primary);
    grad.addColorStop(1, secondary);
    ctx.strokeStyle = grad;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.arc(cx, cy, r, -Math.PI * 0.75, -Math.PI * 0.75 + Math.PI * 1.5 * progress);
    ctx.stroke();

    for (let i = 0; i < 48; i++) {
      const a = (i / 48) * Math.PI * 2 + phase * 0.25;
      const energy = isPlaying ? 0.55 + 0.45 * Math.sin(phase * 2.2 + i * 0.5) : 0.3;
      const inner = r * 0.62;
      const outer = inner + energy * 16;
      ctx.strokeStyle = i % 2 === 0 ? primary : secondary;
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.moveTo(cx + Math.cos(a) * inner, cy + Math.sin(a) * inner);
      ctx.lineTo(cx + Math.cos(a) * outer, cy + Math.sin(a) * outer);
      ctx.stroke();
    }

    ctx.fillStyle = secondary;
    ctx.beginPath();
    ctx.arc(cx, cy, 10, 0, Math.PI * 2);
    ctx.fill();
  } else if (currentViz === 'plasma') {
    const layers = [primary, secondary, tertiary];
    layers.forEach((col, idx) => {
      ctx.strokeStyle = col;
      ctx.lineWidth = 3 - idx * 0.6;
      ctx.beginPath();
      for (let x = 0; x <= w; x += 6) {
        const norm = x / w;
        const amp = (isPlaying ? 36 : 12) * (1 - idx * 0.2);
        const y =
          h / 2 +
          Math.sin(norm * 8 + phase * (1.2 + idx * 0.35)) * amp +
          Math.cos(norm * 14 - phase) * (amp * 0.45);
        if (x === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.stroke();
    });
  } else if (currentViz === 'orb') {
    const cx = w / 2;
    const cy = h / 2;
    [primary, secondary, tertiary].forEach((col, idx) => {
      const pulse = isPlaying ? Math.sin(phase * 2 + idx) * 10 : 0;
      ctx.strokeStyle = col;
      ctx.lineWidth = 3;
      ctx.beginPath();
      ctx.arc(cx, cy, 34 + idx * 24 + pulse, 0, Math.PI * 2);
      ctx.stroke();
    });
    ctx.fillStyle = primary;
    ctx.beginPath();
    ctx.arc(cx, cy, 18, 0, Math.PI * 2);
    ctx.fill();
  } else {
    const bars = 28;
    const gap = 6;
    const barW = (w - 40 - gap * (bars - 1)) / bars;
    for (let i = 0; i < bars; i++) {
      const level = isPlaying
        ? 0.25 + 0.72 * Math.abs(Math.sin(phase * 2.1 + i * 0.42))
        : 0.22;
      const bh = level * (h - 44);
      const x = 20 + i * (barW + gap);
      const y = h - 22 - bh;
      const grad = ctx.createLinearGradient(x, y, x, h - 22);
      grad.addColorStop(0, primary);
      grad.addColorStop(1, secondary);
      ctx.fillStyle = grad;
      ctx.fillRect(x, y, barW, bh);
    }
  }

  requestAnimationFrame(render);
}

updateLabel();
render();
