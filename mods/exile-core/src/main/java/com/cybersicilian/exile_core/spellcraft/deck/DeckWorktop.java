package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Editing a deck on the Arcana bench's worktop (docs/progression/spellcraft.md § 4; #1518), with no menu. Lay a vessel
 * (the test wand, Exile Tinkers' wand or staff) on a cell of the bench as any item is laid; then use a card on that
 * cell to set it along the vessel, at the end of its deck, and sneak-use the cell with an empty hand to take the last
 * card back off into the hand. A plain empty hand still takes the vessel up, deck and all. A card the vessel won't take
 * ({@link Vessel#accepts}: past its slots, the wrong school) is refused with the grid's knock and stays in hand. Each
 * change starts the deck from the top, as laying in the inventory does ({@link DeckLaying}). The bench's renderer draws
 * the cards along the vessel in order. A tome lying on a cell takes cards onto its pages the same way ({@link Tomes}).
 */
public final class DeckWorktop {
    private DeckWorktop() {}

    /**
     * A use of the bench cell at {@code row}, {@code col} with {@code held}: when a vessel lies there, lays the card,
     * takes the last one back, or refuses. Returns whether the use was the vessel's (so the grid does nothing else).
     */
    public static boolean use(ServerPlayer p, CraftingStumpBlockEntity bench, ItemStack held, int row, int col,
                              boolean sneak) {
        return use(p, bench, held, row, col, sneak, com.cybersicilian.exile_core.progress.Acts.of(p));
    }

    static boolean use(ServerPlayer p, CraftingStumpBlockEntity bench, ItemStack held, int row, int col,
                       boolean sneak, int act) {
        if (bench.kind() != StationKind.ARCANA_BENCH) return false;
        ItemStack vessel = bench.at(row, col);
        Vessel.Stats stats = VesselHolder.of(vessel);
        if (stats == null) return Tomes.worktop(p, bench, vessel, held, row, col, sneak);   // a tome's pages (#735)
        BlockPos at = bench.getBlockPos();
        List<ItemStack> cards = DeckRuntime.cards(vessel);
        if (held.isEmpty()) {
            if (!sneak) return false;   // a plain empty hand takes the vessel up
            if (cards.isEmpty()) {
                Cue.no(p, at, Why.EMPTY);
                return true;
            }
            ItemStack last = cards.remove(cards.size() - 1);
            DeckLaying.relay(vessel, cards);
            p.setItemInHand(InteractionHand.MAIN_HAND, last);
        } else {
            Optional<Card> card = DeckRuntime.inVessel(vessel,held);
            if (card.isEmpty()) return false;   // anything else is laid on the cell as usual
            var refusal = DeckLaying.refusal(cards, stats, card.get(), act);
            if (refusal.isPresent()) {
                Cue.no(p, at, refusal.get());
                return true;
            }
            if (!WandCheck.adding(p,vessel,held).accept(p)) return true;
            boolean loose=DeckRuntime.card(held).isPresent();
            cards.add(loose && p.getAbilities().instabuild ? held.copyWithCount(1) : held.split(1));
            DeckLaying.checkFutureDraws(vessel);
            DeckLaying.relay(vessel, cards);
        }
        bench.setAt(row, col, vessel);   // saved and sent, so the worktop draws the new deck
        p.serverLevel().playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.2f);
        return true;
    }

    /**
     * Whether {@code hit} on the bench at {@code pos} falls on an Arcana bench cell where a vessel lies: there a logic
     * card is laid along the vessel, not written ({@link LogicCardWriting} stands aside).
     */
    static boolean onVessel(Level level, BlockPos pos, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP) return false;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CraftingStumpBlock)) return false;
        int[] cell = CraftingStumpBlock.cellAt(state, pos, hit.getLocation());
        return cell != null && level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity b
                && b.kind() == StationKind.ARCANA_BENCH && cell[0] < b.size() && cell[1] < b.size()
                && VesselHolder.of(b.at(cell[0], cell[1])) != null;
    }
}
