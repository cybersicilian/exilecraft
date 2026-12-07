package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.Characters;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Bodies that end in a tail instead of legs (docs/characters.md, Species bodies; Ian, 2026-12-04: "Coilkin for example
 * should have slitheries instead of feet"). A look wearing one of {@link #LOWER}, drawn from the waist to the ground by
 * {@code tools/skins/body_parts.py} ({@code tail_coil}, {@code tail_mantle}), has no legs drawn, and so nothing worn on
 * them ({@code WornMesh} skips hidden bones). Its species takes no leggings and no boots ({@code bare_legs},
 * {@code bare_feet}), which {@code tools/skins/forms.py} checks.
 */
public final class Legless {
    /** The lower bodies, as the look kit names their shapes; forms.py's LOWER is the same list. */
    static final Set<String> LOWER = Set.of("tail/coil", "tail/mantle");

    private Legless() {}

    /** Whether a look wearing these shapes stands on a tail. */
    public static boolean of(List<LookKit.Worn> shapes) {
        for (LookKit.Worn w : shapes) if (LOWER.contains(w.shape())) return true;
        return false;
    }

    /** Whether this entity is a character whose body stands on a tail. */
    public static boolean of(LivingEntity e) {
        return e instanceof AbstractClientPlayer p && p.hasData(Characters.DATA.get())
                && of(SleeperSkins.shapes(p.getData(Characters.DATA).look()));
    }

    /** Leaves the legs undrawn: after the pose, since the renderer shows every part again before the next. */
    public static void hide(PlayerModel<?> m) {
        m.rightLeg.visible = false;
        m.leftLeg.visible = false;
        m.rightPants.visible = false;
        m.leftPants.visible = false;
    }
}
