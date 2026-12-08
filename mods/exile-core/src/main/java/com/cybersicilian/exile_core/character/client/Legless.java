package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.WornMesh;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Bodies that end in a tail instead of legs (docs/characters.md, Species bodies; Ian, 2026-12-04: "Coilkin for example
 * should have slitheries instead of feet"). A look wearing one of {@link #LOWER}, drawn from the waist to the ground by
 * {@code tools/skins/body_parts.py} ({@code tail_coil}, {@code tail_mantle}), has no legs drawn, and so nothing worn on
 * them ({@code WornMesh} skips hidden bones), and no trousers or footwear at all ({@link #bare}: Ian, 2026-12-07, vanity
 * must not draw over the tentacles). Its species takes no leggings and no boots ({@code bare_legs}, {@code bare_feet}),
 * which {@code tools/skins/forms.py} checks.
 */
public final class Legless {
    /** The lower bodies, as the look kit names their shapes' paths; forms.py's LOWER is the same list. */
    static final Set<String> LOWER = Set.of("tail/coil", "tail/mantle");

    private Legless() {}

    /**
     * Whether a look wearing these shapes stands on a tail. A worn shape's id carries its namespace
     * ({@code exile_core:tail/mantle}): the path is what is matched.
     */
    public static boolean of(List<LookKit.Worn> shapes) {
        for (LookKit.Worn w : shapes) if (LOWER.contains(LookBaker.id(w.shape()).getPath())) return true;
        return false;
    }

    /**
     * Whether this entity's body stands on a tail: a player's character, or someone a renderer is drawing in a look
     * ({@link SpeciesBody#drawing}: townsfolk).
     */
    public static boolean of(LivingEntity e) {
        List<LookKit.Worn> drawn = SpeciesBody.shapes(e);
        if (drawn != null) return of(drawn);
        return e instanceof AbstractClientPlayer p && p.hasData(Characters.DATA.get())
                && of(SleeperSkins.shapes(p.getData(Characters.DATA).look()));
    }

    /** Whether a tail-bodied wearer leaves garments of this fit off: trousers and footwear have nothing to go on. */
    public static boolean bare(WornMesh.Fit fit) {
        return fit == WornMesh.Fit.LEGS || fit == WornMesh.Fit.FEET;
    }

    /** Leaves the legs undrawn: after the pose, since the renderer shows every part again before the next. */
    public static void hide(PlayerModel<?> m) {
        m.rightLeg.visible = false;
        m.leftLeg.visible = false;
        m.rightPants.visible = false;
        m.leftPants.visible = false;
    }
}
