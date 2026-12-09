package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Elevated;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HamletFounded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HeirSucceeded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HoldingChangedHands;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseRaised;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitleSplit;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Usurped;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What a player finds in a delve (#2329; docs/emergent-dungeons.md): grave goods and hoards from the history, never a
 * random table. Each {@link Good} rests on one content of the delve and so on one history event: a war dead's arms in
 * their people's style and their house's colours, an ordinary grave's keepsake, an heirloom where the history lost it,
 * the gear of the heroes a beast killed in its den.
 *
 * <p>The act band sets only the grade, never whether there is anything: an ordinary dead's goods are of the band's
 * first act, a title-holder's one act up (within the band), an heirloom of its last. Scars, tellings and lairs hold no
 * goods (a telling's text is the stone's or book's own, #1634). No coins are minted and no XP is given (README rule 8,
 * "no XP or emeralds"). Pure and with no dice: one delve gives one list.
 */
public final class Goods {
    private Goods() {
    }

    /** What a good is. */
    public enum Kind {
        /** A war dead's arms, in their people's style and their house's colours. */
        GEAR,
        /** An ordinary grave's token: what the dead were buried with. */
        KEEPSAKE,
        /** An heirloom the history lost here: the realm artifact itself. */
        HEIRLOOM,
        /** The gear of a beast's victims, left in its den with their bones. */
        RELICS
    }

    /** The realm artifact an heirloom good is: which, its form and its material. */
    public record Heirloom(Ref.ArtifactRef artifact, Artifact.Form form, String material) {
    }

    /**
     * One thing to find. {@code people} is whose style it is in (the dead's people, or the heirloom's maker's, else the
     * delve's builders); {@code house} whose colours it bears, where known; {@code titled} whether its dead held a
     * title; {@code grade} the act its make belongs to, within the delve's band.
     */
    public record Good(Content source, Kind kind, CultureId people, Optional<Ref.HouseRef> house, boolean titled,
                       int grade, Optional<Heirloom> heirloom) {
        /** The history event it rests on: its content's. */
        public long event() {
            return source.event();
        }
    }

    /** The goods of a delve, in room order then content order. */
    public static List<Good> of(Delve d, StoryWorld w) {
        return of(d, w, titled(w));
    }

    /**
     * The goods of a delve, given {@link #titled}: for planning many delves of one world, read the titles once.
     */
    public static List<Good> of(Delve d, StoryWorld w, Set<PersonId> titled) {
        List<Good> out = new ArrayList<>();
        for (Room r : d.rooms()) {
            for (Content c : r.contents()) {
                switch (c) {
                    case Content.Grave g -> out.add(grave(d, w, titled, r, g));
                    case Content.Lost l -> heirloom(d, w, l).ifPresent(out::add);
                    case Content.Scar x -> { }
                    case Content.Telling x -> { }
                    case Content.Lair x -> { }
                }
            }
        }
        return List.copyOf(out);
    }

    /** The lowest grade a delve's goods can have: its band's first act. */
    public static int lowest(ActBand band) {
        return band.low();
    }

    /** The highest grade a delve's goods can have: its band's last act. */
    public static int highest(ActBand band) {
        return band.high();
    }

    /**
     * Everyone the history shows holding a title at some point: heirs who succeeded and those they followed, those
     * who took or split a title, founders of raised houses and new baronies, and today's holders.
     */
    public static Set<PersonId> titled(StoryWorld w) {
        Set<PersonId> out = new HashSet<>();
        w.s.holdings().forEach(h -> h.holder().ifPresent(out::add));
        for (RealmEvent e : w.history()) {
            switch (e) {
                case HeirSucceeded s -> {
                    out.add(s.heir());
                    s.from().ifPresent(out::add);
                }
                case TitleSplit s -> out.add(s.heir());
                case HoldingChangedHands h -> h.holder().ifPresent(out::add);
                case Usurped u -> {
                    u.from().ifPresent(out::add);
                    u.title().holder().ifPresent(out::add);
                }
                case HouseRaised h -> out.add(h.founder().id());
                case HamletFounded h -> h.barony().holder().ifPresent(out::add);
                case Elevated x -> x.created().flatMap(Holding::holder).ifPresent(out::add);
                default -> { }
            }
        }
        return out;
    }

    private static Good grave(Delve d, StoryWorld w, Set<PersonId> titled, Room r, Content.Grave g) {
        PersonId p = g.dead().id();
        Kind kind = r.kind() == Room.Kind.DEN ? Kind.RELICS : g.death() == Death.WAR ? Kind.GEAR : Kind.KEEPSAKE;
        Optional<HouseId> house = w.houseOf(p);
        boolean held = titled.contains(p);
        int grade = Math.min(highest(d.band()), lowest(d.band()) + (held ? 1 : 0));
        return new Good(g, kind, people(w, house, d), house.map(Ref::of), held, grade, Optional.empty());
    }

    private static Optional<Good> heirloom(Delve d, StoryWorld w, Content.Lost l) {
        return w.artifact(l.artifact().id()).map(a -> {
            List<HouseId> held = w.holders(a.id());
            Optional<HouseId> last = held.isEmpty() ? a.holder() : Optional.of(held.get(held.size() - 1));
            CultureId people = people(w, w.houseOf(a.maker()), d);
            return new Good(l, Kind.HEIRLOOM, people, last.map(Ref::of), false, highest(d.band()),
                    Optional.of(new Heirloom(l.artifact(), a.form(), a.materialTag())));
        });
    }

    /** A house's people, else the delve's builders. */
    private static CultureId people(StoryWorld w, Optional<HouseId> house, Delve d) {
        return house.map(h -> w.ix.house(h)).map(House::culture).orElse(d.style());
    }
}
