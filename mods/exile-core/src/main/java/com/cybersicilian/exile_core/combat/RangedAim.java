package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.AimSpread;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ArcheryVolleys;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Ranged shots stray by the shooter's skill (Ian, 2026-12-06, after Abiotic Factor): as an arrow, a thrown weapon or a
 * gun's round enters the world, its flight is turned off the aimed line by {@link AimSpread#stray} degrees of the
 * player's Archery, Throwing or Gunnery level ({@link CombatEvents#shotSkill}), in a random direction round the line.
 * Speed is kept. A novice's shots wander up to about six degrees a spread; from level 60 they go true. Runs early, so
 * other join hooks (Rain's volley) see the strayed line. Rain's volley arrows carry their own spread and are left.
 * Standing Still's Steady perk keeps a still shooter's shots true.
 */
public final class RangedAim {
    /** Archery's Hold Breath: a fully drawn shot (vanilla's critical arrow) flies true. */
    public static final String HOLD_BREATH = "archery.hold_breath";

    private RangedAim() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RangedAim::onJoin);
        AimSync.init(modBus);   // the levels the client's crosshair sway reads (#2473)
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile shot)) return;
        if (!(shot.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p) || !CombatEvents.isWeaponShot(shot)
                || shot.getTags().contains(ArcheryVolleys.VOLLEY_TAG)) return;
        if (com.cybersicilian.exile_core.skills.StillnessPerks.steady(p)) return;   // Standing Still's Steady
        if (com.cybersicilian.exile_core.skills.GunneryRest.steadied(p, shot)) return;   // Gunnery's Rest
        if (com.cybersicilian.exile_core.skills.GlidePerks.strafing(p)) return;   // Gliding's Strafe
        if (shot instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow && arrow.isCritArrow()
                && com.cybersicilian.exile_core.skills.ExileSkills.has(p, HOLD_BREATH)) return;   // a full draw, held
        int level = ExileXp.of(p).level(CombatEvents.shotSkill(shot, p));
        double stray = AimSpread.stray(level, p.getRandom().nextGaussian());
        if (stray == 0) return;
        Vec3 v = shot.getDeltaMovement();
        if (v.lengthSqr() < 1.0E-6) return;
        shot.setDeltaMovement(turn(v, Math.toRadians(stray), p.getRandom()));
    }

    /** {@code v} turned by {@code angle} radians off its own line, toward a random side; its length kept (Fan the Hammer's spread too). */
    public static Vec3 turn(Vec3 v, double angle, RandomSource r) {
        double speed = v.length();
        Vec3 dir = v.scale(1 / speed);
        Vec3 side = Math.abs(dir.y) < 0.99 ? dir.cross(new Vec3(0, 1, 0)).normalize() : dir.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 up = side.cross(dir);
        double around = r.nextDouble() * Math.PI * 2;
        Vec3 off = side.scale(Math.cos(around)).add(up.scale(Math.sin(around)));
        return dir.scale(Math.cos(angle)).add(off.scale(Math.sin(angle))).scale(speed);
    }
}
