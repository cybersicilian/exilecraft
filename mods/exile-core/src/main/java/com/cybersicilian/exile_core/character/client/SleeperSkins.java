package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.CharacterData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.vanity.client.ClothesLayer;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * A sleeper's built look worn in place of the account skin (docs/characters.md, The Look page; Ian, 1 Dec 2026, by
 * card): every client draws a player whose character has a built look with that look's baked texture and arms. Called
 * from {@code AbstractClientPlayer#getSkin}, so the body, the first-person hand and the wide or slim model all follow. A
 * character wearing its own skin, or a look the kit can't draw, keeps the account skin. No player shows the account's
 * cape or the elytra drawn from it ({@link #capeless}; Ian, 7 Dec 2026): a cloak is worn in the cape slot instead.
 * What a player is going through may change how their look is drawn while it lasts ({@link Restyle}: a vampire's pallor
 * and red eyes, #2838); the look itself, and the Look page, stay as chosen.
 */
public final class SleeperSkins {
    /** Each look's layers, once per kit (cleared when the kit reloads). */
    private static final Map<Appearance, Optional<Layers>> LAYERS = new HashMap<>();
    /** The boxes each look wears, likewise. */
    private static final Map<Appearance, List<LookKit.Worn>> SHAPES = new HashMap<>();
    /** Looks kept before both start over: the Look page shows each choice on a look of its own. */
    private static final int MOST = 1024;
    private static final List<Restyle> RESTYLES = new CopyOnWriteArrayList<>();

    private SleeperSkins() {}

    /** A change to how a player's built look is drawn while something lasts; render thread only. */
    public interface Restyle {
        /** The look to draw {@code player} in instead of {@code look} (body and boxes); {@code look} when unchanged. */
        Appearance look(AbstractClientPlayer player, LookKit kit, Appearance look);

        /** The body layers to bake instead of {@code layers}, built from {@link #look}'s answer; {@code layers} when unchanged. */
        default Layers body(AbstractClientPlayer player, LookKit kit, Layers layers) { return layers; }
    }

    /** Adds a restyle, asked for every player drawn, in the order added. */
    public static void restyle(Restyle r) { RESTYLES.add(r); }

    /** The look {@code player} is drawn in now: {@code look} as each restyle changes it. */
    public static Appearance drawn(AbstractClientPlayer player, Appearance look) {
        if (look.own()) return look;
        for (Restyle r : RESTYLES) look = r.look(player, LookKitLoader.current(), look);
        return look;
    }

    private static Layers body(AbstractClientPlayer player, Layers layers) {
        for (Restyle r : RESTYLES) layers = r.body(player, LookKitLoader.current(), layers);
        return layers;
    }

    /** The skin to draw for this player instead of {@code account}, or null to draw the account's. */
    public static @Nullable PlayerSkin skin(AbstractClientPlayer player, PlayerSkin account) {
        if (!RenderSystem.isOnRenderThread() || !player.hasData(Characters.DATA.get())) return null;
        CharacterData d = player.getData(Characters.DATA);
        Appearance look = drawn(player, d.look());
        Optional<ResourceLocation> texture = layers(look).map(l -> LookBaker.texture(body(player, l), account.texture()));
        return texture.map(t -> new PlayerSkin(t, null, null, null,
                look.slender() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, true)).orElse(null);
    }

    /** {@code skin} without the account cape and the elytra drawn from it, so neither layer shows them. */
    public static PlayerSkin capeless(PlayerSkin skin) {
        if (skin.capeTexture() == null && skin.elytraTexture() == null) return skin;
        return new PlayerSkin(skin.texture(), skin.textureUrl(), null, null, skin.model(), skin.secure());
    }

    /** A built look's baked texture, or empty for the own skin or a look the kit can't draw; render thread only. */
    static Optional<ResourceLocation> texture(Appearance look, ResourceLocation fallback) {
        return layers(look).map(l -> LookBaker.texture(l, fallback));
    }

    /**
     * Whether everything a figure of {@code look} in {@code clothes} draws is baked: the body over the account skin
     * {@code own}, each feature box's texture and each garment's. Whatever isn't is started off the render thread
     * ({@link LookBaker#prepare}), every one at once, so a figure waits one painting, not a chain; until then the caller
     * keeps what it drew or a placeholder (#3075). {@code urgent} for the figure in front, not the cells.
     */
    static boolean prepared(Appearance look, PlayerSkin own, Collection<ItemStack> clothes, boolean urgent) {
        Optional<Layers> body = layers(look);
        boolean ready = body.map(l -> LookBaker.prepare(l, own.texture(), urgent)).orElse(true);
        boolean slim = body.isPresent() ? look.slender() : own.model() == PlayerSkin.Model.SLIM;
        List<LookKit.Worn> shapes = body.isPresent() ? shapes(look) : List.of();   // as Figure's body wears them
        for (LookKit.Worn w : shapes) ready &= LookBaker.prepare(w.layers(), null, urgent);
        for (ItemStack s : clothes) ready &= ClothesLayer.layers(s, slim, shapes).map(l -> LookBaker.prepare(l, null, urgent)).orElse(true);
        return ready;
    }

    /** What a built look's texture is baked to, or empty likewise. */
    static Optional<NativeImage> image(Appearance look, ResourceLocation fallback) {
        return layers(look).flatMap(l -> LookBaker.image(l, fallback));
    }

    /** The boxes a built look wears (ponytails, ears, horns, tails, ...); none for the own skin. */
    public static List<LookKit.Worn> shapes(Appearance look) {
        return look.own() ? List.of() : SHAPES.computeIfAbsent(look, LookKitLoader.current()::shapes);
    }

    private static Optional<Layers> layers(Appearance look) {
        if (look.own()) return Optional.empty();
        if (LAYERS.size() > MOST) clear();
        return LAYERS.computeIfAbsent(look, LookKitLoader.current()::layers);
    }

    private record BodyKey(String species, Appearance look) {}
    private static final Map<BodyKey, Build> BUILDS = new HashMap<>();

    /** All model layers share the same immutable dimensions until the look or kit changes. */
    static Build build(String species, Appearance look) {
        if (!RenderSystem.isOnRenderThread()) return LookKitLoader.current().build(species, look);
        if (BUILDS.size() >= MOST) BUILDS.clear();
        return BUILDS.computeIfAbsent(new BodyKey(species, look), k -> LookKitLoader.current().build(k.species(), k.look()));
    }

    static void clear() {
        BUILDS.clear();
        LAYERS.clear();
        SHAPES.clear();
        OutfitFit.clear();
        Figure.forgetPortraits();
    }
}
