package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.Face;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile.rules.character.Appearance;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The awake character of every account this client has met online (docs/characters.md § Wherever you are shown): what
 * draws a player without their entity (the tab list, chat heads, player heads, grave skulls) or with a stand-in for it
 * shows the character, not the account.
 */
public final class KnownFaces {
    private static final Map<UUID, Face> FACES = new ConcurrentHashMap<>();

    private KnownFaces() {}

    public static void learn(CharacterNet.Faces msg) { msg.faces().forEach(f -> FACES.put(f.account(), f)); }

    static void forget() { FACES.clear(); }

    /** The account's character's name, or {@code otherwise} for an account not met. */
    public static String name(UUID account, String otherwise) {
        Face f = FACES.get(account);
        return f == null ? otherwise : f.name();
    }

    /** The skin to draw for an account whose own is {@code own}: its character's built look, or its own. */
    public static PlayerSkin skin(@Nullable UUID account, PlayerSkin own) {
        Face f = account == null ? null : FACES.get(account);
        return f == null ? own : skin(f.look(), own);
    }

    /** A look as a skin, or {@code own} for the own skin or a look the kit can't draw. */
    public static PlayerSkin skin(Appearance look, PlayerSkin own) {
        if (!RenderSystem.isOnRenderThread()) return SleeperSkins.capeless(own);
        Optional<ResourceLocation> texture = SleeperSkins.texture(look, own.texture());
        return texture.map(t -> new PlayerSkin(t, null, null, null,
                look.slender() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, true)).orElseGet(() -> SleeperSkins.capeless(own));
    }

    /** Gives a body that has no character yet (one just seen, or a screen's stand-in) its account's. */
    public static void dress(AbstractClientPlayer p) {
        Face f = FACES.get(p.getUUID());
        if (f != null && !p.hasData(Characters.DATA.get())) p.getData(Characters.DATA).show(f);
    }
}
