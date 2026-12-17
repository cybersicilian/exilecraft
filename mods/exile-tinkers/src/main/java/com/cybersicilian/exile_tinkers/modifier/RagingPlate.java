package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Raging on armour, the Warrior prefab's born trait (Immersive Armors' warrior set, DESIGN-CALLS gear call 10, #3018):
 * the more you're hurt, the harder your blows land. Tinkers' own Raging ({@code tconstruct:raging}) also raised the
 * wearer's blow from armour, an eighth of a point a piece at half health on top of this (the eighth GameTest
 * ragingArmorHitsHarderWhenHurt kept finding, #3570): Tinkers counts a chestplate as an unarmed melee tool (tconstruct:modifiable/melee/unarmed) and
 * runs its modifiers on a monster's blow. Our copy of its file limits that part to held weapons
 * (tconstruct:modifiable/melee/weapon), so on armour this alone counts: each raging piece adds an
 * eighth of the blow for the share of health you've lost, so a full set near death hits half again as hard, and at
 * half health a quarter harder. Only blows struck by the wearer's own hand (not arrows or spells) count.
 */
public final class RagingPlate {
    public static final ModifierId RAGING = new ModifierId(ResourceLocation.fromNamespaceAndPath("tconstruct", "raging"));
    /** Extra share of the blow per raging piece, at no health left. */
    static final float PER_PIECE = 0.125F;

    private RagingPlate() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RagingPlate::onIncomingDamage);
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) return;
        int pieces = Worn.pieces(attacker, RAGING);
        if (pieces > 0) {
            event.setAmount(event.getAmount() * factor(pieces, attacker.getHealth(), attacker.getMaxHealth()));
        }
    }

    /** What a blow is multiplied by for {@code pieces} raging pieces at {@code health} of {@code max}. */
    static float factor(int pieces, float health, float max) {
        float lost = max <= 0 ? 0 : Math.max(0, Math.min(1, 1 - health / max));
        return 1 + PER_PIECE * pieces * lost;
    }
}
