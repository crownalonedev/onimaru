import * as THREE from 'three';
import { OrbitControls } from './three/OrbitControls.js';

/* Colors go through untouched, as in the game. */
THREE.ColorManagement.enabled = false;
const $ = id => document.getElementById(id);
const V = (a, i = 0) => new THREE.Vector3(a[i], a[i + 1], a[i + 2]);

/* ---------- what the game does with a move ---------- */
const pose = a => ({ at: V(a), turn: new THREE.Quaternion(a[3], a[4], a[5], a[6]), size: V(a, 7) });
const HALF = new THREE.Vector3(-.5, -.5, -.5);
const corner = p => HALF.clone().multiply(p.size).applyQuaternion(p.turn);

/** The game glides places and sizes in straight lines and turns the shortest way. It hangs blocks from their corner. */
function between(a, b, part, block) {
  const turn = a.turn.clone().slerp(b.turn, part), size = a.size.clone().lerp(b.size, part), at = a.at.clone().lerp(b.at, part);
  if (block) at.add(corner(a).lerp(corner(b), part)).sub(corner({ size, turn }));
  return { at, turn, size };
}

function played(lane, tick) {
  let now = lane.first;
  for (const m of lane.moves) {
    if (m.at > tick) break;
    now = tick >= m.at + m.ticks ? m.to : between(now, m.to, (tick - m.at) / m.ticks, lane.block);
  }
  return now;
}

const shownAt = (lane, tick) => { let now = -1; for (const s of lane.shows) if (s.at <= tick) now = s.look; return now; };

/* ---------- what things look like ---------- */
const VERTEX = `attribute vec3 tint; varying vec2 vUv; varying vec3 vTint, vNormal2;
void main() { vUv = uv; vTint = tint; vNormal2 = mat3(modelMatrix) * normal; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.); }`;
/* The two lamps of the game, always at the same spots in the sky. */
const FRAGMENT = `uniform sampler2D map; uniform bool lit; varying vec2 vUv; varying vec3 vTint, vNormal2;
void main() { vec4 c = texture2D(map, vUv); if (c.a < .1) discard; vec3 n = normalize(vNormal2);
  float light = lit ? min(1., .4 + .6 * (max(0., dot(n, normalize(vec3(.2, 1., -.7)))) + max(0., dot(n, normalize(vec3(-.2, 1., .7)))))) : 1.;
  gl_FragColor = vec4(c.rgb * vTint * light, c.a); }`;

const material = (map, lit) => new THREE.ShaderMaterial({ vertexShader: VERTEX, fragmentShader: FRAGMENT, uniforms: { map: { value: map }, lit: { value: lit } }, transparent: true });
const rgb = n => [(n >> 16 & 255) / 255, (n >> 8 & 255) / 255, (n & 255) / 255];

function geometry(at, uv, tint) {
  const g = new THREE.BufferGeometry(), normals = [], tints = [], order = [];
  for (let q = 0; q < at.length / 12; q++) {
    const a = V(at, q * 12), n = V(at, q * 12 + 3).sub(a).cross(V(at, q * 12 + 6).sub(a)).normalize(), c = rgb(tint[q]);
    for (let i = 0; i < 4; i++) { normals.push(n.x, n.y, n.z); tints.push(...c); }
    order.push(q * 4, q * 4 + 1, q * 4 + 2, q * 4, q * 4 + 2, q * 4 + 3);
  }
  g.setAttribute('position', new THREE.Float32BufferAttribute(at, 3));
  g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
  g.setAttribute('normal', new THREE.Float32BufferAttribute(normals, 3));
  g.setAttribute('tint', new THREE.Float32BufferAttribute(tints, 3));
  g.setIndex(order);
  return g;
}

function look(l, textures) {
  const group = new THREE.Group();
  const [x, y] = l.least, [X, Y] = l.most;
  if (l.words !== undefined) group.add(new THREE.Mesh(geometry([x, Y, 0, x, y, 0, X, y, 0, X, Y, 0], [0, 0, 0, 1, 1, 1, 1, 0], [0xFFFFFF]), material(textures[l.words], false)));
  for (const p of l.parts) group.add(new THREE.Mesh(geometry(p.at, p.uv, p.tint), material(textures[p.texture], true)));
  /* A pink box for what can't be drawn. */
  if (!group.children.length) group.add(new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.BoxGeometry(1, 1, 1)), new THREE.LineBasicMaterial({ color: 0xF800F8 })));
  return group;
}

