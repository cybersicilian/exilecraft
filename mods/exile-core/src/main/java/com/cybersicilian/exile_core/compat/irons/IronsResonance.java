package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Resonance pool on Iron's Spells' mana bar (#284), server side: {@link ResonancePool}'s body is the player's
 * {@link MagicData} mana (Iron's syncs each change), its capacity Iron's max-mana attribute. Mana Crystals raise that
 * capacity by {@link com.cybersicilian.exile_core.vitals.Vitals#focusBonus} through one attribute modifier, refreshed
 * every two seconds so a crystal shows without a relog; gear adds to the same attribute itself. Loaded only when
 * Iron's Spells is.
 */
public final class IronsResonance {
    static final ResourceLocation FOCUS = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "focus_capacity");
    private static final int REFRESH_TICKS = 40;

    private IronsResonance() {}

    public static void init(IEventBus game) {
        ResonancePool.install(new ResonancePool.Body() {
            @Override public float amount(Player player) { return MagicData.getPlayerMagicData(player).getMana(); }

            @Override public float capacity(Player player) {
                return (float) player.getAttributeValue(AttributeRegistry.MAX_MANA);
            }

            @Override public void set(Player player, float amount) {
                MagicData.getPlayerMagicData(player).setMana(Math.max(0f, Math.min(amount, capacity(player))));
            }
        });
        game.addListener(IronsResonance::refresh);
    }

    /** Register checks that need Iron's classes only when the mod is present. */
    public static void tests(IEventBus modBus) {
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> {
            e.register(IronsResonanceGameTest.class);
            e.register(ScrollWashGameTest.class);
            e.register(WardingHealGameTest.class);
            e.register(LodestonePortalGameTest.class);
            e.register(ScrollUnravelGameTest.class);
            e.register(DeckPlaybackGameTest.class);
        });
    }

    private static void refresh(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % REFRESH_TICKS == 0) applyFocus(sp);
    }

    /** Sets the Focus modifier on the player's max mana to what their Mana Crystals give now. */
    static void applyFocus(ServerPlayer sp) {
        AttributeInstance max = sp.getAttribute(AttributeRegistry.MAX_MANA);
        if (max == null) return;
        int bonus = com.cybersicilian.exile_core.vitals.Vitals.focusBonus(sp);
        AttributeModifier now = max.getModifier(FOCUS);
        if (now != null && now.amount() == bonus) return;
        max.removeModifier(FOCUS);
        if (bonus > 0) max.addPermanentModifier(new AttributeModifier(FOCUS, bonus, AttributeModifier.Operation.ADD_VALUE));
    }
}
