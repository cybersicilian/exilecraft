package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * The Splinter Matriarch's web: six strands, each a chord across her hollow from a low peg on one wall, around the knot
 * (a hub ring 3 blocks across, 9 blocks over the floor's centre), to a high peg on the far wall. She moves only on it,
 * hanging under a strand, crawling to the knot and out along another. Pegs are found by a ray from the centre at their
 * height; where a ray finds no wall within reach (a dug-out bowl, open ground), the peg stands on a crystal post of its
 * own, 3 blocks tall, so the web always has six strands. Each peg is a {@link StrandPegEntity}; snapping either of a
 * strand's pegs drops the strand, and with it the Matriarch if she is on it.
 */
final class MatriarchWeb {
    static final int STRANDS = 6;
    /** The knot: its height over the floor and the hub ring's radius, around which every strand passes. */
    static final double KNOT_HEIGHT = 9.0, KNOT_RADIUS = 1.5;
    /** The rays for the low and high pegs, at these heights over the floor, look this far for a wall. */
    private static final double LOW = 6.0, HIGH = 10.0, REACH = 16.0;
    /** A wall nearer the centre than this is the centre's own clutter (a tree, a pillar): she posts past it. */
    private static final double NEAREST = 5.0;
    /** Where a post stands from the centre, low and high, and how tall (the peg sits on its top). */
    private static final double POST_LOW = 11.0, POST_HIGH = 13.0;
    static final int POST = 3;
    /** The high peg sits this far round from straight across, so the chords pass beside the knot, not through it. */
    private static final double SKEW = Math.toRadians(30.0);

    /** One strand: its low end, its point on the knot, its high end, its pegs, and whether it still stands. */
    static final class Strand {
        final Vec3 low, knot, high;
        @Nullable UUID lowPeg, highPeg;
        boolean whole;

        Strand(Vec3 low, Vec3 knot, Vec3 high, boolean whole) {
            this.low = low;
            this.knot = knot;
            this.high = high;
            this.whole = whole;
        }

        double lowLength() {
            return low.distanceTo(knot);
        }

        double length() {
            return lowLength() + knot.distanceTo(high);
        }

        /** The point {@code s} blocks along it from its low end, round the knot to its high end. */
        Vec3 at(double s) {
            double a = lowLength();
            if (s <= a) return low.lerp(knot, a <= 0 ? 0 : Mth.clamp(s / a, 0, 1));
            double b = knot.distanceTo(high);
            return knot.lerp(high, b <= 0 ? 0 : Mth.clamp((s - a) / b, 0, 1));
        }

        /** How far along it the point nearest {@code p} lies. */
        double nearest(Vec3 p) {
            double a = lowLength();
            double s1 = a * along(low, knot, p);
            double s2 = a + knot.distanceTo(high) * along(knot, high, p);
            return at(s1).distanceToSqr(p) <= at(s2).distanceToSqr(p) ? s1 : s2;
        }

        private static double along(Vec3 from, Vec3 to, Vec3 p) {
            Vec3 d = to.subtract(from);
            double len = d.lengthSqr();
            return len <= 0 ? 0 : Mth.clamp(p.subtract(from).dot(d) / len, 0, 1);
        }
    }

    private final List<Strand> strands = new ArrayList<>();
    private @Nullable Vec3 centre;
    /** Strands she has tried to restring this fight ({@link MatriarchAttacks}: twice a phase at most). */
    private int restrung;

    @Nullable Vec3 centre() {
        return centre;
    }

    boolean strung() {
        return !strands.isEmpty();
    }

    int size() {
        return strands.size();
    }

    Strand strand(int i) {
        return strands.get(i);
    }

    boolean whole(int i) {
        return i >= 0 && i < strands.size() && strands.get(i).whole;
    }

    boolean anyWhole() {
        return standing() > 0;
    }

    /** How many strands still stand. */
    int standing() {
        int n = 0;
        for (Strand s : strands) {
            if (s.whole) n++;
        }
        return n;
    }

    int restrung() {
        return restrung;
    }

    /** A strand still standing, other than {@code not} when another stands; -1 when none does. */
    int pick(RandomSource random, int not) {
        List<Integer> whole = new ArrayList<>();
        for (int i = 0; i < strands.size(); i++) {
            if (strands.get(i).whole && i != not) whole.add(i);
        }
        if (whole.isEmpty()) return whole(not) ? not : -1;
        return whole.get(random.nextInt(whole.size()));
    }

    /** A place on the web: a strand and how far along it. */
    record Spot(int strand, double s) {}

    /** The standing strand nearest {@code p}, and the point on it nearest, or null when none stands. */
    @Nullable Spot nearest(Vec3 p) {
        Spot best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < strands.size(); i++) {
            Strand s = strands.get(i);
            if (!s.whole) continue;
            double at = s.nearest(p);
            double d = s.at(at).distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = new Spot(i, at);
            }
        }
        return best;
    }

    /** Lays out the six strands around {@code centre} (the floor at the hollow's middle), pegs not yet driven. */
    void layOut(ServerLevel level, Vec3 centre, RandomSource random) {
        this.centre = centre;
        strands.clear();
        pending.clear();
        double turn = random.nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < STRANDS; i++) {
            Planned p = plan(level, centre, turn + i * Math.PI * 2.0 / STRANDS);
            strands.add(new Strand(p.low.at, p.knot, p.high.at, false));
            pending.add(new Anchor[]{p.low, p.high});
        }
    }

    /** A strand not strung yet: its low end on bearing {@code bearing} from the centre, its knot point, its pegs' places. */
    record Planned(double bearing, Vec3 knot, Anchor low, Anchor high) {}

    private static Planned plan(ServerLevel level, Vec3 centre, double a) {
        Vec3 knot = centre.add(Math.cos(a + Math.PI / 2) * KNOT_RADIUS, KNOT_HEIGHT, Math.sin(a + Math.PI / 2) * KNOT_RADIUS);
        return new Planned(a, knot, anchor(level, centre, a, LOW, POST_LOW), anchor(level, centre, a + Math.PI + SKEW, HIGH, POST_HIGH));
    }

    /**
     * Where she would restring a strand: on the bearing (of 24 round the centre) farthest from every strand still
     * standing, either way across, so the new line crosses the gap the group cut. Null before her web is laid out.
     */
    @Nullable Planned gap(ServerLevel level) {
        return gap(level, List.of());
    }

    /** {@link #gap(ServerLevel)}, keeping clear of the strands {@code planned} but not yet strung as well. */
    @Nullable Planned gap(ServerLevel level, List<Planned> planned) {
        if (centre == null) return null;
        double best = 0.0, widest = -1.0;
        for (int k = 0; k < 24; k++) {
            double a = k * Math.PI * 2.0 / 24;
            double gap = Math.PI;
            for (Strand s : strands) {
                if (!s.whole) continue;
                double b = Math.atan2(s.low.z - centre.z, s.low.x - centre.x);
                gap = Math.min(gap, Math.min(apart(a, b), apart(a + Math.PI, b)));
            }
            for (Planned p : planned) {
                gap = Math.min(gap, Math.min(apart(a, p.bearing()), apart(a + Math.PI, p.bearing())));
            }
            if (gap > widest) {
                widest = gap;
                best = a;
            }
        }
        return plan(level, centre, best);
    }

    /** The angle between two bearings, 0 to pi. */
    private static double apart(double a, double b) {
        return Math.abs(Mth.wrapDegrees(Math.toDegrees(a - b))) * Mth.DEG_TO_RAD;
    }

    /**
     * Strings a new strand where {@code p} planned it, with two fresh pegs (her restring). It counts as one of her
     * restrings; returns its index.
     */
    int restring(ServerLevel level, Planned p, SplinterMatriarchEntity owner) {
        int i = strands.size();
        Strand s = new Strand(p.low.at, p.knot, p.high.at, true);
        strands.add(s);
        StrandPegEntity low = drive(level, p.low, owner, i, s);
        StrandPegEntity high = drive(level, p.high, owner, i, null);
        s.lowPeg = low == null ? null : low.getUUID();
        s.highPeg = high == null ? null : high.getUUID();
        return i;
    }

    /** One restring tried (it counts whether its line holds or fails). */
    void tried() {
        restrung++;
    }

    /** Where a peg's middle goes (off the wall, or over its post), the way it faces out, and its post (0 on a wall). */
    record Anchor(Vec3 at, Direction facing, int post) {}

    private final List<Anchor[]> pending = new ArrayList<>();

    /** A peg's place: the first wall a ray from the centre meets at {@code height}, else a post on the ground. */
    private static Anchor anchor(ServerLevel level, Vec3 centre, double angle, double height, double postAt) {
        Vec3 dir = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        Vec3 from = centre.add(0, height, 0);
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(dir.scale(REACH)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().distanceTo(from) >= NEAREST) {
            Direction face = hit.getDirection();
            return new Anchor(hit.getLocation().add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.3)), face, 0);
        }
        Vec3 spot = centre.add(dir.scale(postAt));
        return new Anchor(new Vec3(spot.x, ground(level, spot) + POST + StrandPegEntity.SIZE / 2, spot.z), Direction.UP, POST);
    }

    /** The top of the ground under {@code spot}: the first solid block below a little over the floor. */
    static double ground(ServerLevel level, Vec3 spot) {
        BlockPos.MutableBlockPos p = BlockPos.containing(spot.x, spot.y + 4, spot.z).mutable();
        for (int i = 0; i < 16; i++, p.move(Direction.DOWN)) {
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return p.getY() + 1.0;
        }
        return spot.y;
    }

    /** Her arrival clip's length, and when it strings each line (3.8 s, then every 0.35 s). */
    static final int ARRIVE_TICKS = 120, STRING_AT = 76, STRING_EVERY = 7;

    /**
     * Her arrival, {@code tick} ticks into its clip: strings the next strand on the clip's beat, with a twang and a line
     * of {@code glint} down it. True once the clip is over and she should climb to her web.
     */
    boolean stringOnBeat(ServerLevel level, int tick, SplinterMatriarchEntity her, ParticleOptions glint) {
        int i = (tick - STRING_AT) / STRING_EVERY;
        if (tick >= STRING_AT && (tick - STRING_AT) % STRING_EVERY == 0 && string(level, i, her)) {
            Strand s = strand(i);
            level.playSound(null, s.low.x, s.low.y, s.low.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.HOSTILE, 3.0F, 0.7F);
            MatriarchRider.dust(level, s, glint, 1);
        }
        return tick >= ARRIVE_TICKS;
    }

    /** Strings strand {@code i}: drives its two pegs and it stands. Returns false once every laid strand is strung. */
    boolean string(ServerLevel level, int i, SplinterMatriarchEntity owner) {
        if (i >= strands.size() || i >= pending.size()) return false;
        Strand s = strands.get(i);
        Anchor[] ends = pending.get(i);
        StrandPegEntity low = drive(level, ends[0], owner, i, s);
        StrandPegEntity high = drive(level, ends[1], owner, i, null);
        s.lowPeg = low == null ? null : low.getUUID();
        s.highPeg = high == null ? null : high.getUUID();
        s.whole = true;
        return true;
    }

    private static @Nullable StrandPegEntity drive(ServerLevel level, Anchor at, SplinterMatriarchEntity owner, int strand,
            @Nullable Strand draws) {
        StrandPegEntity peg = FrontierRegistries.STRAND_PEG.get().create(level);
        if (peg == null) return null;
        peg.moveTo(at.at.x, at.at.y - StrandPegEntity.SIZE / 2, at.at.z);
        peg.anchor(owner, strand, at.facing, at.post, draws == null ? null : draws.knot, draws == null ? null : draws.high);
        level.addFreshEntity(peg);
        return peg;
    }

    /** Strand {@code i} is snapped: it falls, and its other peg comes out of the wall. False if it was already down. */
    boolean snap(ServerLevel level, int i) {
        if (!whole(i)) return false;
        Strand s = strands.get(i);
        s.whole = false;
        pull(level, s.lowPeg);
        pull(level, s.highPeg);
        return true;
    }

    private static void pull(ServerLevel level, @Nullable UUID peg) {
        Entity e = peg == null ? null : level.getEntity(peg);
        if (e instanceof StrandPegEntity p && p.isAlive()) p.pull();
    }

    /**
     * Her reset ({@link MatriarchHollow}): every peg still standing comes out and six fresh strands are strung round the
     * same centre at once, her restrings counted from nothing again. Nothing before her web is laid out.
     */
    void restringAll(ServerLevel level, SplinterMatriarchEntity owner, RandomSource random) {
        if (centre == null) return;
        clear(level);
        layOut(level, centre, random);
        for (int i = 0; i < STRANDS; i++) string(level, i, owner);
        restrung = 0;
    }

    /** The standing strand other than {@code not} whose line passes nearest {@code p}; -1 when none does. */
    int nearestOther(Vec3 p, int not) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < strands.size(); i++) {
            Strand s = strands.get(i);
            if (!s.whole || i == not) continue;
            double d = s.at(s.nearest(p)).distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** Takes the whole web down (she is dead or gone): every peg still standing. */
    void clear(ServerLevel level) {
        for (Strand s : strands) {
            pull(level, s.lowPeg);
            pull(level, s.highPeg);
            s.whole = false;
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (centre != null) tag.put("Centre", vec(centre));
        tag.putInt("Restrung", restrung);
        ListTag list = new ListTag();
        for (Strand s : strands) {
            CompoundTag one = new CompoundTag();
            one.put("Low", vec(s.low));
            one.put("Knot", vec(s.knot));
            one.put("High", vec(s.high));
            one.putBoolean("Whole", s.whole);
            if (s.lowPeg != null) one.putUUID("LowPeg", s.lowPeg);
            if (s.highPeg != null) one.putUUID("HighPeg", s.highPeg);
            list.add(one);
        }
        tag.put("Strands", list);
        return tag;
    }

    /** A web loaded with strands not yet strung (saved mid-arrival) is taken as strung: its pegs were never driven. */
    void load(CompoundTag tag) {
        centre = tag.contains("Centre") ? vec(tag.getCompound("Centre")) : null;
        restrung = tag.getInt("Restrung");
        strands.clear();
        pending.clear();
        for (Tag t : tag.getList("Strands", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            Strand s = new Strand(vec(one.getCompound("Low")), vec(one.getCompound("Knot")), vec(one.getCompound("High")),
                    one.getBoolean("Whole"));
            if (one.hasUUID("LowPeg")) s.lowPeg = one.getUUID("LowPeg");
            if (one.hasUUID("HighPeg")) s.highPeg = one.getUUID("HighPeg");
            strands.add(s);
        }
    }

    private static CompoundTag vec(Vec3 v) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("X", v.x);
        tag.putDouble("Y", v.y);
        tag.putDouble("Z", v.z);
        return tag;
    }

    private static Vec3 vec(CompoundTag tag) {
        return new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
    }
}
