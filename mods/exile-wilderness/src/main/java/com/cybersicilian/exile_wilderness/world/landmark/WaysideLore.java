package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Books for the wayside, in the same voice as {@link LandmarkLore}: practical, weary, and pointing at the Foundry.
 * The survey note is the field-note kind (docs/worldgen.md, "Lore books"): it gives a bearing and a distance, which
 * the Ledger can turn into a map mark later (#45).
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
        return Charting.mark(LandmarkLore.foreignBook("Survey Note, " + p.name, p.keeper, pages, "cant", toward), p, 3); // the survey left its charts
    }
}
