package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.judge.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Jev as the fact check's second pass (docs/exile-ai.md § The three faculties, #1656): one request for a piece, one
 * question in it for each claim, each claim read beside the one fact it cites (TypeSafe's citation-check pattern).
 * The judge is asked for its confidence ({@link JudgeService#askScored}), and {@link FactCheck#kept} holds every
 * claim to "supports" at {@link FactCheck#KEEP}.
 *
 * <p>The judge is read from {@code judge} on every call, so the one installed when the server started is the one
 * asked. No judge, no answer, an answer short of a claim, or a claim that cites no fact on the sheet gives no
 * verdicts, which keeps nothing.
 */
public final class JevClaims implements ClaimJudge {
    static final String SUPPORTS = "supports", CONTRADICTS = "contradicts", SAYS_NOTHING = "says_nothing";
    private static final Set<String> STANCES = stances();

    private final Supplier<JudgeService> judge;

    public JevClaims(Supplier<JudgeService> judge) {
        this.judge = judge;
    }

    @Override public int checksRemaining() {
        JudgeService current = judge.get();
        return current == null ? 0 : current.checksRemaining();
    }

    private static Set<String> stances() {
        Set<String> s = new LinkedHashSet<>();
        s.add(SUPPORTS);
        s.add(CONTRADICTS);
        s.add(SAYS_NOTHING);
        return s;
    }

    /** The question's field for the claim at {@code index}: {@code claim_1}, {@code claim_2}... */
    static String field(int index) {
        return "claim_" + (index + 1);
    }

    /** What the judge reads: each claim's id, its words, and the fact it cites with its date. Null when a claim cites no fact. */
    static String summary(Sheet sheet, Piece piece) {
        List<Object> claims = new ArrayList<>();
        for (int i = 0; i < piece.claims().size(); i++) {
            Piece.Claim c = piece.claims().get(i);
            Optional<Sheet.Fact> fact = sheet.fact(c.fact());
            if (fact.isEmpty()) return null;
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("id", field(i));
            one.put("claim", c.text());
            one.put("fact", fact.get().text());
            if (!fact.get().date().isBlank()) one.put("date", fact.get().date());
            claims.add(one);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("claims", claims);
        return Json.write(out);
    }

    @Override
    public CompletableFuture<List<Verdict>> judge(Sheet sheet, Piece piece) {
        JudgeService jev = judge.get();
        if (jev == null || jev == JudgeService.NONE || piece.claims().isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        String summary = summary(sheet, piece);
        if (summary == null) return CompletableFuture.completedFuture(List.of());
        Map<String, Set<String>> schema = new LinkedHashMap<>();
        for (int i = 0; i < piece.claims().size(); i++) schema.put(field(i), STANCES);
        return jev.askScored(JudgeService.CLAIM_CHECK, summary, schema)
                .thenApply(answer -> answer.map(a -> verdicts(a, piece.claims().size())).orElse(List.of()))
                .exceptionally(e -> List.of());
    }

    /** One verdict a claim, in the claims' order; none at all when any claim went unanswered. */
    static List<Verdict> verdicts(Map<String, JudgeService.Scored> answer, int claims) {
        List<Verdict> out = new ArrayList<>();
        for (int i = 0; i < claims; i++) {
            JudgeService.Scored s = answer.get(field(i));
            if (s == null) return List.of();
            Stance stance = switch (s.choice()) {
                case SUPPORTS -> Stance.SUPPORTS;
                case CONTRADICTS -> Stance.CONTRADICTS;
                default -> Stance.SAYS_NOTHING;
            };
            out.add(new Verdict(stance, s.confidence()));
        }
        return List.copyOf(out);
    }
}
