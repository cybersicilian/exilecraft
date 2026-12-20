package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Act 10's broken world — gravity and terrain drift near open rifts (#2379; docs/progression/eldritch-end.md):
 * <ul>
 *   <li>Surface blocks within {@link #DRIFT_RADIUS} blocks of an open Overworld rift drift upward and hang suspended
 *       in the air (up to {@link #MAX_LIFTED_PER_RIFT} per rift, skipping unbreakable blocks, crying obsidian anchors,
 *       fluids, and block entities).</li>
 *   <li>Airborne entities within {@link #ENTITY_RADIUS} blocks feel unstable upward buoyancy, and the Draw hums
 *       periodically around the open tear.</li>
 *   <li>When the rift closes ({@link #onRiftClosed}), every suspended block tied to it drops back down as a
 *       {@link FallingBlockEntity} (or restores cleanly if obstructed).</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class BrokenWorldGravity extends SavedData {
    private static final String NAME = "exile_frontier_broken_world_gravity";
    public static final int DRIFT_RADIUS = 16;
    public static final int ENTITY_RADIUS = 12;
    public static final int MAX_LIFTED_PER_RIFT = 12;
    private static final int LIFT_INTERVAL = 40;
    private static final int DRAW_SOUND_INTERVAL = 160;

    public record Lifted(BlockPos origin, BlockPos suspended, BlockState state) {}

    private final Map<Long, List<Lifted>> byRift = new LinkedHashMap<>();

    public static BrokenWorldGravity of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(BrokenWorldGravity::new, BrokenWorldGravity::load, null), NAME);
    }

    /** Number of blocks currently suspended around {@code riftPos}. */
    public static int liftedCount(MinecraftServer server, BlockPos riftPos) {
        return of(server).byRift.getOrDefault(riftPos.asLong(), List.of()).size();
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.players().isEmpty()) return;
        long tick = level.getGameTime();
        List<BlockPos> rifts = RiftFinds.openRifts(level.getServer());
        // A closed rift may have left blocks in unloaded chunks. Retry when those chunks return,
        // including after a server restart, without forcing them to load.
        if (tick % LIFT_INTERVAL == 0L) {
            BrokenWorldGravity data = of(level.getServer());
            RiftFinds finds = RiftFinds.of(level.getServer());
            for (long key : new ArrayList<>(data.byRift.keySet())) {
                if (!finds.isOpen(key)) releaseLoaded(level, data, key);
            }
        }
        if (rifts.isEmpty()) return;

        for (BlockPos rift : rifts) {
            if (!level.isLoaded(rift)) continue;
            // Subtle upward gravity drift for entities near the open rift
            if ((tick & 3L) == 0L) {
                AABB zone = new AABB(rift).inflate(ENTITY_RADIUS);
                for (Entity ent : level.getEntitiesOfClass(Entity.class, zone)) {
                    if (ent.isSpectator() || ent.isNoGravity()) continue;
                    Vec3 v = ent.getDeltaMovement();
                    if (!ent.onGround() && v.y < 0.12) {
                        ent.setDeltaMovement(v.x, Math.min(0.12, v.y + 0.03), v.z);
                        ent.fallDistance = 0.0F;
                    }
                }
            }
            // Lift one loose surface block every LIFT_INTERVAL ticks up to cap
            if (tick % LIFT_INTERVAL == 0L) {
                liftOneAround(level, rift);
            }
            // Periodic low Draw hum beside open rifts
            if (tick % DRAW_SOUND_INTERVAL == 0L) {
                level.playSound(null, rift, SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.45F, 0.52F);
            }
        }
    }

    /** Attempts to lift one valid surface block near {@code riftPos}; returns true when a block was lifted. */
    public static boolean liftOneAround(ServerLevel level, BlockPos riftPos) {
        BrokenWorldGravity data = of(level.getServer());
        List<Lifted> list = data.byRift.computeIfAbsent(riftPos.asLong(), k -> new ArrayList<>());
        if (list.size() >= MAX_LIFTED_PER_RIFT) return false;

        RandomSource rng = level.getRandom();
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = rng.nextInt(DRIFT_RADIUS * 2 + 1) - DRIFT_RADIUS;
            int dz = rng.nextInt(DRIFT_RADIUS * 2 + 1) - DRIFT_RADIUS;
            if (dx * dx + dz * dz < 4 || dx * dx + dz * dz > DRIFT_RADIUS * DRIFT_RADIUS) continue;
            int dy = rng.nextInt(5) - 2;
            BlockPos origin = riftPos.offset(dx, dy, dz);
            if (!level.isLoaded(origin)) continue;
            BlockState state = level.getBlockState(origin);
            if (!canLift(level, origin, state)) continue;
            int liftHeight = 3 + rng.nextInt(3);
            BlockPos suspended = origin.above(liftHeight);
            if (!level.isLoaded(suspended) || !level.getBlockState(suspended).isAir()) continue;
            // Ensure origin is exposed to air immediately above so terrain peels from the surface
            if (!level.getBlockState(origin.above()).isAir()) continue;

            level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(suspended, state, Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    suspended.getX() + 0.5, suspended.getY(), suspended.getZ() + 0.5, 8, 0.25, 0.3, 0.25, 0.02);
            list.add(new Lifted(origin.immutable(), suspended.immutable(), state));
            data.setDirty();
            return true;
        }
        return false;
    }

    /** Releases every block suspended by the rift at {@code riftPos}, dropping them back when the rift closes. */
    public static void onRiftClosed(ServerLevel level, BlockPos riftPos) {
        releaseLoaded(level, of(level.getServer()), riftPos.asLong());
    }

    private static void releaseLoaded(ServerLevel level, BrokenWorldGravity data, long key) {
        List<Lifted> lifted = data.byRift.get(key);
        if (lifted == null) return;
        boolean changed = lifted.removeIf(entry -> {
            if (!level.isLoaded(entry.suspended())) return false;
            if (level.getBlockState(entry.suspended()).equals(entry.state())) {
                FallingBlockEntity.fall(level, entry.suspended(), entry.state());
            }
            // A player may have changed the block; never replace their work.
            return true;
        });
        if (lifted.isEmpty()) data.byRift.remove(key);
        if (changed) data.setDirty();
    }

    public static boolean canLift(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        if (state.is(Blocks.CRYING_OBSIDIAN) || state.getBlock() instanceof RiftBlock) return false;
        float speed = state.getDestroySpeed(level, pos);
        if (speed < 0.0F || speed > 5.0F) return false;
        return level.getBlockEntity(pos) == null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag riftsTag = new ListTag();
        for (Map.Entry<Long, List<Lifted>> entry : byRift.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            CompoundTag rt = new CompoundTag();
            rt.putLong("rift", entry.getKey());
            ListTag blocks = new ListTag();
            for (Lifted l : entry.getValue()) {
                CompoundTag bt = new CompoundTag();
                bt.putLong("origin", l.origin().asLong());
                bt.putLong("suspended", l.suspended().asLong());
                bt.put("state", NbtUtils.writeBlockState(l.state()));
                blocks.add(bt);
            }
            rt.put("blocks", blocks);
            riftsTag.add(rt);
        }
        tag.put("rifts", riftsTag);
        return tag;
    }

    private static BrokenWorldGravity load(CompoundTag tag, HolderLookup.Provider registries) {
        BrokenWorldGravity data = new BrokenWorldGravity();
        var blockLookup = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag t : tag.getList("rifts", Tag.TAG_COMPOUND)) {
            CompoundTag rt = (CompoundTag) t;
            long rift = rt.getLong("rift");
            List<Lifted> list = new ArrayList<>();
            for (Tag bt : rt.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag bc = (CompoundTag) bt;
                BlockPos origin = BlockPos.of(bc.getLong("origin"));
                BlockPos suspended = BlockPos.of(bc.getLong("suspended"));
                BlockState state = NbtUtils.readBlockState(blockLookup, bc.getCompound("state"));
                list.add(new Lifted(origin, suspended, state));
            }
            if (!list.isEmpty()) {
                data.byRift.put(rift, list);
            }
        }
        return data;
    }
}
