package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.MobLevels;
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
 *   <li><b>Rest</b>: a rested gunner's rounds fly true (no stray, {@code combat/RangedAim} asks).</li>
 *   <li><b>One Shot</b>: a round fired rested, after a second held still, kills outright a foe that hasn't marked
 *       anyone and is below your Gunnery level (never a boss).</li>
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
        return CombatEvents.shotSkill(shot, p) == Skill.GUNNERY && ExileSkills.has(p, REST) && rested(p);
    }

    /** One Shot: a round fired rested and still is marked as aimed. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile shot)
                || !(shot.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p) || !CombatEvents.isWeaponShot(shot)) return;
        if (CombatEvents.shotSkill(shot,p) == Skill.GUNNERY) mark(p,shot);
    }

    public static void mark(ServerPlayer p,net.minecraft.world.entity.Entity shot) {
        if (rested(p) && StillnessPerks.stillTicks(p) >= AIMED && ExileSkills.has(p, ONE_SHOT)) {
            shot.addTag(AIMED_TAG);
        }
    }

    private static void onIncoming(LivingDamageEvent.Pre e) {
        var shot = e.getSource().getDirectEntity();
        if (e.getNewDamage() <= 0 || shot == null || !shot.getTags().contains(AIMED_TAG)
                || !(e.getSource().getEntity() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob foe)
                || foe.getTarget() != null || foe.getType().is(Tags.EntityTypes.BOSSES) || foe.isAlliedTo(p)
                || SentinelPerks.ally(p,foe)) return;
        if (MobLevels.of(foe, p, Skill.GUNNERY) >= com.cybersicilian.exile.rules.Scaling.levelOfSkill(ExileSkills.level(p, Skill.GUNNERY))) return;
        e.setNewDamage(Math.max(e.getNewDamage(), foe.getHealth() + 1));
    }
}
