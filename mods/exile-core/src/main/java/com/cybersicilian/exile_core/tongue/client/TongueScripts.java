package com.cybersicilian.exile_core.tongue.client;

import com.cybersicilian.exile.rules.names.Script;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The generated scripts tongues are written in (#2209): a tongue whose file names a {@code script} has its books'
 * unread words in that script's letters. The speller's file is {@code data/exile_core/scripts/<script>.json}, which
 * {@code tools/conlang/font/script.py SPEC --install} ships with its fonts; it is read once from the mod's own jar.
 */
public final class TongueScripts {
    private static final Map<String, Optional<Script>> LOADED = new ConcurrentHashMap<>();

    private TongueScripts() {}

    /** The script this tongue is written in, or empty for our letters (or a script that failed to load). */
    public static Optional<Script> of(Tongue t) {
        return named(t.script());
    }

    /** The script this tongue's people write their figures in, or empty for ours. */
    public static Optional<Script> numerals(Tongue t) {
        return named(t.numerals());
    }

    private static Optional<Script> named(String script) {
        return script.isEmpty() ? Optional.empty() : LOADED.computeIfAbsent(script, TongueScripts::load);
    }

    private static Optional<Script> load(String name) {
        String path = "/data/exile_core/scripts/" + name + ".json";
        try (InputStream in = TongueScripts.class.getResourceAsStream(path)) {
            if (in == null) {
                ExileCore.LOGGER.error("No script {} at {}", name, path);
                return Optional.empty();
            }
            return Optional.of(Script.generated(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
        } catch (IOException | RuntimeException ex) {
            ExileCore.LOGGER.error("Bad script {}: {}", name, ex.getMessage());
            return Optional.empty();
        }
    }
}
