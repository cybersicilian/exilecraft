package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Engineering's perks on one event each (#2421). Insulation: a shock from a live line (the damage types in
 * {@code exile_core:live_lines}: bare wires, electric fences) never lands on its holder.
 */
public final class EngineeringPerks {
    public static final String INSULATION = "engineering.insulation";
    /** Shocks from live lines and fences, which Insulation stops. */
    public static final TagKey<DamageType> LIVE_LINES = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "live_lines"));

    private EngineeringPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EngineeringPerks::onHurt);
    }

    private static void onHurt(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().is(LIVE_LINES) && ExileSkills.has(p, INSULATION)) {
            e.setCanceled(true);
        }
    }
}
