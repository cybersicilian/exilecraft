package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile_core.character.CharacterData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A sleeper's built look worn in place of the account skin (docs/characters.md, The Look page; Ian, 1 Dec 2026, by
 * card): every client draws a player whose character has a built look with that look's baked texture and arms, and the
 * account's cape and elytra. Called from {@code AbstractClientPlayer#getSkin}, so the body, the first-person hand and
 * the wide or slim model all follow. A character wearing its own skin, or a look the kit can't draw, is left alone.
 */
public final class SleeperSkins {
    /** Each look's layers, once per kit (cleared when the kit reloads). */
    private static final Map<Appearance, Optional<Layers>> LAYERS = new HashMap<>();

    private SleeperSkins() {}

    /** The skin to draw for this player instead of {@code account}, or null to draw the account's. */
    public static @Nullable PlayerSkin skin(AbstractClientPlayer player, PlayerSkin account) {
        if (!RenderSystem.isOnRenderThread() || !player.hasData(Characters.DATA.get())) return null;
        CharacterData d = player.getData(Characters.DATA);
        Optional<ResourceLocation> texture = texture(d.look(), account.texture());
        return texture.map(t -> new PlayerSkin(t, null, account.capeTexture(), account.elytraTexture(),
                d.look().slender() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, true)).orElse(null);
    }

    /** A built look's baked texture, or empty for the own skin or a look the kit can't draw; render thread only. */
    static Optional<ResourceLocation> texture(Appearance look, ResourceLocation fallback) {
        if (look.own()) return Optional.empty();
        return LAYERS.computeIfAbsent(look, LookKitLoader.current()::layers).map(l -> LookBaker.texture(l, fallback));
    }

    static void clear() { LAYERS.clear(); }
}
