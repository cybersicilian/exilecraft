package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_core.tongue.TongueBooks;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * Generated lore: each landmark's book is assembled from its own name, founder and keeper and a few lines drawn
 * from its kind's pool, so no two read the same but all tell one story. The Starfall: a light that wandered the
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

    public static ItemStack observatoryLog(LandmarkPiece p, RandomSource rnd) {
        String toward = p.towardFoundry();
        int winters = 40 + rnd.nextInt(160);
        List<String> pages = new ArrayList<>();
        pages.add(p.name + ".\n\nRaised by " + p.founder + " of the Starwatch, " + winters
                + " winters before the Starfall, to chart the Wandering Light.");
        pages.add("The Artificers paid in brass for every sighting. They did not want to know where the Light was. They wanted to know when it would come close enough to tune.");
        List<String> nights = new ArrayList<>(List.of(
                "Night " + (100 + rnd.nextInt(800)) + ". The Light has a twin now. The others say it is a reflection on the glass. It is not.",
                "The dome's copper hums when the Light is high. Something far to the " + toward + " hums back.",
                "Clouds for nine nights. On the tenth the Light was larger, and the stars around it had gone out.",
                "An Artificer came with a sealed letter and a tuning fork. He struck the fork under the dome and wept.",
                "We have stopped writing down the Light's colour. It is no colour we have a word for.",
                "The needles of every compass in the house point " + toward + " now, and not north."));
        for (int i = 0; i < 2; i++) {
            pages.add(nights.remove(rnd.nextInt(nights.size())));
        }
        pages.add("It is not falling toward us. It is falling toward the Foundry, to the " + toward
                + ". We are leaving the instruments as they are. Someone should know where it went.\n\n- " + p.keeper + ", last keeper");
        return inTongue(Charting.mark(book("Night Log of " + p.name, p.keeper, pages), p, 2), VIGIL, pages, toward);
    }

    /** The hedge hut: a swamp alchemist's notes. Alchemy's first steps, and why the Foundry's water tastes of copper. */
    public static ItemStack hedgeNotes(LandmarkPiece p, RandomSource rnd) {
        String toward = p.towardFoundry();
        List<String> pages = new ArrayList<>();
        pages.add("Notes kept at " + p.name + " by " + p.keeper + ", who learned the cauldron from " + p.founder + ".");
        List<String> pool = new ArrayList<>(List.of(
                "The cauldron is a map, not a pot. Each thing you add walks the brew somewhere. Learn where it walks before you learn what it does.",
                "Glow berries pull a brew toward the light; spider eye drags it down into the dark. Never both in one pot.",
                "Boil gently and stir with the sun. Stir against it only when you mean to undo what you just did.",
                "The water out of the " + toward + " tastes of copper since the Starfall. Brews made with it go further and spoil faster.",
                "A brew finished with salt keeps. A brew finished with honey goes down easier. A brew finished with nothing at all is an honest brew.",
                "The Artificers bought my tinctures by the crate and asked for them stronger every year. I stopped asking what for."));
        for (int i = 0; i < 3; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("If you have found this, the hut is yours. Keep the cauldron clean. Keep away from the " + toward + " after dark.\n\n- " + p.keeper);
        return Charting.mark(book("Notes from " + p.name, p.keeper, pages), p, 2);
    }

    /** The failed gate: the Artificers' report on why the way below cannot be forced, only entered at the Foundry. */
    public static ItemStack gateReport(LandmarkPiece p, RandomSource rnd) {
        String toward = p.towardFoundry();
        int attempt = 3 + rnd.nextInt(19);
        List<String> pages = new ArrayList<>();
        pages.add("Report on Gate " + attempt + ", raised at " + p.name + " under " + p.founder + ".");
        pages.add("The frame was cut from obsidian quarried at the Foundry's rim and banded in copper to hold the tuning. On the third night it took the note and the air inside it went red.");
        List<String> pool = new ArrayList<>(List.of(
                "It opened the width of a hand. Heat came through, and a sound like a forge breathing, and then it closed and threw the bands off.",
                "The obsidian wept for nine days after. We have stopped calling the crying stone a flaw.",
                "Two of the tuners went in to their elbows. We do not speak of what came back.",
                "Every gate fails the same way. The way below will open only where the world was opened already: the Foundry."));
        for (int i = 0; i < 2; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("Recommendation: abandon the outer gates. Seal this one. Return to the " + toward + " and dig.\n\n- " + p.keeper + ", for the Order");
        return inTongue(Charting.mark(book("Gate " + attempt + ": " + p.name, p.keeper, pages), p, 2), CANT, pages, toward);
    }

    /** The sealed gate: the order's record of the one gate that opened, and why its eyes were taken. */
    public static ItemStack sealedRecord(LandmarkPiece p, RandomSource rnd) {
        String toward = p.towardFoundry();
        List<String> pages = new ArrayList<>();
        pages.add("Record of the Sealed Gate at " + p.name + ", raised under " + p.founder + ".");
        pages.add("Every outer gate failed but this one. It did not open below. It opened on a dark between the stars, and an island of pale stone hung in it, and something circled the island.");
        List<String> pool = new ArrayList<>(List.of(
                "We took the eyes from the frames, all twelve, and carried them away in lead. Loose, they still turn toward the frames, toward this gate or any other still standing.",
                "The frames hold their note. Set an eye in one and it hums; set twelve and the well goes black and the stars show in it.",
                "We bricked the stair and set lanterns that burn without oil, so whoever comes after will know the way was meant to be found.",
                "The Order rules that no eye be set while the Wither walks. What circles that island is worse."));
        for (int i = 0; i < 2; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("If you have come this far, the Foundry lies " + toward + ". Finish what is there before you open this.\n\n- " + p.keeper + ", for the Order");
        return inTongue(Charting.mark(book("The Sealed Gate: " + p.name, p.keeper, pages), p, 2), CANT, pages, toward);
    }

    /** The Hollowed watch: a scrap of the raiders' creed. The first the player hears of the Hollow Star. */
    public static ItemStack hollowedCreed(LandmarkPiece p, RandomSource rnd) {
        List<String> pages = new ArrayList<>();
        pages.add("The Watch at " + p.name + ", held for the Unlit by " + p.founder + ".");
        List<String> pool = new ArrayList<>(List.of(
                "The light that fell was not the first light. Behind it is the Hollow Star, which gives no light and wants none.",
                "Every lamp the settlers raise is a lie told to the dark. We put them out so the Star can see us.",
                "We do not take the copper for its worth. We take it so they cannot ring their bells.",
                "When the last fire is out, the Hollow Star will come down as the other did, and there will be nothing left to burn.",
                "Bring the captive to the Watch. The Star does not want them dead. It wants them quiet."));
        for (int i = 0; i < 3; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("Watch well. Light nothing.\n\n- " + p.keeper);
        return inTongue(Charting.mark(book("Creed of the Unlit", p.keeper, pages), p, 2), HOLLOW, pages, null);
    }

    /** The reliquary: the funeral rite of an Artificer buried with a tuning fork in each hand. */
    public static ItemStack reliquaryRite(LandmarkPiece p, RandomSource rnd) {
        String toward = p.towardFoundry();
        List<String> pages = new ArrayList<>();
        pages.add("Here lies " + p.founder + ", tuner of the Order, laid down at " + p.name + " with a fork in each hand.");
        List<String> pool = new ArrayList<>(List.of(
                "We bury our tuners in the sand because the sand does not ring. Let them rest out of the note at last.",
                "Do not lift the plate in the vault floor. The Order set its own guard on its dead.",
                "The forks are tuned to the Foundry, to the " + toward + ". If they hum, the Foundry is waking.",
                "We gave the sand our brass and our copper so the living would not dig for it. The living dig anyway."));
        for (int i = 0; i < 2; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("Sealed by " + p.keeper + ". May the note leave you.");
        return inTongue(Charting.mark(book("Rite of " + p.founder.split(" ")[0], p.keeper, pages), p, 2), CANT, pages, toward);
    }

    /** The trapper's lodge: a winter journal. The cold comes from the Outlands, and something walks in it. */
    public static ItemStack trapperJournal(LandmarkPiece p, RandomSource rnd) {
        int day = 20 + rnd.nextInt(70);
        List<String> pages = new ArrayList<>();
        pages.add("Winter journal of " + p.keeper + ", trapper at " + p.name + ". Lodge raised by " + p.founder + ".");
        List<String> pool = new ArrayList<>(List.of(
                "Day " + day + ". Lines empty again. The foxes have gone south. The foxes know something.",
                "The cold comes from the outer lands now, not from the north. It used to come from the north.",
                "Tracks around the cellar door: two feet, too far apart, and no way in or out of the drift.",
                "Salted the last of the meat and put it down cold. Whoever finds the cellar, eat. I won't be back for it.",
                "Saw lights out on the white at the edge of the world. Not fires. Fires move."));
        for (int i = 0; i < 3; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("Going south with the foxes. The furs are yours.\n\n- " + p.keeper);
        return Charting.mark(book("Journal of " + p.keeper.split(" ")[0], p.keeper, pages), p, 2);
    }

    /** The drowned bell tower: the Tolling Ring's keeper on why the bell still rings in a storm. */
    public static ItemStack bellKeeperLog(LandmarkPiece p, RandomSource rnd) {
        String toward = p.towardFoundry();
        List<String> pages = new ArrayList<>();
        pages.add("Log of " + p.name + ". " + p.founder + " hung the bell here to call the marsh-farms in from the fog.");
        List<String> pool = new ArrayList<>(List.of(
                "The water came up a hand a year. We raised the floor twice and then stopped raising anything.",
                "Since the Starfall the bell rings with no wind and no rope, always toward the " + toward + ".",
                "Storm nights it tolls the count of those who have not come home. I stopped counting along with it.",
                "The frogs go quiet a breath before it sounds. They know something we have forgotten.",
                "A tinker took the clapper in the autumn. The bell rang the next storm anyway."));
        for (int i = 0; i < 3; i++) {
            pages.add(pool.remove(rnd.nextInt(pool.size())));
        }
        pages.add("If you can hear it, the " + toward + " is where it is calling you. I have gone as far as I can.\n\n- " + p.keeper + ", last ringer");
        return Charting.mark(book("Log of " + p.name, p.keeper, pages), p, 2);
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
