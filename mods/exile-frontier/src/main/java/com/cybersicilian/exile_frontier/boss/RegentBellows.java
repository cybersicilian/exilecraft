package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Slag Regent's Bellows Breath (docs/bosses/07-slag-regent.md, #3095), phase one's answer to anyone standing before
 * it: its furnace door swings open and it wheezes for {@link #TELL} ticks, embers rising from the floor inside a cone
 * marked before it, then it blows fire down the cone: 60 degrees wide, {@link #REACH} blocks long. Anyone in it is burned
 * and set alight; beside it or behind it nothing reaches. It stands through the whole breath, a window to hit it from the
 * side. Once it is tapped the tap hole is its door, and the breath ends.
 */
final class RegentBellows {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final String CLIP = "bellows";
    /** Ticks from the cue to the blast (the clip's mark, boss_drafts/slag_regent_plan07.py), and the clip's length. */
    static final int TELL = 24;
    static final int LENGTH = 44;
    /** The fire is still in the cone this long after the blast: whoever walks into it then is burned too. */
    private static final int LINGER = 10;
    private static final int PERIOD = 160;
    static final double REACH = 8.0;
    static final double HALF_ANGLE = 30.0;
    /** Its damage as a share of the slam's (the plan's 30% against the slam's 35%). */
    static final float SHARE = 30.0F / 35.0F;
    private static final float BURN_SECONDS = 3.0F;

    private final SlagRegentEntity regent;
    private int timer;
    private long startedAt = Long.MIN_VALUE / 2;

    RegentBellows(SlagRegentEntity regent) {
        this.regent = regent;
    }

    /** Whether the breath is playing (its other moves hold off). */
    boolean busy(long now) {
        return now - startedAt < LENGTH;
    }

    /** Makes the next breath due now, for a test. */
    void due() {
        timer = PERIOD;
    }

    /** Server, each tick of phase one: once it is due, it breathes as soon as its target stands within the cone's reach. */
    void tick(ServerLevel level, LivingEntity target) {
        if (busy(level.getGameTime()) || ++timer < PERIOD) return;
        timer = PERIOD;
        double d = Math.hypot(target.getX() - regent.getX(), target.getZ() - regent.getZ());
        if (d <= REACH - 1.0 && Math.abs(target.getY() - regent.getY()) < 3.0 && start(level, target)) timer = 0;
    }

    /** Turns on {@code target} and opens its door, unless it is busy, guttering, fallen, or the director has no room. */
    boolean start(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (busy(now) || regent.windingUp() || regent.revealing() || regent.stands() || regent.gait().prone()) return false;
        if (!regent.director.admit(null, now, TELL)) return false;
        float yaw = (float) (Mth.atan2(target.getZ() - regent.getZ(), target.getX() - regent.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        regent.setYBodyRot(yaw);
        regent.setYRot(yaw);
        regent.setYHeadRot(yaw);
        GroundArc cone = new GroundArc(regent.position(), yaw, 0.0, REACH, HALF_ANGLE, FX.get("slagfire"));
        Set<UUID> burned = new HashSet<>();
        startedAt = now;
        regent.cue(SlagRegentEntity.BELLOWS_CUE);
        regent.playSound(SoundEvents.BLAZE_AMBIENT, 3.0F, 0.35F); // the wheeze
        regent.windup(TELL, cone, () -> blast(level, cone, burned, true));
        regent.windup(TELL + LINGER, () -> blast(level, cone, burned, false));
        regent.windup(LENGTH, () -> {}); // it stands until its door has shut
        return true;
    }

    /** Fire down the cone: everyone in it who has not been burned by this breath is, once. */
    private void blast(ServerLevel level, GroundArc cone, Set<UUID> burned, boolean first) {
        if (regent.stands()) return; // guttered with its door open: no breath to blow
        Vec3 at = cone.centre();
        if (first) {
            regent.playSound(SoundEvents.BLAZE_SHOOT, 3.0F, 0.4F);
            regent.playSound(SoundEvents.FIRECHARGE_USE, 3.0F, 0.5F);
            BossImpact.shake(level, at, 14.0, 0.3F, 12);
        }
        for (int i = 0; i < (first ? 40 : 16); i++) { // the breath itself: fire thrown out along the cone from its chest
            Vec3 way = Vec3.directionFromRotation(0.0F,
                    cone.yaw() + (float) ((regent.getRandom().nextDouble() * 2.0 - 1.0) * HALF_ANGLE));
            double speed = 0.5 + regent.getRandom().nextDouble() * 0.5;
            level.sendParticles(FX.get("slagfire"), at.x + way.x, at.y + 1.6, at.z + way.z, 0, way.x, -0.08, way.z, speed);
        }
        float damage = (float) regent.getAttributeValue(Attributes.ATTACK_DAMAGE) * SHARE;
        AABB box = new AABB(at, at).inflate(REACH, 3.0, REACH);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != regent && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && cone.contains(e.position()))) {
            if (!burned.add(e.getUUID())) continue;
            if (e.hurt(BossDamage.blow(regent, "slag_regent_bellows"), damage)) e.igniteForSeconds(BURN_SECONDS);
        }
    }
}
