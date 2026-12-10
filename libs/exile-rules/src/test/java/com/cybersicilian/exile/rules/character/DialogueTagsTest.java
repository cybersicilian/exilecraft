package com.cybersicilian.exile.rules.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Skill;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Dialogue tags: what a character carries from its sheet, and the one-line tests conversations key off them. */
class DialogueTagsTest {
    private static DialogueTags.Tag tag(String id, DialogueTags.Source source, String... ids) {
        return new DialogueTags.Tag(id, id, Map.of(source, Set.of(ids)));
    }

    private static final DialogueTags TABLE = new DialogueTags(List.of(
            tag("human", DialogueTags.Source.SPECIES, "human"),
            tag("kobold", DialogueTags.Source.SPECIES, "kobold"),
            tag("stranger", DialogueTags.Source.SPECIES, "kobold", "piglin"),
            tag("warrior", DialogueTags.Source.GROUP, "warrior"),
            tag("sellsword", DialogueTags.Source.BACKGROUND, "sellsword"),
            new DialogueTags.Tag("seafolk", "Seafolk", Map.of(DialogueTags.Source.SPECIES, Set.of("tidekin"),
                    DialogueTags.Source.BACKGROUND, Set.of("fisher"))),
            tag("linguist", DialogueTags.Source.BOON, "polyglot"),
            tag("notorious", DialogueTags.Source.FLAW, "notorious")));

    @Test
    void aCharacterCarriesTheTagsItsPicksGiveInTableOrder() {
        Set<String> sellsword = TABLE.of(new DialogueTags.Who("human", "sellsword", "warrior", List.of(), List.of("notorious")));
        assertEquals(List.of("human", "warrior", "sellsword", "notorious"), List.copyOf(sellsword));
        Set<String> kobold = TABLE.of(new DialogueTags.Who("kobold", "fisher", "adventurer", List.of("polyglot"), List.of()));
        assertEquals(List.of("kobold", "stranger", "seafolk", "linguist"), List.copyOf(kobold));
    }

    @Test
    void eachTagSaysWhichPickGaveIt() {
        Map<String, DialogueTags.Given> given = TABLE.given(new DialogueTags.Who("kobold", "fisher", "adventurer", List.of("polyglot"), List.of()));
        assertEquals(List.of("kobold", "stranger", "seafolk", "linguist"), List.copyOf(given.keySet()));
        assertEquals(new DialogueTags.Given(DialogueTags.Source.SPECIES, "kobold"), given.get("stranger"));
        assertEquals(new DialogueTags.Given(DialogueTags.Source.BACKGROUND, "fisher"), given.get("seafolk"));
        assertEquals(new DialogueTags.Given(DialogueTags.Source.BOON, "polyglot"), given.get("linguist"));
    }

    @Test
    void aFlawBoughtOffOrAMissingPickGivesNothing() {
        assertEquals(Set.of("human"), TABLE.of(new DialogueTags.Who("human", null, null, null, null)));
    }

    @Test
    void aGateNeedsEveryTermAndNoneOfTheNegatedTags() {
        TagGate g = TagGate.parse("warrior|stranger !notorious");
        assertTrue(g.test(Set.of("warrior")));
        assertTrue(g.test(Set.of("stranger", "kobold")));
        assertFalse(g.test(Set.of("warrior", "notorious")));
        assertFalse(g.test(Set.of("human")));
        assertTrue(TagGate.parse("").test(Set.of()));
        assertTrue(TagGate.parse("human warrior").test(Set.of("human", "warrior")));
        assertFalse(TagGate.parse("human warrior").test(Set.of("human")));
    }

    @Test
    void aReplyIsLabelledWithTheFirstTagThatOpenedIt() {
        TagGate g = TagGate.parse("soldier|warrior human");
        assertEquals(Optional.of("warrior"), g.shown(Set.of("warrior", "human")));
        assertEquals(Optional.of("soldier"), g.shown(Set.of("warrior", "soldier", "human")));
        assertEquals(Optional.empty(), g.shown(Set.of("warrior")));
        assertEquals(Optional.empty(), TagGate.parse("!notorious").shown(Set.of("human")));
    }

    @Test
    void aGateReadsBackAsItWasWrittenAndRefusesWhatIsNoTag() {
        assertEquals("a|b c !d|e", TagGate.parse(" a|b  c !d|e ").toString());
        assertEquals(Set.of("a", "b", "c"), TagGate.parse("a|b !c").named());
        assertThrows(IllegalArgumentException.class, () -> TagGate.parse("Mage"));
        assertThrows(IllegalArgumentException.class, () -> TagGate.parse("mage|"));
        assertThrows(IllegalArgumentException.class, () -> TagGate.parse("!"));
    }

    @Test
    void theTableNamesOnlyWhatCreationOffersAndTagsEverySpeciesAndBackground() {
        Background sellsword = new Background("sellsword", "Sellsword", Background.Group.WARRIOR,
                List.of(Skill.values()[0], Skill.values()[1]), "", "notorious", "", "last_stand");
        Background footpad = new Background("footpad", "Footpad", Background.Group.WARRIOR,
                List.of(Skill.values()[0], Skill.values()[1]), "", "jumpy", "", "light_step");
        Species human = new Species("human", "Human", "", "Many hands", "", "", "", "settler", Effects.NONE);
        Species elf = new Species("elf", "Elf", "", "Verb", "", "", "", "settler", Effects.NONE);
        Effects acts = new Effects(List.of(), Map.of(), List.of(), Set.of("x"), 0);
        Creation.Catalog catalog = new Creation.Catalog(Map.of("human", human, "elf", elf),
                Map.of("sellsword", sellsword, "footpad", footpad), Set.of("polyglot"),
                Map.of("notorious", new Flaw("notorious", "Notorious", "", acts)));
        assertEquals(List.of("kobold: no species kobold", "stranger: no species kobold", "stranger: no species piglin",
                        "seafolk: no species tidekin", "seafolk: no background fisher", "species elf: no tag",
                        "background footpad: no tag"),
                TABLE.problems(catalog, Set.of("warrior")));
    }

    @Test
    void aTagNeedsAnIdANameAndSomethingThatGivesIt() {
        assertThrows(IllegalArgumentException.class, () -> tag("Bad Id", DialogueTags.Source.SPECIES, "human"));
        assertThrows(IllegalArgumentException.class, () -> new DialogueTags.Tag("x", "", Map.of(DialogueTags.Source.SPECIES, Set.of("human"))));
        assertThrows(IllegalArgumentException.class, () -> new DialogueTags.Tag("x", "X", Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new DialogueTags(List.of(tag("a", DialogueTags.Source.SPECIES, "h"),
                tag("a", DialogueTags.Source.SPECIES, "k"))));
    }
}