/** Always the same numbers for the same particles, so a tick always looks the same. */
function dice(seed) { return () => { seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }; }
/* How the game moves its common particles: size, friction, fall, how much of the given speed they take, how much they wander by themselves, how many ticks they live, and their color. The rest get the usual numbers. */
const some = (a, b) => roll => a + roll() * b, share = (n, a, b, more = 0) => roll => n / (roll() * a + b) + more, gray = (a, b) => roll => { const n = a + roll() * b; return [n, n, n]; };
const KINDS = {
  crit: { size: .75, friction: .7, fall: .5, push: .4, wander: .1, life: share(6, .8, .6), tone: gray(.6, .3) },
  firework: { size: .75, friction: .91, fall: .1, life: some(48, 12), fade: true },
  totem_of_undying: { size: .75, friction: .6, fall: 1.25, life: some(60, 12), fade: true, tone: roll => roll() < .25 ? [.6 + roll() * .2, .6 + roll() * .3, roll() * .2] : [.1 + roll() * .2, .4 + roll() * .3, roll() * .2] },
  end_rod: { size: .75, friction: .91, fall: .0125, life: some(60, 12), fade: true },
  poof: { size: 2.2, friction: .9, fall: -.1, wander: .3, life: share(16, .8, .2, 2), tone: gray(.7, .3) },
  flame: { friction: .96, wander: .01, life: share(8, .8, .2, 4) },
  smoke: { size: .75, friction: .96, fall: -.1, wander: .1, life: share(8, .8, .2), tone: gray(0, .3) },
  dust: { size: .75, friction: .96, push: .1, wander: .1, life: share(8, .8, .2) },
  heart: { size: 1.5, friction: .86, push: 0, wander: .01, life: () => 16, lift: .1 },
  cherry_leaves: { full: .13, friction: 1, push: 0, fall: .019, wander: .08, life: () => 300, one: true },
  sweep_attack: { full: 2, push: 0, life: () => 4, tone: gray(.4, .6) },
};
Object.assign(KINDS, { enchanted_hit: KINDS.crit, soul_fire_flame: KINDS.flame, small_flame: { ...KINDS.flame, size: .5 }, large_smoke: { ...KINDS.smoke, size: 1.9 }, angry_villager: KINDS.heart });
const USUAL = { friction: .98, wander: .1, life: share(4, .9, .1) };
const bell = roll => Math.sqrt(-2 * Math.log(1 - roll())) * Math.cos(2 * Math.PI * roll());

class Film {
  constructor(data, textures) {
    Object.assign(this, data);
    this.scene = new THREE.Scene();
    for (const lane of data.lanes) {
      lane.first = pose(lane.first);
      lane.moves.forEach(m => m.to = pose(m.to));
      lane.group = new THREE.Group();
      lane.looks = new Map();
      for (const s of lane.shows) if (s.look >= 0 && !lane.looks.has(s.look)) { const g = look(data.looks[s.look], textures); lane.looks.set(s.look, g); lane.group.add(g); }
      this.scene.add(lane.group);
    }
    this.sprites = [];
    data.bursts.forEach((b, i) => {
      if (!b.sprites.length) return;
      const roll = dice(i * 7919 + b.at), kind = { size: 1, fall: 0, push: 1, wander: 0, lift: 0, ...KINDS[b.type.replace('minecraft:', '')] ?? USUAL };
      for (let k = 0; k < Math.min(b.count, 400); k++) {
        const tone = kind.tone?.(roll) ?? [1, 1, 1], m = new THREE.SpriteMaterial({ map: textures[b.sprites[0]], transparent: true, alphaTest: .05, color: b.color ?? new THREE.Color(...tone) }), s = new THREE.Sprite(m);
        const at = V(b.position).add(new THREE.Vector3(bell(roll), bell(roll), bell(roll)).multiply(V(b.spread)));
        const go = new THREE.Vector3(bell(roll), bell(roll), bell(roll)).multiplyScalar(b.speed * kind.push).add(new THREE.Vector3(roll() - .5, roll() - .5, roll() - .5).multiplyScalar(.36 * kind.wander));
        go.y += .1 * kind.wander + kind.lift;
        const life = Math.max(1, Math.floor(kind.life(roll) * (b.type.endsWith('dust') ? b.size : 1))), path = [at.clone()];
        for (let t = 0; t < life; t++) { go.y -= .04 * kind.fall; const next = path.at(-1).clone().add(go); if (kind.one && next.y < .02) break; if (next.y < .02 && b.position[1] >= 0) { next.y = .02; go.x *= .7; go.z *= .7; go.y = 0; } go.multiplyScalar(kind.friction ?? .98); path.push(next); }
        this.sprites.push({ s, path, life: Math.min(life, path.length - 1), one: kind.one ? Math.floor(roll() * b.sprites.length) : -1, from: b.at, fade: kind.fade, size: kind.full ?? .2 * (roll() * .5 + .5) * 2 * kind.size * b.size, pictures: b.sprites.map(t => textures[t]) });
        this.scene.add(s);
      }
    });
  }

