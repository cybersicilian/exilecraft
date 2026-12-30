package com.cybersicilian.exile_core.forms.client;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.client.SleeperSkins;
import com.cybersicilian.exile_core.forms.BeastSync;
import com.cybersicilian.exile_core.skills.VampireSight;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * The vampire as others see it (#2838): while a player is heard to show the vampire's pallor ({@link BeastSync#pale}),
 * their built look is drawn on the palest skin of its own family of tones (a Human's Porcelain, a Mosskin's palest
 * moss) with red irises and fangs, for everyone and in their own first-person hands. The tones, the kit's iris layer
 * and its red eye colour are the look kit's own (docs/characters.md), so every species pales in its own art; the fangs
 * are one layer laid over any body (#3059: two points under the mouth, {@code tools/skins/features.py fangs}). The
 * same two steps ({@link #pale}, {@link #marked}) dress an afflicted {@code Wearer} in Commons' folk renderer, so a
 * vampire townsperson and a vampire player are drawn by the one engine.
 * The look itself is untouched; the Dawn draught brings the old colours straight back. A player wearing the account's
 * own skin has no tones to pale, and shows nothing.
 */
public final class VampireLook implements SleeperSkins.Restyle {
    /** The kit's eye colour the irises take. */
    static final String RED = "red";
    /** The fangs: a white layer over the face, tinted the colour of the eye's white. */
    public static final String FANGS = "exile_core:textures/entity/sleeper/fangs.png";
    static final int FANG_TINT = 0xF0F0EA;
    /** Looks kept before the caches start over. */
    private static final int MOST = 256;
    private static final Map<Appearance, Appearance> PALE = new HashMap<>();
    private static final Map<Layers, Layers> RED_EYED = new HashMap<>();

    private VampireLook() {}

    public static void init() {
        SleeperSkins.restyle(new VampireLook());
        NeoForge.EVENT_BUS.addListener(VampireLook::conceal);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> BeastSync.forget());
    }

    private static void conceal(RenderPlayerEvent.Pre e) {
        var p = e.getEntity();
        int flags = BeastSync.sight(p.getId());
        var view = net.minecraft.client.Minecraft.getInstance();
        if (flags != 0 && view.player != null && view.player != p && !view.player.isSpectator()
                && ((flags & VampireSight.HIDDEN) != 0 || (flags & VampireSight.MIRRORLESS) != 0
                    && VampireSight.reflective(p.level(), view.gameRenderer.getMainCamera().getPosition(), p.getEyePosition()))) {
            e.setCanceled(true);
        }
    }

    @Override
    public Appearance look(AbstractClientPlayer player, LookKit kit, Appearance look) {
        if (!BeastSync.pale(player.getId())) return look;
        if (PALE.size() > MOST) PALE.clear();
        return PALE.computeIfAbsent(look, a -> pale(kit, a));
    }

    @Override
    public Layers body(AbstractClientPlayer player, LookKit kit, Layers layers) {
        if (!BeastSync.pale(player.getId())) return layers;
        if (RED_EYED.size() > MOST) RED_EYED.clear();
        return RED_EYED.computeIfAbsent(layers, l -> marked(kit, l));
    }

    /**
     * The look on the palest tone of its family (the tones naming the same species as its own), with eyes that tone can
     * take: its own when it can, else the tone's first (the irises are painted red over them anyway).
     */
    public static Appearance pale(LookKit kit, Appearance look) {
        LookKit.Tone own = kit.tone(look.tone()).orElse(null);
        if (own == null) return look;
        LookKit.Tone palest = kit.tones().stream().filter(t -> t.species().equals(own.species()))
                .max(Comparator.comparingInt(t -> luma(t.light()))).orElse(own);
        List<LookKit.Swatch> eyes = kit.eyes(palest);
        if (eyes.isEmpty()) return look;
        Appearance pale = look.withTone(palest.id());
        return eyes.stream().anyMatch(s -> s.id().equals(look.eyes())) ? pale : pale.withEyes(eyes.get(0).id());
    }

    /** The body as a vampire's: red irises under everything else laid over it, fangs over everything. */
    public static Layers marked(LookKit kit, Layers body) {
        Layers eyed = redEyes(kit, body);
        if (eyed.over().stream().anyMatch(l -> l.texture().equals(FANGS))) return eyed;
        List<Layers.Layer> over = new ArrayList<>(eyed.over());
        over.add(new Layers.Layer(FANGS, FANG_TINT));
        return new Layers(eyed.base(), over);
    }

    /** The body with the kit's iris painted red, first over it (in place of any iris colour the look had). */
    static Layers redEyes(LookKit kit, Layers body) {
        LookKit.Swatch red = kit.palette(LookKit.EYES).stream().filter(s -> s.id().equals(RED)).findFirst().orElse(null);
        if (red == null || kit.iris().isEmpty()) return body;
        List<Layers.Layer> over = new ArrayList<>(body.over());
        Layers.Layer iris = new Layers.Layer(kit.iris(), red.tint());
        if (!over.isEmpty() && over.get(0).texture().equals(kit.iris())) over.set(0, iris);
        else over.add(0, iris);
        return new Layers(body.base(), over);
    }

    /** How light a colour reads (0xRRGGBB), weighted as the eye sees it. */
    static int luma(int rgb) { return 299 * (rgb >> 16 & 0xFF) + 587 * (rgb >> 8 & 0xFF) + 114 * (rgb & 0xFF); }
}
