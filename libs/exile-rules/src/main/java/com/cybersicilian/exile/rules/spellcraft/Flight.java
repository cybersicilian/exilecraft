package com.cybersicilian.exile.rules.spellcraft;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import static com.cybersicilian.exile.rules.spellcraft.Flight.Mod.*;

/** One flight per saved projectile. F1 is a bounded book and network format. Enums are append-only. */
public record Flight(Form form, Set<Mod> mods, FlightLook look) {
    public enum Form {
        BOLT(.75, 0x8bafff, 0, "The original Ars projectile."),
        NEEDLE(2.15, 0xabf4ff, 1, "A fast straight streak for a precise hit."),
        COMET(.52, 0xff782c, 2, "A burning head gathers speed over distance."),
        DISC(1.04, 0x65dbff, 2, "A spinning crescent flies back after its outward pass."),
        SWARM(.68, 0x60e991, 4, "Three motes steer independently toward nearby targets."),
        ORB(.33, 0xc993ff, 3, "A slow sphere pulses as it passes nearby targets."),
        LANCE(2.75, 0xffed93, 4, "A sustained beam pierces creatures along a fixed ray."),
        SERPENT(.78, 0x8bf05f, 3, "Weaves toward a target and steers around obstacles."),
        MORTAR(.91, 0xff9d53, 3, "An arcing shell delivers its spell in a burst on impact."),
        WISP(.49, 0x4dffe2, 3, "A spectral flame stalks a target, then darts in."),
        VORTEX(.4, 0x977cff, 4, "A spiral draws nearby monsters toward its center."),
        SHARD(.95, 0xa3cbff, 3, "Splinters into a fan of crystal fragments on impact."),
        MINE(.75, 0xff77b0, 3, "Suspends a sigil ahead until a hostile approaches.");
        public final double speed;
        public final int color, weight;
        public final String hint;
        Form(double speed, int color, int weight, String hint) {
            this.speed = speed; this.color = color; this.weight = weight; this.hint = hint;
        }
    }
    public enum Group { TRAJECTORY, TARGETING, BEHAVIOR, TIMING, FORMATION }
    public enum Mod {
        SPIRAL(Group.TRAJECTORY, 1, "Circle the path in widening loops."),
        ZIGZAG(Group.TRAJECTORY, 1, "Cut from side to side in sharp turns."),
        WAVE(Group.TRAJECTORY, 1, "Rise and dip on a smooth wave."),
        BOOMERANG(Group.TRAJECTORY, 2, "Curve back toward the point of release."),
        GRAVITY(Group.TRAJECTORY, 1, "Bend the path down over distance."),
        CORKSCREW(Group.TRAJECTORY, 1, "Turn in tight, rapid coils."),
        HOMING(Group.TARGETING, 2, "Follow the nearest visible target ahead."),
        INTERCEPT(Group.TARGETING, 2, "Lead a moving target."),
        CHAIN(Group.TARGETING, 3, "Arc to a new target after a hit."),
        SEEK_WEAKEST(Group.TARGETING, 2, "Favor the target with the least health."),
        AVOID_ALLIES(Group.TARGETING, 1, "Pass teammates and allied creatures by."),
        BOUNCE(Group.BEHAVIOR, 2, "Reflect off a solid surface up to twice."),
        PIERCE(Group.BEHAVIOR, 2, "Carry on through two more targets."),
        DRILL(Group.BEHAVIOR, 3, "Strike the surface again while the obstruction remains. Uses your glyphs."),
        STICK(Group.BEHAVIOR, 2, "Attach to the first contact before releasing the spell."),
        FRAGMENT(Group.BEHAVIOR, 3, "Break into smaller shots at impact or when the fuse expires."),
        ORBIT(Group.BEHAVIOR, 2, "Circle the release point briefly before flying on."),
        FUSE(Group.TIMING, 2, "Burst after 0.8 seconds or on contact."),
        PULSE(Group.TIMING, 2, "Release a close-range beat every 0.4 seconds."),
        ACCELERATE(Group.TIMING, 1, "Gain speed while flying."),
        DECELERATE(Group.TIMING, 1, "Trade speed for more time in flight."),
        RETURN(Group.TIMING, 2, "Reverse toward the caster after 0.9 seconds."),
        FAN(Group.FORMATION, 3, "Three paths spread across a horizontal fan."),
        RING(Group.FORMATION, 4, "Four shots form a ring. With Fragment, split into a ring instead."),
        HELIX(Group.FORMATION, 3, "Two interlaced paths wind along the cast."),
        WALL(Group.FORMATION, 4, "Four parallel paths form a moving screen."),
        SCATTER(Group.FORMATION, 3, "Four shots spray across a cone."),
        CONSTELLATION(Group.FORMATION, 4, "Five motes trace a star around the center."),
        SEEK_HOSTILE(Group.TARGETING, 2, "Hunt visible hostile creatures only."),
        POISON(Group.BEHAVIOR, 2, "Coat a Harm spell with a spider eye. Poison follows a damaging hit.");
        public final Group group;
        public final int weight;
        public final String hint;
        Mod(Group group, int weight, String hint) { this.group = group; this.weight = weight; this.hint = hint; }
    }

