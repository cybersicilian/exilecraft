package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Found cards are refilled by dipping them in Liquid Resonance (docs/progression/spellcraft.md, Learning and charges;
 * #737): use a spent or part-spent card on anything that holds it (a Create tank, a Source jar, a mana pool, the
 * altar: every Resonance face), and it drinks {@link Casting#refillCost} mB and comes back full. Not enough in the
 * vessel, a full card or a card that never had charges: nothing is taken, and the vessel refuses.
 */
public final class CardRefill {
    private CardRefill() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CardRefill::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !DeckRuntime.found(p, e.getItemStack())) return;
        IFluidHandler vessel = p.level().getCapability(Capabilities.FluidHandler.BLOCK, e.getPos(), e.getFace());
        if (vessel == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (refill(e.getItemStack(), vessel) <= 0) {
            Cue.no(p, e.getPos(), Why.EMPTY);
            return;
        }
        ServerLevel level = p.serverLevel();
        var at = e.getPos().getCenter();
        level.playSound(null, e.getPos(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8f, 1.4f);
        level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 0.6, at.z, 16, 0.3, 0.3, 0.3, 0.2);
    }

    /** Refills a found card from {@code vessel}; the mB taken, or 0 when nothing was done. */
    public static int refill(ItemStack card, IFluidHandler vessel) {
        Optional<Card> c = DeckRuntime.card(card);
        if (!(c.orElse(null) instanceof Card.Payload payload) || !DeckRuntime.found(card)) return 0;
        Casting.Charges ch = card.getOrDefault(DeckItems.CHARGES.get(), Casting.foundCharges(payload.circle()));
        int cost = Casting.refillCost(ch, payload.circle());
        FluidStack want = LiquidResonance.stack(cost);
        if (cost <= 0 || want.isEmpty()) return 0;
        FluidStack can = vessel.drain(want.copy(), FluidAction.SIMULATE);
        if (!LiquidResonance.is(can) || can.getAmount() < cost) return 0;
        vessel.drain(want, FluidAction.EXECUTE);
        card.set(DeckItems.CHARGES.get(), new Casting.Charges(ch.max(), ch.max()));
        return cost;
    }
}
