package com.cybersicilian.exile_core.spellcraft.deck;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The caster stood in at another point for one card (#2398): a card set off by a Trigger, Timer or Expiry goes off
 * from where the carrier reached, not from the caster, when its mod casts from the caster's eyes and look (Iron's spells
 * that fly nowhere: a cone, a burst, a summon). The caster is moved there, eyes at the point and looking along its
 * heading, for the length of the cast, then put back; nothing is sent to clients between. A spell that moved the caster
 * itself (a blink) keeps them where it put them.
 */
record StandIn(Vec3 pos, float xRot, float yRot, float headRot, Vec3 stood) {

    /** Both sources use the player's look for Fan and spread. Only a remote cast may need a move. */
    static StandIn forCast(ServerPlayer p, Origin at, CardSource source) {
        Vec3 d = at.dir();
        if (at.atCaster() ? d.distanceToSqr(p.getLookAngle()) < 1.0E-10 : source.placesItself()) return null;
        Vec3 stood = at.atCaster() ? null : at.pos().subtract(0, p.getEyeHeight(), 0);
        StandIn back = new StandIn(p.position(), p.getXRot(), p.getYRot(), p.getYHeadRot(), stood);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance()));
        if (stood != null) p.setPos(stood);
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
        return back;
    }

    /** Puts {@code p} back as it stood, unless the cast moved it on purpose. */
    void restore(ServerPlayer p) {
        p.setXRot(xRot);
        p.setYRot(yRot);
        p.setYHeadRot(headRot);
        if (stood != null && p.position().distanceToSqr(stood) < 1.0E-4) p.setPos(pos);
    }
}
