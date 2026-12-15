package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.facts.Inner.Phrased;
import com.cybersicilian.exile.rules.story.facts.Said.Slot;
import com.cybersicilian.exile.rules.story.facts.StoryFact.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The words of story facts, every one a {@link Said} whose names are slots: each fact's one written sentence (its
 * template), and how talk, rumours and the Chronicle read it. {@link #fill} names the slots from the ledger.
 */
public final class FactText {
    static final Said EMPTY = Said.of("", Map.of());

    private FactText() {
    }

    /** How the ledger is named when a sentence is read. */
    public interface Names {
        String name(Ref r);

        /** A season of the history: {@code the spring of year 212}. */
        String when(int turn);

        /** An heirloom's epithet, as R9 spells it from one deed. */
        String epithet(Slot.Epithet e);
    }

    public static String fill(Said s, Names n) {
        return Wording.fill(s, slot -> name(slot, n));
    }

    /** What one slot is filled with. */
    public static String name(Slot slot, Names n) {
        return switch (slot) {
            case Slot.Of o -> n.name(o.ref());
            case Slot.When t -> n.when(t.turn());
            case Slot.Named x -> x.name();
            case Slot.Epithet e -> n.epithet(e);
        };
    }

    // --- each fact's one written sentence -------------------------------------------------------------------------

    static Said line(InnerLife f) {
        return said(f, "{who} wants " + p(f.want(), "want") + ", and fears " + p(f.fear(), "fear") + ".");
    }

    static Said site(Ref.SiteRef site, Optional<Ref> house, Optional<Integer> built, Optional<Site.How> fell, int fellTurn,
                     List<StoryFact.Death> dead) {
        Map<String, Slot> slots = new HashMap<>();
        slots.put("site", new Slot.Of(site));
        house.ifPresent(h -> slots.put("house", new Slot.Of(h)));
        StringBuilder t = new StringBuilder("{site} ");
        if (built.isPresent()) {
            slots.put("built", new Slot.When(built.get()));
            t.append("was raised by ").append(house.isPresent() ? "{house}" : "its people").append(" in {built}.");
        } else {
            t.append("stood before the histories began.");
        }
        fell.ifPresent(h -> {
            slots.put("fell", new Slot.When(fellTurn));
            t.append(" It ").append(switch (h) {
                case RAZED -> "was razed";
                case ABANDONED -> "was abandoned";
                case RAVAGED -> "was ravaged by a beast";
                case CLEARED -> "was cleared of its beast";
            }).append(" in {fell}.");
        });
        if (!dead.isEmpty()) {
            for (int i = 0; i < dead.size(); i++) slots.put("dead" + i, new Slot.Of(dead.get(i).who()));
            t.append(' ').append(list("dead", dead.size())).append(" died there.");
        }
        return Wording.said(t.toString(), slots);
    }

    static Said page(Death death, Optional<Site.How> fall, Optional<Ref> house, Ref writer, int turn) {
        String body = fall.filter(h -> h == Site.How.RAZED).isPresent()
                ? "The walls will not hold past tonight. Whoever finds this, tell " + (house.isPresent() ? "{house}" : "my kin")
                + " we kept faith."
                : switch (death) {
                    case WAR -> "The fighting starts at first light. If I fall here, let my house remember why.";
                    case BEAST -> "It came again at dusk. Bar the doors and keep the fires high.";
                    case MURDER -> "Someone has been in my rooms. I will trust no cup tonight.";
                    case PLAGUE -> "The fever is in the house. Keep the children away from me.";
                    case FLOOD -> "The water is still rising. We have carried what we can to the loft.";
                    case STARFALL -> "The sky is burning. If this is found, we did not run.";
                    case AGE -> "My hand is slow now. Let the young ones keep this place.";
                };
        Map<String, Slot> slots = new HashMap<>();
        slots.put("when", new Slot.When(turn));
        slots.put("writer", new Slot.Of(writer));
        house.ifPresent(h -> slots.put("house", new Slot.Of(h)));
        return Wording.said("{when}. " + body + " — {writer}", slots);
    }

    static Said survivor(String name, Ref.SiteRef site, boolean beast, int turn) {
        return Wording.said("{self} lived through the " + (beast ? "beast's raid on" : "sack of") + " {site} in {when}, and tells of it still.",
                Map.of("self", new Slot.Named(name), "site", new Slot.Of(site), "when", new Slot.When(turn)));
    }

    static Said witness(boolean murder, String name, Ref about, int turn) {
        String t = murder ? "{self} saw {about} die in {when}, and has told no one all of it."
                : "{self} was there in {when} when {about} broke faith.";
        return Wording.said(t, Map.of("self", new Slot.Named(name), "about", new Slot.Of(about), "when", new Slot.When(turn)));
    }

    static Said epithet(Ref.ArtifactRef a, Deed deed, int turn, Optional<Ref> who, Optional<Ref> where) {
        return Wording.said("{artifact} is called {epithet} for what befell it in {when}.", Map.of("artifact", new Slot.Of(a),
                "epithet", new Slot.Epithet(a, deed, turn, who, where), "when", new Slot.When(turn)));
    }

    // --- how the Chronicle, rumours and talk read a fact -----------------------------------------------------------

    /** The Chronicle's (and the Archive's) entry: the whole of what is known, never a secret. */
    public static Said archive(StoryFact f) {
        return switch (f) {
            case InnerLife x -> said(x, "{who} wants " + p(x.want(), "want")
                    + (x.wound().value() == Inner.Wound.UNHURT ? "; " + p(x.wound(), "wound") : ", since " + p(x.wound(), "wound"))
                    + ". {who} fears " + p(x.fear(), "fear") + ", " + p(x.voice(), "voice") + ", " + habits(x) + ".");
            case SiteStory x -> x.said();
            case MinorFigure x -> x.said();
            case ArtifactEpithet x -> x.said();
        };
    }

    /** What a townsperson passes on as a rumour. */
    public static Said rumour(StoryFact f) {
        return switch (f) {
            case InnerLife x -> x.secret().value() == Inner.Secret.NOTHING
                    ? said(x, "They say {who} fears " + p(x.fear(), "fear") + ".")
                    : said(x, "They whisper of {who}: " + p(x.secret(), "secret") + ".");
            case SiteStory x -> x.dead().isEmpty() ? x.said()
                    : Wording.said("They say " + list("dead", x.dead().size()) + " died at {site}, and nobody goes there after dark.",
                    x.said().slots());
            case MinorFigure x -> Wording.said("Folk say " + x.said().text(), x.said().slots());
            case ArtifactEpithet x -> Wording.said("Folk still speak of {artifact}, called {epithet}.", x.said().slots());
        };
    }

    /** What townsfolk say of the figure who rules their land, when asked for news. */
    public static Said talk(InnerLife x) {
        return said(x, "Up at the seat, {who} " + p(x.voice(), "voice") + " and " + p(x.habits().get(0), "habit0")
                + ". They say {who} wants " + p(x.want(), "want") + ".");
    }

    /** A last page, as the Chronicle keeps it. */
    public static Optional<Said> page(SiteStory s) {
        return s.page().map(LastPage::said);
    }

    private static String habits(InnerLife x) {
        return x.habits().size() == 1 ? p(x.habits().get(0), "habit0")
                : p(x.habits().get(0), "habit0") + " and " + p(x.habits().get(1), "habit1");
    }

    private static String p(Pick<?> pick, String slot) {
        return Wording.as(((Phrased) pick.value()).phrase(), slot);
    }

    /** A sentence over an inner life's slots: {@code who} and each pick's {@code about}. */
    private static Said said(InnerLife x, String text) {
        Map<String, Slot> slots = new HashMap<>();
        slots.put("who", new Slot.Of(x.subject()));
        Map<String, Pick<?>> picks = Map.of("want", x.want(), "wound", x.wound(), "fear", x.fear(), "secret", x.secret(),
                "voice", x.voice());
        picks.forEach((k, v) -> v.about().ifPresent(a -> slots.put(k, new Slot.Of(a))));
        for (int i = 0; i < x.habits().size(); i++) {
            int n = i;
            x.habits().get(i).about().ifPresent(a -> slots.put("habit" + n, new Slot.Of(a)));
        }
        return Wording.said(text, slots);
    }

    /** {@code {dead0}}, {@code {dead0} and {dead1}}, {@code {dead0}, {dead1} and {dead2}}. */
    private static String list(String slot, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i > 0) b.append(i == n - 1 ? " and " : ", ");
            b.append('{').append(slot).append(i).append('}');
        }
        return b.toString();
    }
}
