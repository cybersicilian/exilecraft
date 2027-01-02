package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.FlatBonus;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Gunnery's rested shots (#2421). A gunner is <i>rested</i> crouched behind a solid block at chest height, right in
 * front of them, the barrel laid on it.
 * <ul>
 *   <li><b>Rest</b> settles the sights immediately. A second on the support also steadies them.</li>
 *   <li><b>One Shot</b> shortens the hold for an aimed shot at an unaware foe's head.</li>
 * </ul>
 */
public final class GunneryRest {
    public static final String REST = "gunnery.rest", ONE_SHOT = "gunnery.one_shot";
    static final int AIMED = 20;
    private static final String AIMED_TAG = "exile_aimed_shot";

    private GunneryRest() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GunneryRest::onJoin);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, GunneryRest::onIncoming);
    }

    /** Crouched, with a solid block at chest height just in front. */
    public static boolean rested(net.minecraft.world.entity.player.Player p) {
        if (!p.isShiftKeyDown() || !p.onGround()) return false;
        Vec3 ahead = p.getLookAngle().multiply(1, 0, 1);
        if (ahead.lengthSqr() < 1.0E-4) return false;
        Vec3 at = p.position().add(ahead.normalize().scale(0.8)).add(0, p.getEyeHeight() - 0.6, 0);
        BlockPos pos = BlockPos.containing(at);
        return !p.level().getBlockState(pos).getCollisionShape(p.level(), pos).isEmpty();
    }

    /** Whether this gunner's round should fly true (Rest). */
    public static boolean steadied(ServerPlayer p, Projectile shot) {
        return CombatEvents.shotSkill(shot, p) == Skill.GUNNERY && steadied(p);
    }

    public static boolean steadied(ServerPlayer p) {
        return rested(p) && (StillnessPerks.stillTicks(p) >= AIMED || ExileSkills.has(p, REST));
    }

    /** One Shot: a round fired rested and still is marked as aimed. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile shot)
                || !(shot.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p) || !CombatEvents.isWeaponShot(shot)) return;
        if (CombatEvents.shotSkill(shot,p) == Skill.GUNNERY) mark(p,shot);
    }

    public static void mark(ServerPlayer p,net.minecraft.world.entity.Entity shot) {
        if (rested(p) && StillnessPerks.stillTicks(p) >= (ExileSkills.has(p, ONE_SHOT) ? AIMED : 2 * AIMED)) {
            shot.addTag(AIMED_TAG);
        }
    }

    private static void onIncoming(LivingDamageEvent.Pre e) {
        var shot = e.getSource().getDirectEntity();
        if (e.getNewDamage() <= 0 || shot == null || !shot.getTags().contains(AIMED_TAG)
                || !(e.getSource().getEntity() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob foe)
                || !(foe instanceof net.minecraft.world.entity.monster.Enemy) || foe.getTarget() != null || foe.getType().is(Tags.EntityTypes.BOSSES) || foe.isAlliedTo(p)
                || SentinelPerks.ally(p,foe)) return;
        // Project this tick's flight onto the eye, so a fast bullet cannot skip the target between samples.
        Vec3 v = shot.getDeltaMovement();
        Vec3 eye = foe.getEyePosition().subtract(shot.position());
        double fraction = v.lengthSqr() < 1e-8 ? 0 : Math.clamp(eye.dot(v) / v.lengthSqr(), -1, 1);
        double radius = Math.clamp(foe.getBbWidth() * .35, .12, .45)
                + .01 + .1 * FlatBonus.scale(ExileSkills.level(p, Skill.GUNNERY));
        if (eye.subtract(v.scale(fraction)).lengthSqr() > radius * radius) return;
        e.setNewDamage(Math.max(e.getNewDamage(), foe.getHealth() + 1));
    }
}
