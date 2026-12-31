package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Unravelling a found wand (docs/progression/spellcraft.md § 5, Skyrim's disenchanting; #3042), as a scroll unravels
 * (#1028): sneak-use a vessel (a wand, a staff, any {@link VesselHolder}) on the Arcana bench and it comes apart. Each
 * card on it holding words the player doesn't know yet, within their Arcana circle, is unravelled: its words go on their
 * known lists through its mod's {@link CardSource#teach} (Iron's learned spells, Ars' known glyphs) and the card is
 * gone. Every other card (deck and logic cards, words already known, a card beyond the circle) comes back to the
 * player. A vessel with nothing new to teach stays whole, and the refusal says why (known, or beyond the circle), so a
 * player's own wand of their own words can't be broken by mistake. Sneaking keeps a plain use of the bench, and the
 * wand's own cast away from it, as they were. Arcana trains on each word's first unravelling, with a scroll's key.
 */
final class WandUnravel {
    private WandUnravel() {}

    /** Arcana for a word's first unravelling, before the first's multiplier (a scroll's, {@code ScrollUnravel}). */
    static final double FIRST_XP = 6;

    static void init() {
        // Ahead of the bench's own grid (CraftingEvents), which would otherwise take a sneak-use on its top as a placing.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WandUnravel::use);
    }

    private static void use(PlayerInteractEvent.RightClickBlock e) {
        ItemStack stack = e.getItemStack();
        if (!e.getEntity().isShiftKeyDown() || VesselHolder.of(stack) == null || !e.getLevel().getBlockState(e.getPos())
                .is(CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (e.getEntity() instanceof ServerPlayer p) unravel(p, stack, e.getPos());
    }

    /** Takes {@code vessel} apart for {@code p} at the bench at {@code at}; false when it stays whole. */
    static boolean unravel(ServerPlayer p, ItemStack vessel, BlockPos at) {
        if (CastCards.deck(vessel).protectsItems()) {
            com.cybersicilian.exile_core.cue.Cue.no(p,at,com.cybersicilian.exile_core.cue.Why.FULL);
            return false;
        }
        List<ItemStack> taught = new ArrayList<>(), back = new ArrayList<>();
        Set<String> words = new LinkedHashSet<>();
        boolean beyond = false;
        for (ItemStack card : DeckRuntime.cards(vessel)) {
            List<String> unknown = DeckRuntime.unknown(p, card);
            if (unknown.isEmpty()) {
                back.add(card);
            } else if (beyondArcana(p, card)) {
                beyond = true;
                back.add(card);
            } else {
                taught.add(card);
                words.addAll(unknown);
            }
        }
        if (taught.isEmpty()) {
            Cue.no(p, at, beyond ? Why.UNSKILLED : Why.DONE);
            return false;
        }
        for (ItemStack card : taught) DeckRuntime.teach(p, card);
        vessel.shrink(1);
        for (ItemStack card : back) p.getInventory().placeItemBackInInventory(card);
        p.serverLevel().playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.6f);
        p.serverLevel().playSound(null, at, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.6f, 1.2f);
        p.serverLevel().sendParticles(ParticleTypes.ENCHANT, at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5,
                16 + 8 * taught.size(), 0.35, 0.3, 0.35, 0.6);
        for (String word : words) {
            String first = "unravel:" + word;
            if (!ExileXp.of(p).progress().seen(first)) ExileXp.awardFirst(p, Skill.ARCANA, FIRST_XP, first);
        }
        return true;
    }

    /** Whether {@code card}'s circle is beyond {@code p}'s Arcana reach (creative players reach every circle). */
    private static boolean beyondArcana(ServerPlayer p, ItemStack card) {
        if (p.isCreative()) return false;
        return DeckRuntime.card(card).filter(c -> c instanceof Card.Payload pay
                && CircleGate.reach(p, pay.circle(), Skill.ARCANA) == Circles.Reach.BEYOND).isPresent();
    }
}
