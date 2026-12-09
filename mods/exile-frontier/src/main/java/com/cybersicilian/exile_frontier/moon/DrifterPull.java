package com.cybersicilian.exile_frontier.moon;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Tidewraith's verb (#2654): <b>pull</b>. It circles its target slowly at {@link #ORBIT} blocks. Every so often it
 * gathers for {@link #GATHER} ticks (the tell: dust streams in toward it from {@link #RANGE} out, and it groans), then
 * pulls for {@link #PULL} ticks: everyone within {@link #RANGE} is dragged toward it, {@link #DRAG} a tick, and off any
 * ledge between. Its touch stings once a second. With its fins broken it circles at half speed.
 */
final class DrifterPull extends Goal {
    static final int GATHER = 30, PULL = 40, REST = 40, STING_EVERY = 20;
    static final double ORBIT = 4.0, RANGE = 5.0, DRAG = 0.09, STING = 1.3;
    private static final double TURN = Math.toRadians(3.0);

    private enum Phase { REST, GATHER, PULL }

    private final DrifterEntity wraith;
    private Phase phase = Phase.REST;
    private int ticks, sting;
    private double angle;

    DrifterPull(DrifterEntity wraith) {
        this.wraith = wraith;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = wraith.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = wraith.getTarget();
        if (target != null) angle = Math.atan2(wraith.getZ() - target.getZ(), wraith.getX() - target.getX());
        phase = Phase.REST;
        ticks = REST;
    }

    @Override
    public void tick() {
        LivingEntity target = wraith.getTarget();
        if (target != null) circle(target);
        if (wraith.level() instanceof ServerLevel level) {
            if (phase == Phase.GATHER) gatherTell(level);
            if (phase == Phase.PULL) drag(level);
            if (++sting >= STING_EVERY) {
                sting = 0;
                for (Player p : near(level, STING)) wraith.strike(p, 1.0F);
            }
        }
        if (--ticks > 0) return;
        switch (phase) {
            case REST -> gather();
            case GATHER -> {
                phase = Phase.PULL;
                ticks = PULL;
                wraith.act();
            }
            case PULL -> {
                phase = Phase.REST;
                ticks = REST;
            }
        }
    }

    /** The tell: it gathers for {@link #GATHER} ticks before it pulls. */
    void gather() {
        phase = Phase.GATHER;
        ticks = GATHER;
        wraith.tell();
        wraith.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 0.8F, 0.5F);
    }

    private void circle(LivingEntity target) {
        angle += TURN * wraith.drift();
        double x = target.getX() + Math.cos(angle) * ORBIT, z = target.getZ() + Math.sin(angle) * ORBIT;
        wraith.getMoveControl().setWantedPosition(x, target.getY() + 1.5, z, wraith.drift());
        wraith.face(target.getEyePosition());
    }

    private void gatherTell(ServerLevel level) {
        for (int i = 0; i < 6; i++) {
            double a = wraith.getRandom().nextDouble() * Math.PI * 2.0;
            double x = wraith.getX() + Math.cos(a) * RANGE, z = wraith.getZ() + Math.sin(a) * RANGE;
            Vec3 in = wraith.position().subtract(x, wraith.getY(), z).normalize();
            // Count 0: the offsets are the particle's motion, so the dust streams in toward it.
            level.sendParticles(ParticleTypes.WHITE_ASH, x, wraith.getY() + 0.5, z, 0, in.x, 0.0, in.z, 0.4);
        }
    }

    /** One tick of the pull: everyone in range drawn {@link #DRAG} toward it. The players it moved. */
    List<Player> drag(ServerLevel level) {
        List<Player> moved = new ArrayList<>();
        for (Player p : near(level, RANGE)) {
            Vec3 in = wraith.position().subtract(p.position()).multiply(1.0, 0.0, 1.0);
            if (in.lengthSqr() < 0.25) continue;
            Vec3 pull = in.normalize().scale(DRAG);
            p.push(pull.x, 0.0, pull.z);
            p.hurtMarked = true;
            moved.add(p);
        }
        return moved;
    }

    private List<Player> near(ServerLevel level, double r) {
        return level.getEntitiesOfClass(Player.class, wraith.getBoundingBox().inflate(r),
                p -> p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable && p.distanceTo(wraith) <= r);
    }

    @Override
    public void stop() {
        phase = Phase.REST;
        ticks = REST;
    }

    /** GameTests: whether it is gathering or pulling now. */
    boolean gathering() {
        return phase == Phase.GATHER;
    }

    boolean pulling() {
        return phase == Phase.PULL;
    }
}
