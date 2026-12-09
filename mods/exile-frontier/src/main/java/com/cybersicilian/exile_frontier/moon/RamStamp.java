package com.cybersicilian.exile_frontier.moon;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * The Ringhorn's verb (#2654): <b>stamp a lift</b>. It rears for {@link #REAR} ticks while a ring of cracked dust
 * {@link #RING} blocks round it shows where the stamp reaches (the tell), then stamps: everyone standing in the ring
 * takes the blow and is thrown straight up into a slow fall ({@link #FLOAT} ticks of it), unable to dodge what comes
 * next. Outside the ring is safe. With its horns broken the ring is half as wide.
 */
final class RamStamp extends Goal {
    static final int REAR = 25, FLOAT = 40, COOLDOWN = 100;
    static final double RING = 6.0, LIFT = 1.0;

    private final RamEntity ram;
    private int rear, cooldown;
    private boolean over = true;

    RamStamp(RamEntity ram) {
        this.ram = ram;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** How far the stamp reaches now. */
    double ring() {
        return ram.broken(MoonParts.HORNS) ? RING / 2.0 : RING;
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = ram.getTarget();
        return target != null && target.isAlive() && ram.onGround() && ram.distanceTo(target) <= ring() - 1.0;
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
        rear();
    }

    /** Rears: the start of a stamp. Also the GameTests' way in. */
    void rear() {
        rear = REAR;
        over = false;
        ram.getNavigation().stop();
        ram.tell();
        ram.playSound(SoundEvents.GOAT_SCREAMING_PREPARE_RAM, 1.5F, 0.5F);
    }

    @Override
    public void tick() {
        if (ram.level() instanceof ServerLevel level && rear % 5 == 0) ringTell(level);
        if (--rear > 0) return;
        if (ram.level() instanceof ServerLevel level) stamp(level);
        over = true;
    }

    /** The tell: dust rising from the ring's edge. */
    private void ringTell(ServerLevel level) {
        double r = ring();
        int points = (int) Math.ceil(r * 6.0);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2.0 * i / points;
            level.sendParticles(dust(), ram.getX() + Math.cos(a) * r, ram.getY() + 0.1, ram.getZ() + Math.sin(a) * r,
                    1, 0.05, 0.02, 0.05, 0.01);
        }
    }

    /** The stamp: everyone in the ring and near the ground is struck and lifted. The players it lifted. */
    List<Player> stamp(ServerLevel level) {
        double r = ring();
        List<Player> lifted = new ArrayList<>();
        ram.act();
        ram.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.5F);
        level.sendParticles(dust(), ram.getX(), ram.getY() + 0.1, ram.getZ(), 80, r * 0.5, 0.1, r * 0.5, 0.1);
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(ram.blockPosition()).inflate(r, 2.0, r),
                p -> p.isAlive() && !p.isSpectator())) {
            double dx = p.getX() - ram.getX(), dz = p.getZ() - ram.getZ();
            if (dx * dx + dz * dz > r * r || Math.abs(p.getY() - ram.getY()) > 1.5) continue;
            if (!ram.strike(p, 1.0F)) continue;
            p.setDeltaMovement(p.getDeltaMovement().x * 0.2, LIFT, p.getDeltaMovement().z * 0.2);
            p.hasImpulse = true;
            p.hurtMarked = true;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FLOAT, 0), ram);
            lifted.add(p);
        }
        return lifted;
    }

    private static BlockParticleOption dust() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState());
    }

    @Override
    public void stop() {
        over = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether it is still rearing. */
    boolean rearing() {
        return !over;
    }
}
