//! How long a world's map steps are on the ground (#2326), ported from `SurfaceMetric` and Wilderness'
//! `GlobeMetric`/`GlobeMap`. The overworld is the azimuthal-equidistant map of a sphere: distance out from the centre
//! is true, along the rim the map stretches. Link lengths and feeder roads ask the surface, not `hypot`.

/// A world's ground: its map itself, or a sphere of a radius in blocks.
#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Surface {
    Flat,
    Globe { radius: f64 },
}

/// Sphere area per map area at `r` from the centre: `sin(r/R)/(r/R)`.
fn area_scale(r: f64, radius: f64) -> f64 {
    if r < 1e-6 {
        return 1.0;
    }
    (libm::sin(r / radius) / (r / radius)).max(0.0)
}

fn to_sphere(x: f64, z: f64, radius: f64) -> [f64; 3] {
    let r = (x * x + z * z).sqrt();
    let t = area_scale(r, radius);
    [x * t, radius * libm::cos(r / radius), z * t]
}

fn chord2(a: &[f64; 3], b: &[f64; 3]) -> f64 {
    (0..3).map(|i| (a[i] - b[i]) * (a[i] - b[i])).sum()
}

impl Surface {
    /// The true distance between two map points: the great circle on a globe.
    pub fn distance(self, ax: f64, az: f64, bx: f64, bz: f64) -> f64 {
        match self {
            Surface::Flat => libm::hypot(bx - ax, bz - az),
            Surface::Globe { radius } => {
                let a = to_sphere(ax, az, radius);
                let b = to_sphere(bx, bz, radius);
                let cx = a[1] * b[2] - a[2] * b[1];
                let cy = a[2] * b[0] - a[0] * b[2];
                let cz = a[0] * b[1] - a[1] * b[0];
                let dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
                let arc = radius * libm::atan2((cx * cx + cy * cy + cz * cz).sqrt(), dot);
                arc.max(chord2(&a, &b).sqrt())
            }
        }
    }

    /// The true length of a short map step (`dx`, `dz`) taken at (`x`, `z`).
    pub fn step(self, x: f64, z: f64, dx: f64, dz: f64) -> f64 {
        match self {
            Surface::Flat => libm::hypot(dx, dz),
            Surface::Globe { radius } => {
                let r = libm::hypot(x, z);
                if r < 1e-6 {
                    return libm::hypot(dx, dz);
                }
                let (ux, uz) = (x / r, z / r);
                let k = area_scale(r, radius);
                let along = ux * dx + uz * dz;
                let across = ux * dz - uz * dx;
                (along * along + k * k * across * across).sqrt()
            }
        }
    }

    /// A lower bound on [`Surface::distance`] for a search heuristic: the chord through the ball on a globe.
    pub fn bound(self, ax: f64, az: f64, bx: f64, bz: f64) -> f64 {
        match self {
            Surface::Flat => self.distance(ax, az, bx, bz),
            Surface::Globe { radius } => chord2(&to_sphere(ax, az, radius), &to_sphere(bx, bz, radius)).sqrt(),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::f64::consts::PI;

    #[test]
    fn flat_is_the_map_and_a_globe_is_true_out_from_the_centre() {
        assert!((Surface::Flat.distance(0.0, 0.0, 300.0, 400.0) - 500.0).abs() < 1e-9);
        let g = Surface::Globe { radius: 3189.0 };
        assert!((g.distance(0.0, 0.0, 1000.0, 0.0) - 1000.0).abs() < 1e-6);
        assert!((g.step(0.0, 0.0, 3.0, 4.0) - 5.0).abs() < 1e-9);
    }

    #[test]
    fn the_rim_shrinks_along_it_and_a_quarter_turn_is_a_quarter_circle() {
        let g = Surface::Globe { radius: 1000.0 };
        let r = 1000.0 * PI / 2.0; // the equator
        let across = g.step(r, 0.0, 0.0, 10.0);
        assert!((across - 10.0 * 2.0 / PI).abs() < 1e-9);
        assert!((g.step(r, 0.0, 10.0, 0.0) - 10.0).abs() < 1e-9);
        // two equator points a quarter turn apart
        let d = g.distance(r, 0.0, 0.0, r);
        assert!((d - 1000.0 * PI / 2.0).abs() < 1e-6, "{d}");
        assert!(g.bound(r, 0.0, 0.0, r) <= d);
    }
}
