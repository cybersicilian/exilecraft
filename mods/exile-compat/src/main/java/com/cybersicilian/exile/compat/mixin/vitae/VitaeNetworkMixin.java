package com.cybersicilian.exile.compat.mixin.vitae;

import com.cybersicilian.exile_core.character.Characters;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * NeoVitae's soul network (LP) is per character, not per account (Ian, 2026-12-11, #2841; docs/characters.md § API:
 * per-character state keys by {@code Characters.id}). Every network lookup goes through {@code NVSavedData.getNetwork};
 * an id that is an online player's account is read as the character they play now, so the many places NeoVitae keys
 * by {@code Player.getUUID} (rituals, the altar, sigils, the orb) reach the character's network. The save migration:
 * the first time a character's network is asked for and it has none, the account's old network becomes theirs (the
 * first character played after the update keeps the LP earned before it). Bindings name the character's id from the
 * start ({@link VitaeBindIdMixin}), so a bound item drains its own character's network even when they are not played.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.world.NVSavedData", remap = false)
public abstract class VitaeNetworkMixin extends SavedData {
    @Shadow(remap = false)
    private Map<UUID, Object> animaMap;

    @ModifyVariable(method = "getNetwork", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private UUID exile_compat$characterNetwork(UUID id) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || id == null) return id;
        ServerPlayer byAccount = server.getPlayerList().getPlayer(id);
        UUID character, account;
        if (byAccount != null) {
            character = Characters.id(byAccount);
            account = id;
        } else {
            ServerPlayer playing = Characters.awake(server, id);
            if (playing == null) return id;
            character = id;
            account = playing.getUUID();
        }
        if (character.equals(account)) return id;
        if (!animaMap.containsKey(character) && animaMap.containsKey(account)) {   // the save migration, once
            animaMap.put(character, animaMap.remove(account));
            setDirty();
        }
        return character;
    }
}
