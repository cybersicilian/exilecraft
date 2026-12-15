package com.cybersicilian.exile_frontier.wardens;

import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

/**
 * The Doorward's verb (#3486): <b>bar</b>. It keeps its post and does not chase. When its target comes within
 * {@link #REACH} blocks its plates grind shut for {@link #GRIND} ticks (the tell), during which it stands braced and
 * does not turn, and then it slams: everyone within reach and within {@link #ARC} degrees of its front takes its
 * whole blow and is thrown back from the door.
 *
 * <p>Its front turns blows ({@link WardenEntity#turns}) and it comes round slowly, so the answer is behind it: step
 * round while it is braced, or let a partner hold its eye, and break the cell on its back or pull it out
 * ({@link WardenWakes#pull}). Without the cell it is cold for good.
 */
final class DoorwardBar extends Goal {
    static final int GRIND = 25, COOLDOWN = 50;
    static final double REACH = 3.5, ARC = 60.0, SHOVE = 1.2;

    private final WardenEntity ward;
    private int grind, cooldown;
    private boolean over = true;

    DoorwardBar(WardenEntity ward) {
        this.ward = ward;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = ward.getTarget();
        return target != null && target.isAlive() && ward.distanceTo(target) <= REACH;
    }

    @Override
    public boolean canContinueToUse() {
        return !over && ward.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        brace();
    }

    /** Its plates begin to grind shut: the start of a slam. Also the GameTests' way in. */
    void brace() {
        grind = GRIND;
        over = false;
        ward.getNavigation().stop();
        ward.brace(true);
        ward.tell();
        ward.playSound(SoundEvents.PISTON_CONTRACT, 2.0F, 0.5F);
    }

    @Override
    public void tick() {
        if (ward.still()) {
            over = true;
            return;
        }
        if (grind == GRIND / 2) ward.playSound(SoundEvents.IRON_DOOR_CLOSE, 2.0F, 0.5F);
        if (--grind > 0) return;
        slam();
        over = true;
        cooldown = COOLDOWN;
    }

    /** The slam falls on everyone before it. How many it struck. */
    int slam() {
        ward.act();
        ward.brace(false);
        ward.playSound(SoundEvents.ANVIL_LAND, 1.5F, 0.5F);
        ward.puff(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CUT_COPPER.defaultBlockState()),
                ward.position().add(0.0, 0.2, 0.0), 20, 1.0);
        int struck = 0;
        for (Player p : ward.playersNear(ward.position(), REACH, 2.5)) {
            if (!ward.inFront(p.position(), ARC) || !ward.strike(p, 1.0F)) continue;
            struck++;
            p.knockback(SHOVE, ward.getX() - p.getX(), ward.getZ() - p.getZ());
            p.hurtMarked = true;
        }
        return struck;
    }

    @Override
    public void stop() {
        over = true;
        ward.brace(false);
    }

    /** GameTests: whether its plates are still grinding, and whether the slam has fallen. */
    boolean grinding() {
        return !over && grind > 0;
    }

    boolean over() {
        return over;
    }
}
