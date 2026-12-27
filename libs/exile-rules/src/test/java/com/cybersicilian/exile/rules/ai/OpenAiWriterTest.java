package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OpenAiWriterTest {
    @Test void requestsUseStrictSharedSchemaAndNoResponseStorage() {
        var body = (Map<?, ?>) Json.parse(OpenAiWriter.body("gpt-5-mini", "world facts", "brief"));
        assertEquals(false, body.get("store"));
        assertEquals("brief", body.get("input"));
        assertTrue(body.get("instructions").toString().contains("world facts"));
        var format = (Map<?, ?>) ((Map<?, ?>) body.get("text")).get("format");
        assertEquals(true, format.get("strict"));
        assertEquals(ClaudeWire.SCHEMA, format.get("schema"));
    }

    @Test void onlyCompletedPiecesReachTheClaimJudge() {
        String text = Json.write(Map.of("text", "An open gate.", "claims", List.of(Map.of("text", "open", "fact", "gate"))));
        String reply = Json.write(Map.of("status", "completed", "output", List.of(Map.of("type", "reasoning"),
                Map.of("type", "message", "content", List.of(Map.of("type", "output_text", "text", text))))));
        var piece = OpenAiWriter.parse(reply).orElseThrow();
        assertEquals("An open gate.", piece.text());
        assertEquals("gate", piece.claims().getFirst().fact());
        assertTrue(OpenAiWriter.parse(reply.replace("completed", "incomplete")).isEmpty());
        assertTrue(OpenAiWriter.parse(reply.replace("output_text", "refusal")).isEmpty());
        assertTrue(OpenAiWriter.parse("error").isEmpty());
    }
}
