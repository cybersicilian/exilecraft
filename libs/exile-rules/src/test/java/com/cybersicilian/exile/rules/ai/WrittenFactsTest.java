package com.cybersicilian.exile.rules.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.ai.Scribe.Source;
import com.cybersicilian.exile.rules.ai.Scribe.Written;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.facts.Fleshing;
import com.cybersicilian.exile.rules.story.facts.Said;
import com.cybersicilian.exile.rules.story.facts.StoryFact;
import com.cybersicilian.exile.rules.story.facts.StoryFact.MinorFigure;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** The writer service in Fleshing's slot (#1656): what it is asked, what it keeps, and when it stops asking. */
class WrittenFactsTest {
    private static final Ref.SiteRef SITE = new Ref.SiteRef(new SiteId(7));
    private static final String TEMPLATE = "{who} outlived the sack of {site} in {when}.";
    private static final Function<Said.Slot, String> NAMES = slot -> switch (slot) {
        case Said.Slot.Of o -> "Greywater";
        case Said.Slot.When t -> "the spring of year 212";
        case Said.Slot.Named n -> n.name();
        case Said.Slot.Epithet e -> "";
    };

    private static MinorFigure survivor(String id) {
        Said said = new Said(TEMPLATE, Map.of("who", new Said.Slot.Named("Tobren"), "site", new Said.Slot.Of(SITE),
                "when", new Said.Slot.When(848)), StoryFact.Source.DIRECTOR);
        return new MinorFigure(id, MinorFigure.Kind.SURVIVOR, "Tobren", new CultureId("frostmarch"), Sex.MALE, SITE, 412L, said);
    }

    @Test
    void locationOrdersRequestsWithoutChangingTheStoryOrder() {
        var far = survivor("far");
        var near = survivor("near");
        var missing = survivor("missing");
        var plan = new Fleshing.Fleshed(List.of(), List.of(), List.of(far, missing, near), List.of(), List.of());
        String checked = "{who} survived the sack of {site} in {when}.";
        var result = WrittenFacts.writeLater(plan, NAMES, requests -> {
            assertEquals(2, requests.size());
            assertTrue(requests.getFirst().brief().contains("near"));
            assertTrue(requests.getLast().brief().contains("far"));
            return List.of(CompletableFuture.completedFuture(new Written(checked, Source.WRITTEN, List.of())),
                    CompletableFuture.completedFuture(new Written(TEMPLATE, Source.TEMPLATE_OFF, List.of())));
        }, f -> f == near ? 1 : f == far ? 100 : Double.POSITIVE_INFINITY).join();
        assertEquals(List.of(TEMPLATE, TEMPLATE, checked), result.minor().stream().map(m -> m.said().text()).toList());
    }

    private static Fleshing.Writer writer(WrittenFacts.Service s, AtomicLong clock) {
        return WrittenFacts.writer(s, NAMES, Duration.ofSeconds(5), Duration.ofMinutes(10), clock::get);
    }

    @Test
    void theSheetGivesTheTemplateAndWhatEachSlotStandsFor() {
        List<Sheet> sheets = new ArrayList<>();
        List<String> briefs = new ArrayList<>();
        WrittenFacts.Service s = (sheet, brief, template) -> {
            sheets.add(sheet);
            briefs.add(brief);
            assertEquals(TEMPLATE, template);
            return CompletableFuture.completedFuture(new Written("In {when} {site} was sacked, and {who} lived.", Source.WRITTEN, List.of()));
        };
        Optional<String> text = writer(s, new AtomicLong()).write(survivor("survivor:412"));
        assertEquals(Optional.of("In {when} {site} was sacked, and {who} lived."), text);
        Sheet sheet = sheets.get(0);
        assertEquals("story_fact", sheet.kind());
        assertEquals(Optional.of(TEMPLATE), sheet.fact("fact:survivor:412").map(Sheet.Fact::text));
        assertEquals(Optional.of("{who} stands for Tobren."), sheet.fact("slot:who").map(Sheet.Fact::text));
        assertEquals(Optional.of("{when} stands for the spring of year 212."), sheet.fact("slot:when").map(Sheet.Fact::text));
        assertTrue(sheet.names().containsAll(List.of("Tobren", "Greywater", "the spring of year 212")));
        assertTrue(briefs.get(0).contains("fact:survivor:412"), briefs.get(0));
    }

    @Test
    void aTemplateStandsAndOffStopsTheAsking() {
        int[] calls = {0};
        WrittenFacts.Service failed = (sheet, brief, template) -> {
            calls[0]++;
            return CompletableFuture.completedFuture(new Written(template, Source.TEMPLATE_FAILED, List.of("the name Tobren")));
        };
        Fleshing.Writer w = writer(failed, new AtomicLong());
        assertEquals(Optional.empty(), w.write(survivor("survivor:1")));
        assertEquals(Optional.empty(), w.write(survivor("survivor:2")));
        assertEquals(2, calls[0], "a piece that failed its check does not stop the next being asked");

        calls[0] = 0;
        WrittenFacts.Service off = (sheet, brief, template) -> {
            calls[0]++;
            return CompletableFuture.completedFuture(new Written(template, Source.TEMPLATE_OFF, List.of()));
        };
        w = writer(off, new AtomicLong());
        assertEquals(Optional.empty(), w.write(survivor("survivor:1")));
        assertEquals(Optional.empty(), w.write(survivor("survivor:2")));
        assertEquals(1, calls[0], "off or out of budget: nothing more is asked this run");
    }

    @Test
    void theRunStopsWhenItsTimeIsUpOrAnAnswerNeverComes() {
        int[] calls = {0};
        AtomicLong clock = new AtomicLong();
        WrittenFacts.Service s = (sheet, brief, template) -> {
            calls[0]++;
            return CompletableFuture.completedFuture(new Written("{who} lived.", Source.WRITTEN, List.of()));
        };
        Fleshing.Writer w = writer(s, clock);
        assertEquals(Optional.of("{who} lived."), w.write(survivor("survivor:1")));
        clock.set(Duration.ofMinutes(11).toMillis());
        assertEquals(Optional.empty(), w.write(survivor("survivor:2")));
        assertEquals(1, calls[0]);

        Fleshing.Writer hung = WrittenFacts.writer((sheet, brief, template) -> new CompletableFuture<>(), NAMES,
                Duration.ofMillis(20), Duration.ofMinutes(10), new AtomicLong()::get);
        assertEquals(Optional.empty(), hung.write(survivor("survivor:1")));
        assertEquals(Optional.empty(), hung.write(survivor("survivor:2")));
    }
}
