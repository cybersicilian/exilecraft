// The globe's furniture, as a Renaissance terrestrial globe stood: a brass meridian ring through the poles, a printed
// horizon ring at the equator with its degrees, and a turned pedestal. Display only: never picked, hidden when the
// view peels down to an inner layer.
import * as THREE from 'three';

const BRASS = new THREE.MeshPhongMaterial({ color: 0x9c7638, specular: 0xffe3a6, shininess: 70 });

/** The horizon ring's face: parchment, two rules, a tick every 5 degrees and numerals every 30. */
function horizonTexture() {
  const W = 2048;
  const H = 128;
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const g = c.getContext('2d');
  g.fillStyle = '#ead9b4';
  g.fillRect(0, 0, W, H);
  g.strokeStyle = '#3a281a';
  g.fillStyle = '#3a281a';
  for (const y of [10, 14, H - 14, H - 10]) {
    g.lineWidth = y === 10 || y === H - 10 ? 2.4 : 1;
    g.beginPath();
    g.moveTo(0, y);
    g.lineTo(W, y);
    g.stroke();
  }
  g.font = 'italic 30px "IM Fell English", Georgia, serif';
  g.textAlign = 'center';
  g.textBaseline = 'middle';
  for (let d = 0; d < 360; d += 5) {
    const x = (d / 360) * W;
    g.lineWidth = d % 30 === 0 ? 2 : 1;
    g.beginPath();
    g.moveTo(x, 14);
    g.lineTo(x, d % 30 === 0 ? 40 : d % 10 === 0 ? 30 : 24);
    g.stroke();
    if (d % 30 === 0) g.fillText(String(d), x + (d ? 0 : 18), 76);
  }
  const t = new THREE.CanvasTexture(c);
  t.colorSpace = THREE.SRGBColorSpace;
  t.wrapS = THREE.RepeatWrapping;
  return t;
}

/** A flat annulus whose u runs round it, so a strip texture wraps the ring. */
function annulus(r0, r1, segs) {
  const pos = [];
  const uv = [];
  const idx = [];
  for (let i = 0; i <= segs; i++) {
    const a = (i / segs) * Math.PI * 2;
    const c = Math.cos(a);
    const s = Math.sin(a);
    pos.push(c * r0, 0, s * r0, c * r1, 0, s * r1);
    uv.push(i / segs, 0, i / segs, 1);
    if (i < segs) idx.push(2 * i, 2 * i + 1, 2 * i + 2, 2 * i + 1, 2 * i + 3, 2 * i + 2);
  }
  const geo = new THREE.BufferGeometry();
  geo.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
  geo.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
  geo.setIndex(idx);
  geo.computeVertexNormals();
  return geo;
}

/** Builds the furniture into a group (radius 1 is the globe's surface). */
export function buildFurniture() {
  const g = new THREE.Group();
  // The meridian ring, in the plane through the axis that misses the cutaway (x = -z), pinned at both poles.
  const meridian = new THREE.Mesh(new THREE.TorusGeometry(1.13, 0.014, 10, 220), BRASS);
  meridian.rotation.y = Math.PI / 4;
  g.add(meridian);
  for (const y of [1.13, -1.13]) {
    const pin = new THREE.Mesh(new THREE.CylinderGeometry(0.008, 0.008, 0.16, 10), BRASS);
    pin.position.y = y - Math.sign(y) * 0.06;
    g.add(pin);
  }
  // The horizon ring at the equator.
  const face = new THREE.MeshLambertMaterial({ map: horizonTexture(), side: THREE.DoubleSide });
  const horizon = new THREE.Mesh(annulus(1.2, 1.34, 240), face);
  g.add(horizon);
  const rim = new THREE.Mesh(new THREE.TorusGeometry(1.34, 0.008, 8, 240), BRASS);
  rim.rotation.x = Math.PI / 2;
  g.add(rim);
  // A turned pedestal under the south pole.
  const profile = [
    [0.0, -1.75],
    [0.36, -1.75],
    [0.36, -1.71],
    [0.28, -1.68],
    [0.1, -1.6],
    [0.06, -1.5],
    [0.09, -1.42],
    [0.05, -1.33],
    [0.04, -1.2],
  ].map(([r, y]) => new THREE.Vector2(r, y));
  g.add(new THREE.Mesh(new THREE.LatheGeometry(profile, 48), BRASS));
  // Three legs from the foot up to the horizon ring, clear of the cutaway's quarter.
  const up = new THREE.Vector3(0, 1, 0);
  for (const deg of [135, 255, 15]) {
    const a = (deg * Math.PI) / 180;
    const foot = new THREE.Vector3(Math.cos(a) * 0.3, -1.71, Math.sin(a) * 0.3);
    const top = new THREE.Vector3(Math.cos(a) * 1.27, 0, Math.sin(a) * 1.27);
    const span = top.clone().sub(foot);
    const leg = new THREE.Mesh(new THREE.CylinderGeometry(0.012, 0.016, span.length(), 8), BRASS);
    leg.position.copy(foot).add(top).multiplyScalar(0.5);
    leg.quaternion.setFromUnitVectors(up, span.normalize());
    g.add(leg);
  }
  return g;
}
