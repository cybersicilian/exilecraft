package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Draws a body in its species' build (docs/characters.md, Species bodies): the posed player model's parts are scaled and
 * moved to meet. Armour, clothes, features and what is held follow, since they copy or stand on the parts.
 */
public final class SpeciesBody {
    private static final float HIP = 12, SHOULDER = 2, SPAN = 5;

    private SpeciesBody() {}

    /** The build an entity is drawn in; a human's for anything but a player's character. */
    public static Build of(LivingEntity e) {
        if (!(e instanceof AbstractClientPlayer p) || !p.hasData(Characters.DATA.get())) return Build.HUMAN;
        var d = p.getData(Characters.DATA);
        return LookKitLoader.current().build(d.species(), d.look());
    }

    /** Puts a model posed as a human's in a build: after the pose, before the overlays copy their parts. */
    public static void apply(PlayerModel<?> m, Build b) {
        float neck = b.neck(), hips = b.hips() - HIP, shoulder = b.shoulder() - SHOULDER, span = b.shoulderSpan() / SPAN;
        part(m.head, b.head(), neck);
        part(m.body, b.body(), neck);
        arm(m.rightArm, b, shoulder, span);
        arm(m.leftArm, b, shoulder, span);
        leg(m.rightLeg, b, hips, -b.hipSpan());
        leg(m.leftLeg, b, hips, b.hipSpan());
    }

    private static void arm(ModelPart p, Build b, float down, float span) {
        part(p, b.arms(), down);
        p.x *= span;
        p.z *= span;
    }

    private static void leg(ModelPart p, Build b, float down, float x) {
        part(p, b.legs(), down);
        p.x = x;
        p.z *= b.body().y();   // crouched, the legs stand back under the bent body's end
    }

    private static void part(ModelPart p, Build.Scale s, float down) {
        p.xScale = s.x();
        p.yScale = s.y();
        p.zScale = s.z();
        p.y += down;
    }
}
