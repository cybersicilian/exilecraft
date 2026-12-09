package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Gunnery's hit perks (#2421), on any round that trains Gunnery ({@link CombatEvents#skillFor}: a round in
 * {@code exile_core:projectiles/guns} or a shot with a gun in hand), once its damage has landed:
 * <ul>
 *   <li><b>Point Blank</b>: a shot from within {@link #ARM} blocks staggers: knocked back, its path dropped and slowed
 *       for a moment.</li>
 *   <li><b>Crippling Shot</b>: a round that strikes the lowest {@link #LEG_SHARE} of the body drops it to a crawl.</li>
 * </ul>
 * The rest of the skill (launchers, sights, rests, ammo) waits in perk_status/deferred.json.
 */
public final class GunneryPerks {
    public static final String POINT_BLANK = "gunnery.point_blank", CRIPPLING_SHOT = "gunnery.crippling_shot";
    /** Arm's length, in blocks, shooter to target. */
    static final double ARM = 3.0;
    /** Point Blank: knockback strength, and the stagger's slow (Slowness III for 1 s). */
    static final float STAGGER_PUSH = 0.8F;
    static final int STAGGER_TICKS = 20, STAGGER_LEVEL = 2;
    /** Crippling Shot: the legs are the lowest share of the body; the crawl is Slowness IV for 5 s. */
    static final double LEG_SHARE = 0.3;
    static final int CRAWL_TICKS = 100, CRAWL_LEVEL = 3;

    private GunneryPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GunneryPerks::onHurt);
    }

    /** The player behind a Gunnery shot, or null. */
    private static ServerPlayer gunner(DamageSource source) {
        if (source.getDirectEntity() == null || !(source.getEntity() instanceof ServerPlayer p) || source.getDirectEntity() == p
                || !NicheActs.real(p)) return null;   // NTGL rounds are plain entities: skillFor reads their tag
        return CombatEvents.skillFor(source, p) == Skill.GUNNERY ? p : null;
    }

    private static void onHurt(LivingDamageEvent.Post e) {
        ServerPlayer p = gunner(e.getSource());
        LivingEntity target = e.getEntity();
        if (p == null || target == p || e.getNewDamage() <= 0) return;
        if (ExileSkills.has(p, POINT_BLANK) && p.distanceTo(target) <= ARM) {
            target.knockback(STAGGER_PUSH, p.getX() - target.getX(), p.getZ() - target.getZ());
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STAGGER_TICKS, STAGGER_LEVEL), p);
            if (target instanceof Mob mob) mob.getNavigation().stop();
            if (target.level() instanceof ServerLevel level)
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.6), target.getZ(), 1, 0, 0, 0, 0);
        }
        if (ExileSkills.has(p, CRIPPLING_SHOT) && e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.Entity shot
                && shot.getY() <= target.getY() + LEG_SHARE * target.getBbHeight()) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CRAWL_TICKS, CRAWL_LEVEL), p);
        }
    }
}
