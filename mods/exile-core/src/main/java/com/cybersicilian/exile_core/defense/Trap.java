package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.part.Turned;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A turret's trap mode (#1197; docs/ammo-and-turrets.md § Trap mode): what a structure's dart trap does in place of
 * a base turret's watch. Only the trap blocks have one ({@link TurretBlock#trap()}), and only structure templates place
 * those: the dispensers in any template become trap turrets ({@link TrapStage}).
 *
 * <ul>
 *   <li><b>It shoots players</b>, never mobs: one standing in its cone ({@link Turrets#TRAP_CONE}) and in sight, or,
 *   when a plate or tripwire powers it, the nearest anywhere before its face; with nobody there a trigger still looses
 *   a dart straight out, so a thrown item or a pet on the plate spends one.</li>
 *   <li><b>A tell first</b>: a click and a puff of dust {@link Turrets#TRAP_TELL} ticks before the shot, and the shot
 *   goes where the tell aimed. A player who reads it and moves is missed.</li>
 *   <li><b>Finite.</b> It draws from its own hidden store (the dispenser's nine places, its items or loot table kept
 *   by the swap), then from any container touching it, as every turret does. Empty, it is spent: no tell, no shot.</li>
 * </ul>
 * The ways past it differ in what the player does: dodge the tell, block its line, come at it from behind (out of its
 * cone) and break it, or set it off with something thrown. The block drops nothing (no loot table), and its rounds go
 * with it.
 */
final class Trap {
    /** A dispenser's nine places: the swap keeps what the template's dispenser held. */
    static final int PLACES = 9;
    /** How often, in ticks, an untriggered trap looks for a player in its cone. */
    static final int LOOK_EVERY = 4;
    /** What the trap saves on its turret: its store, a template's unrolled loot table, the trigger's reading. */
    static final java.util.Set<String> SAVE_KEYS = java.util.Set.of("Items", "LootTable", "LootTableSeed", "trap_signal");

    private final NonNullList<ItemStack> store = NonNullList.withSize(PLACES, ItemStack.EMPTY);
    /** A template's loot table, rolled into the store the first time the trap ticks. */
    @Nullable private ResourceKey<LootTable> loot;
    private long lootSeed;
    /** A neighbour changed, so the trigger is read this tick; else it is read every {@link #LOOK_EVERY} ticks. */
    private boolean stirred = true;
    /** The trigger's last reading: a plate held down sets the trap off once, not every tick. */
    private boolean signal;
    /** Where the pending tell aimed, or null when none is pending. Not saved: a tell lasts half a second. */
    @Nullable private Vec3 spot;
    private long toldAt = Long.MIN_VALUE / 2, shotAt = Long.MIN_VALUE / 2;

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < PLACES; i++) store.set(i, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, store, registries);
        loot = null;
        if (tag.contains("LootTable", 8)) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("LootTable"));
            if (id != null) loot = ResourceKey.create(Registries.LOOT_TABLE, id);
            lootSeed = tag.getLong("LootTableSeed");
        }
        signal = tag.getBoolean("trap_signal");
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        ContainerHelper.saveAllItems(tag, store, registries);
        if (loot != null) {
            tag.putString("LootTable", loot.location().toString());
            if (lootSeed != 0) tag.putLong("LootTableSeed", lootSeed);
        }
        if (signal) tag.putBoolean("trap_signal", true);
    }

    /** When the last tell began and the last dart left, in game ticks (for the GameTest). */
    long toldAt() { return toldAt; }

    long shotAt() { return shotAt; }

    /** Rounds its own store holds for {@code launcher} (the containers touching it are counted by the turret). */
    int rounds(Launcher launcher) {
        int n = 0;
        for (ItemStack s : store) if (launcher.accepts(s)) n += s.getCount();
        return n;
    }

    /** Puts {@code stack} in the store (a test's, or a loot roll's); what doesn't fit is lost. */
    void stock(ItemStack stack) {
        for (int i = 0; i < PLACES && !stack.isEmpty(); i++) {
            ItemStack in = store.get(i);
            if (in.isEmpty()) {
                store.set(i, stack.copy());
                return;
            }
            if (ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(move);
                stack = stack.copyWithCount(stack.getCount() - move);
            }
        }
    }

    /** A block beside the trap changed: read the trigger on the next tick. */
    void stir() { stirred = true; }

    /**
     * A direct signal can inspect the block behind a neighbour, then Goety checks the conductor's
     * own neighbours for polar crystals. Never synchronously generate those chunks from a trap tick
     * (#3573). The trap's own chunk is already ticking. getChunkNow neither tickets nor waits.
     */
    static boolean signalReady(ServerLevel level, BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        for (int cx = (x - 3) >> 4; cx <= (x + 3) >> 4; cx++) {
            for (int cz = (z - 3) >> 4; cz <= (z + 3) >> 4; cz++) {
                if (cx == x >> 4 && cz == z >> 4) continue;
                if (level.getChunkSource().getChunkNow(cx, cz) == null) return false;
            }
        }
        return true;
    }

    // In the full pack a stone plate can report POWERED while the adjacent block gets
    // no weak power. Read contact only on a change or while holding a rising edge.
    private static boolean pressedBeside(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var state = level.getBlockState(pos.relative(side));
            if (state.getBlock() instanceof PressurePlateBlock && state.getValue(PressurePlateBlock.POWERED)) return true;
        }
        return false;
    }

    /** One tick of the trap (every tick, so the tell keeps its timing). */
    void tick(TurretBlockEntity be, ServerLevel level, BlockPos pos, Launcher launcher) {
        long now = level.getGameTime();
        if (loot != null) unpack(be, level, pos);
        // Reading the trigger asks a dozen blocks for their signal, and a tomb holds many traps: only when one of them
        // changed, or on this trap's own beat (which catches the cell above, that tells no one).
        boolean beat = Math.floorMod(now + pos.hashCode(), LOOK_EVERY) == 0;
        boolean powered = signal;
        // Preserve the last signal and any pending neighbour change until a complete read is possible.
        if ((stirred || beat) && signalReady(level, pos)) {
            powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.above())
                    || ((stirred || signal) && pressedBeside(level, pos));
            stirred = false;
        }
        boolean triggered = powered && !signal;
        if (powered != signal) {
            signal = powered;
            be.setChanged();
        }
        // Sample wiring above on every required tick. A pending tell ignores subsequent edges.
        if (spot != null ? now - toldAt < Turrets.TRAP_TELL : !triggered && !beat) return;
        Direction face = Turned.facing(be.getBlockState());
        Vec3 muzzle = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.7));
        if (launcher.muzzle(level, pos) == null) return;
        Turrets.Profile p = launcher.profile();
        if (spot != null) {
            shoot(be, level, pos, launcher, muzzle, p, now);
            return;
        }
        if (!Turrets.ready(now, shotAt, p.interval())) return;
        if (!triggered && !inRange(level, muzzle, p.range())) return;
        if (!hasRound(level, pos, launcher)) return;
        Player target = target(level, muzzle, face, p.range(), triggered ? Turrets.TRAP_FRONT : Turrets.TRAP_CONE);
        Vec3 at = target != null ? target.getBoundingBox().getCenter()
                : triggered ? muzzle.add(Vec3.atLowerCornerOf(face.getNormal()).scale(p.range())) : null;
        if (at == null) return;
        spot = at;
        toldAt = now;
        level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0f, 1.4f);
        level.sendParticles(ParticleTypes.POOF, muzzle.x, muzzle.y, muzzle.z, 4, 0.1, 0.1, 0.1, 0.01);
    }

    private void shoot(TurretBlockEntity be, ServerLevel level, BlockPos pos, Launcher launcher, Vec3 muzzle,
                       Turrets.Profile p, long now) {
        Vec3 at = spot;
        spot = null;
        shotAt = now;
        Turrets.Aim aim = TurretBlockEntity.aimAt(muzzle, at, p);
        if (aim == null) return;
        ItemStack round = draw(level, pos, launcher);
        if (round.isEmpty()) return;
        be.setChanged();
        if (!launcher.fire(level, pos, muzzle, null, aim, round)) stock(round);
    }

    /** Skip inventory scans in deserted tombs. The actual target query still decides ties and sight. */
    private static boolean inRange(ServerLevel level, Vec3 muzzle, double range) {
        for (Player player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative()
                    && player.getBoundingBox().getCenter().distanceToSqr(muzzle) <= range * range) return true;
        }
        return false;
    }

    /** The nearest player, not in creative or spectating, within {@code range}, in sight and within {@code cone} of the face. */
    @Nullable
    static Player target(ServerLevel level, Vec3 muzzle, Direction face, double range, double cone) {
        List<Player> players = level.getEntitiesOfClass(Player.class, AABB.ofSize(muzzle, range * 2, range * 2, range * 2),
                pl -> pl.isAlive() && !pl.isSpectator() && !pl.isCreative());
        List<Turrets.Candidate> candidates = new ArrayList<>(players.size());
        for (Player pl : players) {
            Vec3 at = pl.getBoundingBox().getCenter();
            double dx = at.x - muzzle.x, dy = at.y - muzzle.y, dz = at.z - muzzle.z;
            boolean seen = Turrets.inCone(dx, dy, dz, face.getStepX(), face.getStepZ(), cone)
                    && TurretBlockEntity.inSight(level, muzzle, at);
            candidates.add(new Turrets.Candidate(dx, dy, dz, false, seen));
        }
        int i = Turrets.pick(candidates, range, Turrets.Priority.NEAREST);
        return i < 0 ? null : players.get(i);
    }

    private boolean hasRound(ServerLevel level, BlockPos pos, Launcher launcher) {
        return rounds(launcher) > 0 || TurretBlockEntity.hasRound(level, pos, launcher);
    }

    /** One round from its own store first, then from the containers touching it. */
    private ItemStack draw(ServerLevel level, BlockPos pos, Launcher launcher) {
        for (ItemStack s : store) {
            if (launcher.accepts(s)) return s.split(1);
        }
        return TurretBlockEntity.draw(level, pos, launcher);
    }

    /** Rolls the template's loot table into the store, once. */
    private void unpack(TurretBlockEntity be, ServerLevel level, BlockPos pos) {
        ResourceKey<LootTable> key = loot;
        loot = null;
        be.setChanged();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.CHEST);
        for (ItemStack s : lootSeed == 0 ? table.getRandomItems(params) : table.getRandomItems(params, lootSeed)) stock(s);
    }
}
