package com.cybersicilian.exile_writer;

import com.cybersicilian.exile_core.ai.AiSetup;
import java.time.Duration;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Exile Writer: the writer's Claude adapter and the {@code anthropic-java} SDK it needs, kept out of Exile Core so the
 * players' installs don't carry the SDK's ~60 MB (#3465; Ian, 2026-12-13). Only the machine that runs the world needs
 * it: a dedicated server, or the player who hosts over e4mc. It adds no blocks, items, registries or network channels,
 * so a client without it joins a host that has it.
 *
 * <p>Loading is all it does: it installs {@link ClaudeWriter} as Exile Core's writer adapter. Exile Core still decides
 * whether the writer is on at each server start ({@code [ai]} in {@code exile_core-server.toml} and
 * {@code ANTHROPIC_API_KEY} in the environment, docs/exile-ai.md § Cost and budgets); without this jar every written
 * piece is its template.
 */
@Mod(ExileWriter.MOD_ID)
public final class ExileWriter {
    public static final String MOD_ID = "exile_writer";
    public static final Logger LOGGER = LoggerFactory.getLogger("Exile Writer");

    public ExileWriter() {
        AiSetup.installWriter(c -> ClaudeWriter.create(c.model(), c.effort(), Duration.ofMillis(c.timeoutMs()), c.bible()));
    }
}
