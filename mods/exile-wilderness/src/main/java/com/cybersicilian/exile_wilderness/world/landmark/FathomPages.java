package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * The books of the Fathom's places (docs/fathom.md, "The peoples of the deep"): what the Holds' own people wrote
 * about their road, their dying hold and the trench, and one ledger that fell from the surface. The Holds write in
 * Deepsong, so a reader without it sees the tongue ({@link LandmarkLore#inTongue}); the barge's ledger is in the common
 * tongue. Each book opens on its place, draws three lines from its pool, and closes the same way, as every
 * landmark's does. The deep's people have never seen the surface, so nothing here names it: what falls from above is
 * "the roof of the sea".
 */
final class FathomPages {
    /** The Holds' tongue (exile_core/exile/tongues/deepsong.json). */
    static final String DEEPSONG = "deepsong";

    private FathomPages() {
    }

    private static List<String> draw(List<String> pool, int n, SplittableRandom rnd) {
        List<String> left = new ArrayList<>(pool);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n && !left.isEmpty(); i++) {
            out.add(left.remove(rnd.nextInt(left.size())));
        }
        return out;
    }

    private static LandmarkPages.Book book(String title, String author, String open, List<String> drawn, String last, String bearing) {
        List<String> pages = new ArrayList<>();
        pages.add(open);
        pages.addAll(drawn);
        pages.add(last);
        return new LandmarkPages.Book(title, author, pages, bearing);
    }

    private static ItemStack inDeepsong(LandmarkPages.Book b) {
        return LandmarkLore.inTongue(LandmarkLore.item(b), DEEPSONG, b.pages(), b.bearing());
    }

    private static SplittableRandom draws(LandmarkPiece p) {
        return new SplittableRandom(RandomSource.create(p.seed).nextLong());
    }

    /** The waystation: the lamp keeper's tally of the road, the caravans, and what keeps falling from above. */
    static ItemStack waykeepersTally(LandmarkPiece p) {
        LandmarkPages.Story s = p.story();
        List<String> pool = List.of(
                "Fed the lamps at the slack of the cold current. Eleven burn. The twelfth has not taken since the last caravan.",
                "A caravan of nine walkers came through for the Hold. They carried nodules and would not say what they were paid.",
                "A Drift house passed high overhead and did not come down. They never do unless they want salt.",
                "Something heavy fell through the roof of the sea again: wood, iron, and a dead thing with no gills. I put it with the "
                        + "others. The Hold does not want to hear of it.",
                "The lamps toward the trench go dark faster than I can feed them. I do not walk that road after the slack.",
                "The water tasted of metal for three sleeps. The old keepers say it did the same the season the bright thing came "
                        + "down through the roof of the sea.");
        return inDeepsong(book("Tally of " + s.name(), "the waykeeper",
                s.name() + ", a lamp and a held breath of air on the Tread's road, one sleep's walk from the next.",
                draw(pool, 3, draws(p)), "The road runs on by the lamps. Where they stop, stop.\n\n- the waykeeper", ""));
    }

    /** The dead hold: the last air-warden's count as the galleries flooded and the lamps went out. */
    static ItemStack airWardensCount(LandmarkPiece p) {
        LandmarkPages.Story s = p.story();
        List<String> pool = List.of(
                "Gallery nine is wet to the lamps. I have closed the valve-shells and written off the stores behind them.",
                "The polyps in the low court went dark together, all in one sleep. Fed or unfed made no difference.",
                "The court has gone up the tube-way to the Throne Hold to ask for growers. The shelled wardens stay. So do I.",
                "The shell has stopped growing. A hold that does not grow is a hold that is dying; every warden is taught that first.",
                "They came up out of the trench at the slack and stood at the edge of the lamps. They did not come in. They are "
                        + "waiting for the air to finish.",
                "Three chambers hold. I sleep in the middle one, where the air is oldest.");
        return inDeepsong(book("Count of the Air", "the last air-warden",
                s.name() + ". The count of its air, kept by its wardens from the first chamber grown to the last one lost.",
                draw(pool, 3, draws(p)), "If you can read this you came after the air. Take what the stores hold. Nobody here has a "
                        + "use for it now.\n\n- the last air-warden", ""));
    }

    /** The warren: a Tread scout's warning, left at the ring where the Holds' ground ends. */
    static ItemStack scoutsWarning(LandmarkPiece p) {
        LandmarkPages.Story s = p.story();
        List<String> pool = List.of(
                "This is as far as a scout of the Holds goes. Past the ring the floor is theirs.",
                "They were here before the first shell was seeded. Our oldest hold is grown on the edge of one of their roads.",
                "They do not light their water. If you see a lamp below this ring, it is bait.",
                "I watched them carry something bright and heavy into the pit, a thing fallen from above. They treat such things "
                        + "as owed to them.",
                "The great one with the lantern jaw answers when they call. Count your walkers before the slack, and again after.");
        return inDeepsong(book("Go No Deeper", "a scout of the Tread",
                "Marked at " + s.name() + " for the Throne Hold, by a scout of the Tread.",
                draw(pool, 3, draws(p)), "No hold below the plain. Ever.\n\n- a scout of the Tread", ""));
    }

    /** The long-fallen barge: the master's ledger from the surface, over water nobody had sounded. */
    static ItemStack bargeLedger(LandmarkPiece p) {
        LandmarkPages.Story s = p.story();
        String toward = s.toward();
        List<String> pool = List.of(
                "Sounded at noon and found no bottom with the whole line out. The mate says the lead is still falling.",
                "The water here is black from the rail down. Fish come up at night with lights in them.",
                "Took on water at the stern in a flat calm. Nothing struck us that anyone saw.",
                "The keeper's light is two days behind us. Nobody has charted this water, because nobody has come back to do it.",
                "Something under us rang the hull like a bell, twice, and was gone. The settlers are praying. I let them.");
        return LandmarkLore.item(book("Ledger of the " + s.name(), "the barge master",
                "The " + s.name() + ", out of the coast to the " + toward + " with salt pork, lamp oil and forty settlers' tools.",
                draw(pool, 3, draws(p)), "If she goes down here she goes down a long way. The coast lies to the " + toward
                        + ".\n\n- the barge master", toward));
    }
}
