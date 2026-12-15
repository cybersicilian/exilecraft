package com.cybersicilian.exile_writer;

import com.cybersicilian.exile.rules.ai.ClaudeHttpWriter;
import com.cybersicilian.exile_core.ai.AiSetup;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Exile Writer: the switch that turns the writer on Claude on, for the machine that runs the world only (#3465; Ian,
 * 2026-12-13): a dedicated server, or the player who hosts over e4mc. It adds no blocks, items, registries or network
 * channels, so a client without it joins a host that has it.
 *
 * <p>Loading is all it does: it installs {@link ClaudeHttpWriter} as Exile Core's writer adapter, the Messages API
 * called with the JDK's own HTTP client (Ian, 2026-12-14, #1656: plain {@code java.net.http} with no new dependency,
 * not the SDK jar). The key is read from the server environment at each call and goes only into that request's
 * header. Exile Core still decides whether the writer is on at each server start ({@code [ai]} in
 * {@code exile_core-server.toml} and {@code ANTHROPIC_API_KEY} in the environment, docs/exile-ai.md § Cost and
 * budgets); without this jar every written piece is its template.
 *
 * <p>{@link ClaudeWriter}, the earlier adapter on the {@code anthropic-java} SDK, is no longer installed; it and the
 * SDK this jar still carries wait for their removal (docs/exile-ai.md § Cost and budgets).
 */
@Mod(ExileWriter.MOD_ID)
public final class ExileWriter {
    public static final String MOD_ID = "exile_writer";
    public static final Logger LOGGER = LoggerFactory.getLogger("Exile Writer");

    public ExileWriter() {
        AiSetup.installWriter(c -> ClaudeHttpWriter.create(c.model(), c.effort(), c.timeoutMs(), c.bible(),
                () -> System.getenv(AiSetup.KEY_ENV), LOGGER::info));
    }
}
