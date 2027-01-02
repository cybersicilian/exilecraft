package com.cybersicilian.exile_core.client.keys;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.neoforged.neoforge.client.settings.KeyModifier;

/** Default Options updates Reset, but leaves every binding already in a carried options.txt alone. */
final class KeyMoves {
    record Move(String from, String to) {}

    private KeyMoves() {}

    static Map<String, Move> read() throws IOException {
        try (var stream = KeyMoves.class.getResourceAsStream("/exile_core/key_moves.json")) {
            if (stream == null) throw new IOException("Missing key moves");
            return new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8),
                    new TypeToken<Map<String, Move>>() {});
        }
    }

    // Only resolve a previous default if the player still uses the original journal or how-to key.
    static Map<String, String> changes(Map<String, String> bindings, Map<String, Move> moves) {
        Map<String, String> result = new HashMap<>();
        moves.forEach((name, move) -> {
            String key = move.from().split(":")[0];
            String current = bindings.get(name);
            // Some carried profiles predate the Shift and Alt defaults.
            if (!move.from().equals(current) && !(key + ":NONE").equals(current)) return;
            String owner = key.equals("key.keyboard.j") ? "key.exile_core.ledger" : "key.exile_core.how_to";
            if (!(key + ":NONE").equals(bindings.get(owner))) return;
            if (!bindings.containsValue(move.to())) result.put(name, move.to());
        });
        return result;
    }

    static boolean upgrade(Options options) {
        try {
            Map<String, String> keys = new HashMap<>();
            for (KeyMapping m : options.keyMappings)
                keys.put(m.getName(), m.getKey().getName() + ":" + m.getKeyModifier().name());
            var changes = changes(keys, read());
            if (changes.isEmpty()) return false;
            for (KeyMapping m : options.keyMappings) {
                String target = changes.get(m.getName());
                if (target == null) continue;
                String[] parts = target.split(":");
                m.setKeyModifierAndCode(KeyModifier.valueOf(parts[1]), InputConstants.getKey(parts[0]));
            }
            KeyMapping.resetMapping();
            options.save();
            return true;
        } catch (IOException | RuntimeException ex) {
            ExileCore.LOGGER.warn("Could not update earlier default keys", ex);
            return false;
        }
    }
}
