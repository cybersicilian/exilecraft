package com.cybersicilian.exile.compat.names;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.client.KnownFaces;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The two names a player answers to in other mods: the account's, which a mod stores and compares, and the
 * character's, which people read and type (docs/characters.md § Wherever you are shown). A name typed into another
 * mod (a present's recipient, a parcel address, a turret list) matches either.
 */
public final class ChosenNames {
    private ChosenNames() {
    }

    /** Whether {@code typed} is the player's character name (case ignored); the caller already tried the account's. */
    public static boolean isCharacter(@Nullable String typed, Player player) {
        return typed != null && typed.equalsIgnoreCase(Characters.name(player));
    }

    /** The character name of the online player whose account is called {@code account}, or null (server side). */
    @Nullable
    public static String ofAccountName(String account) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayerByName(account);
        return player == null ? null : Characters.name(player);
    }

    /**
     * The character name for an account id: on a client what the server told it ({@link KnownFaces}, every online
     * account), on a dedicated server the online player's; null for an account offline or never met.
     */
    @Nullable
    public static String ofAccount(UUID account) {
        if (FMLEnvironment.dist.isClient()) return KnownFaces.name(account, null);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer player = server == null ? null : server.getPlayerList().getPlayer(account);
        return player == null ? null : Characters.name(player);
    }
}
