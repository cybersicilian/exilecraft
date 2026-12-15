package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_core.tongue.TongueBooks;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * Each landmark's book as an item: its words are {@link LandmarkPages}' (the site's account from the history when the
 * landmark stands on a ledger site, #1634, and a few lines drawn from its kind's pool), so no two read the same but all
 * tell one story. The Starfall: a light that wandered the
 * sky for generations, watched by the Starwatch and paid for by the Artificers, who wanted to tune its Resonance,
 * until it fell into the Foundry. The books point toward the Foundry. Exile Core logs them in the Ledger later (#45).
 * The Starwatch write in Vigil, the order in its Cant and the Hollowed in Hollowtongue ({@link #inTongue}, #1725); a
 * page that gives a bearing stays in the common tongue, so no book hides where a place is (docs/languages.md).
 */
public final class LandmarkLore {
    /** The tongues the landmarks' peoples write in (exile_core/exile/tongues). */
    static final String VIGIL = "starwatch", CANT = "cant", HOLLOW = "hollowed";

    private LandmarkLore() {
    }

    /**
     * Writes a landmark's book in its people's tongue (#1725). Every page that names {@code bearing} stays in the
     * common tongue; with no bearing ("" or null) every page is in the tongue. Call after {@link Charting#mark}, which
     * sets the book's custom data whole.
     */
    static ItemStack inTongue(ItemStack book, String tongue, List<String> pages, String bearing) {
        int[] plain = bearing == null || bearing.isEmpty() ? new int[0]
                : IntStream.range(0, pages.size()).filter(i -> pages.get(i).contains(bearing)).toArray();
        return TongueBooks.write(book, tongue, plain);
    }

    /** The written book of a book's words. */
    static ItemStack item(LandmarkPages.Book b) {
        return book(b.title(), b.author(), b.pages());
    }

    private static SplittableRandom draws(RandomSource rnd) {
        return new SplittableRandom(rnd.nextLong());
    }

    public static ItemStack observatoryLog(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.observatoryLog(p.story(), draws(rnd));
        return inTongue(Charting.mark(item(b), p, 2), VIGIL, b.pages(), b.bearing());
    }

    /** The hedge hut: a swamp alchemist's notes. Alchemy's first steps, and why the Foundry's water tastes of copper. */
    public static ItemStack hedgeNotes(LandmarkPiece p, RandomSource rnd) {
        return Charting.mark(item(LandmarkPages.hedgeNotes(p.story(), draws(rnd))), p, 2);
    }

    /** The failed gate: the Artificers' report on why the way below cannot be forced, only entered at the Foundry. */
    public static ItemStack gateReport(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.gateReport(p.story(), draws(rnd));
        return inTongue(Charting.mark(item(b), p, 2), CANT, b.pages(), b.bearing());
    }

    /** The sealed gate: the order's record of the one gate that opened, and why its eyes were taken. */
    public static ItemStack sealedRecord(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.sealedRecord(p.story(), draws(rnd));
        return inTongue(Charting.mark(item(b), p, 2), CANT, b.pages(), b.bearing());
    }

    /** The Hollowed watch: a scrap of the raiders' creed. The first the player hears of the Hollow Star. */
    public static ItemStack hollowedCreed(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.hollowedCreed(p.story(), draws(rnd));
        return inTongue(Charting.mark(item(b), p, 2), HOLLOW, b.pages(), b.bearing());
    }

    /** The reliquary: the funeral rite of the Artificers buried there. */
    public static ItemStack reliquaryRite(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.reliquaryRite(p.story(), draws(rnd));
        return inTongue(Charting.mark(item(b), p, 2), CANT, b.pages(), b.bearing());
    }

    /** The trapper's lodge: a winter journal. The cold comes from the Outlands, and something walks in it. */
    public static ItemStack trapperJournal(LandmarkPiece p, RandomSource rnd) {
        return Charting.mark(item(LandmarkPages.trapperJournal(p.story(), draws(rnd))), p, 2);
    }

    /** The drowned bell tower: the Tolling Ring's keeper on why the bell still rings in a storm. */
    public static ItemStack bellKeeperLog(LandmarkPiece p, RandomSource rnd) {
        return Charting.mark(item(LandmarkPages.bellKeeperLog(p.story(), draws(rnd))), p, 2);
    }

    /** The Lighthouse: the keeper's log. What the light was for, what it saw fall, and the coast as the keeper knew it. */
    public static ItemStack lighthouseLog(LandmarkPiece p, RandomSource rnd) {
        return Charting.mark(item(LandmarkPages.lighthouseLog(p.story(), draws(rnd))), p, 3);
    }

    static ItemStack book(String title, String author, List<String> pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> list = new ArrayList<>();
        for (String page : pages) {
            list.add(Filterable.passThrough(Component.literal(page)));
        }
        String t = title.length() > 32 ? title.substring(0, 32) : title;
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(t), author, 0, list, true));
        return stack;
    }
}
