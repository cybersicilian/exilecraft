package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.Aesthetics;
import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.RoomScore;
import com.cybersicilian.exile.rules.RoomSummary;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * How a room looks, in the judge's eye (docs/houses.md, The Realtor): one call with the room's summary and up to three
 * pictures of it. Pictures come from a client and so are untrusted, so the judge may only choose among the grades the
 * room's decoration allows ({@link Aesthetics#allowed}). With the judge off, over budget or talking nonsense, the
 * verdict is the count's ({@link Aesthetics#byRule}).
 */
public final class RoomAppraiser {
    public static final String QUESTION = "room_aesthetics";
    private static final Set<String> ASPECTS = Arrays.stream(Aesthetics.Aspect.values()).map(Aesthetics.Aspect::id)
            .collect(Collectors.toUnmodifiableSet());

    private final JudgeService judge;
    private final RoomViews.Source views;

    public RoomAppraiser(JudgeService judge, RoomViews.Source views) {
        this.judge = judge;
        this.views = views;
    }

    /** The verdict on a room used as {@code type}; never fails. */
    public CompletableFuture<Aesthetics.Verdict> appraise(RoomSummary room, RoomScore score, String type, RoomViews.Place where) {
        Aesthetics.Verdict rules = Aesthetics.byRule(score);
        Map<String, Set<String>> schema = Map.of("grade",
                Aesthetics.allowed(score.looks()).stream().map(Aesthetics.Grade::id).collect(Collectors.toUnmodifiableSet()),
                "praise", ASPECTS, "fault", ASPECTS);
        return views.views(room, where).completeOnTimeout(List.of(), RoomViews.WAIT_MS, TimeUnit.MILLISECONDS)
                .exceptionally(t -> List.of())
                .thenCompose(pictures -> judge.ask(QUESTION, summary(room, score, type), schema, pictures))
                .thenApply(answer -> answer.flatMap(a -> validate(a, score)).orElse(rules))
                .exceptionally(t -> rules);
    }

    static String summary(RoomSummary room, RoomScore s, String type) {
        return String.format(Locale.ROOT, "{\"room\":%s,\"used_as\":\"%s\",\"decoration\":%.1f,\"furnishing\":%.1f,\"spaciousness\":%.2f,"
                + "\"lighting\":%.2f,\"finished_walls\":%.2f,\"litter\":%.0f,\"decorated_by_count\":\"%s\"}", room.toJson(), type,
                s.looks(), s.furnishing(), s.size(), s.light(), s.finish(), s.litter(), Aesthetics.counted(s.looks()).id());
    }

    /** Only a grade the room's decoration allows; an aspect that isn't one is none. */
    static Optional<Aesthetics.Verdict> validate(Map<String, String> a, RoomScore score) {
        return Aesthetics.Grade.byId(a.getOrDefault("grade", "")).filter(Aesthetics.allowed(score.looks())::contains)
                .map(grade -> {
                    Aesthetics.Aspect praise = aspect(a, "praise"), fault = aspect(a, "fault");
                    return new Aesthetics.Verdict(grade, praise, fault == praise ? Aesthetics.Aspect.NONE : fault);
                });
    }

    private static Aesthetics.Aspect aspect(Map<String, String> a, String field) {
        return Aesthetics.Aspect.byId(a.getOrDefault(field, "")).orElse(Aesthetics.Aspect.NONE);
    }
}