    public static final int MAX_MODS = 8;
    public static final Flight DEFAULT = new Flight(Form.BOLT, Set.of(), FlightLook.PLAIN);
    public Flight {
        Objects.requireNonNull(form); Objects.requireNonNull(look);
        mods = Set.copyOf(mods);
        if (mods.size() > MAX_MODS || mods.stream().filter(m -> m.group == Group.FORMATION).count() > 1
                || mods.contains(ACCELERATE) && mods.contains(DECELERATE)
                || mods.contains(SPIRAL) && mods.contains(CORKSCREW)
                || mods.contains(BOUNCE) && (mods.contains(STICK) || mods.contains(DRILL))
                || mods.contains(STICK) && mods.contains(DRILL)
                || mods.contains(RETURN) && mods.contains(BOOMERANG))
            throw new IllegalArgumentException("Incompatible flight modifiers");
    }

    public boolean has(Mod m) { return mods.contains(m); }
    public boolean mechanical() { return form != Form.BOLT || !mods.isEmpty(); }
    public boolean splits() { return form == Form.SHARD || has(FRAGMENT); }
    public int width() {
        if (has(CONSTELLATION)) return 5;
        if (has(WALL) || has(SCATTER) || has(RING) && !splits()) return 4;
        if (has(FAN)) return 3;
        if (has(HELIX)) return 2;
        return form == Form.SWARM ? 3 : 1;
    }
    public Flight choose(Form next) { return new Flight(next, mods, look); }
    public Flight finish(FlightLook next) { return new Flight(form, mods, next); }
    public Flight toggle(Mod mod) {
        var next = EnumSet.noneOf(Mod.class);
        next.addAll(mods);
        if (!next.remove(mod)) {
            if (mod.group == Group.FORMATION) next.removeIf(m -> m.group == Group.FORMATION);
            if (mod == ACCELERATE || mod == DECELERATE) { next.remove(ACCELERATE); next.remove(DECELERATE); }
            if (mod == SPIRAL || mod == CORKSCREW) { next.remove(SPIRAL); next.remove(CORKSCREW); }
            if (mod == BOOMERANG || mod == RETURN) { next.remove(BOOMERANG); next.remove(RETURN); }
            if (mod == BOUNCE || mod == DRILL || mod == STICK) {
                next.remove(BOUNCE); next.remove(DRILL); next.remove(STICK);
            }
            next.add(mod);
        }
        return new Flight(form, next, look);
    }

    public int weight() { return form.weight + mods.stream().mapToInt(m -> m.weight).sum(); }
    public int circle(int nativeCircle) {
        return Math.clamp(nativeCircle + (weight() + 3) / 4, 1, Circles.MAX);
    }

    /** A surcharge on the native cast, including a share of the payload for additional paths. */
    public int fee(int base) {
        if (!mechanical()) return 0;
        int extra = width() - 1 + (splits() ? 2 : 0) + (has(CHAIN) || has(PIERCE) ? 1 : 0);
        return Math.clamp(3L * weight() + (Math.max(0, base) * (long) extra + 1) / 2, 1, Integer.MAX_VALUE);
    }

    public String encode() {
        StringBuilder code = new StringBuilder("F1").append((char)('A' + form.ordinal()));
        int bits = 0;
        for (Mod m : mods) bits |= 1 << m.ordinal();
        code.append(Integer.toHexString(bits | 0x80000000));
        for (var option : look.choices()) code.append((char)('A' + option.ordinal()));
        return code.toString();
    }

    /** Reject unknown bits, noncanonical text, invalid ordinals, conflicts and version mismatches. */
    public static Optional<Flight> decode(String code) {
        if (code == null || code.length() != 19 || !code.startsWith("F1")) return Optional.empty();
        try {
            var form = Form.values()[code.charAt(2) - 'A'];
            var mods = EnumSet.noneOf(Mod.class);
            int bits = Integer.parseUnsignedInt(code, 3, 11, 16);
            for (Mod m : Mod.values()) if ((bits & (1 << m.ordinal())) != 0) mods.add(m);
            int[] v = new int[8];
            for (int n = 0; n < v.length; n++) v[n] = code.charAt(n + 11) - 'A';
            var flight = new Flight(form, mods, FlightLook.of(v));
            return flight.encode().equals(code) ? Optional.of(flight) : Optional.empty();
        } catch (IllegalArgumentException | IndexOutOfBoundsException ex) {
            return Optional.empty();
        }
    }
}
