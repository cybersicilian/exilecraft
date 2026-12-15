package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Tomes hold cards as pages (docs/progression/spellcraft.md, Vessels; #735). A tome is another mod's book (Iron's
 * spellbook, through {@code compat/irons/IronsTomes}); its own mod's spells are its pages already, and this adds the
 * cards that mod cannot hold: an Ars sentence card (a written parchment) set on a page. Turning pages and casting
 * stay the tome's own (Iron's spell wheel); a card page goes off through {@link DeckRuntime#page}, so its mod's
 * {@link CardSource} casts it from the caster and pays from the one bar.
 *
 * <p>No menu: lay the tome on a cell of the Arcana bench as any item is laid, use a card on that cell to set it on the
 * tome's next free page, and sneak-use the cell with an empty hand to take the last card page back. A tome with no
 * page left, or a card it won't take (a deck or logic card: a tome has no deck), is refused with the bench's knock.
 * The cards are kept on the tome in {@link DeckItems#PAGES}, by page place.
 */
public final class Tomes {
    private Tomes() {}

    /** The most card pages a tome holds: the Codex's nine. */
    public static final int MOST = 9;

    /** One mod's tomes: how a card page is put into, and taken out of, that mod's book. */
    public interface Book {
        /** Whether {@code stack} is one of this mod's tomes. */
        boolean is(ItemStack stack);

        /**
         * Makes page place {@code place} (0 to {@link #MOST} - 1) of {@code tome} a card page, in the mod's own page
         * list (so its wheel shows it). False when the tome has no page left.
         */
        boolean open(ItemStack tome, int place);

        /** Takes card page {@code place} out of the mod's own page list. */
        void close(ItemStack tome, int place);

        /** Whether the mod's page list still shows card page {@code place} (it may have been torn out at the mod's own table). */
        boolean shows(ItemStack tome, int place);
    }

    private static final List<Book> BOOKS = new CopyOnWriteArrayList<>();

    /** A mod's tomes (compat/irons). */
    public static void book(Book b) { BOOKS.add(b); }

    /** The mod whose tome {@code stack} is, or null when it is no tome. */
    public static Book of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Book b : BOOKS) if (b.is(stack)) return b;
        return null;
    }

    // ------------------------------------------------------------------ the cards on a tome

    /** The cards on {@code tome}'s card pages, by place: {@link #MOST} stacks, empty where a place holds none. */
    public static List<ItemStack> pages(ItemStack tome) {
        NonNullList<ItemStack> out = NonNullList.withSize(MOST, ItemStack.EMPTY);
        tome.getOrDefault(DeckItems.PAGES.get(), ItemContainerContents.EMPTY).copyInto(out);
        return new ArrayList<>(out);
    }

    /** The card on page place {@code place}, or empty. */
    public static ItemStack page(ItemStack tome, int place) {
        return place < 0 || place >= MOST ? ItemStack.EMPTY : pages(tome).get(place);
    }

    /** Whether {@code tome} has any card page. */
    public static boolean hasPages(ItemStack tome) {
        return tome.has(DeckItems.PAGES.get()) && pages(tome).stream().anyMatch(s -> !s.isEmpty());
    }

    static void store(ItemStack tome, List<ItemStack> pages) {
        if (pages.stream().allMatch(ItemStack::isEmpty)) tome.remove(DeckItems.PAGES.get());
        else tome.set(DeckItems.PAGES.get(), ItemContainerContents.fromItems(pages));
    }

    /** Whether {@code card} can be a card page: a payload card of some mod (a sentence, a named spell), not a deck or logic card. */
    public static boolean takes(ItemStack card) {
        return DeckRuntime.card(card).orElse(null) instanceof Card.Payload;
    }

    /**
     * Sets one of {@code card} on {@code tome}'s next free page. Returns the place it took, or -1 when the tome is no
     * tome, has no page left, or won't take the card. The caller takes the card from the hand.
     */
    public static int add(ItemStack tome, ItemStack card) {
        Book book = of(tome);
        if (book == null || !takes(card)) return -1;
        List<ItemStack> pages = mended(book, tome);
        for (int place = 0; place < MOST; place++) {
            if (!pages.get(place).isEmpty()) continue;
            if (!book.open(tome, place)) return -1;
            pages.set(place, card.copyWithCount(1));
            store(tome, pages);
            return place;
        }
        return -1;
    }

    /** Takes the last card page off {@code tome}; empty when it has none. */
    public static ItemStack takeLast(ItemStack tome) {
        Book book = of(tome);
        if (book == null) return ItemStack.EMPTY;
        List<ItemStack> pages = pages(tome);
        for (int place = MOST - 1; place >= 0; place--) {
            if (pages.get(place).isEmpty()) continue;
            ItemStack card = pages.set(place, ItemStack.EMPTY);
            book.close(tome, place);
            store(tome, pages);
            return card;
        }
        return ItemStack.EMPTY;
    }

    /**
     * The tome's cards, with every card page the mod's own list has lost put back into it where there is room: a card
     * is never stranded on a tome with no page to cast it from, and comes off only here, at the bench.
     */
    private static List<ItemStack> mended(Book book, ItemStack tome) {
        List<ItemStack> pages = pages(tome);
        for (int place = 0; place < MOST; place++) {
            if (!pages.get(place).isEmpty() && !book.shows(tome, place)) book.open(tome, place);
        }
        return pages;
    }

    /**
     * Casts card page {@code place} of {@code tome} for {@code p} ({@link DeckRuntime#page}); a found card's spent
     * charge is written back to the tome. False when the place holds no card or it did not go off.
     */
    public static boolean cast(ServerPlayer p, ItemStack tome, int place) {
        List<ItemStack> pages = pages(tome);
        if (place < 0 || place >= MOST || pages.get(place).isEmpty()) return false;
        boolean went = DeckRuntime.page(p, pages.get(place));
        store(tome, pages);
        return went;
    }

    // ------------------------------------------------------------------ at the bench

    /**
     * A use of the Arcana bench cell at {@code row}, {@code col}, where {@code tome} lies, with {@code held}: sets the
     * card on a page, takes the last card page back, or refuses. Returns whether the use was the tome's.
     */
    static boolean worktop(ServerPlayer p, CraftingStumpBlockEntity bench, ItemStack tome, ItemStack held, int row,
                           int col, boolean sneak) {
        if (bench.kind() != StationKind.ARCANA_BENCH || of(tome) == null) return false;
        BlockPos at = bench.getBlockPos();
        if (held.isEmpty()) {
            if (!sneak) return false;   // a plain empty hand takes the tome up
            ItemStack card = takeLast(tome);
            if (card.isEmpty()) {
                Cue.no(p, at, Why.EMPTY);
                return true;
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, card);
        } else {
            if (!takes(held)) return false;   // anything else is laid on the cell as usual
            if (add(tome, held) < 0) {
                Cue.no(p, at, Why.FULL);   // no page left; the card stays in hand
                return true;
            }
            if (!p.getAbilities().instabuild) held.shrink(1);
        }
        bench.setAt(row, col, tome);   // saved and sent
        p.serverLevel().playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.2f);
        return true;
    }
}
