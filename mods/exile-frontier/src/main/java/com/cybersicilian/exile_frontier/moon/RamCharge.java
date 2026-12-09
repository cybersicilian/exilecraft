package com.cybersicilian.exile_frontier.moon;

import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The Moonram's verb (#2654): <b>launch</b>. It paws the dust with its head lowered for {@link #LOWER} ticks (the
 * tell; its line is fixed when it lowers its head), then charges straight along that line at {@link #SPEED} blocks a
 * tick for up to {@link #RUN} blocks. Whoever it meets is butted and thrown {@link #LAUNCH} times as far as an
 * ordinary blow, in a slow arc; with its horns broken it is an ordinary blow. A wall or a hit ends the charge.
 */
final class RamCharge extends Goal {
    static final int LOWER = 20, COOLDOWN = 80;
    static final double MIN = 4.0, MAX = 14.0, SPEED = 0.7, RUN = 12.0, LAUNCH = 3.0;
    /** An ordinary blow's throw, and the lift it gets. */
    private static final double THROW = 0.8, LIFT = 0.45;

    private final RamEntity ram;
    private int lower, cooldown;
    private boolean charging, over;
    private Vec3 dir = Vec3.ZERO, from = Vec3.ZERO;

    RamCharge(RamEntity ram) {
        this.ram = ram;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = ram.getTarget();
        if (target == null || !target.isAlive() || !ram.onGround()) return false;
        double d = ram.distanceTo(target);
        return d >= MIN && d <= MAX && ram.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return !over && ram.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = ram.getTarget();
        if (target != null) aim(target.position());
    }

    /** Lowers its head along the line to {@code at}: the start of a charge. Also the GameTests' way in. */
    void aim(Vec3 at) {
        Vec3 flat = new Vec3(at.x - ram.getX(), 0.0, at.z - ram.getZ());
        dir = flat.lengthSqr() < 1.0E-4 ? ram.getLookAngle().multiply(1.0, 0.0, 1.0).normalize() : flat.normalize();
        lower = LOWER;
        charging = over = false;
        ram.getNavigation().stop();
        ram.tell();
        ram.playSound(SoundEvents.GOAT_PREPARE_RAM, 1.2F, 0.7F);
    }

    @Override
    public void tick() {
        if (!charging) {
            ram.face(ram.position().add(dir.scale(4.0)));
            if (ram.level() instanceof ServerLevel level && lower % 5 == 0) {
                level.sendParticles(dust(), ram.getX(), ram.getY() + 0.1, ram.getZ(), 6, 0.4, 0.05, 0.4, 0.03);
            }
            if (--lower <= 0) {
                charging = true;
                from = ram.position();
                ram.act();
                ram.playSound(SoundEvents.GOAT_RAM_IMPACT, 0.6F, 0.6F);
            }
            return;
        }
        ram.face(ram.position().add(dir.scale(4.0)));
        ram.setDeltaMovement(dir.x * SPEED, ram.getDeltaMovement().y, dir.z * SPEED);
        ram.hasImpulse = true;
        for (Player p : ram.level().getEntitiesOfClass(Player.class, ram.getBoundingBox().inflate(0.4),
                p -> p.isAlive() && !p.isSpectator())) {
            butt(p);
            over = true;
        }
        if (ram.horizontalCollision || ram.position().distanceTo(from) >= RUN) over = true;
    }

    /** The butt: its blow, then the throw along its line, {@link #LAUNCH} times as far unless its horns are broken. */
    void butt(LivingEntity victim) {
        if (!ram.strike(victim, 1.0F)) return;
        double scale = ram.broken(MoonParts.HORNS) ? 1.0 : LAUNCH;
        victim.setDeltaMovement(dir.x * THROW * scale, LIFT * Math.sqrt(scale), dir.z * THROW * scale);
        victim.hasImpulse = true;
        victim.hurtMarked = true;
        ram.playSound(SoundEvents.GOAT_RAM_IMPACT, 1.4F, 0.8F);
    }

    private static BlockParticleOption dust() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState());
    }

    @Override
    public void stop() {
        charging = false;
        over = true;
        cooldown = COOLDOWN;
        ram.setDeltaMovement(ram.getDeltaMovement().multiply(0.2, 1.0, 0.2));
    }

    /** GameTests: lowered, charging, or done. */
    boolean lowered() {
        return !charging && !over;
    }

    boolean charging() {
        return charging && !over;
    }

    boolean over() {
        return over;
    }
}
