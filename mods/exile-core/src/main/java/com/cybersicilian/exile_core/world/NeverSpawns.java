package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Mobs the pack cuts whose mod has no spawn config (#716: BloomingNature's wandering gardener, a trader; rule 8). A
 * type in {@code #exile_core:never_spawns} never joins a level fresh, however its mod spawns it (biome spawns, a
 * trader spawner, structures). Loaded entities stay, and a command or spawn egg still makes one for testing: those
 * spawns are marked in finalizeSpawn, which runs before the join.
 */
public final class NeverSpawns {
    public static final TagKey<EntityType<?>> TAG =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "never_spawns"));
    static final String ALLOWED = "exile_core:spawn_allowed";

    private NeverSpawns() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(NeverSpawns::onFinalize);
        NeoForge.EVENT_BUS.addListener(NeverSpawns::onJoin);
    }

    private static void onFinalize(FinalizeSpawnEvent e) {
        if (!e.getEntity().getType().is(TAG)) return;
        if (e.getSpawnType() == MobSpawnType.COMMAND || e.getSpawnType() == MobSpawnType.SPAWN_EGG) {
            e.getEntity().getPersistentData().putBoolean(ALLOWED, true);
        } else {
            e.setSpawnCancelled(true);
        }
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        Entity entity = e.getEntity();
        if (!e.loadedFromDisk() && entity.getType().is(TAG) && !entity.getPersistentData().getBoolean(ALLOWED)) {
            e.setCanceled(true);
        }
    }
}
