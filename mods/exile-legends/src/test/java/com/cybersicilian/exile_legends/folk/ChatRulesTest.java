package com.cybersicilian.exile_legends.folk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.folk.Grapevine;
import com.cybersicilian.exile.rules.folk.Word;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Talk you can see (#1903): who talks, what kind of talk, who speaks first, and what Eavesdrop hears. */
class ChatRulesTest {
    private static final UUID TOWN = UUID.randomUUID(), ANN = UUID.randomUUID(), BEN = UUID.randomUUID();

    private static Folk folk(UUID id, String name) {
        return new Folk(id, TOWN, name);
    }

    private static void tie(Folk a, Folk b, Tie.Kind ab) {
        a.ties.put(b.id, new Tie(b.id, ab, 1));
        b.ties.put(a.id, new Tie(a.id, ChatRules.mirror(ab), 1));
    }

    @Test
    void strangersHaveNothingToSay() {
        assertTrue(ChatRules.talk(folk(ANN, "Ann"), folk(BEN, "Ben")).isEmpty());
    }

    @Test
    void tiedFolkTalkAsWhatTheyAreToEachOther() {
        for (Tie.Kind k : new Tie.Kind[] {Tie.Kind.FRIEND, Tie.Kind.COUPLE, Tie.Kind.RIVAL}) {
            Folk a = folk(ANN, "Ann"), b = folk(BEN, "Ben");
            tie(a, b, k);
            ChatRules.Pair p = ChatRules.talk(a, b).orElseThrow();
            assertEquals(k.name(), p.kind().name());
            assertSame(a, p.first());
        }
    }

    @Test
    void theMentorGivesTheAdviceWhicheverWayRoundTheyAreAsked() {
        Folk master = folk(ANN, "Ann"), learner = folk(BEN, "Ben");
        tie(master, learner, Tie.Kind.MENTOR);
        assertSame(master, ChatRules.talk(learner, master).orElseThrow().first());
        assertSame(master, ChatRules.talk(master, learner).orElseThrow().first());
        assertEquals(ChatRules.Kind.MENTOR, ChatRules.talk(learner, master).orElseThrow().kind());
    }

    @Test
    void aFightLoomingIsSeenAsAnArgumentFirstTheAngryOneSpeaking() {
        Folk a = folk(ANN, "Ann"), b = folk(BEN, "Ben");
        tie(a, b, Tie.Kind.RIVAL);
        b.looming = new Breaks.Looming(FolkRules.BlackMood.COME_TO_BLOWS, 3, a.id, "", false);
        ChatRules.Pair p = ChatRules.talk(a, b).orElseThrow();
        assertEquals(ChatRules.Kind.ARGUE, p.kind());
        assertSame(b, p.first());
    }

    @Test
    void atMostTwoScenesATown() {
        assertTrue(ChatRules.room(0));
        assertTrue(ChatRules.room(1));
        assertFalse(ChatRules.room(ChatRules.MOST_A_TOWN));
    }

    @Test
    void eavesdropHearsTheWeightiestWordAboutSomeoneAwake() {
        UUID awake = UUID.randomUUID(), away = UUID.randomUUID();
        Folk a = folk(ANN, "Ann"), b = folk(BEN, "Ben");
        Word small = Word.firstHand(awake, "courted", 3, ANN, "Ann", "Saltmarsh", 10);
        Word big = Word.firstHand(awake, "theft", -25, BEN, "Ben", "Saltmarsh", 10);
        Word gone = Word.firstHand(away, "harmed", -40, BEN, "Ben", "Saltmarsh", 10);
        a.words = List.of(small);
        b.words = List.of(big, gone);
        assertEquals(big, ChatRules.news(a, b, Set.of(awake), 11).orElseThrow(), "the weightiest; a word about someone not awake is never said");
        assertTrue(ChatRules.news(a, b, Set.of(awake), 10 + Grapevine.KEEP_DAYS + 1).isEmpty(), "forgotten words aren't passed");
    }

    @Test
    void everyKindOfTalkAndEveryDeedOverheardHasItsLines() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/exile_legends/lang/en_us.json"))).getAsJsonObject();
        for (ChatRules.Kind k : ChatRules.Kind.values()) {
            for (int n = 0; n < ChatRules.LINES; n++) {
                assertTrue(lang.has(ChatRules.key(k, false, n)), ChatRules.key(k, false, n));
                assertTrue(lang.has(ChatRules.key(k, true, n)), ChatRules.key(k, true, n));
            }
        }
        for (com.cybersicilian.exile_commons.town.Relationship.Event e : com.cybersicilian.exile_commons.town.Relationship.Event.values()) {
            if (Grapevine.worthTelling(e.delta)) assertTrue(lang.has(ChatRules.toldKey(WordRules.deed(e))), WordRules.deed(e));
        }
    }
}
