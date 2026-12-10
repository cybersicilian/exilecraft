package com.cybersicilian.exile_legends.talk;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The talk menu's conditions (#674). */
class TalkRulesTest {
    static final List<TalkRules.Option> OPTIONS = List.of(
            new TalkRules.Option("part_ways", 70, List.of("spouse")),
            new TalkRules.Option("shop", -10, List.of("shop")),
            new TalkRules.Option("chat", 0, List.of()),
            new TalkRules.Option("town", 10, List.of("adult")),
            new TalkRules.Option("court", 50, List.of("adult", "single", "regard:trusted")),
            new TalkRules.Option("odd", 5, List.of("moonlit")));

    static List<String> ids(TalkRules.Facts f) {
        return TalkRules.visible(OPTIONS, f).stream().map(TalkRules.Option::id).toList();
    }

    @Test
    void optionsShowInOrderWhileTheirConditionsHold() {
        assertEquals(List.of("chat", "town"), ids(new TalkRules.Facts(false, false, false, false, false, 10)));
        assertEquals(List.of("chat", "town", "court"), ids(new TalkRules.Facts(false, false, false, false, false, 60)));
        assertEquals(List.of("chat"), ids(new TalkRules.Facts(true, false, false, false, false, 60)), "children: just chat");
        assertEquals(List.of("chat", "town", "part_ways"), ids(new TalkRules.Facts(false, true, true, true, false, 100)),
                "no courting once married; parting only with your spouse");
    }

    @Test
    void theShopComesFirstAndOnlyForThoseWhoKeepOne() {
        assertEquals(List.of("shop", "chat", "town"), ids(new TalkRules.Facts(false, false, false, false, true, 10)));
        assertFalse(ids(new TalkRules.Facts(false, false, false, false, false, 10)).contains("shop"));
    }

    @Test
    void anUnknownConditionHidesItsOption() {
        assertFalse(TalkRules.holds("moonlit", new TalkRules.Facts(false, false, false, false, false, 0)));
        assertFalse(TalkRules.holds("regard:smitten", new TalkRules.Facts(false, false, false, false, false, 100)));
    }

    @Test
    void aPerkOptionShowsOnlyToThoseWhoHaveThePerk() {
        List<TalkRules.Option> gossip = List.of(new TalkRules.Option("name_drop", 35, List.of("adult", "perk:gossip.name_drop")));
        assertTrue(TalkRules.visible(gossip, new TalkRules.Facts(false, false, false, false, false, 0)).isEmpty());
        assertEquals(1, TalkRules.visible(gossip, new TalkRules.Facts(false, false, false, false, false, 0,
                java.util.Set.of("gossip.name_drop"))).size());
        assertEquals(java.util.Set.of("gossip.name_drop"), TalkRules.perksNamed(gossip));
    }

    @Test
    void theShippedTalkFileNamesOnlyGossipPerksThatExist() throws Exception {
        String talk = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/exile_legends/legends/talk.json"));
        String skill = java.nio.file.Files.readString(java.nio.file.Path.of(
                "../exile-core/src/main/resources/data/exile_core/exile/skills/gossip.json"));
        for (String perk : new String[] {"name_drop", "spin_doctor"}) {
            assertTrue(talk.contains("perk:gossip." + perk), perk);
            assertTrue(skill.contains("\"id\": \"" + perk + "\""), perk);
        }
    }
}
