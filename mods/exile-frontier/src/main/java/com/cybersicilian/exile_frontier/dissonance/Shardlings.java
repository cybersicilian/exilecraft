package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.variant.VariantRules;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Dissonance's mobs (#2182; docs/progression/terraria/enemies.md thin spot 1, Ian's card 2026-12-04: the trait
 * rule plus one native mob, not a roster). The shardling is registered here so the Frontier's main registry does not
 * grow; it spawns in {@code #exile_core:is_dissonance} ({@code neoforge/biome_modifier/shardling_spawns.json}), which
 * holds nothing until the Dissonance biome lands (#13). Everything else spawned there is a Dissonant variant (Exile
 * Core's {@code variant} package): this class also hands Core the world flags its variant rules read.
 */
public final class Shardlings {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ShardlingEntity>> SHARDLING = ENTITIES.register("shardling",
            () -> EntityType.Builder.<ShardlingEntity>of(ShardlingEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 0.45F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":shardling"));

    /** The variant-rule flag that holds in Dissonant and Hollow worlds ({@link Resonance#dissonant}). */
    public static final String RESONANCE_DISSONANT = "resonance/dissonant";

    private Shardlings() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(SHARDLING.get(), ShardlingEntity.attributes().build()));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(SHARDLING.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        // The variant rules' world flags: the Frontier's boss flags and Commons' kills (the Seal: killed/minecraft:ender_dragon),
        // and RESONANCE_DISSONANT while the world's Resonance mode is Dissonant or Hollow (Apotheosis elites' second verb).
        VariantRules.installFlags((server, flag) -> (RESONANCE_DISSONANT.equals(flag) && Resonance.dissonant(server))
                || FoundryData.get(server).hasFlag(flag) || SettlementData.get(server).hasFlag(flag));
    }
}
