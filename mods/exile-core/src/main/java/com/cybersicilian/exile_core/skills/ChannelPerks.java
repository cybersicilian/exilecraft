package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Comparator;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Channeling's perks on a spell's hit (#2421), from any spell system whose harm carries the
 * {@code exile_core:spells} damage tag ({@link SkillEffects#SPELLS}):
 * <ul>
 *   <li><b>Echo</b>: a bolt (a spell that flies: its harm comes by a projectile, not from you) jumps from the foe it
 *       hits to the nearest other hostile within 6 blocks, for half the harm.</li>
 *   <li><b>Warding's Radiance</b>: a bolt that hits a foe mends you and your allies within 4 blocks of it by a heart.</li>
 * </ul>
 */
public final class ChannelPerks {
    public static final String ECHO = "channeling.echo", RADIANCE = "warding.radiance";
    static final double RADIANCE_REACH = 4;
    static final float MEND = 2F;
    static final double JUMP = 6;
    static final float ECHO_SHARE = 0.5F;
    /** Echo's own jump, so it never jumps again. */
    private static boolean echoing;

    private ChannelPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ChannelPerks::onHit);
    }

    private static void onHit(LivingDamageEvent.Post e) {
        DamageSource src = e.getSource();
        if (echoing || !src.is(SkillEffects.SPELLS) || !(src.getEntity() instanceof ServerPlayer p) || src.getDirectEntity() == p
                || src.getDirectEntity() == null || e.getEntity() == p || !NicheActs.real(p)) return;
        LivingEntity from = e.getEntity();
        if (ExileSkills.has(p, RADIANCE)) {
            for (ServerPlayer a : from.level().getEntitiesOfClass(ServerPlayer.class, from.getBoundingBox().inflate(RADIANCE_REACH),
                    o -> o == p || SentinelPerks.ally(p, o))) a.heal(MEND);
        }
        if (!ExileSkills.has(p, ECHO)) return;
        float amount = e.getNewDamage() * ECHO_SHARE;
        if (amount <= 0 || !(from.level() instanceof ServerLevel level)) return;
        LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(JUMP),
                        o -> o != from && o != p && o.isAlive() && o instanceof Enemy && from.hasLineOfSight(o)).stream()
                .min(Comparator.comparingDouble(o -> o.distanceToSqr(from))).orElse(null);
        if (next == null) return;
        Vec3 a = from.getEyePosition(), b = next.getEyePosition();
        for (int i = 1; i < 10; i++) {
            Vec3 at = a.lerp(b, i / 10.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        echoing = true;
        try {
            next.hurt(src, amount);
        } finally {
            echoing = false;
        }
    }
}
