package com.cybersicilian.exile_legends.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Grapevine;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Word gets around in play: every deed worth telling can be said, ties carry word as they should, hearsay is capped. */
class WordRulesTest {
    @Test
    void everyDeedWorthTellingHasALineForEachWay() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/exile_legends/lang/en_us.json"))).getAsJsonObject();
        int deeds = 0;
        for (Relationship.Event e : Relationship.Event.values()) {
            if (!Grapevine.worthTelling(e.delta)) continue;
            deeds++;
            for (boolean firstHand : new boolean[] {true, false}) {
                String key = WordRules.key(WordRules.deed(e), firstHand);
                assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), key);
            }
        }
        assertTrue(deeds >= 10, "every event but a sale and the daily fade is worth telling");
    }

    @Test
    void couplesAreKinMakersAreFriendsRivalsSayNothing() {
        assertEquals(Grapevine.Closeness.KIN, WordRules.closeness(Tie.Kind.COUPLE));
        assertEquals(Grapevine.Closeness.FRIEND, WordRules.closeness(Tie.Kind.FRIEND));
        assertEquals(Grapevine.Closeness.FRIEND, WordRules.closeness(Tie.Kind.MENTOR));
        assertEquals(Grapevine.Closeness.FRIEND, WordRules.closeness(Tie.Kind.APPRENTICE));
        assertEquals(Grapevine.Closeness.RIVAL, WordRules.closeness(Tie.Kind.RIVAL));
    }

    @Test
    void hearsayMovesRegardUpToItsCapAndSaysWhetherItMoved() {
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        UUID player = UUID.randomUUID();
        assertTrue(WordRules.hear(p, player, 6));
        assertEquals(6, p.relationship(player));
        p.relationships.put(player, 40);
        assertFalse(WordRules.hear(p, player, 6), "deeds already took them past what hearsay can");
        assertEquals(40, p.relationship(player));
        assertTrue(WordRules.hear(p, player, -12));
        assertEquals(28, p.relationship(player));
    }
}