  /** Puts everything where it is at this tick, for someone looking from this camera. */
  show(tick, camera) {
    camera.updateMatrixWorld();
    const face = camera.getWorldQuaternion(new THREE.Quaternion()), e = new THREE.Euler().setFromQuaternion(face, 'YXZ'), upright = new THREE.Quaternion().setFromEuler(new THREE.Euler(0, e.y, 0));
    for (const lane of this.lanes) {
      const now = shownAt(lane, tick), p = played(lane, tick);
      lane.group.visible = now >= 0;
      lane.looks.forEach((g, i) => g.visible = i === now);
      lane.group.position.copy(p.at);
      lane.group.scale.copy(p.size).max(new THREE.Vector3(1e-4, 1e-4, 1e-4));
      lane.group.quaternion.copy(p.turn);
      if (lane.facing !== 'FIXED') lane.group.quaternion.premultiply(lane.facing === 'PLAYER' ? face : upright);
    }
    for (const p of this.sprites) {
      const age = tick - p.from;
      p.s.visible = age >= 0 && age < p.life;
      if (!p.s.visible) continue;
      const n = Math.floor(age);
      p.s.position.copy(p.path[n]).lerp(p.path[Math.min(p.life, n + 1)], age - n);
      p.s.scale.setScalar(p.size);
      p.s.material.opacity = p.fade && age > p.life / 2 ? 1 - (age - p.life / 2) / p.life : 1;
      p.s.material.map = p.one >= 0 ? p.pictures[p.one] : p.pictures[Math.min(p.pictures.length - 1, Math.floor(age / p.life * p.pictures.length))];
    }
  }
}

async function load(name) {
  const answer = await fetch('scene?name=' + encodeURIComponent(name)), data = await answer.json();
  if (data.problems) throw new Error(data.problems.join('\n'));
  const loader = new THREE.TextureLoader();
  /* Sprites are drawn from the bottom up, unlike everything else here. */
  const sprites = new Set(data.bursts.flatMap(b => b.sprites));
  const textures = await Promise.all(data.textures.map(async (t, i) => { const x = await loader.loadAsync(t); x.magFilter = x.minFilter = THREE.NearestFilter; x.generateMipmaps = false; x.flipY = sprites.has(i); return x; }));
  return new Film(data, textures);
}

const renderer = canvas => { const r = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true, preserveDrawingBuffer: true }); r.outputColorSpace = THREE.LinearSRGBColorSpace; r.setClearColor(0, 0); return r; };

/* ---------- one picture with chosen ticks from three sides ---------- */
const SIDES = [
  { name: 'Front', from: [0, 0, 1], up: [0, 1, 0], across: 0, high: 1 },
  { name: 'Side', note: 'front is on the left', from: [1, 0, 0], up: [0, 1, 0], across: 2, high: 1 },
  { name: 'Top', note: 'front is at the bottom', from: [0, 1, 0], up: [0, 0, -1], across: 0, high: 2 }];

