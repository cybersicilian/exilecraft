package com.cybersicilian.exile_core.ledger.client;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Packaged hints for unlocked drawings only. The server sends the actual stock and fittings. */
final class ServicePostNotes {
    private ServicePostNotes() {}
    private static final Map<String,String> HINTS=read();

    static Component hint(String host) {
        String fallback=HINTS.getOrDefault(host,"Build outside the machine and fasten the fittings to the frames.");
        var key=ResourceLocation.tryParse(host);
        return key==null ? Component.literal(fallback) : Component.translatableWithFallback(
                "exile_core.service.posts."+key.toLanguageKey(),fallback);
    }

    private static Map<String,String> read() {
        var file=ServicePostNotes.class.getResourceAsStream("/data/exile_core/exile/service_posts.json");
        if (file==null) return Map.of();
        try (var reader=new InputStreamReader(file,StandardCharsets.UTF_8)) {
            var root=JsonParser.parseReader(reader).getAsJsonObject();
            if (!root.has("notes")) return Map.of();
            var notes=new HashMap<String,String>();
            root.getAsJsonObject("notes").entrySet().forEach(e->notes.put(e.getKey(),e.getValue().getAsString()));
            return Map.copyOf(notes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
