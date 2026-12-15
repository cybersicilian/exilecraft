// Exile Lantern: the night sky that tells the story.
// "Act 0 has a sparse starfield, with dark gaps where stars fell. The Hollow Star is always visible."
#ifndef EL_STARS
#define EL_STARS

// Celestial frame: the stars keep their place in it. On the globe it is the sky over the camera (Exile Core sends
// its axes); elsewhere the sky turns with the sun about the east-west axis, tilted like the sun path.
vec3 celestial(vec3 dir) {
    if (dot(exileSkyY, exileSkyY) > 0.5) return vec3(dot(exileSkyX, dir), dot(exileSkyY, dir), dot(exileSkyZ, dir));
    float a = sunAngle * TAU;
    float r = radians(sunPathRotation);
    // undo the sun path tilt (rotation about the Z axis), then the daily turn (about X)
    vec3 d = vec3(dir.x * cos(r) + dir.y * sin(r), -dir.x * sin(r) + dir.y * cos(r), dir.z);
    return vec3(d.x, d.y * cos(a) + d.z * sin(a), -d.y * sin(a) + d.z * cos(a));
}

// Sparse stars on a cube-mapped grid, carved by large dark gaps: the Starfall's scars.
vec3 starfield(vec3 dir, float visibility) {
    vec3 c = celestial(dir);
    vec3 a = abs(c);
    vec2 uv; float face;
    if (a.x > a.y && a.x > a.z) { uv = c.yz / a.x; face = sign(c.x); }
    else if (a.y > a.z)         { uv = c.xz / a.y; face = 2.0 + sign(c.y); }
    else                        { uv = c.xy / a.z; face = 4.0 + sign(c.z); }
    const float grid = 150.0;
    vec2 g = uv * grid;
    vec2 cell = floor(g);
    vec2 seed = cell + face * 371.0;
    float h = hash12(seed);
    // Once the stars are home (the Hollow Star fell) the field is three times as thick.
    float threshold = 1.0 - 0.055 * STAR_DENSITY * (1.0 + 2.0 * exileStarsHome);
    if (h < threshold) return vec3(0.0);
    vec2 pos = hash22(seed) * 0.6 + 0.2;
    float d = length(fract(g) - pos);
    float size = 0.09 + 0.12 * hash12(seed + 7.0);
    float star = smoothstep(size, 0.0, d);
    // The gaps: low-frequency noise on the sphere, so whole regions are empty.
    float gap = smoothstep(0.38, 0.55, valueNoise3(c * 2.6 + 11.0));
    gap *= smoothstep(0.25, 0.4, valueNoise3(c * 6.0 - 3.0));
    gap = mix(gap, 1.0, exileStarsHome); // and the Starfall's scars are filled
    float twinkle = 0.75 + 0.25 * sin(frameTimeCounter * (1.5 + 3.0 * hash12(seed + 3.0)) + h * 40.0);
    // Most stars are starglass-warm, a few are platinum-cold. None are Resonance-blue.
    vec3 col = mix(P_STARGLASS, P_PLATINUM, step(0.7, hash12(seed + 11.0)));
    return col * star * gap * twinkle * visibility * 3.0;
}

// The Hollow Star: the one star that never fell. A dark disc that drinks the sky, ringed in a thin
// starglass corona that curls inward. It never moves: the other stars wheel round it, and it is
// always in the northern sky, day and night. On the globe it is the celestial pole, over the Foundry:
// toward it, as high as your latitude (docs/sky.md). Off the globe it hangs in the north.
const vec3 HOLLOW_STAR_DIR = vec3(0.26, 0.82, -0.51);

vec3 hollowStar(vec3 dir, vec3 bg, float nightness, out float cover) {
    vec3 c = dir;
    vec3 hs = dot(exileNorthPole, exileNorthPole) > 0.5 ? exileNorthPole : normalize(HOLLOW_STAR_DIR);
    float cosA = dot(c, hs);
    float ang = acos(clamp(cosA, -1.0, 1.0));
    const float R = 0.028; // angular radius
    cover = 0.0;
    if (ang > R * 6.0 || exileStarsHome > 0.5) return bg; // it gave back what it kept: nothing hangs there now
    // tangent frame for the swirl
    vec3 t1 = normalize(cross(hs, abs(hs.z) > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 0.0, 1.0)));
    vec3 t2 = cross(hs, t1);
    float theta = atan(dot(c, t2), dot(c, t1));
    float r = ang / R;
    // Inward curl: the corona's light spirals toward the void.
    float swirl = 0.5 + 0.5 * sin(theta * 5.0 + r * 6.0 - frameTimeCounter * 0.15);
    float corona = exp(-pow(max(r - 1.0, 0.0) * 2.2, 1.3)) * step(1.0, r);
    vec3 rim = mix(P_STARGLASS, P_PARCH_MID, 0.4) * corona * (0.55 + 0.45 * swirl);
    // The disc: darker than the sky around it, by day as well as night.
    float disc = 1.0 - smoothstep(0.92, 1.0, r);
    cover = disc;
    vec3 voidCol = mix(bg * 0.18, P_SOOT * 0.25, nightness);
    vec3 outC = mix(bg, voidCol, disc);
    outC += rim * mix(0.35, 1.4, nightness);
    return outC;
}

#endif