async function shoot(name, ticks, cell) {
  const film = await load(name), [ax, ay, az, bx, by, bz] = film.frame, least = [ax, ay, az], most = [bx, by, bz], pad = .25;
  const middle = least.map((a, i) => (a + most[i]) / 2), room = Math.max(...most.map((b, i) => b - least[i])) + pad * 2, scale = cell / room;
  middle[1] = least[1] - pad + room / 2;
  const left = 74, head = 104, gap = 6, row = 8, columns = Math.min(row, ticks.length), rows = Math.ceil(ticks.length / row), band = 3 * (cell + gap) + 74;
  const wide = left + columns * (cell + gap) + 14, high = head + rows * band - 30, down = i => head + Math.floor(i / row) * band, over = i => left + i % row * (cell + gap);
  const sheet = document.createElement('canvas'), gl = document.createElement('canvas'), r = renderer(gl), c = sheet.getContext('2d');
  sheet.width = wide; sheet.height = high;
  r.setSize(cell, cell, false);
  c.fillStyle = '#FAF5EA'; c.fillRect(0, 0, wide, high);
  c.fillStyle = '#0D0A09'; c.font = '600 24px system-ui, sans-serif'; c.fillText(film.name, 16, 36);
  const badge = 'Not verified against the real game yet';
  c.font = '600 15px system-ui, sans-serif';
  const w = c.measureText(badge).width;
  if (wide > w + 260) { c.fillStyle = '#FFD23F'; c.fillRect(wide - w - 38, 15, w + 24, 28); c.fillStyle = '#231A00'; c.fillText(badge, wide - w - 26, 34); } else { c.fillStyle = '#231A00'; c.fillText(badge, 16, 60); }
  c.fillStyle = '#6B6155'; c.font = '14px system-ui, sans-serif'; c.fillText(film.length + ' ticks, Minecraft ' + film.version + '. Every square is one block.', 16, wide > w + 260 ? 58 : 78);
  const camera = new THREE.OrthographicCamera(-room / 2, room / 2, room / 2, -room / 2, .01, 400);
  ticks.forEach((tick, i) => {
    const x = over(i), top = down(i), beat = film.beats.filter(b => b.at === tick).map(b => b.name).join(', ');
    c.fillStyle = '#0D0A09'; c.font = '600 16px system-ui, sans-serif'; c.fillText('Tick ' + tick, x + 2, top - 10);
    const wideTick = c.measureText('Tick ' + tick).width;
    c.fillStyle = '#B81404'; c.font = '14px system-ui, sans-serif'; c.fillText(beat, x + wideTick + 10, top - 10, Math.max(10, cell - wideTick - 12));
    SIDES.forEach((side, k) => {
      const y = top + k * (cell + gap);
      c.fillStyle = '#2A2D33'; c.fillRect(x, y, cell, cell);
      c.save(); c.beginPath(); c.rect(x, y, cell, cell); c.clip();
      c.strokeStyle = '#3C4048'; c.lineWidth = 1;
      const flipX = side.name === 'Side' ? -1 : 1, flipY = side.name === 'Top' ? -1 : 1, X = v => x + cell / 2 + (v - middle[side.across]) * scale * flipX, Y = v => y + cell / 2 - (v - middle[side.high]) * scale * flipY;
      for (let n = -40; n <= 40; n++) { c.beginPath(); c.moveTo(X(n), y); c.lineTo(X(n), y + cell); c.moveTo(x, Y(n)); c.lineTo(x + cell, Y(n)); c.stroke(); }
      camera.position.set(...middle).addScaledVector(V(side.from), 100); camera.up.set(...side.up); camera.lookAt(...middle);
      film.show(tick, camera);
      r.render(film.scene, camera);
      if (side.high === 1) { c.fillStyle = '#6A944855'; c.fillRect(x, Y(0), cell, cell); c.fillStyle = '#8FBF63'; c.fillRect(x, Y(0), cell, 2); }
      c.drawImage(gl, x, y);
      c.restore();
    });
  });
  for (let n = 0; n < rows; n++) SIDES.forEach((side, k) => {
    const y = down(n * row) + k * (cell + gap);
    c.save(); c.translate(26, y + cell / 2); c.rotate(-Math.PI / 2); c.textAlign = 'center';
    c.fillStyle = '#0D0A09'; c.font = '600 17px system-ui, sans-serif'; c.fillText(side.name, 0, 0);
    if (side.note) { c.fillStyle = '#6B6155'; c.font = '13px system-ui, sans-serif'; c.fillText(side.note, 0, 21); }
    c.restore();
  });
  // What starts in this tick, or since the tick before it in the picture.
  const all = film.noises.concat(film.bursts), at = n => [...new Set(all.filter(s => s.at === n).map(s => s.type))].join(', ');
  const since = (from, to) => [...new Set(all.map(s => s.at))].filter(n => n > from && n < to).sort((a, b) => a - b).slice(-2).map(n => 'at ' + n + ': ' + at(n)).join('; ');
  c.font = '13px system-ui, sans-serif'; c.fillStyle = '#6B6155';
  for (let n = 0; n < rows; n++) c.fillText('Starts', 14, down(n * row) + band - 56, 56);
  ticks.forEach((t, i) => {
    const between = i ? since(ticks[i - 1], t) : since(-1, t), words = at(t) || (between ? '(' + between + ')' : '-');
    let short = words; while (short.length > 4 && c.measureText(short).width > (cell - 4) * 1.35) short = short.slice(0, -4) + '...';
    c.fillText(short, over(i) + 2, down(i) + band - 56, cell - 4);
  });
  return sheet;
}

