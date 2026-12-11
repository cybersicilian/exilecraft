package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.SplittableRandom;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Books for the wayside, in the same voice as {@link LandmarkLore}: practical, weary, and pointing at the Foundry. Their
 * words are {@link LandmarkPages}' (#1634). The survey note is the field-note kind (docs/worldgen.md, "Lore books"): it
 * gives a bearing and a distance, which the Ledger can turn into a map mark later (#45). The order's books are in its
 * Cant, their bearings in the common tongue ({@link LandmarkLore#inTongue}, #1725).
 */
final class WaysideLore {
    private WaysideLore() {
    }

    /** The survey note: where this post stands from the Foundry, the road it stands on, and why the survey stopped. */
    static ItemStack surveyNote(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.surveyNote(p.story(), new SplittableRandom(rnd.nextLong()));
        // the survey left its charts
        return LandmarkLore.inTongue(Charting.mark(LandmarkLore.item(b), p, 3), LandmarkLore.CANT, b.pages(), b.bearing());
    }

    /** The tuner's log of a tuning tower (the Tolling Ring's summon, docs/bosses/01-tolling-ring.md). */
    static ItemStack tunerLog(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.tunerLog(p.story(), new SplittableRandom(rnd.nextLong()));
        return LandmarkLore.inTongue(LandmarkLore.item(b), LandmarkLore.CANT, b.pages(), b.bearing());
    }

    /** The day book of a workshop ruin: its last page breaks off (docs/worldgen.md, "Placement tells the story"). */
    static ItemStack workshopLog(LandmarkPiece p, RandomSource rnd) {
        LandmarkPages.Book b = LandmarkPages.workshopLog(p.story(), new SplittableRandom(rnd.nextLong()));
        return LandmarkLore.inTongue(LandmarkLore.item(b), LandmarkLore.CANT, b.pages(), b.bearing());
    }
}
