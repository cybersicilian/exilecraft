package com.cybersicilian.exile_frontier.boss.layer;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What the layered fights share (#2292, #2293, #2295, #734): their projectiles' entity types, one per projectile so
 * each takes its own model later ({@link LayerShot}), and the event listeners of {@link LayerFights}.
 * {@code ExileFrontier} calls {@link #register}; each fight's own blocks and items are in its own registry.
 */
public final class LayerRegistry {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** The Wither's soul skull: slow, homing, shot down in two hits. */
    public static final Supplier<EntityType<LayerShot>> SOUL_SKULL = shot("soul_skull", 0.75F);
    /** The Wither's ash skull, in the volleys the layer fires itself (the Collection, the leading volley). */
    public static final Supplier<EntityType<LayerShot>> ASH_SKULL = shot("ash_skull", 0.5F);
    /** The Wither's side heads torn free in Dissonant's Last Count: each hovers and fires until it is shot down. */
    public static final Supplier<EntityType<LayerShot>> SEVERED_ASH_HEAD = shot("severed_ash_head", 0.7F);
    public static final Supplier<EntityType<LayerShot>> SEVERED_SOUL_HEAD = shot("severed_soul_head", 0.7F);
    /** The Dragon's breath bolt. */
    public static final Supplier<EntityType<LayerShot>> BREATH_BOLT = shot("breath_bolt", 0.9F);
    /** A Seal winch's harpoon. */
    public static final Supplier<EntityType<LayerShot>> SEAL_HARPOON = shot("seal_harpoon", 0.4F);
    /** A star of the Second Starfall (the Sky Breaks, the Starfall call). */
    public static final Supplier<EntityType<LayerShot>> FALLING_STAR = shot("falling_star", 1.0F);
    /** The Keeper of Winds' gust bolt. */
    public static final Supplier<EntityType<LayerShot>> GUST_BOLT = shot("gust_bolt", 0.6F);
    /** The Keeper of Tides' bog arrow. */
    public static final Supplier<EntityType<LayerShot>> BOG_ARROW = shot("bog_arrow", 0.3F);
    /** The Keeper of Suns' ember. */
    public static final Supplier<EntityType<LayerShot>> SUN_EMBER = shot("sun_ember", 0.4F);

    private LayerRegistry() {
    }

    private static Supplier<EntityType<LayerShot>> shot(String name, float size) {
        return ENTITIES.register(name, () -> EntityType.Builder.<LayerShot>of(LayerShot::new, MobCategory.MISC)
                .sized(size, size).fireImmune().noSave().clientTrackingRange(8).updateInterval(2)
                .build(ExileFrontier.MOD_ID + ":" + name));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.register(LayerFights.class);
    }
}
