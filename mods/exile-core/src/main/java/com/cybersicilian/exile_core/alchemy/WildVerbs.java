package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.heat.Heat;
import com.cybersicilian.exile_core.spellcraft.ManaOverflow;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Alchemy's verbs that bend the wild and the body's surroundings (#1029). Each reads its custom effect through
 * {@link AlchemyEffects#level} once a second at most, or registers with the system it bends:
 * <ul>
 *   <li>stillwing: creatures that flee the player (rabbits, fish, critters) don't flee the drinker, so they can be
 *       caught by hand or net ({@link #unseen}, read by {@code mixin/StillwingAvoidMixin}).</li>
 *   <li>mothlight: at night, moths and the other creatures in {@code #exile_core:drawn_to_light} within 24 blocks
 *       come to the drinker.</li>
 *   <li>saltblood (Ian, 30 Nov): in salt water (an ocean biome) the drinker breathes and slowly mends.</li>
 *   <li>kindle: the drinker counts as a lit fire for what stands within {@link Heat#BODY_RANGE} blocks (alchemy
 *       cauldrons, kegs, kilns, frosted crops) through {@link Heat#warmBy}.</li>
 *   <li>overflow: Resonance past the bar is kept, up to half again, while the flask lasts ({@link ManaOverflow}).</li>
 * </ul>
 */
public final class WildVerbs {
    static final String STILLWING = "stillwing_draught", MOTHLIGHT = "mothlight_draught", SALTBLOOD = "saltblood_draught",
            KINDLE = "kindle_draught", OVERFLOW = "overflow";
    /** Creatures a mothlight drinker draws at night (moths, fireflies, bats); their own mods' ids, optional. */
    public static final TagKey<EntityType<?>> DRAWN_TO_LIGHT = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "drawn_to_light"));
    static final double MOTH_RANGE = 24, MOTH_CLOSE = 3, MOTH_PULL = 0.3;
    /** Saltblood mends half a heart every this many seconds in salt water; breath is topped up each second. */
    static final int SALT_MEND_SECONDS = 4, SALT_BREATH_TICKS = 40;

    public WildVerbs() {
        Heat.warmBy(p -> AlchemyEffects.level(p, KINDLE) > 0);
        ManaOverflow.keepsWhile(p -> AlchemyEffects.level(p, OVERFLOW) > 0);
    }

    /** Whether creatures that flee players overlook this one (stillwing). */
    public static boolean unseen(Player p) {
        return p instanceof ServerPlayer sp && AlchemyEffects.level(sp, STILLWING) > 0;
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        if (AlchemyEffects.level(p, MOTHLIGHT) > 0 && p.serverLevel().isNight()) gather(p);
        if (AlchemyEffects.level(p, SALTBLOOD) > 0) saltblood(p, p.isInWater() && p.serverLevel().getBiome(p.blockPosition()).is(BiomeTags.IS_OCEAN));
    }

    /** Draws the light-loving creatures in range toward the drinker: walkers path there, fliers are nudged. */
    static int gather(ServerPlayer p) {
        Vec3 lure = p.getEyePosition();
        int n = 0;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(MOTH_RANGE),
                m -> m.isAlive() && m.getType().is(DRAWN_TO_LIGHT) && m.distanceToSqr(lure) > MOTH_CLOSE * MOTH_CLOSE)) {
            if (!m.getNavigation().moveTo(lure.x, lure.y, lure.z, 1.0)) {
                m.setDeltaMovement(m.getDeltaMovement().scale(0.5).add(lure.subtract(m.position()).normalize().scale(MOTH_PULL)));
                m.hurtMarked = true;
            }
            n++;
        }
        return n;
    }

    /** One second of saltblood: in salt water the drinker breathes, and mends every few seconds. */
    static void saltblood(ServerPlayer p, boolean inSaltWater) {
        if (!inSaltWater) return;
        p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, SALT_BREATH_TICKS, 0, true, false, true));
        if (p.tickCount % (20 * SALT_MEND_SECONDS) == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1);
    }
}
