package com.cybersicilian.exile.rules.story;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.DelveChange;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DelveChangeTest {
    private static Content grave(int person, long event) {
        return new Content.Grave(new Ref.PersonRef(new PersonId(person)), Death.WAR, event);
    }

    private static Delve delve(Delve.Shell shell, Room... rooms) {
        return new Delve(new Ref.SiteRef(new SiteId(7)), Site.Kind.values()[0], shell, new CultureId("northfolk"),
                Delve.Decay.FRESH, 0, new ActBand(1, 2), List.of(rooms), List.of());
    }

    private static Room room(int id, Room.Kind kind, Content... contents) {
        return new Room(id, kind, id == 0 ? 0 : 1, Room.Size.SMALL, List.of(contents));
    }

    private static final Delve CRYPT = delve(Delve.Shell.CRYPT,
            room(0, Room.Kind.THRESHOLD),
            room(1, Room.Kind.STORY, new Content.Telling(List.of(10L))),
            room(2, Room.Kind.BURIAL, grave(1, 10), grave(2, 11)));

    @Test
    void aCryptThatGainsAGraveGrowsByOneBurialAndNothingElse() {
        Delve after = delve(Delve.Shell.CRYPT,
                room(0, Room.Kind.THRESHOLD),
                room(1, Room.Kind.STORY, new Content.Telling(List.of(10L))),
                room(2, Room.Kind.BURIAL, grave(1, 10), grave(2, 11), grave(3, 20)));
        DelveChange c = DelveChange.between(Optional.of(CRYPT), after);
        assertEquals(DelveChange.Kind.GREW, c.kind());
        assertTrue(c.rooms().isEmpty());
        assertEquals(List.of(new DelveChange.Added(2, 2, grave(3, 20))), c.contents());
    }

    @Test
    void aFourthGraveOpensASecondBurialRoomAndTheStoryIsRetold() {
        Delve after = delve(Delve.Shell.CRYPT,
                room(0, Room.Kind.THRESHOLD),
                room(1, Room.Kind.STORY, new Content.Telling(List.of(20L, 10L))),
                room(2, Room.Kind.BURIAL, grave(1, 10), grave(2, 11), grave(3, 20)),
                room(3, Room.Kind.BURIAL, grave(4, 20)));
        DelveChange c = DelveChange.between(Optional.of(CRYPT), after);
        assertEquals(DelveChange.Kind.GREW, c.kind());
        assertEquals(List.of(after.rooms().get(3)), c.rooms());
        assertEquals(2, c.contents().size());
        assertTrue(c.contents().get(0).content() instanceof Content.Telling);
    }

    @Test
    void aTownThatFallsIsRaisedWhole() {
        DelveChange c = DelveChange.between(Optional.empty(), CRYPT);
        assertEquals(DelveChange.Kind.RAISED, c.kind());
        assertEquals(CRYPT.rooms(), c.rooms());
    }

    @Test
    void theSamePlanIsNoChangeAndALostThingOrANewShellIsRemade() {
        assertEquals(DelveChange.Kind.NONE, DelveChange.between(Optional.of(CRYPT), CRYPT).kind());
        Delve emptied = delve(Delve.Shell.CRYPT, room(0, Room.Kind.THRESHOLD),
                room(1, Room.Kind.STORY, new Content.Telling(List.of(10L))), room(2, Room.Kind.BURIAL, grave(1, 10)));
        assertEquals(DelveChange.Kind.REMADE, DelveChange.between(Optional.of(CRYPT), emptied).kind());
        Delve den = delve(Delve.Shell.DEN, room(0, Room.Kind.THRESHOLD));
        assertEquals(DelveChange.Kind.REMADE, DelveChange.between(Optional.of(CRYPT), den).kind());
    }

    @Test
    void aPlaceIsNeverChangedWithAPlayerInside() {
        assertFalse(DelveChange.mayLay(true, true));
        assertTrue(DelveChange.mayLay(true, false));
        assertFalse(DelveChange.mayLay(false, false));
    }
}
