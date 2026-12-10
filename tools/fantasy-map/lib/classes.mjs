// The map's glyph classes: what a biome looks like drawn by hand. One rule set reads both the reference
// simulation's families and a real export's biome ids, by the words in the id and the export's `ground`.

/** Glyph classes, by index; the viewer draws each with its own symbol (web/js/glyphs.js). */
export const GLYPHS = ['sea', 'grass', 'forest', 'conifer', 'jungle', 'marsh', 'desert', 'badlands', 'snow', 'peaks', 'volcanic', 'hills', 'beach', 'odd', 'river'];
export const GLYPH = Object.fromEntries(GLYPHS.map((g, i) => [g, i]));

const RULES = [
  [/ocean|sea\b|_sea|deep|reef|boundary/, 'sea'],
  [/river/, 'river'],
  [/beach|shore|strand|dune_coast/, 'beach'],
  [/volcan|caldera|basalt|ash|crater|yellowstone|cinder|fumarole/, 'volcanic'],
  [/badland|mesa|canyon|red_rock/, 'badlands'],
  [/desert|sand|dune|ziggurat|scintillant|arid|outback/, 'desert'],
  [/ice|frozen|snow|glacier|tundra|alpine_peak|white/, 'snow'],
  [/peak|spire|crag|cliff|jagged|mountain|summit|range|massif|stony/, 'peaks'],
  [/swamp|marsh|bog|fen|mire|mangrove|sedge|wetland/, 'marsh'],
  [/jungle|bamboo|tropic|rainforest|cloud_forest|verdigris/, 'jungle'],
  [/taiga|pine|spruce|conifer|redwood|fir|boreal|cedar/, 'conifer'],
  [/forest|wood|grove|coppice|birch|oak|maple|orchard|thicket|weald/, 'forest'],
  [/hill|fell|slope|highland|upland|windswept|moor|skyland|heath/, 'hills'],
  [/mushroom|amethyst|crystal|lavender|cherry|deep_dark|lush/, 'odd'],
  [/plain|meadow|savanna|steppe|prairie|field|down|grass|pasture/, 'grass'],
];

const BY_GROUND = { ocean: 'sea', river: 'river', beach: 'beach', peak: 'peaks', wood: 'forest', open: 'grass' };

/** The glyph class of a biome id (and the export's `ground`, when there is one). */
export function glyphOf(id, ground) {
  const key = id.toLowerCase().replace(/^[a-z0-9_]+:/, '');
  if (ground === 'ocean') return GLYPH.sea;
  if (ground === 'river') return GLYPH.river;
  for (const [re, g] of RULES) if (re.test(key)) return GLYPH[g];
  return GLYPH[BY_GROUND[ground] || 'grass'];
}

/** A biome's wash colour from an export record: its foliage, else grass, else a class default. */
const DEFAULT_WASH = {
  sea: [70, 104, 128], grass: [150, 168, 104], forest: [92, 128, 72], conifer: [72, 100, 78], jungle: [66, 128, 58],
  marsh: [100, 116, 86], desert: [214, 192, 138], badlands: [190, 112, 70], snow: [226, 230, 228], peaks: [160, 156, 150],
  volcanic: [96, 80, 76], hills: [140, 146, 112], beach: [220, 204, 160], odd: [160, 132, 170], river: [90, 130, 150],
};
export function washOf(glyph, rgbInt) {
  if (typeof rgbInt === 'number') return [(rgbInt >> 16) & 255, (rgbInt >> 8) & 255, rgbInt & 255];
  return DEFAULT_WASH[GLYPHS[glyph]];
}
