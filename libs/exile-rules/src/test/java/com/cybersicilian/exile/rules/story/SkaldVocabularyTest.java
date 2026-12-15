package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.world.TownView;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * #1970 (Skald P1): the vocabulary {@code exile.realm} ({@code tools/skald/vocab/exile.realm.json}) and the Java it
 * names say the same. The test fails when a {@link Verb}, {@link Deed.Kind}, {@link Reward}, {@link Role},
 * {@link Mood}, {@link Tenor}, {@link Hook.Kind} or {@link Reward.Title.Rank} has no vocabulary entry, and when an
 * entry names no constant; a verb's approach and target, a tenor's tones and a town fact's source are held too.
 */
class SkaldVocabularyTest {
    static final Path FILE = Path.of("../../tools/skald/vocab/exile.realm.json");

    @SuppressWarnings("unchecked")
    private static Map<String, Object> vocabulary() {
        try {
            return (Map<String, Object>) Json.parse(Files.readString(FILE));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Object> table(String name) {
        Object v = vocabulary().get(name);
        if (!(v instanceof List<?>)) fail("the vocabulary has no table `" + name + "`");
        return (List<Object>) v;
    }

    private static List<String> words(String name) {
        List<String> out = new ArrayList<>();
        for (Object w : table(name)) out.add((String) w);
        return out;
    }

    /** The rows of a table of objects, by the string each holds under {@code key}. */
    @SuppressWarnings("unchecked")
    private static Map<String, Map<String, Object>> rows(String name, String key) {
        Map<String, Map<String, Object>> out = new HashMap<>();
        for (Object row : table(name)) {
            Map<String, Object> m = (Map<String, Object>) row;
            assertTrue(out.put((String) m.get(key), m) == null, name + " declares `" + m.get(key) + "` twice");
        }
        return out;
    }

    /** Both ways at once: every constant has an entry, and every entry names a constant. */
    private static <E extends Enum<E>> void parity(String what, E[] constants, List<String> entries, Function<E, String> word) {
        Set<String> java = new TreeSet<>();
        for (E c : constants) java.add(word.apply(c));
        Set<String> listed = new TreeSet<>(entries);
        assertEquals(entries.size(), listed.size(), what + ": an entry is listed twice");
        Set<String> missing = new TreeSet<>(java);
        missing.removeAll(listed);
        Set<String> stray = new TreeSet<>(listed);
        stray.removeAll(java);
        assertTrue(missing.isEmpty(), what + " with no vocabulary entry: " + missing);
        assertTrue(stray.isEmpty(), "vocabulary " + what + " entries that name no constant: " + stray);
    }

    private static String lower(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    @Test
    void theVocabularyIsExileRealm() {
        Map<String, Object> v = vocabulary();
        assertEquals("skald.vocabulary/0", v.get("schema"));
        assertEquals("exile.realm", v.get("name"));
    }

    @Test
    void everyVerbHasAnEntryWithItsApproachAndTarget() {
        Map<String, Map<String, Object>> verbs = rows("verbs", "name");
        parity("Verb", Verb.values(), new ArrayList<>(verbs.keySet()), SkaldVocabularyTest::lower);
        for (Verb verb : Verb.values()) {
            Map<String, Object> entry = verbs.get(lower(verb));
            assertEquals(verb.approach().name(), entry.get("approach"), verb + "'s approach");
            assertEquals(verb.target().name(), entry.get("target"), verb + "'s target");
        }
    }

    /** What a goal may carry is every {@link Objective.Carry} but {@code NONE}, which a goal says by naming nothing. */
    @Test
    void everyCarryHasAnEntry() {
        List<String> carries = new ArrayList<>();
        for (Objective.Carry c : Objective.Carry.values()) if (c != Objective.Carry.NONE) carries.add(c.name());
        assertEquals(carries, words("carries"), "carries");
        Map<String, Map<String, Object>> verbs = rows("verbs", "name");
        assertEquals("required", verbs.get("deliver").get("carry"), "deliver names what it carries");
        assertEquals("required", verbs.get("escort").get("carry"), "escort names what it brings");
        assertEquals("optional", verbs.get("take").get("carry"), "take may lift a proof");
    }

    @Test
    void everyDeedKindHasAnEntry() {
        parity("Deed.Kind", Deed.Kind.values(), words("deeds"), Enum::name);
    }

    @Test
    void everyRoleHasAnEntry() {
        parity("Role", Role.values(), words("roles"), SkaldVocabularyTest::lower);
    }

    @Test
    void everyRewardHasAWordAndEveryWordAReward() {
        Set<String> types = new TreeSet<>();
        for (Class<?> c : Reward.class.getPermittedSubclasses()) types.add(c.getSimpleName());
        Set<String> listed = new TreeSet<>();
        for (Map<String, Object> reward : rows("rewards", "word").values()) {
            String type = (String) reward.get("type");
            assertTrue(types.contains(type), "reward word `" + reward.get("word") + "` makes `" + type + "`, which is no Reward");
            listed.add(type);
            List<?> args = (List<?>) reward.get("args");
            // A title is a rank and what it is of; every other reward names one thing.
            assertEquals(type.equals("Title") ? List.of("rank", "ref") : List.of("ref"), args, reward.get("word") + "'s arguments");
        }
        Set<String> missing = new TreeSet<>(types);
        missing.removeAll(listed);
        assertTrue(missing.isEmpty(), "Reward types with no vocabulary word: " + missing);
        parity("Reward.Title.Rank", Reward.Title.Rank.values(), words("ranks"), Enum::name);
    }

    @Test
    void everyToneAndTenorHasAnEntryAndATenorsTonesAreItsMoods() {
        parity("Mood", Mood.values(), words("tones"), SkaldVocabularyTest::lower);
        Map<String, Map<String, Object>> tenors = rows("tenors", "name");
        parity("Tenor", Tenor.values(), new ArrayList<>(tenors.keySet()), SkaldVocabularyTest::lower);
        for (Tenor tenor : Tenor.values()) {
            Set<String> moods = new TreeSet<>();
            for (Mood m : tenor.moods()) moods.add(lower(m));
            Set<String> listed = new TreeSet<>();
            for (Object tone : (List<?>) tenors.get(lower(tenor)).get("tones")) listed.add((String) tone);
            assertEquals(moods, listed, tenor + "'s tones");
        }
    }

    @Test
    void everyLeadIsAHookKindAndTheLeadEventTakesThem() {
        parity("Hook.Kind", Hook.Kind.values(), words("leads"), Enum::name);
        assertEquals("leads", rows("events", "name").get("lead").get("takes"));
    }

    @Test
    void aLeadRoleSourceNamesARole() {
        // `lead.claim` and `lead.house` are things a lead holds that no Role names (a claim, the patron's house).
        Set<String> notRoles = Set.of("claim", "house");
        Set<String> roles = new TreeSet<>(words("roles"));
        for (String source : words("roleSources")) {
            if (!source.startsWith("lead.")) continue;
            String word = source.substring("lead.".length());
            assertTrue(notRoles.contains(word) || roles.contains(word), "role source `" + source + "` names no Role");
        }
    }

    @Test
    void aTownFactReadsAFieldTheLedgerHas() {
        Map<String, Class<?>> fields = new HashMap<>();
        for (RecordComponent rc : TownView.class.getRecordComponents()) fields.put(rc.getName(), rc.getType());
        int town = 0;
        for (Map<String, Object> fact : rows("facts", "name").values()) {
            String name = (String) fact.get("name");
            String answer = (String) fact.get("answer");
            assertTrue(Arrays.asList("yesno", "number", "gate").contains(answer), name + " answers " + answer);
            if (!name.startsWith("town.")) continue;
            town++;
            assertEquals(List.of("town"), fact.get("subjects"), name + "'s subject");
            String source = (String) fact.get("source");
            assertTrue(source != null && source.startsWith("TownView."), name + " names its TownView field");
            Class<?> type = fields.get(source.substring("TownView.".length()));
            assertTrue(type != null, name + ": TownView has no " + source);
            boolean yesNo = type == boolean.class;
            assertTrue(yesNo || type == int.class || type == long.class, name + ": " + source + " is neither a number nor yes-or-no");
            assertEquals(yesNo ? "yesno" : "number", answer, name + " answers as " + source + " does");
        }
        assertTrue(town > 0, "the vocabulary declares town facts");
    }
}
