package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The pack's one judge (Jev), used sparingly: naming a room the rules could not type, and later the dynamic content
 * hooks. There is one interface, here; Exile Core holds the live instance ({@code ExileServices.judge()}) and every
 * mod asks through it. Asynchronous, cached by question, server-only: the key (TYPESAFE_API_KEY, from the server
 * environment) never leaves the server and is never in the pack or the repo. An empty answer means "use the rules".
 */
public interface JudgeService {
    /**
     * @param question  question type, e.g. "room_type"
     * @param summary   compact JSON
     * @param schema    allowed answer fields and, per field, the allowed values (empty set = free text)
     */
    CompletableFuture<Optional<Map<String, String>>> ask(String question, String summary, Map<String, Set<String>> schema);

    /**
     * The same question with pictures. {@code views} are small PNGs (a few renders of a room, say), already checked
     * by the asker. A judge that can't see images ignores them, which is the default.
     */
    default CompletableFuture<Optional<Map<String, String>>> ask(String question, String summary,
                                                                Map<String, Set<String>> schema, List<View> views) {
        return ask(question, summary, schema);
    }

    /**
     * The same question, with how sure the judge is of each choice (0 to 1), for askers that hold an answer to a
     * bar of their own (the writer's fact check keeps a claim at 0.8, #1656). A judge that does not say how sure it
     * is answers at 0, which no bar passes; Jev says. Not cached: the asker keeps what it decides.
     */
    default CompletableFuture<Optional<Map<String, Scored>>> askScored(String question, String summary,
                                                                      Map<String, Set<String>> schema) {
        return ask(question, summary, schema).thenApply(answer -> answer.map(choices -> {
            Map<String, Scored> out = new java.util.LinkedHashMap<>();
            choices.forEach((field, choice) -> out.put(field, new Scored(choice, 0)));
            return out;
        }));
    }

    /** A choice and the judge's confidence in it, 0 to 1. */
    record Scored(String choice, double confidence) {
    }

    /**
     * One picture for the judge.
     *
     * @param label what it shows, e.g. "view 1 of 3, from the doorway"
     * @param png   PNG bytes
     */
    record View(String label, byte[] png) {
        public View {
            png = png.clone();
        }

        @Override
        public byte[] png() {
            return png.clone();
        }
    }

    /** The question type of the writer's fact check: is each claim backed by the fact it cites (#1656). */
    String CLAIM_CHECK = "claim_check";

    /** Visual comparison requires both images. It has no text-only interpretation. */
    String MAP_THUMBNAIL = "map_thumbnail";
    default boolean canCompareImages() { return false; }

    /** No judge: always empty. Used when Core or the key is missing. */
    JudgeService NONE = (q, s, schema) -> CompletableFuture.completedFuture(Optional.empty());
    /** Upper bound for new checks right now. Other callers may use slots before replies arrive. */
    default int checksRemaining() { return this == NONE ? 0 : Integer.MAX_VALUE; }
}
