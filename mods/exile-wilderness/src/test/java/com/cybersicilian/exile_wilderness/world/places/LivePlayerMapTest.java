package com.cybersicilian.exile_wilderness.world.places;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.places.LivePlayerMap.Frame;
import com.cybersicilian.exile_wilderness.world.places.LivePlayerMap.Marker;
import com.cybersicilian.exile_wilderness.world.places.LivePlayerMap.Profile;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LivePlayerMapTest {
    private static final String SURFACE = "minecraft:overworld";

    static Frame sample(long time, String dimension, int x) {
        var profile = new Profile("Salt Wind", "Human", "Cook", 8);
        var player = new Marker("Avery_7", dimension, x, 12, profile, null);
        return new Frame(time, List.of(1, 8), List.of(player));
    }

    @Test
    void movementAndLogoutPreemptHeartbeat() {
        var start = sample(100, SURFACE, 1);
        assertTrue(start.due(null));
        assertFalse(sample(100, SURFACE, -1).due(start));
        assertFalse(sample(104, SURFACE, 1).due(start));
        assertTrue(sample(105, SURFACE, 1).due(start));
        assertTrue(sample(101, SURFACE, -1).due(start));
        assertTrue(sample(101, "minecraft:the_nether", 1).due(start));
        var empty = new Frame(101, List.of(0, 8), List.of());
        assertTrue(empty.due(start));
        assertFalse(new Frame(145, empty.online(), List.of()).due(empty));
        assertTrue(new Frame(146, empty.online(), List.of()).due(empty));
    }

    @Test
    void replacesOneFrame(@TempDir Path directory) throws IOException {
        sample(100, SURFACE, 1).write(directory);
        sample(101, "minecraft:the_nether", -29).write(directory);
        try (var files = Files.list(directory)) {
            assertEquals(1L, files.count());
        }
        var frame = JsonParser.parseString(Files.readString(directory.resolve("exilecraft-players.json"))).getAsJsonObject();
        var row = frame.getAsJsonArray("players").get(0).getAsJsonObject();
        assertEquals(-29, row.get("x").getAsInt());
        assertEquals("minecraft:the_nether", row.get("layer").getAsString());
        assertFalse(row.has("y") || row.has("uuid") || row.has("saved"));
    }

    @Test
    void onlyPublishesTextureHash() {
        String hash = "a".repeat(64);
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
        assertEquals(hash, LivePlayerMap.texture(encode(json)).orElseThrow());
        assertTrue(LivePlayerMap.texture(encode(json.replace("minecraft.net", "example.test"))).isEmpty());
        assertTrue(LivePlayerMap.texture("invalid").isEmpty());
    }

    private static String encode(String json) {
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
