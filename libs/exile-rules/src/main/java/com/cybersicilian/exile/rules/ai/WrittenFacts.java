package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.story.facts.Fleshing;
import com.cybersicilian.exile.rules.story.facts.Said;
import com.cybersicilian.exile.rules.story.facts.StoryFact;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * The writer service in Fleshing's slot (docs/exile-ai.md § Fleshing out the world, #1656 and #1658): a story fact's
 * one sentence goes to the writer as a fact sheet, and what comes back through the fact check stands in the
 * template's place. The sentence keeps its names as slots ({@code {site}}, {@code {built}}), so the sheet gives the
 * template, what each slot stands for, and nothing else; {@code Fleshing} then holds the answer to
 * {@code Wording.problems} as it does any writer's.
 *
 * <p>Only sentences that are read are asked for: a site's story, a minor figure, an heirloom's epithet. A figure's
 * inner life is told from its picks, not from its sentence, so it is left to its template. It blocks for each
 * answer, so it runs where Fleshing runs: off the server thread. Once the service says it is off or out of budget,
 * or the run's time is up, nothing more is asked and the templates stand.
 */
public final class WrittenFacts {
    /** What the writer is asked for; the fact's id is named so its claims can cite it. */
    static final String BRIEF = "Rewrite the sentence of %s as one or two sentences in the voice given. Keep every"
            + " {slot} exactly as it is written: the slots stand for the names and dates, so write no name, number or"
            + " date yourself. Say only what the sentence says. Cite %s for every claim.";

    private WrittenFacts() {
    }

    /** Join by fact identity, since distinct witnesses may share a subject. Only printable facts need prose. */
    public static CompletableFuture<Fleshing.Fleshed> writeLater(Fleshing.Fleshed plan, Function<Said.Slot, String> names,
            Function<List<Scribe.Request>, List<CompletableFuture<Scribe.Written>>> submit) {
        return writeLater(plan, names, submit, f -> 0);
    }

    /** Offer nearby facts first. A non-finite distance leaves an unplaced fact in its original wording. */
    public static CompletableFuture<Fleshing.Fleshed> writeLater(Fleshing.Fleshed plan, Function<Said.Slot, String> names,
            Function<List<Scribe.Request>, List<CompletableFuture<Scribe.Written>>> submit,
            java.util.function.ToDoubleFunction<StoryFact> distance) {
        var facts = plan.all().stream().filter(f -> !(f instanceof StoryFact.InnerLife))
                .map(f -> Map.entry(f, distance.applyAsDouble(f))).filter(e -> Double.isFinite(e.getValue()))
                .sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
        var requests = facts.stream().map(f -> new Scribe.Request(sheet(f, names), brief(f), f.said().text())).toList();
        // A cancelled draft should leave just its own fact in the original wording.
        var results = submit.apply(requests).stream().map(f -> f.exceptionally(error -> null)).toList();
        if (results.size() != facts.size()) return CompletableFuture.completedFuture(plan);
        var answers = new java.util.IdentityHashMap<StoryFact, CompletableFuture<Scribe.Written>>();
        for (int i = 0; i < facts.size(); i++) answers.put(facts.get(i), results.get(i));
        return CompletableFuture.allOf(results.toArray(CompletableFuture[]::new)).thenApply(ignored ->
                Fleshing.writePlanned(plan, f -> Optional.ofNullable(answers.get(f)).map(CompletableFuture::join)
                        .filter(w -> !w.template() && !f.said().text().equals(w.text())).map(Scribe.Written::text)))
                .exceptionally(error -> plan);
    }

    /** The writer service as this needs it: Exile Core's {@code ExileServices.ai()::write}. */
    @FunctionalInterface
    public interface Service {
        CompletableFuture<Scribe.Written> write(Sheet sheet, String brief, String template);
    }

    /**
     * @param names what a slot is filled with, as the Chronicle names it
     * @param each  how long one answer is waited for
     * @param whole how long the whole run may ask for, from its first question
     */
    public static Fleshing.Writer writer(Service service, Function<Said.Slot, String> names, Duration each,
                                         Duration whole, LongSupplier clockMs) {
        boolean[] stopped = {false};
        long[] started = {-1};
        return fact -> {
            if (stopped[0] || fact instanceof StoryFact.InnerLife) return Optional.empty();
            long now = clockMs.getAsLong();
            if (started[0] < 0) started[0] = now;
            if (now - started[0] > whole.toMillis()) {
                stopped[0] = true;
                return Optional.empty();
            }
            String template = fact.said().text();
            Scribe.Written written;
            try {
                written = service.write(sheet(fact, names), brief(fact), template).get(each.toMillis(), TimeUnit.MILLISECONDS);
            } catch (Exception e) {
                if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                stopped[0] = true;
                return Optional.empty();
            }
            if (written.source() == Scribe.Source.TEMPLATE_OFF) stopped[0] = true;
            return written.template() || written.text().equals(template) ? Optional.empty() : Optional.of(written.text());
        };
    }

    static String factId(StoryFact fact) {
        return "fact:" + fact.id();
    }

    static String brief(StoryFact fact) {
        return String.format(Locale.ROOT, BRIEF, factId(fact), factId(fact));
    }

    /** The sheet for one fact: its template under the fact's id, and one fact for each slot saying what it stands for. */
    static Sheet sheet(StoryFact fact, Function<Said.Slot, String> names) {
        List<String> named = new ArrayList<>();
        List<Sheet.Fact> facts = new ArrayList<>();
        facts.add(new Sheet.Fact(factId(fact), fact.said().text(), ""));
        for (Map.Entry<String, Said.Slot> slot : fact.said().slots().entrySet()) {
            String name = names.apply(slot.getValue());
            if (name == null || name.isBlank()) continue;
            if (!named.contains(name)) named.add(name);
            facts.add(new Sheet.Fact("slot:" + slot.getKey(), "{" + slot.getKey() + "} stands for " + name + ".", ""));
        }
        return new Sheet("story_fact", named, facts, Optional.empty(), "chronicle", List.of());
    }
}
