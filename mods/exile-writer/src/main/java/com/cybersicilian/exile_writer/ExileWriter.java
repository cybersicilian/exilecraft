package com.cybersicilian.exile_writer;

import com.cybersicilian.exile_core.ai.AiSetup;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Enables environment-based writer startup on a host. API Keys also lets an owner opt in per world. */
@Mod(ExileWriter.MOD_ID)
public final class ExileWriter {
    public static final String MOD_ID = "exile_writer";
    public static final Logger LOGGER = LoggerFactory.getLogger("Exile Writer");

    public ExileWriter() {
        AiSetup.installWriter(AiSetup.Config::create);
    }
}
