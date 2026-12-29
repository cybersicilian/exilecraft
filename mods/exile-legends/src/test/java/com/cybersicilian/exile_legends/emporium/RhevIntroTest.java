package com.cybersicilian.exile_legends.emporium;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.scene.SceneSpec;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class RhevIntroTest {
    @Test
    void firstVisitFramesTheCounterThenReturnsControl() throws Exception {
        String path = "/data/exile_legends/exile/scenes/rhev_boul_intro.json";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            var scene = SceneSpec.parse(json.getAsJsonObject());
            assertEquals(SceneSpec.Audience.SELF, scene.audience());
            assertEquals(0, scene.seenLength());
            assertTrue(scene.skippable());
            assertEquals(SceneSpec.Bars.INTRO, scene.bars());
            assertTrue(scene.letterbox());
            var card = scene.cues().stream().filter(SceneSpec.Card.class::isInstance)
                    .map(SceneSpec.Card.class::cast).findFirst().orElseThrow();
            assertEquals("entity.exile_legends.rhev_boul.epithet", card.under());
            assertEquals(60, card.tick());
            assertEquals(30, card.length());
            for (int tick = 0; tick < scene.length(); tick++) {
                var pose = scene.track().at(tick).orElseThrow();
                assertTrue(pose.pos().y() > 0, "Camera below the counter at " + tick);
                if (pose.pos().z() <= 1.6) assertTrue(Math.abs(pose.pos().x()) < 0.5, "Camera in a case");
                if (tick >= 60 && tick < 90) assertTrue(pose.look().y() > 0.5 && pose.look().y() < 1);
            }
            assertTrue(scene.track().at(scene.length()).isEmpty());
        }
    }
}
