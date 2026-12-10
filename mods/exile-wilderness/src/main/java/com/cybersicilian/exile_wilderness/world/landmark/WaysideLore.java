package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Books for the wayside, in the same voice as {@link LandmarkLore}: practical, weary, and pointing at the Foundry.
 * The survey note is the field-note kind (docs/worldgen.md, "Lore books"): it gives a bearing and a distance, which
 * the Ledger can turn into a map mark later (#45). The order's books are in its Cant, their bearings in the common tongue
 * ({@link LandmarkLore#inTongue}, #1725).
 */
final class WaysideLore {
    private WaysideLore() {
    }

    /** The survey note: where this post stands from the Foundry, what the relay line is, and why the survey stopped. */
    static ItemStack surveyNote(LandmarkPiece p, RandomSource rnd) {
        String toward = p.towardFoundry();
        long paces = Math.round(Math.hypot(p.origin().getX(), p.origin().getZ()) / 100.0) * 100;
        int post = 12 + rnd.nextInt(180);
        List<String> pages = new ArrayList<>();
        pages.add(p.name + ", post " + post + " of the Order's survey, kept by " + p.keeper + " under " + p.founder + ".");
        pages.add("Bearing to the Foundry: " + toward + ". Distance by the chain: about " + paces + " paces.");
        List<String> pool = new ArrayList<>(List.of(
                "The relay line runs along the high ground. Every pylon in a row points the same way, and it is the way home.",
                "Copper left out turns green in a season here. The pylons were green before they were finished.",
                "The lamp's cell ran dry on the " + (3 + rnd.nextInt(25)) + "th. No cart has come with another.",
                "Struck the benchmark again at dawn. The rod hums when the wind is from the " + toward + ".",
                "The survey is to be finished before the Light comes close. Nobody has said what happens to the surveyors after."));
        for (int i = 0; i < 2; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("Recalled to the Foundry. Leaving the charts. Follow the pylons.\n\n- " + p.keeper);
        // the survey left its charts
        return LandmarkLore.inTongue(Charting.mark(LandmarkLore.book("Survey Note, " + p.name, p.keeper, pages), p, 3),
                LandmarkLore.CANT, pages, toward);
    }

    /**
     * The tuner's log of a tuning tower: what the crown was for, the night it would not stop, and how its fork calls
     * it (the Tolling Ring's summon, docs/bosses/01-tolling-ring.md). It says where it went, so the reader knows what
     * hangs over the tower.
     */
    static ItemStack tunerLog(LandmarkPiece p, RandomSource rnd) {
        int bells = 8;
        int night = 3 + rnd.nextInt(40);
        List<String> pages = new ArrayList<>();
        pages.add(p.name + " tower, tuner's log, kept by " + p.keeper + " under " + p.founder + ".");
        pages.add("The crown is " + bells + " bells on an iron hoop, each cast a little out of true. When the ground under it "
                + "is out of tune, it rings. Since the Starfall it has rung most nights.");
        List<String> pool = new ArrayList<>(List.of(
                "Struck the fork at dusk under a clear sky and the crown answered. It will not answer in rain.",
                "We built it to listen. Tonight it rang before the ground moved, not after.",
                "The tenor cracked in the frost. The crown rings on without it, one note low.",
                "The hoop is copper now as much as iron; it greens in a season up here like everything the Order makes.",
                "Bearing to the Foundry: " + p.towardFoundry() + ". The relay line can be seen from the slits on a clear day."));
        for (int i = 0; i < 2; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("Night " + night + ". The crown rang on with the ground still. The chain parted at the third hour and it "
                + "did not fall. It is up there now, over the tower, keeping time. Nobody goes up.\n\n- " + p.keeper);
        return LandmarkLore.inTongue(LandmarkLore.book("Tuner's Log, " + p.name, p.keeper, pages), LandmarkLore.CANT, pages,
                p.towardFoundry());
    }

    /**
     * The log of a workshop ruin: the order's work going on as their machines failed them (docs/worldgen.md,
     * "Placement tells the story": "a workshop log stopping mid-sentence"). Its last page breaks off.
     */
    static ItemStack workshopLog(LandmarkPiece p, RandomSource rnd) {
        int day = 2 + rnd.nextInt(26);
        List<String> pages = new ArrayList<>();
        pages.add(p.name + " workshop, day book, kept by " + p.keeper + " under " + p.founder + ".");
        List<String> pool = new ArrayList<>(List.of(
                "Fitted the new cog to the line shaft. It turned for an hour, then seized. The brass is good; the turning is not.",
                "The kiln cracked again on the cooling. Relined it with the last of the good clay.",
                "Orders from the Foundry: every finished part goes down the relay road. We keep nothing.",
                "The great wheel stopped in the night with nobody near it. Could not move it with four of us on the bar.",
                "Brass takes copper and zinc both. We are short of zinc, and the carts have stopped coming."));
        for (int i = 0; i < 3; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("Day " + day + ". The bench shaft has seized the same as the wheel. I have laid the cog down. If it is the "
                + "brass then every machine below is the same, and if it is not the brass then");
        return LandmarkLore.inTongue(LandmarkLore.book("Day Book, " + p.name, p.keeper, pages), LandmarkLore.CANT, pages, null);
    }
}
