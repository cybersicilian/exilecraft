package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.story.Cast;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * A questline's hook through the writer service (docs/exile-ai.md § What a questline is, #3466): the hook as its
 * templates tell it goes to the writer with a sheet of what the director planned (the cast by the names the ledger
 * gave, the wrong that started it with its date in the calendar, the telling's mood), and a text that passes the fact
 * check is kept with the questline as a {@link Text}. A text stands only beside the template it was written from, so a
 * questline recast or renamed tells its template again until it is written anew.
 */
public final class WrittenQuestlines {
    /** What the writer is asked for; the questline's id is named so its claims can cite it. */
    static final String BRIEF = "Write the hook of %s as townsfolk would tell it: two or three sentences in the voice"
            + " given, saying who asks for help, where they are found and the wrong that started it. Use only the"
            + " names on the sheet and no number or date the sheet does not hold. Say only what the facts say, and"
            + " cite a fact for every claim.";

    private WrittenQuestlines() {
    }

    /**
     * One questline's written hook.
     *
     * @param questline the questline's id
     * @param template  the hook as its templates told it when this was written
     * @param text      the written hook, checked against its sheet
     */
    public record Text(String questline, String template, String text) {
    }

    static String questlineId(Questline q) {
        return "questline:" + q.id();
    }

    static String brief(Questline q) {
        return String.format(Locale.ROOT, BRIEF, questlineId(q));
    }

    /**
     * The sheet for one questline's hook.
     *
     * @param template the hook as the templates tell it, names filled
     * @param names    a ref's name as the Chronicle gives it; blank for none
     * @param places   names the template uses that no ref gives (where the patron holds court)
     * @param when     a season of the history in words
     */
    public static Sheet sheet(Questline q, String template, Function<Ref, String> names, List<String> places,
                              IntFunction<String> when) {
        List<String> named = new ArrayList<>();
        List<Sheet.Fact> facts = new ArrayList<>();
        facts.add(new Sheet.Fact(questlineId(q), template, ""));
        String started = "It began with " + words(q.hook().kind().name()) + ".";
        String date = q.hook().event() >= 0 ? when.apply(q.hook().turn()) : "";
        facts.add(new Sheet.Fact(q.hook().event() >= 0 ? "event:" + q.hook().event() : "hook", started, date == null ? "" : date));
        for (Cast c : q.cast()) {
            String name = names.apply(c.ref());
            if (name == null || name.isBlank()) continue;
            if (!named.contains(name)) named.add(name);
            facts.add(new Sheet.Fact("cast:" + words(c.role().name()), name + " is the " + words(c.role().name())
                    + " of it.", ""));
        }
        for (String p : places) if (p != null && !p.isBlank() && !named.contains(p)) named.add(p);
        return new Sheet("questline", named, facts, Optional.empty(), words(q.telling().mood().name()), List.of());
    }

    /**
     * Asks the service for one questline's hook; a text when one passed the check and differs from its template,
     * empty when the template stands (the service off, out of budget, or the writer's text turned down).
     */
    public static CompletableFuture<Optional<Text>> write(WrittenFacts.Service service, Questline q, Sheet sheet,
                                                         String template) {
        return service.write(sheet, brief(q), template).thenApply(w -> answer(q, template, w))
                .exceptionally(e -> Optional.empty());
    }

    public static Scribe.Request request(Questline q, Sheet sheet, String template) {
        return new Scribe.Request(sheet, brief(q), template);
    }

    public static Optional<Text> answer(Questline q, String template, Scribe.Written w) {
        return w.template() || w.text().equals(template)
                ? Optional.empty() : Optional.of(new Text(q.id(), template, w.text()));
    }

    /** The hook to show: the kept text when it was written from this very template, else the template. */
    public static String shown(Optional<Text> kept, String questline, String template) {
        return kept.filter(t -> t.questline().equals(questline) && t.template().equals(template))
                .map(Text::text).orElse(template);
    }

    /** Whether a questline still wants writing: nothing is kept for it from its template as it is now. */
    public static boolean wanted(Optional<Text> kept, String template) {
        return kept.filter(t -> t.template().equals(template)).isEmpty();
    }

    private static String words(String constant) {
        return constant.toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
