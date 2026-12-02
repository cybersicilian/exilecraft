package com.cybersicilian.exile_core.character;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * Posted on the game bus when an account's body becomes a character (docs/characters.md): a new character just made
 * ({@code fresh}, including the account's first at its first login), or a sleeper woken from its file. Exile Frontier
 * wakes a fresh one in its cryopod. Keyed by {@link Characters#id}, not the account.
 */
public final class SleeperWokeEvent extends Event {
    private final ServerPlayer player;
    private final UUID character;
    private final boolean fresh;

    public SleeperWokeEvent(ServerPlayer player, UUID character, boolean fresh) {
        this.player = player;
        this.character = character;
        this.fresh = fresh;
    }

    /** The player object now playing the character (a swap makes a new one). */
    public ServerPlayer player() { return player; }

    public UUID character() { return character; }

    /** A character never awake before: it starts at the world spawn with a newborn's body. */
    public boolean fresh() { return fresh; }
}
