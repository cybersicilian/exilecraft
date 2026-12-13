package com.cybersicilian.exile.rules.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.ai.ClaimJudge.Stance;
import com.cybersicilian.exile.rules.ai.ClaimJudge.Verdict;
import com.cybersicilian.exile.rules.judge.JevProtocol;
import com.cybersicilian.exile.rules.judge.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

/** Jev as the fact check's second pass (#1656): one request a piece, one question a claim, kept at 0.8. */
class JevClaimsTest {
    private static final Sheet SHEET = new Sheet("questline", List.of("Maren Holt", "House Holt", "Greywater"),
            List.of(new Sheet.Fact("event:412", "Maren Holt lost the sword of House Holt at Greywater.", "the 3rd of Thaw, 212"),
                    new Sheet.Fact("event:9", "House Holt holds Greywater.", "")),
            Optional.empty(), "dry", List.of());
    private static final Piece PIECE = new Piece("The sword of House Holt was lost at Greywater, which the house still holds.",
            List.of(new Piece.Claim("the sword was lost at Greywater", "event:412"),
                    new Piece.Claim("the house still holds Greywater", "event:9")));

    /** A judge that answers every question it is asked from a table, and keeps what it was asked. */
    private static final class Fake implements JudgeService {
        final Map<String, Scored> answers;
        final List<String> questions = new ArrayList<>();
        final List<String> summaries = new ArrayList<>();
        final List<Map<String, Set<String>>> schemas = new ArrayList<>();

        Fake(Map<String, Scored> answers) {
            this.answers = answers;
        }

        @Override
        public CompletableFuture<Optional<Map<String, String>>> ask(String question, String summary, Map<String, Set<String>> schema) {
            throw new AssertionError("the claim check asks for confidence");
        }

        @Override
        public CompletableFuture<Optional<Map<String, Scored>>> askScored(String question, String summary,
                                                                         Map<String, Set<String>> schema) {
            questions.add(question);
            summaries.add(summary);
            schemas.add(schema);
            return CompletableFuture.completedFuture(answers == null ? Optional.empty() : Optional.of(answers));
        }
    }

    private static List<Verdict> judge(JudgeService j, Piece p) throws Exception {
        return new JevClaims(() -> j).judge(SHEET, p).get();
    }

    @Test
    void oneRequestAsksEveryClaimBesideItsFact() throws Exception {
        Fake jev = new Fake(Map.of("claim_1", new JudgeService.Scored("supports", 0.93),
                "claim_2", new JudgeService.Scored("supports", 0.85)));
        List<Verdict> v = judge(jev, PIECE);
        assertEquals(List.of(new Verdict(Stance.SUPPORTS, 0.93), new Verdict(Stance.SUPPORTS, 0.85)), v);
        assertTrue(FactCheck.kept(PIECE, v));
        assertEquals(List.of(JudgeService.CLAIM_CHECK), jev.questions, "one request for the piece");
        assertEquals(List.of("claim_1", "claim_2"), List.copyOf(jev.schemas.get(0).keySet()));
        assertEquals(Set.of("supports", "contradicts", "says_nothing"), jev.schemas.get(0).get("claim_1"));
        Map<?, ?> summary = (Map<?, ?>) Json.parse(jev.summaries.get(0));
        List<?> claims = (List<?>) summary.get("claims");
        assertEquals(2, claims.size());
        Map<?, ?> first = (Map<?, ?>) claims.get(0);
        assertEquals("claim_1", first.get("id"));
        assertEquals("the sword was lost at Greywater", first.get("claim"));
        assertEquals("Maren Holt lost the sword of House Holt at Greywater.", first.get("fact"));
        assertEquals("the 3rd of Thaw, 212", first.get("date"));
        assertFalse(((Map<?, ?>) claims.get(1)).containsKey("date"), "a standing fact has no date");
    }

    @Test
    void aClaimBelowTheBarOrNotSupportedIsNotKept() throws Exception {
        assertFalse(FactCheck.kept(PIECE, judge(new Fake(Map.of("claim_1", new JudgeService.Scored("supports", 0.95),
                "claim_2", new JudgeService.Scored("supports", 0.79))), PIECE)));
        List<Verdict> v = judge(new Fake(Map.of("claim_1", new JudgeService.Scored("contradicts", 0.99),
                "claim_2", new JudgeService.Scored("says_nothing", 0.99))), PIECE);
        assertEquals(List.of(Stance.CONTRADICTS, Stance.SAYS_NOTHING), v.stream().map(Verdict::stance).toList());
        assertFalse(FactCheck.kept(PIECE, v));
    }

    @Test
    void noJudgeNoAnswerOrAShortAnswerGivesNoVerdicts() throws Exception {
        assertEquals(List.of(), judge(JudgeService.NONE, PIECE));
        assertEquals(List.of(), judge(new Fake(null), PIECE));
        assertEquals(List.of(), judge(new Fake(Map.of("claim_1", new JudgeService.Scored("supports", 0.9))), PIECE));
        Piece cites = new Piece("x", List.of(new Piece.Claim("the sword was found", "event:1")));
        Fake jev = new Fake(Map.of("claim_1", new JudgeService.Scored("supports", 0.9)));
        assertEquals(List.of(), judge(jev, cites));
        assertEquals(List.of(), jev.questions, "a claim that cites no fact on the sheet is never sent");
    }

    @Test
    void aJudgeThatDoesNotSayHowSureItIsKeepsNothing() throws Exception {
        // The default askScored of a judge that only answers choices: confidence 0.
        JudgeService plain = (q, s, schema) -> {
            Map<String, String> a = new LinkedHashMap<>();
            schema.keySet().forEach(k -> a.put(k, "supports"));
            return CompletableFuture.completedFuture(Optional.of(a));
        };
        List<Verdict> v = judge(plain, PIECE);
        assertEquals(2, v.size());
        assertFalse(FactCheck.kept(PIECE, v));
    }

    @Test
    void theWireAnswerIsReadWithItsConfidence() {
        Map<String, Set<String>> schema = new LinkedHashMap<>();
        schema.put("claim_1", Set.of("supports", "contradicts", "says_nothing"));
        schema.put("claim_2", Set.of("supports", "contradicts", "says_nothing"));
        String reply = "{\"answers\":{\"claim_1\":{\"type\":\"choice\",\"choice\":\"supports\",\"confidence\":0.91},"
                + "\"claim_2\":{\"type\":\"choice\",\"choice\":\"says_nothing\"}}}";
        Map<String, JudgeService.Scored> a = JevProtocol.parseScored(reply, schema).orElseThrow();
        assertEquals(new JudgeService.Scored("supports", 0.91), a.get("claim_1"));
        assertEquals(new JudgeService.Scored("says_nothing", 0), a.get("claim_2"), "no confidence counts as 0");
        assertEquals(Optional.empty(), JevProtocol.parseScored(reply.replace("says_nothing\"}", "maybe\"}"), schema));
        assertEquals(Optional.empty(), JevProtocol.parseScored("not json", schema));
        String body = JevProtocol.build("jev-latest", JudgeService.CLAIM_CHECK, "{\"claims\":[]}", schema, List.of())
                .orElseThrow().text();
        assertTrue(body.contains("does its fact alone back what the claim says"), body);
    }
}
