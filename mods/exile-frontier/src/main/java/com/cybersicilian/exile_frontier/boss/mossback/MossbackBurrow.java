package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity.Stance;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackRig.Act;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Lead Burrow, the Engine's verb turned on you (docs/bosses/05-mossback-engine.md § Attacks): its lamp beam finds a
 * player and follows them while it digs in ({@link #DIG}); then it locks ({@link #LOCK}), its whistles shriek and a
 * lane of crushed moss runs from it toward them, to the first footing or wall or {@link #REACH} blocks; then it
 * tunnels the lane under the floor, untouchable, tearing out every vine by the root.
 * <ul>
 *   <li>Into a pier's <b>footing</b> (a block in {@link #FOOTINGS}): it bursts up onto its back, flipped
 *   {@link #FLIP} ticks ({@link #FLIP_HOT} in phase 2) with its heart to the sky, and the pier cracks; a second strike
 *   breaks it to a rubble mound.</li>
 *   <li>Into the <b>wall</b> (any other block, or the arena's edge): it erupts two blocks back, dazed {@link #DAZE}.</li>
 *   <li>Hot (phase 2): {@link #HOT_SPEED} a tick, vines over its lane catch fire, and a second burrow follows under
 *   the floor at another player with only a {@link #RELOCK} lock, unless the first one flipped it.</li>
 *   <li>Hollow: a pier that has flipped it once brakes it {@link #BRAKE} blocks short, and it comes up into a slam.</li>
 * </ul>
 * The target picks the lane: stand with a pier behind you and step aside on the shriek.
 */
final class MossbackBurrow {
    static final int DIG = 20, LOCK = 20, RELOCK = 25, RELOCK_SOLO = 40, FLIP = 60, FLIP_HOT = 45, DAZE = 20;
    static final double SPEED = 0.9, HOT_SPEED = 1.0, REACH = 30.0, HALF_WIDTH = 1.75, BRAKE = 3.0;
    /** Its blow: the unit its other blows are weighed in; and how far it throws you out of the lane. */
    static final float HIT = 1.0F;
    static final double THROW = 1.5;
    /** Blocks that are a pier's footing: shrine stone. The shrine (a later slice) builds its piers of these. */
    static final TagKey<Block> FOOTINGS = TagKey.create(Registries.BLOCK, ExileFrontier.id("mossback_footings"));
    /** A pier stands this many blocks over the floor, and spreads this far round the block struck. */
    private static final int PIER_HIGH = 6, PIER_SPAN = 2;
    /** The heart plinth's half width round the arena's centre (3×3): no lane stops at it. */
    private static final double PLINTH = 2.0;

    private enum Step { NONE, DIG, LOCK, TUNNEL, FLIPPED }

    private final MossbackEngineEntity engine;
    private Step step = Step.NONE;
    private int ticks;
    private @Nullable UUID target;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private @Nullable BlockPos footing;
    /** A toppled rolling plate across the lane (Dissonant): it flips on it as on a pier, once. */
    private @Nullable MossbackPlate stall;
    private boolean hot, second, braked;
    /** The Burn-off's approach: a marked lane that hurts nobody, to {@link #dest}, then {@link #arrive}. */
    private boolean harmless;
    private Vec3 dest = Vec3.ZERO;
    private @Nullable Runnable arrive;
    private double travelled;
    private final Set<UUID> hit = new HashSet<>();
    /** Pier strikes so far, by the column struck; Hollow's memory of piers that have flipped it. */
    private final Map<BlockPos, Integer> strikes = new HashMap<>();
    private final Map<BlockPos, BlockState> rubbled = new HashMap<>();

    MossbackBurrow(MossbackEngineEntity engine) {
        this.engine = engine;
    }

    boolean running() {
        return step != Step.NONE;
    }

    boolean flipped() {
        return step == Step.FLIPPED;
    }

    /** True while it is under the floor: nothing reaches it. */
    boolean buried() {
        return step == Step.DIG && ticks > DIG / 2 || step == Step.LOCK || step == Step.TUNNEL;
    }

    @Nullable Stance stance() {
        return switch (step) {
            case DIG -> Stance.DIGGING;
            case LOCK -> Stance.LOCKED;
            case TUNNEL -> Stance.TUNNELLING;
            case FLIPPED -> Stance.FLIPPED;
            case NONE -> null;
        };
    }

    /** Starts a burrow at {@code at}: it rears and digs in, the lamp beam on them. */
    void start(ServerLevel level, Player at, boolean hotNow) {
        target = at.getUUID();
        hot = hotNow;
        second = false;
        step = Step.DIG;
        ticks = DIG;
        engine.getNavigation().stop();
        engine.face(at.position());
        MossbackRig.sound(level, engine.position(), "dig", 2.0F, 0.9F);
        BossImpact.shake(level, engine.position(), 16.0, 0.2F, DIG);
    }

    /** Starts a burrow straight ahead with no one lit (a GameTest's, or a lost target's): the lane runs where it faces. */
    void startAhead(ServerLevel level, boolean hotNow) {
        target = null;
        hot = hotNow;
        second = false;
        step = Step.DIG;
        ticks = DIG;
        engine.getNavigation().stop();
        MossbackRig.sound(level, engine.position(), "dig", 2.0F, 0.9F);
    }

    /**
     * The Burn-off's approach (§ The memorable moment): it digs in and tunnels to {@code to}, under everything, its lane
     * marked as a burrow's but hurting nobody, then erupts there and calls {@code then}.
     */
    void approach(ServerLevel level, Vec3 to, Runnable then) {
        target = null;
        hot = false;
        second = false;
        harmless = true;
        dest = to;
        arrive = then;
        step = Step.DIG;
        ticks = DIG;
        engine.getNavigation().stop();
        engine.face(to);
        MossbackRig.sound(level, engine.position(), "dig", 2.0F, 0.9F);
    }

    void stop() {
        harmless = false;
        arrive = null;
        step = Step.NONE;
        engine.setNoGravity(false);
        engine.noPhysics = false;
    }

    void tick(ServerLevel level) {
        if (step == Step.NONE) return;
        ticks--;
        switch (step) {
            case DIG -> {
                Player p = player(level);
                if (harmless) engine.face(dest);
                if (p != null) {
                    engine.face(p.position());
                    beam(level, p);
                }
                if (ticks <= 0) lock(level, p, LOCK);
            }
            case LOCK -> {
                new GroundLane(from, to, HALF_WIDTH, MossbackRig.MOSS_DUST).draw(level, 1.0 - ticks / (double) LOCK);
                whistles(level);
                if (ticks <= 0) {
                    step = Step.TUNNEL;
                    travelled = 0.0;
                    hit.clear();
                    engine.setNoGravity(true);
                    engine.noPhysics = true;
                }
            }
            case TUNNEL -> tunnel(level);
            case FLIPPED -> {
                if (ticks % 10 == 0) MossbackRig.sound(level, engine.position(), "flipped", 1.0F, 1.0F + 0.3F * (1.0F - ticks / (float) FLIP));
                if (ticks <= 0) rightItself(level);
            }
            default -> { }
        }
    }

    /** The lamp beam: amber dust from its gauges to the target's feet. */
    private void beam(ServerLevel level, Player p) {
        Vec3 eyes = engine.position().add(0.0, 2.0, 0.0);
        Vec3 run = p.position().subtract(eyes);
        double length = run.length();
        for (double d = 1.0; d < length; d += 0.7) {
            Vec3 at = eyes.add(run.scale(d / length));
            level.sendParticles(MossbackRig.LAMP, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Fixes the lane at {@code at} (or straight ahead): its end is the first footing, wall or the reach. */
    private void lock(ServerLevel level, @Nullable Player at, int tell) {
        step = Step.LOCK;
        ticks = tell;
        from = engine.position();
        if (harmless) {
            Vec3 run = flat(dest.subtract(from));
            footing = null;
            braked = false;
            to = new Vec3(dest.x, from.y, dest.z);
            if (run.lengthSqr() > 1.0E-4) engine.face(from.add(run));
            MossbackRig.sound(level, engine.position(), "lock", 3.0F, 1.0F);
            return;
        }
        Vec3 dir = at != null ? flat(at.position().subtract(from)) : engine.getLookAngle();
        dir = flat(dir);
        if (dir.lengthSqr() < 1.0E-4) dir = new Vec3(0.0, 0.0, 1.0);
        engine.face(from.add(dir));
        footing = null;
        stall = null;
        double reach = REACH;
        List<MossbackPlate> stalls = level.getEntitiesOfClass(MossbackPlate.class, engine.getBoundingBox().inflate(REACH + 4),
                MossbackPlate::stall);
        for (double d = 1.0; d <= REACH; d += 0.5) {
            Vec3 p = from.add(dir.scale(d));
            MossbackPlate across = stallAt(stalls, p);
            if (across != null) {
                stall = across;
                reach = Math.max(0.0, d - 1.5);
                break;
            }
            if (!engine.nearCentre(p, MossbackEngineEntity.WALL)) {
                reach = d - 1.0;
                break;
            }
            // The heart plinth stands a block proud of the floor, but it tunnels under it.
            BlockPos block = engine.nearCentre(p, PLINTH) ? null : blocking(level, p, dir);
            if (block != null) {
                footing = level.getBlockState(block).is(FOOTINGS) ? block : null;
                reach = Math.max(0.0, d - 1.5);
                break;
            }
        }
        braked = footing != null && engine.hollow() && strikes.getOrDefault(pier(footing), 0) > 0;
        if (braked) reach = Math.max(0.0, reach - BRAKE);
        to = from.add(dir.scale(reach));
        MossbackRig.sound(level, engine.position(), "lock", 3.0F, hot ? 1.2F : 1.0F);
    }

    /** A whole toppled plate whose slab the lane meets at {@code at} (its width either side of the middle), or null. */
    private static @Nullable MossbackPlate stallAt(List<MossbackPlate> stalls, Vec3 at) {
        for (MossbackPlate plate : stalls) {
            if (plate.getBoundingBox().inflate(HALF_WIDTH, 0.5, HALF_WIDTH).contains(at.x, plate.getY() + 0.3, at.z)) return plate;
        }
        return null;
    }

    /** The first block that stands in the lane at body height (either edge or the middle), or null. */
    /** Blocks a player placed in the fight never stop it: the furrow heaves up and crushes them as it passes. */
    private @Nullable BlockPos blocking(ServerLevel level, Vec3 at, Vec3 dir) {
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x).scale(HALF_WIDTH - 0.3);
        for (Vec3 p : new Vec3[] {at, at.add(side), at.subtract(side)}) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos pos = BlockPos.containing(p.x, at.y + dy + 0.1, p.z);
                BlockState state = level.getBlockState(pos);
                if (!state.getCollisionShape(level, pos).isEmpty() && !(state.getBlock() instanceof CogvineBlock)
                        && !engine.guard().placed(pos)) {
                    return pos;
                }
            }
        }
        return null;
    }

    private void tunnel(ServerLevel level) {
        Vec3 run = to.subtract(from);
        double length = flat(run).length() < 1.0E-3 ? 0.0 : Math.hypot(run.x, run.z);
        double before = travelled;
        travelled = Math.min(length, travelled + (hot ? HOT_SPEED : SPEED));
        Vec3 dir = length < 1.0E-3 ? Vec3.ZERO : new Vec3(run.x / length, 0.0, run.z / length);
        Vec3 at = from.add(dir.scale(travelled));
        engine.setPos(at.x, from.y, at.z);
        Vec3 segFrom = from.add(dir.scale(before));
        for (BlockPos placed : engine.guard().inLane(segFrom, at, HALF_WIDTH)) engine.guard().crush(level, placed);
        if (harmless) {
            whistles(level);
            level.sendParticles(MossbackRig.fx(MossbackRig.P_HEAVE), at.x, at.y + 0.2, at.z, 6, 1.0, 0.1, 1.0, 0.05);
            if (travelled >= length) surface(level);
            return;
        }
        if (hot) engine.vines().burn(level, segFrom, at, HALF_WIDTH);
        else engine.vines().tear(level, segFrom, at, HALF_WIDTH);
        whistles(level);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_HEAVE), at.x, at.y + 0.2, at.z, 6, 1.0, 0.1, 1.0, 0.05);
        if (engine.tickCount % 4 == 0) MossbackRig.sound(level, at, "tunnel", 1.5F, 0.7F);
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            Vec3 off = p.position().subtract(at);
            double along = off.x * dir.x + off.z * dir.z, side = off.x * dir.z - off.z * dir.x;
            if (hit.contains(p.getUUID()) || Math.abs(along) > 1.5 || Math.abs(side) > HALF_WIDTH || Math.abs(off.y) > 2.0) continue;
            Vec3 away = new Vec3(dir.z, 0.0, -dir.x).scale(side >= 0 ? -1.0 : 1.0);
            if (engine.strike(p, "mossback_engine_burrow", HIT, away, THROW)) hit.add(p.getUUID());
        }
        if (travelled >= length) surface(level);
    }

    private void whistles(ServerLevel level) {
        Vec3 at = engine.position();
        level.sendParticles(MossbackRig.fx(MossbackRig.P_STEAM), at.x, at.y + 1.2, at.z, 2, 0.3, 0.2, 0.3, 0.02);
    }

    /** It comes up: onto its back at a footing, or dazed at a wall or the lane's end. */
    private void surface(ServerLevel level) {
        engine.setNoGravity(false);
        engine.noPhysics = false;
        Vec3 at = engine.position();
        level.sendParticles(MossbackRig.fx(MossbackRig.P_CLOD), at.x, at.y + 0.5, at.z, 30, 1.5, 0.5, 1.5, 0.2);
        BossImpact.shake(level, at, 24.0, 0.6F, 12);
        MossbackRig.sound(level, at, "erupt", 3.0F, 0.9F);
        if (harmless) {
            Runnable then = arrive;
            harmless = false;
            arrive = null;
            step = Step.NONE;
            engine.act(Act.ERUPT);
            if (then != null) then.run();
            return;
        }
        if (braked) {
            MossbackRig.sound(level, at, "brake", 2.0F, 0.6F);
            level.sendParticles(MossbackRig.fx(MossbackRig.P_SPARK), at.x, at.y + 0.5, at.z, 20, 1.0, 0.3, 1.0, 0.2);
            step = Step.NONE;
            engine.act(Act.ERUPT);
            engine.attacks().slamNearest(level);
            return;
        }
        if (footing != null) {
            flip(level, footing);
            return;
        }
        if (stall != null && stall.stall()) {
            step = Step.FLIPPED;
            ticks = hot ? FLIP_HOT : FLIP;
            engine.act(Act.ERUPT_FLIP);
            stall.spend(level);
            stall = null;
            return;
        }
        step = Step.NONE;
        Vec3 back = flat(from.subtract(to));
        if (back.lengthSqr() > 1.0E-4) {
            Vec3 b = at.add(back.normalize().scale(2.0));
            engine.setPos(b.x, at.y, b.z);
        }
        engine.act(Act.ERUPT);
        engine.reel(DAZE);
        if (hot && !second) relay(level);
    }

    private void flip(ServerLevel level, BlockPos pier) {
        step = Step.FLIPPED;
        ticks = hot ? FLIP_HOT : FLIP;
        engine.act(Act.ERUPT_FLIP);
        int struck = strikes.merge(pier(pier), 1, Integer::sum);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_CHIPS), pier.getX() + 0.5, pier.getY() + 1.0, pier.getZ() + 0.5,
                24, 0.8, 1.0, 0.8, 0.15);
        throwOff(level, pier);
        if (struck >= 2) rubble(level, pier);
    }

    /** Whoever stands on the struck pier is thrown two blocks outward, unhurt, with grace. */
    private void throwOff(ServerLevel level, BlockPos pier) {
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            if (Math.abs(p.getX() - pier.getX() - 0.5) > PIER_SPAN + 0.5 || Math.abs(p.getZ() - pier.getZ() - 0.5) > PIER_SPAN + 0.5
                    || p.getY() < pier.getY() + 2) continue;
            Vec3 out = flat(p.position().subtract(engine.centre()));
            if (out.lengthSqr() < 1.0E-4) out = new Vec3(1.0, 0.0, 0.0);
            p.knockback(0.8, -out.normalize().x, -out.normalize().z);
            p.hurtMarked = true;
            engine.director().grace(p.getUUID(), level.getGameTime());
        }
    }

    /** The second strike: the pier falls to a one-high mound of rubble; a reset stands it up again ({@link #restore}). */
    private void rubble(ServerLevel level, BlockPos pier) {
        int floor = Mth.floor(engine.centre().y);
        for (int dx = -PIER_SPAN; dx <= PIER_SPAN; dx++) {
            for (int dz = -PIER_SPAN; dz <= PIER_SPAN; dz++) {
                for (int y = floor; y <= floor + PIER_HIGH; y++) {
                    BlockPos pos = new BlockPos(pier.getX() + dx, y, pier.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!state.is(FOOTINGS)) continue;
                    rubbled.putIfAbsent(pos.immutable(), state);
                    level.setBlock(pos, y == floor ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_ALL);
                }
            }
        }
        level.sendParticles(MossbackRig.fx(MossbackRig.P_DUST), pier.getX() + 0.5, floor + 2.0, pier.getZ() + 0.5,
                60, 1.5, 2.0, 1.5, 0.05);
        BossImpact.shake(level, Vec3.atCenterOf(pier), 30.0, 0.8F, 20);
    }

    /** Stands every pier it broke back up (a reset; the shrine's stone holds its shape). */
    void restore(ServerLevel level) {
        rubbled.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL));
        rubbled.clear();
        strikes.clear();
    }

    private void rightItself(ServerLevel level) {
        step = Step.NONE;
        engine.act(Act.RIGHT_ITSELF);
        engine.reel(14);
        if (hot && !second) engine.attacks().afterFlip();
    }

    /** The hot burrow's second run: it turns under the floor for another player, a short lock and no surfacing. */
    private void relay(ServerLevel level) {
        Player next = null;
        double best = -1.0;
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            if (p.getUUID().equals(target) && engine.players(MossbackEngineEntity.PRESENT).size() > 1) continue;
            double d = p.distanceToSqr(engine);
            if (d > best) {
                best = d;
                next = p;
            }
        }
        if (next == null) return;
        second = true;
        target = next.getUUID();
        lock(level, next, engine.solo() ? RELOCK_SOLO : RELOCK);
    }

    private @Nullable Player player(ServerLevel level) {
        if (target == null) return null;
        Player p = level.getPlayerByUUID(target);
        return p != null && p.isAlive() ? p : null;
    }

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0.0, v.z);
    }

    /** The pier a struck footing block belongs to: the first one already struck within its span, else the block itself. */
    private BlockPos pier(BlockPos block) {
        for (BlockPos known : strikes.keySet()) {
            if (Math.abs(known.getX() - block.getX()) <= PIER_SPAN && Math.abs(known.getZ() - block.getZ()) <= PIER_SPAN) return known;
        }
        return new BlockPos(block.getX(), 0, block.getZ());
    }

    @Nullable LivingEntity targetEntity(ServerLevel level) {
        return player(level);
    }
}
