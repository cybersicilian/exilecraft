package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The cogvines on the Engine's floor and the root rule (docs/bosses/05-mossback-engine.md § The root rule): it sows
 * sprouts ({@link #sowRing}, {@link #sow}), its burrows tear them out by the root ({@link #tear}) or set them alight
 * ({@link #burn}), and the Burn-off runs fire along them only ({@link #startFire}).
 *
 * <p>Stand on grown vine {@link #TO_ROOT} ticks in a row (never while sprinting) and you are rooted: you can turn,
 * strike and use items but not move. Crouch {@link #STRUGGLE} times to tear free (the plan says jump, but the server
 * never sees a jump press; a crouch it does), or an ally strikes the vine at your feet, or it lets go after
 * {@link #ROOT_MAX}. Then {@link #GRACE} ticks of root grace, and the tile you stood on withers.
 */
final class MossbackVines {
    static final int TO_ROOT = 10, ROOT_MAX = 60, GRACE = 40, STRUGGLE = 3;
    /** The Burn-off's front: blocks a tick, its damage share, and seconds alight. */
    static final double FIRE_SPEED = 0.4;
    static final float FIRE_HIT = 1.125F;
    static final int FIRE_SECONDS = 4;
    /** The plinth's clear ring: no vine is ever sown within it. */
    static final double CLEAR = 3.0;
    private static final ResourceLocation ROOT_ID = ExileFrontier.id("mossback_root");

    /** A player's standing with the vines: ticks on grown vine, rooted until, crouches while rooted, grace until. */
    private static final class Hold {
        int onVine;
        long rootedUntil = Long.MIN_VALUE, graceUntil = Long.MIN_VALUE;
        int struggles;
        boolean crouched;
        BlockPos at = BlockPos.ZERO;
    }

    /** Rooted players everywhere, so an ally's blow on any vine finds whom it frees. */
    private static final Map<UUID, Hold> HOLDS = new ConcurrentHashMap<>();

    private final MossbackEngineEntity engine;
    private final Set<BlockPos> vines = new HashSet<>();
    /** The Burn-off's fire: each vine with the tick its front reaches it, and the tick it started. */
    private final List<BlockPos> fireOrder = new ArrayList<>();
    private final List<Integer> fireStep = new ArrayList<>();
    private int fireAt = -1, fireNext;
    private final Set<UUID> burnt = new HashSet<>();

    MossbackVines(MossbackEngineEntity engine) {
        this.engine = engine;
    }

    // ---- sowing and clearing ----

    /** Sprouts a {@code share} of the floor tiles between {@code inner} and {@code outer} of {@code at}. */
    int sowRing(ServerLevel level, Vec3 at, double inner, double outer, float share) {
        RandomSource rng = engine.getRandom();
        int sown = 0;
        int r = Mth.ceil(outer);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < inner || d > outer || rng.nextFloat() >= share) continue;
                if (sow(level, BlockPos.containing(at.x + dx, at.y, at.z + dz))) sown++;
            }
        }
        if (sown > 0) MossbackRig.sound(level, at, "vine_sprout", 1.0F, 0.9F);
        return sown;
    }

    /** Sprouts one tile at the floor under {@code pos} (none inside the plinth's ring, on air or on a wall). */
    boolean sow(ServerLevel level, BlockPos pos) {
        BlockPos spot = floor(level, pos);
        if (spot == null || engine.nearCentre(Vec3.atCenterOf(spot), CLEAR)) return false;
        BlockState here = level.getBlockState(spot);
        if (here.getBlock() instanceof CogvineBlock) return false;
        if (!here.isAir() && !here.canBeReplaced()) return false;
        BlockState vine = FrontierRegistries.COGVINE.get().defaultBlockState();
        if (!vine.canSurvive(level, spot)) return false;
        level.setBlock(spot, vine, Block.UPDATE_ALL);
        vines.add(spot.immutable());
        return true;
    }

    /** Grows a sprout-free vine at once (a vent's burst, later): grown, no tell of its own beyond the vent's. */
    void grow(ServerLevel level, BlockPos pos) {
        if (sow(level, pos)) {
            BlockPos spot = floor(level, pos);
            if (spot != null) level.setBlock(spot, level.getBlockState(spot).setValue(CogvineBlock.STAGE,
                    CogvineBlock.Stage.GROWN), Block.UPDATE_CLIENTS);
        }
    }

    /** Tears out every vine within {@code halfWidth} of the lane, by the root (the burrow's plough). True if any. */
    boolean tear(ServerLevel level, Vec3 from, Vec3 to, double halfWidth) {
        return lane(level, from, to, halfWidth, pos -> {
            level.removeBlock(pos, false);
            level.sendParticles(MossbackRig.fx(MossbackRig.P_MOSS), pos.getX() + 0.5, pos.getY() + 0.2,
                    pos.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.05);
        });
    }

    /** Sets alight every grown vine within {@code halfWidth} of the lane (the hot shell, phase 2). */
    boolean burn(ServerLevel level, Vec3 from, Vec3 to, double halfWidth) {
        return lane(level, from, to, halfWidth, pos -> ignite(level, pos));
    }

    private boolean lane(ServerLevel level, Vec3 from, Vec3 to, double halfWidth, java.util.function.Consumer<BlockPos> each) {
        Vec3 run = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double length = run.length();
        boolean any = false;
        for (BlockPos pos : List.copyOf(vines)) {
            Vec3 at = Vec3.atBottomCenterOf(pos).subtract(from);
            double along = length < 1.0E-3 ? 0.0 : (at.x * run.x + at.z * run.z) / length;
            if (along < -1.0 || along > length + 1.0) continue;
            double side = length < 1.0E-3 ? Math.hypot(at.x, at.z) : Math.abs(at.x * run.z - at.z * run.x) / length;
            if (side > halfWidth + 0.5 || !(level.getBlockState(pos).getBlock() instanceof CogvineBlock)) continue;
            each.accept(pos);
            any = true;
        }
        return any;
    }

    private void ignite(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CogvineBlock) || state.getValue(CogvineBlock.STAGE) == CogvineBlock.Stage.BURNING) return;
        level.setBlock(pos, state.setValue(CogvineBlock.STAGE, CogvineBlock.Stage.BURNING), Block.UPDATE_ALL);
    }

    /** Clears every vine it sowed (a reset, its death). */
    void clear(ServerLevel level) {
        for (BlockPos pos : vines) {
            if (level.getBlockState(pos).getBlock() instanceof CogvineBlock) level.removeBlock(pos, false);
        }
        vines.clear();
        fireAt = -1;
        for (UUID id : List.copyOf(HOLDS.keySet())) {
            Player p = level.getPlayerByUUID(id);
            if (p != null) free(p, HOLDS.get(id), level.getGameTime(), false);
        }
    }

    /** Vine tiles alive on the floor now. */
    int count(ServerLevel level) {
        vines.removeIf(pos -> !(level.getBlockState(pos).getBlock() instanceof CogvineBlock));
        return vines.size();
    }

    /** Whether {@code at} stands on a vine of any stage (the Plough picks whoever is nearest the new sprouts). */
    double nearestVine(Vec3 at) {
        double best = Double.MAX_VALUE;
        for (BlockPos pos : vines) best = Math.min(best, Vec3.atBottomCenterOf(pos).distanceToSqr(at));
        return Math.sqrt(best);
    }

    // ---- the Burn-off's fire: along the vines only ----

    /** Lays out the fire's run: every vine joined to one within {@code seed} of {@code centre}, by its distance along them. */
    void startFire(ServerLevel level, Vec3 centre, double seed) {
        fireOrder.clear();
        fireStep.clear();
        burnt.clear();
        count(level);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Map<BlockPos, Integer> step = new HashMap<>();
        for (BlockPos pos : vines) {
            if (Vec3.atBottomCenterOf(pos).distanceTo(centre) <= seed) {
                step.put(pos, 0);
                queue.add(pos);
            }
        }
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            fireOrder.add(at);
            fireStep.add(step.get(at));
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos next = at.relative(d).offset(0, dy, 0);
                    if (vines.contains(next) && !step.containsKey(next)) {
                        step.put(next, step.get(at) + 1);
                        queue.add(next);
                    }
                }
            }
        }
        fireAt = 0;
        fireNext = 0;
        MossbackRig.sound(level, centre, "burn_off", 4.0F, 0.8F);
    }

    /** The Burn-off's tell: every vine smokes and glows orange while the Engine docks. */
    void smoke(ServerLevel level) {
        count(level);
        for (BlockPos pos : vines) {
            level.sendParticles(MossbackRig.fx(MossbackRig.P_SOOT), pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5,
                    1, 0.3, 0.1, 0.3, 0.01);
            level.sendParticles(MossbackRig.EMBER, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 1, 0.3, 0.0, 0.3, 0.0);
        }
    }

    /** True while the Burn-off's front is still running. */
    boolean burning() {
        return fireAt >= 0;
    }

    private void tickFire(ServerLevel level) {
        if (fireAt < 0) return;
        double reach = ++fireAt * FIRE_SPEED;
        while (fireNext < fireOrder.size() && fireStep.get(fireNext) <= reach) {
            BlockPos pos = fireOrder.get(fireNext++);
            ignite(level, pos);
            level.sendParticles(MossbackRig.fx(MossbackRig.P_MOSS_FIRE), pos.getX() + 0.5, pos.getY() + 0.3,
                    pos.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.02);
        }
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            BlockState under = level.getBlockState(p.blockPosition());
            if (burnt.contains(p.getUUID()) || !(under.getBlock() instanceof CogvineBlock)
                    || under.getValue(CogvineBlock.STAGE) != CogvineBlock.Stage.BURNING) continue;
            if (engine.strike(p, FIRE_HIT, Vec3.ZERO, 0.0)) {
                p.igniteForSeconds(FIRE_SECONDS);
                burnt.add(p.getUUID());
            }
        }
        if (fireNext >= fireOrder.size()) fireAt = -1;
    }

    // ---- the root rule ----

    void tick(ServerLevel level) {
        tickFire(level);
        long now = level.getGameTime();
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            Hold hold = HOLDS.computeIfAbsent(p.getUUID(), id -> new Hold());
            if (hold.rootedUntil > now) {
                holdFast(level, p, hold, now);
                continue;
            }
            if (hold.rootedUntil != Long.MIN_VALUE) free(p, hold, now, true); // its time ran out
            boolean onGrown = CogvineBlock.grown(level.getBlockState(p.blockPosition()));
            hold.onVine = onGrown && !p.isSprinting() && hold.graceUntil <= now ? hold.onVine + 1 : 0;
            if (hold.onVine >= TO_ROOT) root(level, p, hold, now);
        }
    }

    private void root(ServerLevel level, Player p, Hold hold, long now) {
        hold.rootedUntil = now + ROOT_MAX;
        hold.struggles = 0;
        hold.crouched = p.isShiftKeyDown();
        hold.at = p.blockPosition().immutable();
        slow(p, true);
        MossbackRig.sound(level, p.position(), "vine_root", 1.0F, 1.0F);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_MOSS), p.getX(), p.getY() + 0.3, p.getZ(), 12, 0.3, 0.2, 0.3, 0.02);
    }

    private void holdFast(ServerLevel level, Player p, Hold hold, long now) {
        p.setDeltaMovement(0.0, Math.min(0.0, p.getDeltaMovement().y), 0.0);
        p.hurtMarked = true;
        boolean crouching = p.isShiftKeyDown();
        if (crouching && !hold.crouched) hold.struggles++;
        hold.crouched = crouching;
        if (hold.struggles >= STRUGGLE) free(p, hold, now, true);
    }

    private static void free(Player p, Hold hold, long now, boolean wither) {
        slow(p, false);
        hold.rootedUntil = Long.MIN_VALUE;
        hold.onVine = 0;
        hold.graceUntil = now + GRACE;
        if (wither && p.level() instanceof ServerLevel level) {
            if (level.getBlockState(hold.at).getBlock() instanceof CogvineBlock) level.removeBlock(hold.at, false);
            MossbackRig.sound(level, p.position(), "root_break", 1.0F, 1.0F);
        }
    }

    /** True while {@code player} is rooted. */
    static boolean rooted(Player player) {
        Hold hold = HOLDS.get(player.getUUID());
        return hold != null && hold.rootedUntil > player.level().getGameTime();
    }

    /** An ally struck the vine at {@code pos}: whoever it roots tears free. */
    static void struck(ServerLevel level, BlockPos pos, Player by) {
        long now = level.getGameTime();
        for (Map.Entry<UUID, Hold> e : HOLDS.entrySet()) {
            Hold hold = e.getValue();
            if (hold.rootedUntil <= now || !hold.at.equals(pos) || e.getKey().equals(by.getUUID())) continue;
            Player rooted = level.getPlayerByUUID(e.getKey());
            if (rooted != null) free(rooted, hold, now, true);
        }
    }

    private static void slow(Player p, boolean on) {
        for (var attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            AttributeInstance inst = p.getAttribute(attribute);
            if (inst == null) continue;
            inst.removeModifier(ROOT_ID);
            if (on) inst.addTransientModifier(new AttributeModifier(ROOT_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    // ---- where the floor is ----

    /** The air block on the floor at {@code pos}'s column, within two of its height; null over a hole or in a wall. */
    private static BlockPos floor(ServerLevel level, BlockPos pos) {
        for (int dy = 2; dy >= -2; dy--) {
            BlockPos at = pos.offset(0, dy, 0);
            BlockState here = level.getBlockState(at);
            if ((here.isAir() || here.canBeReplaced() || here.getBlock() instanceof CogvineBlock)
                    && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) return at;
        }
        return null;
    }

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (BlockPos pos : vines) list.add(NbtUtils.writeBlockPos(pos));
        tag.put("Vines", list);
    }

    void load(CompoundTag tag) {
        vines.clear();
        ListTag list = tag.getList("Vines", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < list.size(); i++) {
            int[] p = list.getIntArray(i);
            if (p.length == 3) vines.add(new BlockPos(p[0], p[1], p[2]));
        }
    }
}
