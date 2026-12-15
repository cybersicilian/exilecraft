package com.cybersicilian.exile.rules.ai;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ClaudeWireTest {
    static final String USER = "Kind: site\nFacts:\n- [event:1] \"Quoted\" and a\ttab\n";

    static Map<?, ?> body(String bible) {
        return (Map<?, ?>) Json.parse(ClaudeWire.body("writer-model", "high", bible, USER));
    }

    /** A 200 reply whose text block holds {@code written}, the model's own JSON. */
    static String reply(String stop, String written) {
        return "{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"writer-model\",\"content\":["
                + "{\"type\":\"thinking\",\"thinking\":\"\",\"signature\":\"s\"},"
                + "{\"type\":\"text\",\"text\":" + Json.quote(written) + "}],"
                + "\"stop_reason\":" + (stop == null ? "null" : Json.quote(stop)) + ",\"stop_details\":null,"
                + "\"usage\":{\"input_tokens\":412,\"cache_creation_input_tokens\":0,"
                + "\"cache_read_input_tokens\":1100,\"output_tokens\":96,\"a_field_added_later\":{\"x\":1}}}";
    }

    static final String WRITTEN = "{\"text\":\"Old {name} kept the ford.\",\"claims\":["
            + "{\"text\":\"{name} kept the ford\",\"fact\":\"event:1\"}]}";

    @Test
    void requestCarriesModelEffortSchemaAndTheUserTurn() {
        Map<?, ?> body = body("");
        assertEquals("writer-model", body.get("model"));
        assertEquals(16000.0, body.get("max_tokens"));
        assertEquals(Map.of("type", "adaptive"), body.get("thinking"));
        Map<?, ?> output = (Map<?, ?>) body.get("output_config");
        assertEquals("high", output.get("effort"));
        Map<?, ?> format = (Map<?, ?>) output.get("format");
        assertEquals("json_schema", format.get("type"));
        Map<?, ?> schema = (Map<?, ?>) format.get("schema");
        assertEquals("object", schema.get("type"));
        assertEquals(List.of("text", "claims"), schema.get("required"));
        assertEquals(Boolean.FALSE, schema.get("additionalProperties"));
        Map<?, ?> claim = (Map<?, ?>) ((Map<?, ?>) ((Map<?, ?>) schema.get("properties")).get("claims")).get("items");
        assertEquals(List.of("text", "fact"), claim.get("required"));
        assertEquals(Boolean.FALSE, claim.get("additionalProperties"));
        List<?> messages = (List<?>) body.get("messages");
        assertEquals(1, messages.size(), "one user turn, no prefilled answer");
        assertEquals("user", ((Map<?, ?>) messages.get(0)).get("role"));
        assertEquals(USER, ((Map<?, ?>) messages.get(0)).get("content"), "quotes, tabs and newlines survive");
    }

    @Test
    void requestSendsNoSamplingSettingsAndNoKey() {
        Map<?, ?> body = body("");
        for (String gone : List.of("temperature", "top_p", "top_k", "stream", "api_key")) {
            assertFalse(body.containsKey(gone), gone);
        }
    }

    @Test
    void rulesAloneCarryTheCacheBreakpoint() {
        for (String none : new String[] {null, "", "  \n"}) {
            List<?> system = (List<?>) body(none).get("system");
            assertEquals(1, system.size());
            Map<?, ?> rules = (Map<?, ?>) system.get(0);
            assertEquals("text", rules.get("type"));
            assertEquals(WriterPrompt.RULES, rules.get("text"));
            assertEquals(Map.of("type", "ephemeral"), rules.get("cache_control"));
        }
    }

    @Test
    void bibleFollowsTheRulesAndTakesTheBreakpoint() {
        List<?> system = (List<?>) body("The peoples: ...").get("system");
        assertEquals(2, system.size());
        Map<?, ?> rules = (Map<?, ?>) system.get(0);
        Map<?, ?> bible = (Map<?, ?>) system.get(1);
        assertEquals(WriterPrompt.RULES, rules.get("text"));
        assertFalse(rules.containsKey("cache_control"), "one breakpoint, on the last block");
        assertEquals("The peoples: ...", bible.get("text"));
        assertEquals(Map.of("type", "ephemeral"), bible.get("cache_control"));
    }

    @Test
    void sameRequestIsTheSameBytes() {
        assertEquals(ClaudeWire.body("m", "low", "bible", USER), ClaudeWire.body("m", "low", "bible", USER));
    }

    @Test
    void finishedAnswerParsesToAPieceAndItsUsage() {
        ClaudeWire.Reply r = ClaudeWire.parse(reply("end_turn", WRITTEN));
        Piece piece = r.piece().orElseThrow();
        assertEquals("Old {name} kept the ford.", piece.text());
        assertEquals(List.of(new Piece.Claim("{name} kept the ford", "event:1")), piece.claims());
        assertEquals("end_turn", r.stopReason());
        assertEquals(new ClaudeWire.Usage(412, 1100, 0, 96), r.usage());
    }

    @Test
    void refusalAndCutOffAnswerGiveNoPieceButKeepTheUsage() {
        for (String stop : List.of("refusal", "max_tokens", "pause_turn", "a_reason_added_later")) {
            ClaudeWire.Reply r = ClaudeWire.parse(reply(stop, WRITTEN));
            assertEquals(Optional.empty(), r.piece(), stop);
            assertEquals(stop, r.stopReason());
            assertEquals(96, r.usage().output());
        }
        assertEquals(Optional.empty(), ClaudeWire.parse(reply(null, WRITTEN)).piece());
    }

    @Test
    void refusalWithNoContentGivesNoPiece() {
        String refused = "{\"type\":\"message\",\"content\":[],\"stop_reason\":\"refusal\","
                + "\"stop_details\":{\"type\":\"refusal\",\"category\":\"cyber\",\"explanation\":\"x\"},"
                + "\"usage\":{\"input_tokens\":5,\"output_tokens\":0}}";
        ClaudeWire.Reply r = ClaudeWire.parse(refused);
        assertTrue(r.piece().isEmpty());
        assertEquals(new ClaudeWire.Usage(5, 0, 0, 0), r.usage());
    }

    @Test
    void answerThatIsNotTheSchemaGivesNoPiece() {
        assertTrue(ClaudeWire.parse(reply("end_turn", "Old Harn kept the ford.")).piece().isEmpty(), "prose");
        assertTrue(ClaudeWire.parse(reply("end_turn", "{\"claims\":[]}")).piece().isEmpty(), "no text");
        assertTrue(ClaudeWire.parse(reply("end_turn", "{\"text\":7,\"claims\":[]}")).piece().isEmpty(), "text a number");
        assertTrue(ClaudeWire.parse(reply("end_turn", "[]")).piece().isEmpty(), "an array");
        String noText = "{\"content\":[{\"type\":\"thinking\",\"thinking\":\"\"}],\"stop_reason\":\"end_turn\"}";
        assertTrue(ClaudeWire.parse(noText).piece().isEmpty(), "no text block");
    }

    @Test
    void garbageNeverThrows() {
        for (String bad : new String[] {null, "", "<html>502</html>", "{", "[1,2]", "\"text\"", "{\"content\":7}"}) {
            ClaudeWire.Reply r = ClaudeWire.parse(bad);
            assertTrue(r.piece().isEmpty(), String.valueOf(bad));
            assertEquals(new ClaudeWire.Usage(0, 0, 0, 0), r.usage());
        }
    }

    @Test
    void claimsWithMissingPartsAreKeptEmptyForTheFactCheckToTurnDown() {
        Piece piece = ClaudeWire.written("{\"text\":\"T\",\"claims\":[{\"text\":\"c\"},7,{\"fact\":\"event:2\"}]}")
                .orElseThrow();
        assertEquals(List.of(new Piece.Claim("c", ""), new Piece.Claim("", "event:2")), piece.claims());
        assertEquals(List.of(), ClaudeWire.written("{\"text\":\"T\"}").orElseThrow().claims());
    }

    @Test
    void errorTypeIsReadAndNothingElse() {
        assertEquals("rate_limit_error", ClaudeWire.errorType(
                "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"slow down\"}}"));
        assertEquals("", ClaudeWire.errorType("{\"error\":{\"type\":\"Not A Type: see sk-secret\"}}"));
        assertEquals("", ClaudeWire.errorType("{\"error\":\"no\"}"));
        assertEquals("", ClaudeWire.errorType("<html>"));
        assertEquals("", ClaudeWire.errorType(null));
    }
}
