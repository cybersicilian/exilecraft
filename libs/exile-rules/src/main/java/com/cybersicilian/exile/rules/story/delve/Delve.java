package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Ref;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A dungeon the history made (docs/emergent-dungeons.md): the plan of one ledger {@link Site} as a place to go into,
 * before any block is laid. Its {@code shell} is what the site was (a keep, a crypt, a barrow, a den), its
 * {@code style} the people who built it, its {@code decay} the years since it fell (or was made, when it stands), and
 * its {@code band} the acts of the ring it lies in. Its rooms are a tree from the {@link Room.Kind#THRESHOLD}, deeper
 * the further in, and every thing in them is a {@link Content} that cites the history event it rests on: the dead of
 * the sack in the burial rooms, the heirloom where it was lost, the beast in its den. Nothing in a delve is invented,
 * so its text, its loot and its fights can only tell what happened (lore-generation rule 4).
 *
 * <p>The plan is pure and the same ledger always gives the same delve. A game builder lays it out (Exile Wilderness,
 * #1677) and the questlines that name the site anchor their objectives to its rooms ({@link Anchors}).
 */
public record Delve(Ref.SiteRef site, Site.Kind kind, Shell shell, CultureId style, Decay decay, int years,
                    ActBand band, List<Room> rooms, List<Passage> passages) {
    public Delve {
        rooms = List.copyOf(rooms);
        passages = List.copyOf(passages);
    }

    /** What the site was, which sets the shape the game builds round the rooms. */
    public enum Shell {
        /** A house's seat, fallen: a keep's shell over its undercroft. */
        KEEP,
        /** A hamlet, fallen: a village's ruin over its cellars. */
        VILLAGE,
        /** A battlefield: the cairn above, the barrow of the dead below it. */
        BARROW,
        /** A house's crypt. */
        CRYPT,
        /** A tower over a crossing. */
        TOWER,
        /** A beast's den in a cave, a crater or a ruin. */
        DEN,
        /** Sealed rooms where a dying house hid its heirlooms. */
        VAULT,
        /** A people's holy place. */
        SHRINE,
        /** A cold camp of a house driven out. */
        CAMP,
        /** Old workings on an ore body. */
        WORKINGS,
        /** A landless order's house. */
        CLOISTER
    }

    /** How long the place has lain as it is: within a season or two, within memory, within the oldest lives, or past them. */
    public enum Decay {
        FRESH(0), WORN(5), OLD(30), ANCIENT(100);

        /** The fewest years for this decay. */
        public final int from;

        Decay(int from) {
            this.from = from;
        }

        public static Decay of(int years) {
            Decay d = FRESH;
            for (Decay x : values()) if (years >= x.from) d = x;
            return d;
        }
    }

    /** A room: what it is for, how far in it lies, how big it is, and what it holds. */
    public record Room(int id, Kind kind, int depth, Size size, List<Content> contents) {
        public Room {
            contents = List.copyOf(contents);
        }

        public enum Kind {
            /** Where the place is entered: what reaching the site means. Carries the mark of how it fell. */
            THRESHOLD,
            /** Where its story can be read: the memorial stone, the keeper's log, the cairn, a last page. */
            STORY,
            /** Where the dead of the place lie. */
            BURIAL,
            /** Where something of note was lost or sealed. */
            HOARD,
            /** Where the beast that holds the place dens, or did. */
            DEN
        }

        public enum Size { SMALL, MEDIUM, LARGE }
    }

    /** A way between two rooms, outward to inward. */
    public record Passage(int from, int to) {
    }

    /**
     * Something in a room, and the history event it rests on ({@link #event()}, an id in the history the delve was
     * planned from).
     */
    public sealed interface Content {
        long event();

        /** The place's wound: how it fell, or the plague or flood that emptied it. */
        record Scar(Wound wound, long event) implements Content {
        }

        /** A stone, log or page telling the events at the site, the loudest first. */
        record Telling(List<Long> events) implements Content {
            public Telling {
                events = List.copyOf(events);
            }

            @Override
            public long event() {
                return events.get(0);
            }
        }

        /** Someone who died here, and how: a grave, a cairn's name, a hero's bones in a den. */
        record Grave(Ref.PersonRef dead, Death death, long event) implements Content {
        }

        /** An heirloom the history lost here, with the event that lost it. */
        record Lost(Ref.ArtifactRef artifact, long event) implements Content {
        }

        /** The beast whose lair this is: alive and waiting, or slain and its bones left. */
        record Lair(Ref.BeastRef beast, boolean alive, long event) implements Content {
        }
    }

    /** What a scar shows. */
    public enum Wound { BURNT, RAVAGED, ABANDONED, CLEARED, PLAGUE, FLOOD, STARFALL }

    public Optional<Room> room(int id) {
        return rooms.stream().filter(r -> r.id() == id).findFirst();
    }

    public List<Room> rooms(Room.Kind k) {
        return rooms.stream().filter(r -> r.kind() == k).toList();
    }

    /** Every content of every room, in room order. */
    public List<Content> contents() {
        List<Content> all = new ArrayList<>();
        rooms.forEach(r -> all.addAll(r.contents()));
        return all;
    }

    /** The room a content lies in. */
    public Optional<Room> holding(Content c) {
        return rooms.stream().filter(r -> r.contents().contains(c)).findFirst();
    }

    /** The deepest room: where the place's heart is. */
    public Room heart() {
        return rooms.stream().max((a, b) -> a.depth() != b.depth() ? Integer.compare(a.depth(), b.depth())
                : Integer.compare(b.id(), a.id())).orElseThrow();
    }
}
