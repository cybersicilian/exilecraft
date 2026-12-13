package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;

/**
 * Concord, the Concord Engine's Dissonant-only drop (#2074; docs/bosses/25-concord-engine.md § Resonance modes), set
 * in armour: for each other player within {@value #RANGE} blocks the wearer takes {@value #EACH_PERCENT}% less damage,
 * {@value #MOST_PERCENT}% at most. Coupled, each covers the others. One piece is enough; more pieces add nothing.
 *
 * <p>It keeps its own id and registration here so the shared modifier list gains no lines.
 */
public final class ConcordModifier extends NoLevelsModifier {
    public static final ModifierId ID = new ModifierId(ExileTinkers.id("concord"));
    static final int RANGE = 8, EACH_PERCENT = 4, MOST_PERCENT = 12;

    public static void register(IEventBus modBus) {
        modBus.addListener(ModifierManager.ModifierRegistrationEvent.class, e -> e.registerStatic(ID, new ConcordModifier()));
        NeoForge.EVENT_BUS.addListener(ConcordModifier::onIncomingDamage);
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        if (hurt.level().isClientSide || !Worn.any(hurt, ID)) return;
        int near = hurt.level().getEntitiesOfClass(Player.class, hurt.getBoundingBox().inflate(RANGE),
                p -> p != hurt && p.isAlive() && !p.isSpectator() && p.distanceToSqr(hurt) <= RANGE * RANGE).size();
        event.setAmount(event.getAmount() * kept(near));
    }

    /** The share of a blow the wearer still takes with {@code near} others in range. */
    static float kept(int near) {
        return 1.0F - Math.min(MOST_PERCENT, EACH_PERCENT * Math.max(0, near)) / 100.0F;
    }
}
