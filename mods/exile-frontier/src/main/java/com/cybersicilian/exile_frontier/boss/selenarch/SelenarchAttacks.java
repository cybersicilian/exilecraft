package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchCharge.Leg;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchRig.Act;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Selenarch's attacks (docs/bosses/26-selenarch.md § Attacks), each a fair blow through {@code FrontierBoss.windup}
 * with its tell on the floor, asked of the {@code AttackDirector} first. Damage is its attack damage (the Charge's
 * blow, 30% of an on-band player's health) times the blow's weight. Almost every blow throws you outward: the verb
 * turned on you.
 * <ul>
 *   <li>Phase 1, the Count: the <b>Charge</b> ({@link SelenarchCharge}), the <b>Bound</b> (a slow leap onto a marked
 *   circle, a ring of regolith thrown outward, which cover breaks), the <b>Horn Hook</b> (a 120° sweep that throws you
 *   along its tangent; gone once the left horn snaps) and the <b>Regolith Toss</b> (its own {@link SelenarchSlab}).</li>
 *   <li>Phase 2, the Wane: the <b>Double Charge</b> (two legs hinged, both drawn at once) and the <b>Plate Shed</b>
 *   (after a fall, the broken plate's fragments land as low cover for {@link #SHED_LIFE} ticks).</li>
 *   <li>Phase 3, Perigee: the <b>Stampede</b> (three lanes fanned, four with eight players) and the <b>Ring Flare</b>
 *   (a ring of light per phase so far, each with one dark gap to step through).</li>
 * </ul>
 * Not yet: the Terminator (the Core's climate line sweeping the Shelf), Perigee's climb of the dome and its tilting
 * bowl, and the First Ring's slumping tors, all of which wait for the Shelf structure.
 */
final class SelenarchAttacks {
    enum Move { CHARGE, BOUND, HOOK, TOSS, DOUBLE, STAMPEDE, FLARE }

    static final int REST = 30, REST_LATE = 20;
    static final int BOUND_TELL = 40, BOUND_FLIGHT = 30, HOOK_TELL = 18, TOSS_TELL = 28, TOSS_FLIGHT = 22,
            FLARE_TELL = 24, FLARE_EVERY = 12, PERIGEE_TELL = 80, PERIGEE_FLIGHT = 36, SHED_TELL = 24, SHED_LIFE = 600;
    /** Weights of its attack damage: the Charge is the unit. */
    static final float BOUND = 0.83F, RING = 0.27F, HOOK = 0.67F, TOSS = 0.6F, SHED = 0.4F, FLARE = 0.5F;
    static final double BOUND_RADIUS = 5.0, BOUND_RISE = 7.0, RING_OUTER = 10.0, HOOK_INNER = 1.5, HOOK_OUTER = 8.0,
            HOOK_HALF = 60.0, TOSS_RADIUS = 3.0, PERIGEE_RADIUS = 16.0, PERIGEE_RISE = 14.0;
    /** The Ring Flare: walking pace, how far a ring runs, its dark gap's half width (degrees), how thick it hits. */
    static final double FLARE_SPEED = 0.21, FLARE_REACH = 28.0, FLARE_GAP = 22.0, FLARE_BAND = 0.7;
    /** The Double Charge's hinge angle and first leg; the Stampede's fan. */
    static final double HINGE = 75.0, HINGE_LEG = 16.0, FAN = 40.0, STAMPEDE_LEG = 14.0;
    static final int STAMPEDE_LANES = 3, STAMPEDE_LANES_EIGHT = 4;
    /** Throws, as knockback strengths. */
    static final double THROW_HOOK = 1.8, THROW_BOUND = 1.4, THROW_RING = 0.9, THROW_FLARE = 0.8;

    /** A ring of light running outward from where it flared. */
    private static final class Flare {
        final Vec3 centre;
        final double gap;
        double radius = 2.0;
        int wait;
        final Set<UUID> hit = new HashSet<>();

        Flare(Vec3 centre, double gap, int wait) {
            this.centre = centre;
            this.gap = gap;
            this.wait = wait;
        }
    }

    /** A plate's fragment standing as cover: its blocks and the tick it crumbles. */
    private record Shard(List<BlockPos> blocks, long until) {}

    private final SelenarchEntity ram;
    private int cooldown = 60;
    private final List<Flare> flares = new ArrayList<>();
    private final List<Shard> shards = new ArrayList<>();

    SelenarchAttacks(SelenarchEntity ram) {
        this.ram = ram;
    }

    /** Server: picks and starts its next blow when it has rested. */
    void tick(ServerLevel level) {
        if (ram.busy()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity target = ram.getTarget();
        if (target == null || !target.isAlive()) return;
        Move move = pick(target);
        cooldown = move != null && perform(level, move, target) ? (ram.phase() >= 3 ? REST_LATE : REST) : 10;
    }

    /** Server, every tick whatever it does: runs its flares, and crumbles fragments past their time. */
    void tickHazards(ServerLevel level) {
        flares.removeIf(f -> flare(level, f));
        long now = level.getGameTime();
        shards.removeIf(s -> {
            if (now < s.until()) return false;
            crumble(level, s);
            return true;
        });
    }

    /** Takes down everything it left: fragments back to air, flares out (death, reset). */
    void clear(ServerLevel level) {
        for (Shard s : shards) crumble(level, s);
        shards.clear();
        flares.clear();
    }

    // ---- choosing ----

    private @Nullable Move pick(LivingEntity target) {
        double d = ram.distanceTo(target);
        int phase = ram.phase();
        List<Move> deck = new ArrayList<>();
        add(deck, Move.CHARGE, d >= 6.0 ? 3 : 1);
        add(deck, Move.BOUND, d >= 6.0 && d <= 26.0 ? 2 : 0);
        add(deck, Move.HOOK, d <= HOOK_OUTER && !ram.parts().broken(SelenarchRig.HORN_L) ? 3 : 0);
        add(deck, Move.TOSS, d >= 8.0 ? 2 : 0);
        add(deck, Move.DOUBLE, phase >= 2 ? 2 : 0);
        add(deck, Move.STAMPEDE, phase >= 3 ? 2 : 0);
        add(deck, Move.FLARE, phase >= 3 && flares.isEmpty() ? 2 : 0);
        return deck.isEmpty() ? null : deck.get(ram.getRandom().nextInt(deck.size()));
    }

    private static void add(List<Move> deck, Move move, int weight) {
        for (int i = 0; i < weight; i++) deck.add(move);
    }

    private boolean perform(ServerLevel level, Move move, LivingEntity target) {
        return switch (move) {
            case CHARGE -> charge(level, target);
            case DOUBLE -> doubleCharge(level, target);
            case STAMPEDE -> stampede(level, target);
            case BOUND -> bound(level, target);
            case HOOK -> hook(level, target);
            case TOSS -> toss(level, target);
            case FLARE -> ringFlare(level);
        };
    }

    private long now() {
        return ram.level().getGameTime();
    }

    private Vec3 toward(LivingEntity target) {
        Vec3 flat = new Vec3(target.getX() - ram.getX(), 0.0, target.getZ() - ram.getZ());
        return flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, ram.getYRot()) : flat.normalize();
    }

    // ---- the charges ----

    private boolean charge(ServerLevel level, LivingEntity target) {
        Leg leg = ram.charge().leg(level, ram.position(), toward(target), SelenarchCharge.REACH);
        return leg != null && ram.charge().start(List.of(leg), SelenarchCharge.TELL, target.getUUID());
    }

    /** Two legs hinged at a marked point; the second turns toward the Shelf's middle, so the hinge skid faces out. */
    private boolean doubleCharge(ServerLevel level, LivingEntity target) {
        Vec3 dir = toward(target);
        Leg first = ram.charge().leg(level, ram.position(), dir, HINGE_LEG);
        if (first == null) return false;
        Vec3 left = dir.yRot((float) Math.toRadians(HINGE)), right = dir.yRot((float) -Math.toRadians(HINGE));
        Vec3 in = ram.centre().subtract(first.to());
        Leg second = ram.charge().leg(level, first.to(), left.dot(in) >= right.dot(in) ? left : right, SelenarchCharge.REACH);
        if (second == null) return false;
        return ram.charge().start(List.of(first, second), SelenarchCharge.TELL, target.getUUID());
    }

    /** Lanes fanned out one after another, each from the last one's end: the gaps between stay safe. */
    private boolean stampede(ServerLevel level, LivingEntity target) {
        int lanes = ram.players(SelenarchEntity.PRESENT).size() >= 8 ? STAMPEDE_LANES_EIGHT : STAMPEDE_LANES;
        Vec3 dir = toward(target), from = ram.position();
        List<Leg> plan = new ArrayList<>();
        for (int i = 0; i < lanes; i++) {
            double turn = (i - (lanes - 1) / 2.0) * FAN;
            Leg leg = ram.charge().leg(level, from, dir.yRot((float) Math.toRadians(turn)), STAMPEDE_LEG);
            if (leg == null) break;
            plan.add(leg);
            from = leg.to();
        }
        return plan.size() >= 2 && ram.charge().start(plan, SelenarchCharge.STAMPEDE_TELL, null);
    }

    // ---- the Bound ----

    /** A crouch, its shadow drawn where it lands, a slow arc (light all the way), a landing and a ring of regolith. */
    private boolean bound(ServerLevel level, LivingEntity target) {
        Vec3 land = ram.shelfSpot(target.position(), BOUND_RADIUS);
        if (!ram.director().admit(target.getUUID(), now(), BOUND_TELL + BOUND_FLIGHT)) return false;
        leap(level, land, BOUND_TELL, BOUND_FLIGHT, BOUND_RISE, BOUND_RADIUS, BOUND);
        return true;
    }

    /** A leap onto {@code land}: the crouch for {@code tell} ticks, then {@code flight} in the air, its circle drawn throughout. */
    private void leap(ServerLevel level, Vec3 land, int tell, int flight, double rise, double radius, float weight) {
        ram.face(land);
        ram.act(Act.BOUND_WINDUP);
        ram.windUp(tell + flight, new GroundMark(land, radius, SelenarchRig.DUST), () -> {});
        ram.windUp(tell, null, () -> ram.fly(new Leap(ram.position(), land, flight, rise),
                () -> slam(level, ram.position(), radius, weight, true)));
    }

    /**
     * It comes down at {@code at}: everyone within {@code radius} takes {@code weight} and is thrown out; with
     * {@code ring}, a ring of regolith runs on to {@link #RING_OUTER} past it, and cover (a tor, a fragment) breaks it.
     * Nothing if it came down over nothing (pushed off the Lip in the air: then it falls).
     */
    void slam(ServerLevel level, Vec3 at, double radius, float weight, boolean ring) {
        if (!ram.grounded()) return;
        ram.act(Act.LAND);
        SelenarchRig.sound(level, at, SelenarchRig.S_LAND, 4.0F, 0.8F);
        BossImpact.shake(level, at, radius * 4.0, Math.min(1.0F, (float) (radius / 16.0) + 0.4F), 20);
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), at.x, at.y + 0.3, at.z, 60, radius * 0.5, 0.2,
                radius * 0.5, 0.2);
        double outer = radius + RING_OUTER - BOUND_RADIUS;
        for (Player p : ram.players(outer + 1.0)) {
            Vec3 out = p.position().subtract(at);
            double d = Math.sqrt(out.x * out.x + out.z * out.z);
            if (Math.abs(p.getY() - at.y) > 4.0) continue;
            if (d <= radius) {
                ram.strike(p, weight, out, THROW_BOUND);
            } else if (ring && d <= outer && clear(level, at, p.position())) {
                ram.strike(p, RING, out, THROW_RING);
            }
        }
    }

    /** Whether the regolith ring runs from {@code from} to {@code to} unbroken by cover. */
    private boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 a = from.add(0.0, 1.0, 0.0), b = to.add(0.0, 1.0, 0.0);
        return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ram)).getType()
                == HitResult.Type.MISS;
    }

    // ---- the Horn Hook and the Regolith Toss ----

    /** The left horn swept low through a 120° arc; whoever it catches is thrown along the sweep. */
    private boolean hook(ServerLevel level, LivingEntity target) {
        if (!ram.director().admit(target.getUUID(), now(), HOOK_TELL)) return false;
        ram.face(target.position());
        GroundArc arc = new GroundArc(ram.position(), ram.getYRot(), HOOK_INNER, HOOK_OUTER, HOOK_HALF, SelenarchRig.DUST);
        ram.act(Act.HOOK);
        ram.windUp(HOOK_TELL, arc, () -> {
            for (Player p : ram.players(HOOK_OUTER + 1.0)) {
                if (!arc.contains(p.position()) || Math.abs(p.getY() - ram.getY()) > 5.0) continue;
                Vec3 out = p.position().subtract(arc.centre());
                ram.strike(p, HOOK, new Vec3(out.z, 0.0, -out.x).add(out.scale(0.3)), THROW_HOOK); // along the sweep
            }
        });
        return true;
    }

    /** A slab scooped on the horns and flung onto a marked circle, splashing dust in parabolas. */
    private boolean toss(ServerLevel level, LivingEntity target) {
        if (!ram.director().admit(target.getUUID(), now(), TOSS_TELL + TOSS_FLIGHT)) return false;
        Vec3 land = ram.ground(target.position());
        ram.face(land);
        ram.act(Act.TOSS);
        ram.windUp(TOSS_TELL + TOSS_FLIGHT, new GroundMark(land, TOSS_RADIUS, SelenarchRig.DUST), () -> {});
        ram.windUp(TOSS_TELL, null, () -> {
            Vec3 horns = ram.position().add(Vec3.directionFromRotation(0.0F, ram.getYRot()).scale(4.0))
                    .add(0.0, ram.getBbHeight() * 0.8, 0.0);
            SelenarchSlab.lob(level, ram, horns, land, TOSS_FLIGHT);
        });
        return true;
    }

    // ---- the Ring Flare ----

    /** Its horns blaze; a ring of light per phase so far runs outward at walking pace, each with one dark gap. */
    private boolean ringFlare(ServerLevel level) {
        if (!ram.director().admit(null, now(), FLARE_TELL)) return false;
        Vec3 at = ram.position();
        RandomSource random = ram.getRandom();
        List<Flare> lit = new ArrayList<>();
        for (int i = 0; i < ram.phase(); i++) lit.add(new Flare(at, random.nextDouble() * 360.0, i * FLARE_EVERY));
        Vec3 horns = at.add(0.0, ram.getBbHeight(), 0.0);
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_RING), horns.x, horns.y, horns.z, 30, 1.2, 0.6, 1.2, 0.02);
        GroundTell shown = (lvl, progress) -> {
            for (Flare f : lit) ring(lvl, f, 2.0 + 4.0 * progress);
        };
        ram.windUp(FLARE_TELL, shown, () -> flares.addAll(lit));
        return true;
    }

    /** Runs one ring a tick; true when it has run its course. */
    private boolean flare(ServerLevel level, Flare f) {
        if (f.wait > 0) {
            if (--f.wait == 0) SelenarchRig.sound(level, f.centre, SelenarchRig.S_RING, 3.0F, 1.2F);
            return false;
        }
        f.radius += FLARE_SPEED;
        if (level.getGameTime() % 2 == 0) ring(level, f, f.radius);
        for (Player p : ram.players(FLARE_REACH + 2.0)) {
            Vec3 out = p.position().subtract(f.centre);
            double d = Math.sqrt(out.x * out.x + out.z * out.z);
            if (Math.abs(d - f.radius) > FLARE_BAND || Math.abs(p.getY() - f.centre.y) > 3.0 || inGap(f, out)) continue;
            if (f.hit.add(p.getUUID())) ram.strike(p, FLARE, out, THROW_FLARE);
        }
        return f.radius >= FLARE_REACH;
    }

    private static boolean inGap(Flare f, Vec3 out) {
        double bearing = Math.toDegrees(Math.atan2(out.z, out.x));
        return Math.abs(Mth.wrapDegrees(bearing - f.gap)) <= FLARE_GAP;
    }

    /** Draws a ring of light at {@code radius}, its gap left dark. */
    private void ring(ServerLevel level, Flare f, double radius) {
        int points = Math.max(12, (int) (radius * Math.PI * 2.0 / 0.9));
        for (int i = 0; i < points; i++) {
            double a = i * 360.0 / points;
            if (Math.abs(Mth.wrapDegrees(a - f.gap)) <= FLARE_GAP) continue;
            double r = Math.toRadians(a);
            level.sendParticles(SelenarchRig.fx(SelenarchRig.P_RING), f.centre.x + Math.cos(r) * radius,
                    f.centre.y + 0.15, f.centre.z + Math.sin(r) * radius, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    // ---- the phase beats ----

    /** 65%, the First Ring: it stops and roars, and one horn ring lights. */
    void firstRing(ServerLevel level) {
        ram.charge().stop();
        ram.reel(30);
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_BREATH), ram.getX(), ram.getEyeY(), ram.getZ(),
                40, 1.0, 0.5, 1.0, 0.05);
    }

    /**
     * 30%, Perigee: in slice 1 it gathers where it stands and comes down across the Shelf's middle in one Bound whose
     * shadow covers a third of the mesa ({@link #PERIGEE_RADIUS}), {@link #PERIGEE_TELL} ticks drawn.
     */
    void perigee(ServerLevel level) {
        ram.charge().stop();
        ram.director().admit(null, now(), PERIGEE_TELL);
        leap(level, ram.ground(ram.centre()), PERIGEE_TELL - PERIGEE_FLIGHT, PERIGEE_FLIGHT, PERIGEE_RISE,
                PERIGEE_RADIUS, 1.0F);
    }

    // ---- the Plate Shed ----

    /** The broken plate's fragments fly out to marked spots and land as low cover, fight blocks for {@link #SHED_LIFE}. */
    void shed(ServerLevel level, Vec3 at) {
        RandomSource random = ram.getRandom();
        for (int i = 0; i < 3; i++) {
            double a = random.nextDouble() * Math.PI * 2.0, d = 6.0 + random.nextDouble() * 4.0;
            Vec3 spot = ram.ground(at.add(Math.cos(a) * d, 0.0, Math.sin(a) * d));
            level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), at.x, at.y + 4.0, at.z, 8, 0.5, 0.5, 0.5, 0.2);
            ram.windUp(SHED_TELL, new GroundMark(spot, 1.5, SelenarchRig.DUST), () -> fragment(level, spot, a));
        }
    }

    /** A fragment lands: whoever stands under it is struck, and it stands three wide and two high, square to its flight. */
    private void fragment(ServerLevel level, Vec3 spot, double flight) {
        for (Player p : ram.players(SelenarchEntity.PRESENT)) {
            if (p.position().distanceToSqr(spot) <= 1.5 * 1.5 + 0.5) ram.strike(p, SHED, p.position().subtract(spot), 0.5);
        }
        BlockPos base = BlockPos.containing(spot);
        int sx = (int) Math.round(-Math.sin(flight)), sz = (int) Math.round(Math.cos(flight));
        List<BlockPos> placed = new ArrayList<>();
        BlockState plate = Blocks.CALCITE.defaultBlockState();
        for (int w = -1; w <= 1; w++) {
            for (int h = 0; h < 2; h++) {
                BlockPos p = base.offset(sx * w, h, sz * w);
                if (!level.getBlockState(p).canBeReplaced()) continue;
                level.setBlock(p, plate, Block.UPDATE_ALL);
                placed.add(p);
            }
        }
        if (!placed.isEmpty()) shards.add(new Shard(List.copyOf(placed), level.getGameTime() + SHED_LIFE));
        SelenarchRig.sound(level, spot, SelenarchRig.S_LAND, 1.5F, 1.4F);
    }

    private static void crumble(ServerLevel level, Shard s) {
        for (BlockPos p : s.blocks()) {
            if (level.isLoaded(p) && level.getBlockState(p).is(Blocks.CALCITE)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
