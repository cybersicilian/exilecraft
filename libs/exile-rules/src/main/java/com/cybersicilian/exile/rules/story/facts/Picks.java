package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.calc.Dice;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Picks from closed lists for the fleshing (docs/exile-ai.md: "select before generating"). One question per subject
 * covers all its fields. The seeded picks are pure and repeatable and favour what a deed drew over a leaning; Jev's
 * picks ({@link #judged}) read the figure's facts and fall back to the seeded pick per field when Jev is off, unsure,
 * slow or out of budget.
 */
public interface Picks {
    /** A field's options, labels unique, those a deed drew first ({@code deeds} of them). */
    record Field(List<String> labels, int deeds) {
        public Field {
            labels = List.copyOf(labels);
        }
    }

    /**
     * The label picked for each field.
     *
     * @param question the question type, e.g. {@code "story_inner_life"}
     * @param subject  a stable key for what is asked about (the fact id), which seeds the fallback
     * @param facts    what the judge reads: the subject's facts, as a JSON tree
     */
    Map<String, String> pick(String question, String subject, Map<String, Object> facts, Map<String, Field> fields);

    static Picks seeded(long seed) {
        return (question, subject, facts, fields) -> {
            Map<String, String> out = new LinkedHashMap<>();
            int salt = 0;
            for (Map.Entry<String, Field> f : fields.entrySet()) {
                List<String> l = f.getValue().labels();
                int n = f.getValue().deeds() > 0 ? f.getValue().deeds() : l.size();
                out.put(f.getKey(), l.get(Dice.pick(seed, salt++, 9301, (question + subject).hashCode(), f.getKey().hashCode(), n)));
            }
            return out;
        };
    }

    /**
     * Jev's picks, at most {@code calls} questions, each waited on up to {@code wait}; anything Jev leaves out or answers
     * outside the list is the fallback's. Blocks: run it off the server thread (rule 6).
     */
    static Picks judged(JudgeService judge, Picks fallback, int calls, Duration wait) {
        AtomicInteger left = new AtomicInteger(calls);
        return (question, subject, facts, fields) -> {
            Map<String, String> out = new HashMap<>(fallback.pick(question, subject, facts, fields));
            if (judge == JudgeService.NONE || left.getAndDecrement() <= 0) return out;
            Map<String, Set<String>> schema = new LinkedHashMap<>();
            fields.forEach((k, f) -> schema.put(k, new LinkedHashSet<>(f.labels())));
            Optional<Map<String, String>> said;
            try {
                said = judge.ask(question, Json.write(facts), schema).get(wait.toMillis(), TimeUnit.MILLISECONDS);
            } catch (Exception ex) {
                if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
                return out;
            }
            said.ifPresent(a -> a.forEach((k, v) -> {
                if (fields.containsKey(k) && fields.get(k).labels().contains(v)) out.put(k, v);
            }));
            return out;
        };
    }
}
