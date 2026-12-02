package com.cybersicilian.exile_core.character;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Where one sleeper may hand over to another (docs/characters.md § The register). With none registered, anywhere.
 * Exile Frontier registers the Wake Hall's pods (Ian, 1 Dec 2026: "Only at the Wake Hall pods").
 */
public interface HandOverPlace {
    /** Whether this world ties handing over to places at all; false (no pods built, say) means anywhere. */
    boolean active(MinecraftServer server);

    /** Whether the player stands at such a place now. */
    boolean at(ServerPlayer player);
}
