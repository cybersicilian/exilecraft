package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.Blow;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gleam Consort's arena (docs/bosses/12-gleam-consort.md § Summon and arena; #3147, not compiled): the gleam rim
 * at radius {@link #RADIUS}, the glaze that fills every gap in the floor inside it, and the rules that keep the fight
 * on that floor.
 * <ul>
 *   <li><b>The rim</b> rises {@link #RIM} high when it wakes ({@link #RIM_HOLLOW} under Hollow), can't be broken, and
 *   throws back whoever presses on it. It is gel through the Courtship and turns to crystal in the Veil.</li>
 *   <li><b>The void</b>: a player below the floor by {@link #VOID} within {@link #CATCH} of the bed is caught and set
 *   down a block inside the nearest rim point, for 15% and a grace. Nobody dies to the void here.</li>
 *   <li><b>Building</b>: a block set inside the rim shimmers white at once and, {@link #SPAT} ticks on, is spat out as
 *   an item at its placer's feet.</li>
 *   <li><b>Digging</b>: a floor block broken inside the rim gives nothing and refills with glaze after {@link #REFILL}
 *   ticks, lifting whoever stands in the hole; anyone {@link #DEEP} under the floor for {@link #REFILL} ticks is
 *   lifted out the same way.</li>
 *   <li><b>Gel puddles</b>: the plunge leaves four round its ring, a slow for {@link #PUDDLE} ticks.</li>
 * </ul>
 * Every block it changes sits in one {@link FightBlocks} box, put back exactly on its death and on a reset; an unload
 * keeps the record with the Consort, so the rim stands until the fight truly ends. The rim and glaze are vanilla
 * blocks until their own ship (slime, amethyst, purple stained glass): art owed, the rule is whole.
 */
final class ConsortArena {
    static final int RADIUS = 16, RIM = 3, RIM_HOLLOW = 6, VOID = 8, DEEP = 3, SPAT = 100, REFILL = 60, PUDDLE = 100;
    static final double CATCH = 24.0;
    /** The catch's blow: 15% against the plunge's 35%. */
    static final float CAUGHT = 0.43F;

    private record Puddle(Vec3 at, long until) {
    }

    private final GleamConsortEntity consort;
    private @Nullable FightBlocks blocks;
    private boolean crystal;
    private final FightBlocks.Laid placed = new FightBlocks.Laid(this::spitOut);
    private final Map<BlockPos, UUID> placers = new HashMap<>();
    private final Map<BlockPos, Long> holes = new HashMap<>();
    private final Map<UUID, Integer> deep = new HashMap<>();
    private final List<Puddle> puddles = new ArrayList<>();

    ConsortArena(GleamConsortEntity consort) {
        this.consort = consort;
    }

    private static BlockState gel() {
        return Blocks.SLIME_BLOCK.defaultBlockState();
    }

    private static BlockState glaze() {
        return Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
    }

    /** The floor's own layer: the block under the bed. */
    int floor() {
        return consort.arena().centre().getY() - 1;
    }

    boolean up() {
        return blocks != null && blocks.taken();
    }

    private double out(double x, double z) {
        BlockPos c = consort.arena().centre();
        double dx = x - (c.getX() + 0.5), dz = z - (c.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }

    private boolean rimColumn(BlockPos pos) {
        double r = out(pos.getX() + 0.5, pos.getZ() + 0.5);
        return r >= RADIUS - 0.5 && r < RADIUS + 0.5;
    }

    /** Whether {@code pos} is one of the rim's own blocks. */
    boolean rim(BlockPos pos) {
        return up() && rimColumn(pos) && pos.getY() >= floor() && pos.getY() <= floor() + RIM_HOLLOW
                && (consort.level().getBlockState(pos).is(Blocks.SLIME_BLOCK)
                        || consort.level().getBlockState(pos).is(Blocks.AMETHYST_BLOCK));
    }

    /** Whether {@code pos} lies in the fight's box and inside the rim. */
    boolean inside(BlockPos pos) {
        return up() && blocks.box().isInside(pos) && out(pos.getX() + 0.5, pos.getZ() + 0.5) < RADIUS - 0.5;
    }

    /** The rim rises and the floor's gaps glaze over. Once a fight. */
    void raise(ServerLevel level) {
        BlockPos c = consort.arena().centre();
        if (up() || c.equals(BlockPos.ZERO)) return;
        int floor = floor(), reach = RADIUS + 1;
        blocks = new FightBlocks(new BoundingBox(c.getX() - reach, floor, c.getZ() - reach,
                c.getX() + reach, floor + RIM_HOLLOW, c.getZ() + reach));
        blocks.take(level);
        int high = Resonance.hollow(level.getServer()) ? RIM_HOLLOW : RIM;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                at.set(c.getX() + dx, floor, c.getZ() + dz);
                double r = out(at.getX() + 0.5, at.getZ() + 0.5);
                if (r >= RADIUS + 0.5) continue;
                boolean gap = level.getBlockState(at).getCollisionShape(level, at).isEmpty();
                if (r >= RADIUS - 0.5) {
                    if (gap) level.setBlock(at, gel(), Block.UPDATE_ALL);
                    for (int y = 1; y <= high; y++) level.setBlock(at.setY(floor + y), gel(), Block.UPDATE_ALL);
                } else if (gap) {
                    level.setBlock(at, glaze(), Block.UPDATE_ALL);
                }
            }
        }
        ConsortRig.sound(level, consort.bed(), "rim_rise", 4.0F, 1.0F);
    }

    /** The Veil: the rim's gel sets to crystal. */
    void crystallise(ServerLevel level) {
        if (!up() || crystal) return;
        crystal = true;
        BoundingBox box = blocks.box();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (rimColumn(p) && level.getBlockState(p).is(Blocks.SLIME_BLOCK)) {
                level.setBlock(p, Blocks.AMETHYST_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** Puts back everything the fight changed: its death, a reset. Placed blocks go back to their placers first. */
    void restore(ServerLevel level) {
        placed.undoAll(level);
        placers.clear();
        holes.clear();
        deep.clear();
        puddles.clear();
        if (blocks != null && blocks.taken()) blocks.restore(level);
        blocks = null;
        crystal = false;
    }

    // ---- building and digging ----

    void placed(ServerLevel level, BlockPos pos, @Nullable Player by) {
        placed.lay(pos, level.getGameTime() + SPAT);
        if (by != null) placers.put(pos.immutable(), by.getUUID());
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.4, 0.4, 0.4, 0.01);
    }

    /** A block inside the rim was broken. True when the arena took it: nothing drops and the hole refills. */
    boolean broke(ServerLevel level, BlockPos pos) {
        if (placed.forget(pos)) { // their own block, taken back: it drops as it would anywhere
            placers.remove(pos);
            return false;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (pos.getY() == floor()) holes.put(pos.immutable(), level.getGameTime() + REFILL);
        return true;
    }

    private void spitOut(ServerLevel level, BlockPos pos, boolean early) {
        BlockState state = level.getBlockState(pos);
        UUID who = placers.remove(pos);
        if (state.isAir()) return;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Player placer = who == null ? null : level.getPlayerByUUID(who);
        Vec3 at = placer != null ? placer.position() : Vec3.atCenterOf(pos);
        ItemStack stack = new ItemStack(state.getBlock());
        if (!stack.isEmpty()) level.addFreshEntity(new ItemEntity(level, at.x, at.y + 0.2, at.z, stack));
        level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05);
    }

    // ---- its rules, every tick ----

    void puddle(ServerLevel level, Vec3 at) {
        puddles.add(new Puddle(at, level.getGameTime() + PUDDLE));
    }

    void tick(ServerLevel level) {
        if (!up()) return;
        long now = level.getGameTime();
        placed.tick(level);
        refill(level, now);
        tickPuddles(level, now);
        Vec3 bed = consort.bed();
        int floor = floor();
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(bed, bed).inflate(CATCH, 64.0, CATCH),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            double r = out(p.getX(), p.getZ());
            if (r > CATCH) continue;
            if (p.getY() < floor - VOID) {
                caught(level, p, r);
                continue;
            }
            if (r < RADIUS - 0.5 && p.getY() < floor - DEEP) {
                if (deep.merge(p.getUUID(), 1, Integer::sum) >= REFILL) {
                    deep.remove(p.getUUID());
                    liftOut(level, p, BlockPos.containing(p.getX(), floor, p.getZ()));
                }
            } else {
                deep.remove(p.getUUID());
            }
            // The rim throws back whoever presses on it from inside.
            if (r > RADIUS - 0.95 && r < RADIUS && p.getY() <= floor + 1 + RIM_HOLLOW && !consort.swallow().holds(p)) {
                Vec3 in = new Vec3(bed.x - p.getX(), 0.0, bed.z - p.getZ()).normalize();
                p.setDeltaMovement(in.scale(0.7).add(0.0, 0.25, 0.0));
                p.hurtMarked = true;
                ConsortRig.sound(level, p.position(), "rim_bounce", 1.0F, 1.0F);
            }
        }
    }

    /** "It won't let you go": out of the void, a block inside the nearest rim point. */
    private void caught(ServerLevel level, Player p, double r) {
        Vec3 bed = consort.bed();
        Vec3 dir = r < 0.5 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(p.getX() - bed.x, 0.0, p.getZ() - bed.z).normalize();
        Vec3 to = bed.add(dir.scale(RADIUS - 1.5));
        BlockPos under = BlockPos.containing(to.x, floor(), to.z);
        if (level.getBlockState(under).getCollisionShape(level, under).isEmpty()) level.setBlock(under, glaze(), Block.UPDATE_ALL);
        level.sendParticles(ConsortRig.fx(ConsortRig.P_STAR), p.getX(), p.getY(), p.getZ(), 20, 0.3, 1.0, 0.3, 0.05);
        p.teleportTo(to.x, floor() + 1.0, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        p.hurtMarked = true;
        consort.strike(p, Blow.TOUCH, CAUGHT, 0.0);
        consort.director().grace(p.getUUID(), level.getGameTime());
        ConsortRig.sound(level, to, "catch", 2.0F, 1.0F);
        level.sendParticles(ConsortRig.fx(ConsortRig.P_MOTE), to.x, floor() + 1.5, to.z, 20, 0.4, 0.8, 0.4, 0.03);
    }

    private void refill(ServerLevel level, long now) {
        Iterator<Map.Entry<BlockPos, Long>> it = holes.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> e = it.next();
            if (e.getValue() > now) continue;
            it.remove();
            BlockPos pos = e.getKey();
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
            for (LivingEntity in : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.0, 4.0, 0.0).move(0.0, -4.0, 0.0),
                    in -> in != consort)) {
                in.teleportTo(in.getX(), pos.getY() + 1.0, in.getZ());
                in.fallDistance = 0.0F;
            }
            level.setBlock(pos, glaze(), Block.UPDATE_ALL);
        }
    }

    private void liftOut(ServerLevel level, Player p, BlockPos hole) {
        if (level.getBlockState(hole).getCollisionShape(level, hole).isEmpty()) level.setBlock(hole, glaze(), Block.UPDATE_ALL);
        p.teleportTo(p.getX(), hole.getY() + 1.0, p.getZ());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), p.getX(), hole.getY() + 1.2, p.getZ(), 12, 0.4, 0.2, 0.4, 0.04);
    }

    private void tickPuddles(ServerLevel level, long now) {
        puddles.removeIf(p -> p.until <= now);
        for (Puddle puddle : puddles) {
            Vec3 at = puddle.at;
            if (consort.tickCount % 4 == 0) {
                level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), at.x, at.y + 0.1, at.z, 3, 0.6, 0.02, 0.6, 0.0);
            }
            for (Player p : level.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(1.0, 0.6, 1.0),
                    p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 2, false, false, false));
            }
        }
    }

    /** Whether at least {@code share} of the floor within the rim's reach of {@code centre} is solid (the crown's check). */
    static boolean room(ServerLevel level, BlockPos centre, double share) {
        int solid = 0, all = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz > RADIUS * RADIUS) continue;
                all++;
                at.set(centre.getX() + dx, centre.getY() - 1, centre.getZ() + dz);
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) solid++;
            }
        }
        return solid >= all * share;
    }

    void save(CompoundTag tag) {
        if (blocks != null && blocks.taken()) tag.put("ConsortRim", blocks.save());
        tag.putBoolean("ConsortCrystal", crystal);
        placed.save(tag, "ConsortPlaced");
    }

    void load(CompoundTag tag) {
        crystal = tag.getBoolean("ConsortCrystal");
        placed.load(tag, "ConsortPlaced");
        BlockPos c = consort.arena().centre();
        if (tag.contains("ConsortRim") && !c.equals(BlockPos.ZERO)) {
            int reach = RADIUS + 1;
            blocks = new FightBlocks(new BoundingBox(c.getX() - reach, c.getY() - 1, c.getZ() - reach,
                    c.getX() + reach, c.getY() - 1 + RIM_HOLLOW, c.getZ() + reach));
            blocks.load(tag.getCompound("ConsortRim"), consort.level().holderLookup(Registries.BLOCK));
        }
    }

    /** The crown, dropped back on the bed when a fight is left unfinished. */
    void returnCrown(ServerLevel level) {
        Vec3 bed = consort.bed();
        level.addFreshEntity(new ItemEntity(level, bed.x, bed.y + 0.5, bed.z,
                new ItemStack(FrontierRegistries.GLAZED_CROWN.get())));
    }
}
