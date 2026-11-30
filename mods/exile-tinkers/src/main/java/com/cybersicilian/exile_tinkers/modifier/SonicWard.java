package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Sonic Ward, resonarium's verb (Deeper and Darker's Sludge drop, Act 6, #347): plating that rings with a sonic blast
 * and cancels it. Each warded armour piece takes a fifth off damage in {@code #exile_tinkers:sonic} (the Warden's sonic
 * boom; add other sonic attacks to the tag), which no armour or enchantment otherwise touches: a full set takes four
 * fifths off. Hushed keeps the Warden from hearing you; this lets you stand in front of it. The modifier itself is data
 * ({@code tinkering/modifiers/sonic_ward.json}, no modules).
 */
public final class SonicWard {
    public static final ModifierId SONIC_WARD = new ModifierId(ExileTinkers.id("sonic_ward"));
    public static final TagKey<DamageType> SONIC = TagKey.create(Registries.DAMAGE_TYPE, ExileTinkers.id("sonic"));
    /** Share of sonic damage each warded piece takes off. */
    static final float PER_PIECE = 0.2F;

    private SonicWard() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SonicWard::onIncomingDamage);
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source.is(SONIC)) {
            event.setAmount(event.getAmount() * left(Worn.pieces(event.getEntity(), SONIC_WARD)));
        }
    }

    /** The share of a sonic hit that gets through {@code pieces} warded pieces. */
    static float left(int pieces) {
        return Math.max(0.0F, 1.0F - PER_PIECE * pieces);
    }
}