/* ---------- the page ---------- */
async function page() {
  const canvas = $('stage'), r = renderer(canvas), camera = new THREE.PerspectiveCamera(70, 1, .05, 200), controls = new OrbitControls(camera, canvas);
  const grid = new THREE.GridHelper(48, 48, 0x5A606B, 0x40444D), ground = new THREE.Mesh(new THREE.PlaneGeometry(48, 48).rotateX(-Math.PI / 2), new THREE.MeshBasicMaterial({ color: 0x33373E, polygonOffset: true, polygonOffsetFactor: 2, polygonOffsetUnits: 2 }));
  let film, tick = 0, playing = true, speed = 1, last = 0, stamp = '';

  const view = name => {
    const [ax, ay, az, bx, by, bz] = film.frame, middle = new THREE.Vector3((ax + bx) / 2, (ay + by) / 2, (az + bz) / 2), far = Math.max(bx - ax, by - ay, bz - az) * .85 + 1;
    if (name === 'player') { camera.position.set(0, 1.62, film.distance); controls.target.set(0, film.distance > 4 ? 1.62 + film.distance * .12 : Math.min(1.2, middle.y), 0); }
    else { controls.target.copy(middle); camera.position.copy(middle).add(V({ front: [0, 0, far], side: [far, 0, 0], top: [0, far, .001] }[name])); }
    controls.update();
    document.querySelectorAll('[data-view]').forEach(b => b.setAttribute('aria-pressed', b.dataset.view === name));
  };
  controls.addEventListener('start', () => document.querySelectorAll('[data-view]').forEach(b => b.setAttribute('aria-pressed', false)));

  const percent = t => t / film.length * 100 + '%';
  function draw() {
    $('names').replaceChildren(); $('rows').replaceChildren();
    const row = (name, ...parts) => { const p = document.createElement('p'), d = document.createElement('div'); p.textContent = p.title = name; d.className = 'row'; d.append(...parts); $('names').append(p); $('rows').append(d); };
    const mark = (kind, at, words, title) => { const m = document.createElement(kind); m.style.left = percent(at); if (words) { m.textContent = words; if (at > film.length * .85) m.className = 'left'; } m.title = title ?? 'Tick ' + at; return m; };
    if (film.beats.length) row('Moments', ...film.beats.map(b => mark('span', b.at, b.name)));
    for (const lane of film.lanes) {
      const bars = lane.shows.flatMap((s, i) => { if (s.look < 0) return []; const b = mark('b', s.at); b.style.width = percent((lane.shows[i + 1]?.at ?? film.length) - s.at); return [b]; });
      row(lane.name, ...bars, ...lane.keys.map(k => mark('i', k)));
    }
    if (film.noises.length) row('Sounds', ...film.noises.map(n => mark('u', n.at, '', n.type + ', tick ' + n.at)));
    if (film.bursts.length) row('Particles', ...film.bursts.map(n => mark('u', n.at, '', n.type + ', tick ' + n.at)));
    const list = (title, lines, kind) => { if (!lines.length) return []; const h = document.createElement('h2'), u = document.createElement('ul'); h.textContent = title; u.className = kind; u.append(...lines.map(l => { const li = document.createElement('li'); li.textContent = l; return li; })); return [h, u]; };
    const good = document.createElement('p'); good.className = 'good'; good.textContent = 'Nothing to fix in the numbers.';
    $('review').replaceChildren(...(film.fix.length ? list('To fix', film.fix, 'fix') : [good]), ...list('To look at', film.look, ''), ...list("Can't be shown", film.notes, 'quiet'), ...list('Numbers', film.facts, 'quiet'));
    $('scrub').max = film.length;
  }

  function sounds(from, to) {
    if (!$('loud').checked) return;
    for (const n of film.noises) if (n.at >= from && n.at < to) { const a = new Audio('sound?type=' + encodeURIComponent(n.type)); a.volume = Math.min(1, n.volume); a.preservesPitch = false; a.playbackRate = n.pitch; a.play().catch(() => { }); }
  }
  const play = on => { if (on && tick >= film.length) tick = 0; playing = on; $('play').textContent = on ? 'Pause' : 'Play'; };
  const seek = to => { tick = Math.max(0, Math.min(film.length, to)); };
  async function open(name, keep) {
    try {
      const next = await load(name), first = !film;
      film = next; film.scene.add(ground, grid);
      if (!keep) { tick = 0; play(true); view('player'); } else seek(tick);
      if (first) requestAnimationFrame(frame);
      draw();
      $('which').value = name; $('problem').hidden = true; location.hash = name;
    } catch (e) { $('problem').textContent = e.message; $('problem').hidden = false; }
  }

  function frame(now) {
    const passed = Math.min(100, now - (last || now)); last = now;
    if (playing) {
      const before = tick; tick += passed / 50 * speed;
      sounds(before, tick);
      if (tick >= film.length) { if ($('loop').checked) tick %= film.length; else { tick = film.length; play(false); } }
    }
    const w = canvas.clientWidth, h = canvas.clientHeight, dots = Math.min(2, devicePixelRatio);
    if (canvas.width !== Math.round(w * dots) || canvas.height !== Math.round(h * dots)) { r.setPixelRatio(dots); r.setSize(w, h, false); camera.aspect = w / h; camera.updateProjectionMatrix(); }
    controls.update();
    /* The last tick is when it's taken away, so this stops right before. */
    film.show(Math.min(tick, film.length - .001), camera);
    r.render(film.scene, camera);
    $('head').style.left = percent(tick);
    if (document.activeElement !== $('scrub') || playing) $('scrub').value = tick;
    $('tick').textContent = 'Tick ' + Math.floor(tick) + ' of ' + film.length;
    requestAnimationFrame(frame);
  }

  $('play').onclick = () => play(!playing);
  $('scrub').oninput = e => { play(false); seek(+e.target.value); };
  $('which').onchange = e => open(e.target.value);
  document.querySelectorAll('[data-view]').forEach(b => b.onclick = () => view(b.dataset.view));
  document.querySelectorAll('[data-speed]').forEach(b => b.onclick = () => { speed = +b.dataset.speed; document.querySelectorAll('[data-speed]').forEach(o => o.setAttribute('aria-pressed', o === b)); });
  addEventListener('keydown', e => {
    if (/SELECT|INPUT|BUTTON/.test(e.target.tagName) && e.target.id !== 'scrub') return;
    if (e.key === ' ') { e.preventDefault(); play(!playing); }
    if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') { e.preventDefault(); play(false); seek(Math.round(tick) + (e.key === 'ArrowLeft' ? -1 : 1)); }
  });

  /* A changed file shows up by itself. */
  async function watch(first) {
    try {
      const list = await (await fetch('list')).json();
      if (list.names.join() !== [...$('which').options].map(o => o.value).join()) $('which').replaceChildren(...list.names.map(n => new Option(n, n)));
      if (first || list.stamp !== stamp) { stamp = list.stamp; const wanted = first ? decodeURIComponent(location.hash.slice(1)) : film?.name ?? $('which').value, name = list.names.includes(wanted) ? wanted : list.names[0]; if (name) await open(name, !first && !!film); else { $('problem').textContent = 'There are no animations yet. They go in src/main/resources/animations.'; $('problem').hidden = false; } }
    } catch { /* the tool was closed */ }
    setTimeout(watch, 1000);
  }
  /* For Claude: the same page without clicking. */
  window.film = { open, seek: t => { play(false); seek(t); }, play, view, get tick() { return tick; } };
  watch(true);
}

const asked = new URLSearchParams(location.search);
if (asked.has('shoot')) {
  shoot(asked.get('shoot'), asked.get('ticks').split(',').map(Number), +asked.get('cell'))
    .then(sheet => fetch('picture', { method: 'POST', body: sheet.toDataURL('image/png') }))
    .catch(e => fetch('picture', { method: 'POST', body: 'problem:' + (e.stack || e) }));
} else page();
