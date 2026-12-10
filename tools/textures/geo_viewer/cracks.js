// A parted boss's damage cracks in the viewer, as Exile Frontier's Cracks and BossCracks draw them in game: the body
// cracks as the boss's health falls from 90% to 10%, each zone by its own hits (a crack level of 0 to 14, as
// BossParts syncs it, and 15 once the part is destroyed at full damage), every level eased toward its mark a tick at
// a time so new cracks spider out from the old. The
// model's crack map (<model>_cracks.png, geo_cracks.py) is read in the model shader (gl.js), with each bone's damage
// in its vertices.

const TICK = 0.05;
const FROM = 0.9, THROUGH = 0.1; // Cracks.FROM, Cracks.THROUGH
const EASE = 0.12, STEP = 0.012; // Cracks.EASE, Cracks.STEP
const TOP = 14; // the highest crack level short of broken
const BROKEN = 15; // BossParts.BROKEN: the part is destroyed, its bone hidden (BossWear)
const SWEEP = 8; // seconds the "Hurt it" run takes from whole to near death

function ease(at, mark) {
  const gap = mark - at;
  const step = Math.max(Math.abs(gap) * EASE, Math.min(STEP, Math.abs(gap)));
  return at + Math.sign(gap) * step;
}

export class Cracks {
  /** @param {HTMLElement} panel */
  constructor(panel) {
    this.panel = panel;
    /** @type {string[]} */
    this.zones = [];
    this.health = 1;
    /** @type {Map<string, number>} each zone's crack level, 0 to 14, or 15 destroyed */
    this.levels = new Map();
    /** @type {Map<string, number>} each level's eased value, 0 to 1; '' is the body */
    this.now = new Map();
    this.clock = 0;
    this.sweep = -1; // seconds into a "Hurt it" run, or -1
    this.has = false;
  }

  /**
   * A model loaded: its zones (bosses.py CRACKS), and whether it has a crack map at all.
   * @param {string[]} zones
   * @param {boolean} has
   */
  reset(zones, has) {
    this.zones = zones;
    this.has = has;
    this.levels = new Map(zones.map((z) => [z, 0]));
    this.now = new Map();
    this.health = 1;
    this.sweep = -1;
    this.build();
  }

  build() {
    if (!this.has) {
      this.panel.innerHTML = '<span class="dim">No crack map for this model (bosses.py CRACKS).</span>';
      return;
    }
    const rows = this.zones.map((z) => `<tr><td>${z}</td><td><input type="range" min="0" max="${BROKEN}" step="1" value="0" data-zone="${z}"></td>`
      + `<td class="lv" data-lv="${z}">0</td></tr>`).join('');
    this.panel.innerHTML = `<div class="row"><button id="crackHurt" title="Run the boss from whole to near death, each part hit at its own pace">Hurt it</button>`
      + `<button id="crackHeal">Whole</button><button id="crackAll" title="Every part one level further">All parts +1</button></div>`
      + `<div class="row"><label>Boss health <input id="crackHealth" type="range" min="0" max="100" step="1" value="100"></label>`
      + `<span id="crackHealthLv" class="dim">100%</span></div>`
      + `<table><thead><tr><th>Part (zone)</th><th>Hits</th><th>Level</th></tr></thead><tbody>${rows}</tbody></table>`
      + '<div class="row dim">The body cracks from 90% health down to 10%; each part only by hits on it; at 15, full damage, the part is destroyed.</div>';
    const health = /** @type {HTMLInputElement} */ (this.panel.querySelector('#crackHealth'));
    health.addEventListener('input', () => { this.sweep = -1; this.health = Number(health.value) / 100; this.show(); });
    this.panel.querySelectorAll('input[data-zone]').forEach((el) => el.addEventListener('input', () => {
      const input = /** @type {HTMLInputElement} */ (el);
      this.sweep = -1;
      this.levels.set(input.dataset.zone || '', Number(input.value));
      this.show();
    }));
    this.panel.querySelector('#crackHurt')?.addEventListener('click', () => { this.sweep = 0; });
    this.panel.querySelector('#crackHeal')?.addEventListener('click', () => {
      this.sweep = -1;
      this.health = 1;
      for (const z of this.zones) this.levels.set(z, 0);
      this.show();
    });
    this.panel.querySelector('#crackAll')?.addEventListener('click', () => {
      this.sweep = -1;
      for (const z of this.zones) this.levels.set(z, Math.min(BROKEN, (this.levels.get(z) || 0) + 1));
      this.show();
    });
  }

  /** The panel's sliders and figures, to match the state. */
  show() {
    const health = /** @type {HTMLInputElement|null} */ (this.panel.querySelector('#crackHealth'));
    if (!health) return;
    health.value = String(Math.round(this.health * 100));
    const lv = this.panel.querySelector('#crackHealthLv');
    if (lv) lv.textContent = `${Math.round(this.health * 100)}%`;
    for (const z of this.zones) {
      const v = this.levels.get(z) || 0;
      const input = /** @type {HTMLInputElement|null} */ (this.panel.querySelector(`input[data-zone="${z}"]`));
      if (input) input.value = String(v);
      const cell = this.panel.querySelector(`[data-lv="${z}"]`);
      if (cell) cell.textContent = v >= BROKEN ? 'destroyed' : String(v);
    }
  }

  /** Moves a "Hurt it" run on and eases every level toward its mark, a game tick at a time. */
  tick(dt) {
    if (!this.has) return;
    if (this.sweep >= 0) {
      this.sweep = Math.min(SWEEP, this.sweep + dt);
      const k = this.sweep / SWEEP;
      this.health = 1 - k;
      this.zones.forEach((z, i) => { // each part struck at its own pace, some hardly at all, the fastest destroyed
        const pace = 0.25 + ((i * 7919) % 13) / 9;
        this.levels.set(z, Math.floor(BROKEN * Math.min(1, k * pace)));
      });
      if (this.sweep >= SWEEP) this.sweep = -1;
      this.show();
    }
    this.clock += dt;
    while (this.clock >= TICK) {
      this.clock -= TICK;
      const body = Math.min(1, Math.max(0, (FROM - this.health) / (FROM - THROUGH)));
      this.now.set('', ease(this.now.get('') ?? body, body));
      for (const z of this.zones) {
        const mark = Math.min(TOP, this.levels.get(z) || 0) / TOP;
        this.now.set(z, ease(this.now.get(z) ?? mark, mark));
      }
    }
  }

  /**
   * Each bone's damage, 0 to 1, as BossGeoRenderer's crack pass gives it: the zone it is or sits under, else the body.
   * @param {import('./geo.js').Geo} geo
   * @returns {(bone: string) => number}
   */
  damageOf(geo) {
    const body = this.now.get('') || 0;
    const zones = new Set(this.zones);
    return (bone) => {
      for (let n = bone; n; n = geo.byName.get(n)?.parent || null) {
        if (zones.has(n)) return this.now.get(n) || 0;
      }
      return body;
    };
  }

  /**
   * A zone's wear as BossParts.wearOf gives it: 0 whole, 1 cracked (level 5), 2 shattering (10), 3 destroyed (15).
   * @param {string} zone
   */
  wear(zone) {
    const v = this.levels.get(zone) || 0;
    return v >= BROKEN ? 3 : v >= 10 ? 2 : v >= 5 ? 1 : 0;
  }

  /** Whether any crack shows now. */
  any() {
    for (const v of this.now.values()) if (v > 0) return true;
    return false;
  }
}
