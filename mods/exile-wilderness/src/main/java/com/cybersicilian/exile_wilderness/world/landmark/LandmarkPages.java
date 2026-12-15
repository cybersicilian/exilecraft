package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * The words of the landmarks' and the wayside's books (#1634, docs/lore-generation.md rule 4: text says only what
 * happened). A book on a ledger site tells its account: who raised it and in whose days, when, how it fell, the Chronicle's
 * lines there, and who kept it last. A book on no site names no one and dates nothing; it speaks of its order or its
 * people as a whole. The Starfall spine (the Wandering Light, the Starwatch, the Artificers, the Foundry) stays authored,
 * and the line pools choose words only. The only number of its own a book gives is the distance to the Foundry, read off
 * the map. Pure: no Minecraft types, so a test can read every book ({@code LandmarkPagesTest}).
 */
final class LandmarkPages {
    /** The Chronicle's lines a book tells, the latest. */
    static final int TOLD = 3;

    private LandmarkPages() {
    }

    /** What a book is written from: the landmark's name, where it stands from the Foundry, and its site's account. */
    record Story(String name, String toward, long paces, Optional<SiteAccount> account) {
        Optional<String> keeper() {
            // Older saves may contain a keeper inferred from a birth or death, not a recorded role.
            return Optional.empty();
        }

        /** "raised by House Vell in the days of Mara of House Vell, in the spring, 212 years before the Fall". */
        String raised(String by) {
            Optional<SiteAccount> a = account;
            String who = a.flatMap(SiteAccount::house).orElse(by);
            String days = a.flatMap(SiteAccount::elder).map(e -> " in the days of " + e).orElse("");
            String when = a.flatMap(SiteAccount::built).map(b -> ", in " + b).orElse("");
            return "raised by " + who + days + when;
        }

        /** "Razed in the autumn, 40 years before the Fall." or "". */
        String fell() {
            return account.flatMap(SiteAccount::fell).map(f -> " " + switch (f.how()) {
                case RAZED -> "Razed";
                case ABANDONED -> "Abandoned";
                case RAVAGED -> "Ravaged by a beast";
                case CLEARED -> "Cleared of its beast";
            } + " in " + f.when() + ".").orElse("");
        }

        /** The sign-off: "- Mara of House Vell, last keeper", or "- the last keeper". */
        String signed(String role) {
            return keeper().map(k -> "- " + k + ", " + role).orElse("- the " + role);
        }

        /** The book's author: its keeper, or its role. */
        String author(String role) {
            return keeper().orElse("the " + role);
        }

        /** The Chronicle's latest lines at the site, a page each. */
        List<String> told() {
            List<String> l = account.map(SiteAccount::lines).orElse(List.of());
            return l.subList(Math.max(0, l.size() - TOLD), l.size());
        }
    }

    /** A book's words; {@code bearing} is the word that gives the way to the Foundry, so its pages stay readable. */
    record Book(String title, String author, List<String> pages, String bearing) {
    }

