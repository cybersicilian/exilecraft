package com.cybersicilian.exile_core.character;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code <world>/serverconfig/exile_core-characters-server.toml}: the server's say over characters (docs/characters.md
 * § Settings). A server config, so each world or server sets its own and a client joining is told it.
 */
public final class CharacterConfig {
    /** Character slots per player when the config hasn't loaded yet (and the file's default). */
    public static final int DEFAULT_SLOTS = 3;
    private static final ModConfigSpec.IntValue SLOTS;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("characters");
        SLOTS = b.comment("Characters each player may keep here: the slots on the world and server lists, and pods in the",
                        "Wake Hall's register. Lowering it never deletes a character; it only stops new ones.")
                .defineInRange("slots", DEFAULT_SLOTS, 1, 8);
        b.pop();
        SPEC = b.build();
    }

    private CharacterConfig() {}

    static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "exile_core-characters-server.toml");
    }

    /** Character slots per player on this world or server. */
    public static int slots() {
        try {
            return SLOTS.get();
        } catch (IllegalStateException notLoaded) {
            return DEFAULT_SLOTS;
        }
    }
}
