// Everything named on the map as one list: what symbol it takes, from which zoom its symbol and its name show,
// its label's style and priority, and the layer it belongs to. The search reads the same list.

/** [symbol, layer, mark from, label from, label until, style, priority, words for the search] by kind. */
const KINDS = {
  foundry: ['foundry', 'landmarks', 0, 0, 99, 'foundry', 100, 'The Sunken Foundry'],
  city: ['city', 'settlements', 1.8, 2.6, 99, 'city', 90, 'City'],
  town: ['town', 'settlements', 2.6, 3.4, 99, 'town', 70, 'Town'],
  village: ['village', 'settlements', 3.4, 4.2, 99, 'village', 50, 'Village'],
  hamlet: ['hamlet', 'settlements', 4.0, 4.9, 99, 'hamlet', 30, 'Hamlet'],
  delve: ['delve', 'delves', 3.6, 4.8, 99, 'ruin', 40, 'Fallen seat'],
  landmark: ['landmark', 'landmarks', 3.2, 4.2, 99, 'landmark', 60, 'Landmark'],
  ziggurat: ['ziggurat', 'landmarks', 3.2, 4.2, 99, 'landmark', 60, 'Ziggurat'],
  wayside: ['wayside', 'wayside', 5.2, 6.2, 99, 'small', 10, 'Wayside'],
  structure: ['structure', 'wayside', 5, 6, 99, 'small', 12, 'Structure'],
  region: [null, 'regions', 99, 1.9, 5.4, 'region', 80, 'Region'],
  sea: [null, 'regions', 99, 1.6, 4.3, 'sea', 75, 'Sea'],
  peak: [null, 'regions', 99, 3.8, 99, 'peak', 45, 'Peak'],
  river: [null, 'rivers', 99, 3.6, 99, 'river', 52, 'River'],
  lake: [null, 'rivers', 99, 3.4, 99, 'river', 55, 'Lake'],
  land: [null, 'regions', 99, 3.0, 5.4, 'land', 65, 'Land'],
};

const titleCase = (s) => s.charAt(0).toUpperCase() + s.slice(1);

/** The direction of the stream nearest a point, as an angle kept upright for text. */
function riverAngle(A, x, z) {
  let best = Infinity;
  let ang = 0;
  for (const s of A.streams) {
    const b = s.box;
    if (x < b[0] - 600 || x > b[2] + 600 || z < b[1] - 600 || z > b[3] + 600) continue;
    for (let i = 3; i < s.pts.length; i += 3) {
      const d = (s.pts[i] - x) ** 2 + (s.pts[i + 1] - z) ** 2;
      if (d < best) {
        best = d;
        ang = Math.atan2(s.pts[i + 1] - s.pts[i - 2], s.pts[i] - s.pts[i - 3]);
      }
    }
  }
  if (ang > Math.PI / 2) ang -= Math.PI;
  if (ang < -Math.PI / 2) ang += Math.PI;
  return ang;
}

export function buildFeatures(A) {
  const out = [];
  const add = (kind, name, x, z, extra = {}) => {
    const [mark, layer, markZ, labelZ, labelMax, style, prio, word] = KINDS[kind];
    out.push({ id: out.length, kind, word, name, x, z, mark, layer, markZ, labelZ, labelMax, style, prio, angle: 0, ...extra });
  };
  for (const s of A.sites) {
    if (s.group === 'foundry') add('foundry', s.name, s.x, s.z);
    else if (s.group === 'delve') add('delve', s.name, s.x, s.z, { word: s.kind });
    else if (s.group === 'landmark') add(s.type === 'ziggurat' ? 'ziggurat' : 'landmark', s.name, s.x, s.z, { word: s.kind });
    else if (s.group === 'wayside') add('wayside', s.name, s.x, s.z, { word: s.kind });
    else add('structure', s.name, s.x, s.z, { word: s.kind });
  }
  for (const s of A.settlements) add(s.tier, s.name, s.x, s.z, { people: s.people });
  A.regions.forEach((r, i) => {
    if (!r) return;
    const sea = r.kind === 'sea' || r.kind === 'bay' || r.kind === 'strait' || r.kind === 'deeps';
    add(sea ? 'sea' : 'region', r.name, r.x, r.z, { word: titleCase(r.kind), region: i, levels: r.levels });
    if (r.peak) add('peak', r.peak.name, r.peak.x, r.peak.z, { height: r.peak.y });
  });
  for (const r of A.rivers) add('river', r.name, r.x, r.z, { angle: riverAngle(A, r.x, r.z) });
  for (const l of A.lakes) add('lake', l.name, l.x, l.z);
  for (const l of A.lands) add('land', l.name, l.x, l.z, { word: l.size || 'Land' });
  return out;
}