    private static List<String> draw(List<String> pool, int n, SplittableRandom rnd) {
        List<String> left = new ArrayList<>(pool);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n && !left.isEmpty(); i++) out.add(left.remove(rnd.nextInt(left.size())));
        return out;
    }

    /** Opening page(s), then the drawn lines, then the site's Chronicle lines, then the last page. */
    private static Book book(String title, String author, List<String> open, List<String> drawn, Story s, String last,
                             String bearing) {
        List<String> pages = new ArrayList<>(open);
        pages.addAll(drawn);
        pages.addAll(s.told());
        pages.add(last);
        return new Book(title, author, pages, bearing);
    }

    static Book observatoryLog(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        String role = "last keeper";
        List<String> nights = List.of(
                "The Light has a twin now. The others say it is a reflection on the glass. It is not.",
                "The dome's copper hums when the Light is high. Something far to the " + toward + " hums back.",
                "Clouds for nine nights. On the tenth the Light was larger, and the stars around it had gone out.",
                "An Artificer came with a sealed letter and a tuning fork. He struck the fork under the dome and wept.",
                "We have stopped writing down the Light's colour. It is no colour we have a word for.",
                "The needles of every compass in the house point " + toward + " now, and not north.");
        return book("Night Log of " + s.name(), s.author(role), List.of(
                        s.name() + ".\n\nAn observatory " + s.raised("the Starwatch")
                                + ", to chart the Wandering Light." + s.fell(),
                        "The Artificers paid in brass for every sighting. They did not want to know where the Light was. They wanted to know when it would come close enough to tune."),
                draw(nights, 2, rnd), s, "It is not falling toward us. It is falling toward the Foundry, to the " + toward
                        + ". We are leaving the instruments as they are. Someone should know where it went.\n\n" + s.signed(role), toward);
    }

    /** The hedge hut: a swamp alchemist's notes. Alchemy's first steps, and why the Foundry's water tastes of copper. */
    static Book hedgeNotes(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> pool = List.of(
                "The cauldron is a map, not a pot. Each thing you add walks the brew somewhere. Learn where it walks before you learn what it does.",
                "Glow berries pull a brew toward the light; spider eye drags it down into the dark. Never both in one pot.",
                "Boil gently and stir with the sun. Stir against it only when you mean to undo what you just did.",
                "The water out of the " + toward + " tastes of copper since the Starfall. Brews made with it go further and spoil faster.",
                "A brew finished with salt keeps. A brew finished with honey goes down easier. A brew finished with nothing at all is an honest brew.",
                "The Artificers bought my tinctures by the crate and asked for them stronger every year. I stopped asking what for.");
        return book("Notes from " + s.name(), s.author("hedgewife"), List.of("Notes kept at " + s.name() + ", a hut "
                        + s.raised("the marsh folk") + "." + s.fell()), draw(pool, 3, rnd), s,
                "If you have found this, the hut is yours. Keep the cauldron clean. Keep away from the " + toward
                        + " after dark.\n\n" + s.signed("hedgewife"), toward);
    }

    /** The failed gate: the Artificers' report on why the way below cannot be forced, only entered at the Foundry. */
    static Book gateReport(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> pool = List.of(
                "It opened the width of a hand. Heat came through, and a sound like a forge breathing, and then it closed and threw the bands off.",
                "The obsidian wept for nine days after. We have stopped calling the crying stone a flaw.",
                "Two of the tuners went in to their elbows. We do not speak of what came back.",
                "Every gate fails the same way. The way below will open only where the world was opened already: the Foundry.");
        return book("Gate Report: " + s.name(), s.author("tuner of the Order"), List.of(
                        "Report on the gate at " + s.name() + ", " + s.raised("the Order") + "." + s.fell(),
                        "The frame was cut from obsidian quarried at the Foundry's rim and banded in copper to hold the tuning. On the third night it took the note and the air inside it went red."),
                draw(pool, 2, rnd), s, "Recommendation: abandon the outer gates. Seal this one. Return to the " + toward
                        + " and dig.\n\n" + s.signed("tuner of the Order"), toward);
    }

    /** The sealed gate: the order's record of the one gate that opened, and why its eyes were taken. */
    static Book sealedRecord(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> pool = List.of(
                "We took the eyes from the frames, all twelve, and carried them away in lead. Loose, they still turn toward the frames, toward this gate or any other still standing.",
                "The frames hold their note. Set an eye in one and it hums; set twelve and the well goes black and the stars show in it.",
                "We bricked the stair and set lanterns that burn without oil, so whoever comes after will know the way was meant to be found.",
                "The Order rules that no eye be set while the Wither walks. What circles that island is worse.");
        return book("The Sealed Gate: " + s.name(), s.author("warden of the Order"), List.of(
                        "Record of the Sealed Gate at " + s.name() + ", " + s.raised("the Order") + "." + s.fell(),
                        "Every outer gate failed but this one. It did not open below. It opened on a dark between the stars, and an island of pale stone hung in it, and something circled the island."),
                draw(pool, 2, rnd), s, "If you have come this far, the Foundry lies " + toward
                        + ". Finish what is there before you open this.\n\n" + s.signed("warden of the Order"), toward);
    }

    /** The Hollowed watch: a scrap of the raiders' creed. The first the player hears of the Hollow Star. */
    static Book hollowedCreed(Story s, SplittableRandom rnd) {
        List<String> pool = List.of(
                "The light that fell was not the first light. Behind it is the Hollow Star, which gives no light and wants none.",
                "Every lamp the settlers raise is a lie told to the dark. We put them out so the Star can see us.",
                "We do not take the copper for its worth. We take it so they cannot ring their bells.",
                "When the last fire is out, the Hollow Star will come down as the other did, and there will be nothing left to burn.",
                "Bring the captive to the Watch. The Star does not want them dead. It wants them quiet.");
        return book("Creed of the Unlit", s.author("watch of the Unlit"), List.of("The Watch at " + s.name() + ", held for the Unlit, "
                + s.raised("the Hollowed") + "." + s.fell()), draw(pool, 3, rnd), s, "Watch well. Light nothing.\n\n"
                + s.signed("watch of the Unlit"), "");
    }

    /** The reliquary: the funeral rite of the Artificers buried there; its dead are the site's own. */
    static Book reliquaryRite(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> dead = s.account().map(SiteAccount::dead).orElse(List.of());
        String lies = dead.isEmpty() ? "Here lie the tuners of the Order" : "Here lie " + String.join(", ", dead) + ", of the Order";
        List<String> pool = List.of(
                "We bury our tuners in the sand because the sand does not ring. Let them rest out of the note at last.",
                "Do not lift the plate in the vault floor. The Order set its own guard on its dead.",
                "The forks are tuned to the Foundry, to the " + toward + ". If they hum, the Foundry is waking.",
                "We gave the sand our brass and our copper so the living would not dig for it. The living dig anyway.");
        return book("Rite of " + s.name(), s.author("warden of the Order"), List.of(lies + ", laid down at " + s.name()
                        + " with a fork in each hand. The crypt was " + s.raised("the Order") + "." + s.fell()),
                draw(pool, 2, rnd), s, "Sealed " + s.keeper().map(k -> "by " + k).orElse("for the Order")
                        + ". May the note leave you.", toward);
    }

    /** The trapper's lodge: a winter journal. The cold comes from the Outlands, and something walks in it. */
    static Book trapperJournal(Story s, SplittableRandom rnd) {
        List<String> pool = List.of(
                "The lines are empty again. The foxes have gone south. The foxes know something.",
                "The cold comes from the outer lands now, not from the north. It used to come from the north.",
                "Tracks around the cellar door: two feet, too far apart, and no way in or out of the drift.",
                "Salted the last of the meat and put it down cold. Whoever finds the cellar, eat. I won't be back for it.",
                "Saw lights out on the white at the edge of the world. Not fires. Fires move.");
        return book("Trapper's Journal, " + s.name(), s.author("trapper"), List.of("Winter journal kept at " + s.name()
                        + ", a lodge " + s.raised("trappers") + "." + s.fell()), draw(pool, 3, rnd), s,
                "Going south with the foxes. The furs are yours.\n\n" + s.signed("trapper"), "");
    }

    /** The drowned bell tower: the Tolling Ring's keeper on why the bell still rings in a storm. */
    static Book bellKeeperLog(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> pool = List.of(
                "The water came up a hand a year. We raised the floor twice and then stopped raising anything.",
                "Since the Starfall the bell rings with no wind and no rope, always toward the " + toward + ".",
                "Storm nights it tolls the count of those who have not come home. I stopped counting along with it.",
                "The frogs go quiet a breath before it sounds. They know something we have forgotten.",
                "A tinker took the clapper in the autumn. The bell rang the next storm anyway.");
        return book("Log of " + s.name(), s.author("last ringer"), List.of("Log of " + s.name() + ". The bell was hung here to call "
                        + "the marsh-farms in from the fog, in a tower " + s.raised("the marsh-farms") + "." + s.fell()),
                draw(pool, 3, rnd), s, "If you can hear it, the " + toward + " is where it is calling you. I have gone as far as I can.\n\n"
                        + s.signed("last ringer"), toward);
    }

    /** The Lighthouse: the keeper on the barges the light brought in, the night the Light fell, and the wrecks since. */
    static Book lighthouseLog(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> pool = List.of(
                "Lit at dusk, trimmed at midnight, doused at dawn. Three barges in, none out. Wind steady off the water.",
                "A barge went down on the bar in plain sight of the lamp. We put a float over her so the salvors can find her.",
                "The night the Light fell the sea went flat as a plate and every fish in the weir turned to face the " + toward + ".",
                "The Order's divers left their bell on the bottom when the hoist parted. The float is still out there. Follow the chain.",
                "The kelp cutters say the water is warmer than their fathers knew it. The kelp stands higher every year.",
                "No barge this season. I keep the fire for whoever is still out, and because I do not know what else to keep.");
        return book("Log of " + s.name(), s.author("last keeper"), List.of("Log of " + s.name() + ", a light on this shore "
                        + s.raised("the barge masters") + "." + s.fell()),
                draw(pool, 3, rnd), s, "From the gallery I can see every float on this water. I have marked the ones I know. "
                        + "The rest of the coast lies to the " + toward + ", and so does the place the barges came from.\n\n"
                        + s.signed("last keeper"), toward);
    }

    // --- the wayside -----------------------------------------------------------------------------------------------

    /** The survey note: where this post stands from the Foundry, the road the history laid here, and why it stopped. */
    static Book surveyNote(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> pool = List.of(
                "The relay line runs along the high ground. Every pylon in a row points the same way, and it is the way home.",
                "Copper left out turns green in a season here. The pylons were green before they were finished.",
                "The lamp's cell ran dry. No cart has come with another.",
                "Struck the benchmark again at dawn. The rod hums when the wind is from the " + toward + ".",
                "The survey is to be finished before the Light comes close. Nobody has said what happens to the surveyors after.");
        String road = s.account().map(a -> " It stands by " + a.name() + ", " + s.raised("the Order") + ".").orElse("");
        return book("Survey Note, " + s.name(), s.author("surveyor"), List.of(
                        s.name() + ", a post of the Order's survey." + road + s.fell(),
                        "Bearing to the Foundry: " + toward + ". Distance by the chain: about " + s.paces() + " paces."),
                draw(pool, 2, rnd), s, "Recalled to the Foundry. Leaving the charts. Follow the pylons.\n\n" + s.signed("surveyor"), toward);
    }

    /**
     * The tuner's log of a tuning tower: what the crown was for, the night it would not stop, and how its fork calls it
     * (the Tolling Ring's summon, docs/bosses/01-tolling-ring.md).
     */
    static Book tunerLog(Story s, SplittableRandom rnd) {
        String toward = s.toward();
        List<String> pool = List.of(
                "Struck the fork at dusk under a clear sky and the crown answered. It will not answer in rain.",
                "We built it to listen. Tonight it rang before the ground moved, not after.",
                "The tenor cracked in the frost. The crown rings on without it, one note low.",
                "The hoop is copper now as much as iron; it greens in a season up here like everything the Order makes.",
                "Bearing to the Foundry: " + toward + ". The relay line can be seen from the slits on a clear day.");
        return book("Tuner's Log, " + s.name(), s.author("tuner"), List.of(
                        s.name() + " tower, tuner's log. A tower " + s.raised("the Order") + "." + s.fell(),
                        "The crown is eight bells on an iron hoop, each cast a little out of true. When the ground under it "
                                + "is out of tune, it rings. Since the Starfall it has rung most nights."),
                draw(pool, 2, rnd), s, "The last night, the crown rang on with the ground still. The chain parted at the third "
                        + "hour and it did not fall. It is up there now, over the tower, keeping time. Nobody goes up.\n\n" + s.signed("tuner"),
                toward);
    }

    /** The day book of a workshop ruin: the order's work going on as their machines failed them. It breaks off. */
    static Book workshopLog(Story s, SplittableRandom rnd) {
        List<String> pool = List.of(
                "Fitted the new cog to the line shaft. It turned for an hour, then seized. The brass is good; the turning is not.",
                "The kiln cracked again on the cooling. Relined it with the last of the good clay.",
                "Orders from the Foundry: every finished part goes down the relay road. We keep nothing.",
                "The great wheel stopped in the night with nobody near it. Could not move it with four of us on the bar.",
                "Brass takes copper and zinc both. We are short of zinc, and the carts have stopped coming.");
        return book("Day Book, " + s.name(), s.author("smith of the Order"), List.of(s.name() + " workshop, day book. Works "
                        + s.raised("the Order") + "." + s.fell()), draw(pool, 3, rnd), s,
                "The last day. The bench shaft has seized the same as the wheel. I have laid the cog down. If it is the "
                        + "brass then every machine below is the same, and if it is not the brass then", "");
    }

    /**
     * The Starwatch dome's chart log (#3393): a keeper's nights above the clouds, where the sky is never shut. Its
     * pages chart the fall: the stars that stood over the crater line, the one that did not fall, and which way it
     * draws. A Starwatch chart page, the kind the Starwatch's sealed tomb asks for.
     */
    static Book starwatchChart(Story s, String height, SplittableRandom rnd) {
        String toward = s.toward();
        String role = "keeper of the high dome";
        List<String> nights = List.of(
                "No cloud above us, ever. Below, the weather rolls like a sea and none of it reaches the glass.",
                "Charted again: seven stars over the crater line, the Bellwright's handle bent toward the " + toward + ".",
                "The one that did not fall stands lower over the cloud sea every winter.",
                "On the islands the motes rise after dark. They go up toward it, every one, as straight as plumb lines.",
                "The starheath opened at dusk. We mix its bloom into the chart ink: it shows the faint stars the lamp hides.",
                "We weighed a stone from an island's underside. It weighed less at midnight than at noon.");
        return book("Chart Log of " + s.name(), s.author(role), List.of(
                        s.name() + ", height " + height + ".\n\nA dome " + s.raised("the Starwatch")
                                + ", above the clouds, where the sky is never shut." + s.fell(),
                        "The chart, as it stood on the night of the fall: seven stars over the crater line, the Wandering "
                                + "Light among them, and one beside it that stayed."),
                draw(nights, 3, rnd), s, "We are leaving the chart pinned under the glass. Whoever reads it: the stars that "
                        + "fell are in the ground, and the one that stayed is drawing them back.\n\n" + s.signed(role), toward);
    }

    /** The trig log of a summit station: its height read off the map, and who kept it. */
    static Book trigLog(Story s, String height) {
        return new Book("Trig Log, " + s.name(), s.author("surveyor"), List.of(
                "Trig log, " + s.name() + ". Height " + height + ".",
                "Bearings taken from this pillar to the places in sight. Their marks are in the margin.\n\n" + s.signed("surveyor")), "");
    }
}
