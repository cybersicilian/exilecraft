package com.cybersicilian.exile_core.compat.fossils;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Fossils slice 2 (#2532, docs/plans/fossils-intake.md § 3): a revival that would bring back one of Fossils and
 * Archaeology: Legacy's merged animals brings back the pack's own instead. Legacy's mammoth is cut for Naturalist's, so
 * when its culture chain (mammoth DNA, embryo syringe, a pregnant host) gives birth to {@code fossilslegacy:mammoth}, the
 * newborn that joins the world is a {@code naturalist:mammoth} calf in its place, with the birth's owner when both can
 * be owned. Done at the join, not by forking Legacy, so every road into the cut entity (birth, egg, spawn egg, summon)
 * leads to the one mammoth. Entities loaded from disk are left alone. Loaded only with Legacy.
 */
public final class FossilRevivals {
    public static final String MODID = "fossilslegacy";

    /** Legacy's cut animal to the pack's living one that its revival makes instead. */
    static final Map<ResourceLocation, ResourceLocation> MERGED = Map.of(
            ResourceLocation.fromNamespaceAndPath(MODID, "mammoth"), ResourceLocation.fromNamespaceAndPath("naturalist", "mammoth"));

    private FossilRevivals() {}

    public static void init(IEventBus game) {
        game.addListener(EventPriority.HIGH, FossilRevivals::onJoin);
        TroughFeeding.init();   // revived animals eat at the pack's troughs
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)) return;
        Entity born = e.getEntity();
        ResourceLocation into = MERGED.get(BuiltInRegistries.ENTITY_TYPE.getKey(born.getType()));
        if (into == null) return;
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(into);
        if (type.isEmpty()) return;   // Naturalist absent: Legacy's own animal stays rather than nothing
        Entity kin = type.get().create(level);
        if (kin == null) return;
        kin.moveTo(born.getX(), born.getY(), born.getZ(), born.getYRot(), born.getXRot());
        if (kin instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(born.blockPosition()), MobSpawnType.BREEDING, null);
        }
        if (kin instanceof AgeableMob calf && born instanceof AgeableMob newborn && newborn.isBaby()) calf.setBaby(true);
        UUID owner = born instanceof OwnableEntity ownable ? ownable.getOwnerUUID() : null;
        if (owner != null && kin instanceof TamableAnimal tame) {
            tame.setTame(true, true);
            tame.setOwnerUUID(owner);
        }
        if (born.hasCustomName()) kin.setCustomName(born.getCustomName());
        e.setCanceled(true);
        level.addFreshEntity(kin);
    }
}
