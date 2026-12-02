package com.cybersicilian.exile_wilderness.world.migrants;

import com.cybersicilian.exile.rules.migration.Migration.Migrant;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * Seasonal migrants (docs/migrants.md, #1780): the entity types in the data map {@code exile_wilderness:migrant}
 * arrive and leave with the local season. Each animal that spawned in the wild has its own lot, drawn from its id: it
 * is here while the share of its kind here is above it. It is asked when it spawns and whenever its chunk loads, so
 * migrants come and go out of sight and nothing vanishes before a player's eyes.
 *
 * <p>Only wild animals go. One a player has touched (fed, leashed, ridden) stays, as do tamed and named ones, bred
 * young, and any animal spawned before this or off the globe.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class Migrants {
    /** Marks an animal that spawned in the wild as a migrant; a player's hand takes it off. */
    private static final String WILD = "exile_wilderness:migrant";

    private static final Codec<Migrant> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(0, 90).fieldOf("summer").forGetter(Migrant::summer),
            Codec.doubleRange(0, 90).fieldOf("winter").forGetter(Migrant::winter),
            Codec.doubleRange(1, 90).fieldOf("spread").forGetter(Migrant::spread)).apply(i, Migrant::new));
    public static final DataMapType<EntityType<?>, Migrant> TYPE =
            DataMapType.builder(ExileWilderness.id("migrant"), Registries.ENTITY_TYPE, CODEC).build();

    private Migrants() {
    }

    @EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD)
    static final class Register {
        @SubscribeEvent
        static void dataMaps(RegisterDataMapTypesEvent event) {
            event.register(TYPE);
        }
    }

    @SubscribeEvent
    static void onSpawn(FinalizeSpawnEvent event) {
        MobSpawnType why = event.getSpawnType();
        if ((why == MobSpawnType.NATURAL || why == MobSpawnType.CHUNK_GENERATION) && migrant(event.getEntity()) != null) {
            event.getEntity().getPersistentData().putBoolean(WILD, true);
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        Level level = event.getLevel();
        if (level.isClientSide() || !(event.getEntity() instanceof Mob mob) || !mob.getPersistentData().getBoolean(WILD)) return;
        if (mob.hasCustomName() || mob.isLeashed() || mob.isPassenger() || mob.isVehicle()
                || mob instanceof TamableAnimal t && t.isTame() || !LocalSeasons.local(level)) return;
        Migrant m = migrant(mob);
        if (m != null && lot(mob) >= presence(level, m, mob.blockPosition())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onTouch(PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide()) event.getTarget().getPersistentData().remove(WILD);
    }

    /** The share of a migrant's kind that is at a place now, 0 to 1. */
    public static double presence(Level level, Migrant migrant, BlockPos pos) {
        return migrant.presence(LocalSeasons.at(level, pos), LocalSeasons.latitude(level, pos.getX(), pos.getZ()));
    }

    private static Migrant migrant(Entity entity) {
        return entity.getType().builtInRegistryHolder().getData(TYPE);
    }

    /** An animal's own place in line, 0 to 1, the same all its life: the low ones come first and leave last. */
    private static double lot(Entity entity) {
        return (entity.getUUID().getLeastSignificantBits() & 0xFFFF) / 65536.0;
    }
}
