package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ledger.client.LedgerScreen.Spread;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Pages another mod writes in the Ledger (#1012): Exile Genomics' Breeding page is the first. A mod registers its page
 * for a {@link Slot} from its client setup; the page then turns, shows, searches and scrolls like the Ledger's own.
 * Each slot is one page in its chapter, after that chapter's own pages; a slot nobody filled never shows. To open
 * another slot, add it here and a matching {@code ADDED_*} spread to {@link LedgerScreen.Spread}.
 */
public final class LedgerPages {
    /** Where an added page stands. */
    public enum Slot {
        /** In Nature, after Fishing: what grows and breeds. */
        NATURE(Spread.ADDED_NATURE),
        /** In the World, after the Library: the lie of the land. */
        WORLD(Spread.ADDED_WORLD),
        /** Towns, next to Places. */
        TOWNS(Spread.ADDED_TOWNS);

        private final Spread spread;

        Slot(Spread spread) { this.spread = spread; }
    }

    /** A page another mod writes. It draws in a {@link LedgerCtx} like the Ledger's own pages. */
    public interface Page {
        /** Its tab's name. */
        Component label();

        /** Whether it shows: an empty page stays out of the book until it has something on it. */
        boolean shown();

        void draw(LedgerCtx c);

        /** Its search line, when it is a list; null otherwise. */
        @Nullable
        default ListSearch<?> search() { return null; }

        /** The wheel over the page, in canvas units; true when the page used it (else the wheel turns the page). */
        default boolean scrolled(double mouseX, double mouseY, double dy) { return false; }

        /** A drag over the page, in canvas units; true when the page used it. */
        default boolean dragged(double mouseX, double mouseY, double dx, double dy) { return false; }
    }

    private static final Map<Spread, Page> PAGES = new EnumMap<>(Spread.class);

    private LedgerPages() {}

    /** A world interaction can turn straight to the corresponding page. */
    public static void open(Slot slot) {
        if (!shown(slot.spread)) return;
        LedgerScreen.lastSpread = slot.spread;
        LedgerClient.open();
    }

    /** Registers {@code page} in {@code slot}, from a mod's client setup; a slot takes one page. */
    public static synchronized void add(Slot slot, Page page) {
        Page had = PAGES.putIfAbsent(slot.spread, page);
        if (had != null && had != page) throw new IllegalStateException("Ledger slot " + slot + " already holds a page");
    }

    @Nullable
    static Page in(Spread s) { return PAGES.get(s); }

    static boolean shown(Spread s) {
        Page p = PAGES.get(s);
        return p != null && p.shown();
    }

    static void draw(Spread s, LedgerCtx c) {
        Page p = PAGES.get(s);
        if (p != null) p.draw(c);
    }

    @Nullable
    static ListSearch<?> search(Spread s) {
        Page p = PAGES.get(s);
        return p == null ? null : p.search();
    }

    static boolean dragged(Spread s, double mouseX, double mouseY, double dx, double dy) {
        Page p = PAGES.get(s);
        return p != null && p.dragged(mouseX, mouseY, dx, dy);
    }

    static boolean scrolled(Spread s, double mouseX, double mouseY, double dy) {
        Page p = PAGES.get(s);
        return p != null && p.scrolled(mouseX, mouseY, dy);
    }
}
