package com.cybersicilian.exile_tinkers.vise;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;

/**
 * Naming a piece by hand at the gunsmith's vise (#2559; the Tinker Station's name field and the anvils' are retired):
 * write the name on the first page of a book and quill, lay the book on the clamped piece and strike with a hammer.
 * The first line of the page is engraved as the piece's name (at most {@link #MAX} letters, as an anvil allowed); a
 * blank page takes the name off. The book comes back. Any single item (a tool, a weapon, armour, a ring) can be
 * clamped for it.
 *
 * <p>The Tinker Station's own work also takes a book and quill (Tinkers' Writable, one more upgrade slot), and the
 * station's fitter came first, so a written book gave Writable and no name (GameTest theViseRepairsModifiesSwapsAndNames,
 * #3570). Engraving now comes before it and takes only a book that does something here: a written page, or a blank
 * page on a named piece (which takes the name off). A blank book on an unnamed piece falls through to the station's
 * Writable.
 */
public final class Engraving implements ItemFitter {
    public static final Engraving INSTANCE = new Engraving();

    /** The longest name, as the anvil's field allowed. */
    static final int MAX = 50;

    private Engraving() {
    }

    @Override
    public boolean handles(ItemStack held) {
        return !held.isEmpty() && held.getMaxStackSize() == 1 && !held.is(Items.WRITABLE_BOOK);
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        return handles(held) && fitting.is(Items.WRITABLE_BOOK)
                && (name(fitting).isPresent() || held.has(DataComponents.CUSTOM_NAME));
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        if (!fits(held, fitting)) {
            return false;
        }
        Optional<String> name = name(fitting);
        if (name.isPresent()) {
            held.set(DataComponents.CUSTOM_NAME, Component.literal(name.get()));
        } else if (held.has(DataComponents.CUSTOM_NAME)) {
            held.remove(DataComponents.CUSTOM_NAME);
        } else {
            return false;   // a blank page on an unnamed piece: nothing to engrave
        }
        HandBench.give(smith, fitting.copyWithCount(1));   // the book comes back
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        return ItemStack.EMPTY;   // a name is taken off with a blank page
    }

    /** The first line of the book's first page, trimmed and cut to {@link #MAX}; empty when it is blank. */
    static Optional<String> name(ItemStack book) {
        WritableBookContent content = book.get(DataComponents.WRITABLE_BOOK_CONTENT);
        if (content == null || content.pages().isEmpty()) {
            return Optional.empty();
        }
        Filterable<String> page = content.pages().getFirst();
        String line = page.raw().lines().findFirst().orElse("").strip();
        if (line.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(line.length() > MAX ? line.substring(0, MAX).strip() : line);
    }
}
