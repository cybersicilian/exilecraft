package com.cybersicilian.exile_core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Spawners run dry (#778, rule 5 "finite early"; SevTech wave, take 2.5). Each monster spawner counts the mobs it has
 * made in its block entity's persistent data; at {@link FiniteWorldTable.SpawnerLimit#maxSpawns()} its cage goes out
 * (smoke and a hiss, the spinning mob gone) and it never spawns again. Trial spawners and mob-carried spawners are
 * left alone: only {@link SpawnerBlockEntity} (vanilla's, and Apothic Spawners', which extends it) counts.
 */
public final class DrySpawners {
    static final String SPAWNS = "exile_core:spawns";

    private DrySpawners() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(DrySpawners::onFinalize);
    }

    private static void onFinalize(FinalizeSpawnEvent e) {
        if (e.getSpawnType() != MobSpawnType.SPAWNER || e.getSpawner() == null) return;
        e.getSpawner().left().ifPresent(be -> {
            if (be instanceof SpawnerBlockEntity spawner && !spend(spawner)) e.setSpawnCancelled(true);
        });
    }

    /** Counts one spawn against the spawner; false (and the cage put out) once it is dry. */
    public static boolean spend(SpawnerBlockEntity spawner) {
        FiniteWorldTable.SpawnerLimit limit = FiniteWorldTable.INSTANCE.spawners();
        if (!limit.enabled()) return true;
        CompoundTag data = spawner.getPersistentData();
        int made = data.getInt(SPAWNS);
        if (made >= limit.maxSpawns()) { putOut(spawner); return false; }
        data.putInt(SPAWNS, made + 1);
        spawner.setChanged();
        if (made + 1 >= limit.maxSpawns()) putOut(spawner);
        return true;
    }

    /** Spawns this spawner has left, or -1 when the rule is off. */
    public static int left(SpawnerBlockEntity spawner) {
        FiniteWorldTable.SpawnerLimit limit = FiniteWorldTable.INSTANCE.spawners();
        return limit.enabled() ? Math.max(0, limit.maxSpawns() - spawner.getPersistentData().getInt(SPAWNS)) : -1;
    }

    /** Empties the cage: no mob to spawn or to show, so the block stays as a spent spawner. */
    private static void putOut(SpawnerBlockEntity spawner) {
        if (!(spawner.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = spawner.getBlockPos();
        CompoundTag tag = spawner.getSpawner().save(new CompoundTag());
        if (!tag.getCompound("SpawnData").getCompound("entity").contains("id")) return; // already out
        tag.put("SpawnData", SpawnData.CODEC.encodeStart(NbtOps.INSTANCE, new SpawnData()).getOrThrow());
        tag.remove("SpawnPotentials");
        spawner.getSpawner().load(level, pos, tag);
        spawner.setChanged();
        level.sendBlockUpdated(pos, spawner.getBlockState(), spawner.getBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.01);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 0.6f);
    }
}
