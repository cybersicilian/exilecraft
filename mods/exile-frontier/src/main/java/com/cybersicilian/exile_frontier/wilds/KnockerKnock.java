package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Knocker's verb (docs/plans/mob-rosters.md): <b>knock</b>. With its target within {@link #SIGHT} blocks and
 * natural stone ({@code #minecraft:base_stone_overworld}) for a roof no more than {@link #ROOF} blocks over the
 * target's head, it stops and raps on the rock: three knocks {@link #GAP} ticks apart, each answered by grit falling
 * from the spot in the roof that will give (the tell, heard and seen). On the third a loose stone drops from that
 * spot: it falls on where the target <em>was</em> at the first knock, so whoever moved is missed. Then it rests
 * {@link #REST} ticks.
 *
 * <p>The stone is a falling cobblestone that never touches the roof block itself: the cave is not dug away, and the
 * stone that lands is the player's to take. A roof the player built (anything but natural stone) cannot be knocked,
 * so propping the roof is an answer, and a raised shield takes the blow. Where mob griefing is off no stone falls.
 * With its hands broken it cannot knock.
 */
final class KnockerKnock extends Goal {
    static final int KNOCKS = 3, GAP = 12, REST = 120, ROOF = 6;
    static final double SIGHT = 12.0;

    private final KnockerEntity knocker;
    private @Nullable BlockPos loose;
    private int knocks, wait, rest;

    KnockerKnock(KnockerEntity knocker) {
        this.knocker = knocker;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** The air block just under the natural stone roof over {@code who}, or null where there is none in reach. */
    static @Nullable BlockPos roofOver(LivingEntity who) {
        Level level = who.level();
        BlockPos.MutableBlockPos at = BlockPos.containing(who.getX(), who.getEyeY(), who.getZ()).mutable();
        for (int up = 1; up <= ROOF; up++) {
            at.move(0, 1, 0);
            BlockState state = level.getBlockState(at);
            if (state.isAir()) continue;
            return up > 1 && state.is(BlockTags.BASE_STONE_OVERWORLD) ? at.below().immutable() : null;
        }
        return null;
    }

    @Override
    public boolean canUse() {
        if (rest > 0) {
            rest -= 2; // canUse runs every other tick
            return false;
        }
        LivingEntity target = knocker.getTarget();
        if (target == null || !target.isAlive() || knocker.broken(LandfallParts.HANDS)) return false;
        if (knocker.distanceTo(target) > SIGHT || !knocker.hasLineOfSight(target)) return false;
        loose = roofOver(target);
        return loose != null;
    }

    @Override
    public boolean canContinueToUse() {
        return loose != null && knocks < KNOCKS && knocker.isAlive() && !knocker.broken(LandfallParts.HANDS);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        knocks = 0;
        wait = 0;
        knocker.getNavigation().stop();
    }

    /** Knocks for a stone at {@code at} from now on. The GameTests' way in. */
    void knockAt(BlockPos at) {
        loose = at;
        knocks = 0;
        wait = 0;
    }

    @Override
    public void tick() {
        if (loose == null) return;
        knocker.getNavigation().stop();
        knocker.face(Vec3.atCenterOf(loose));
        if (wait > 0) {
            wait--;
            return;
        }
        knocks++;
        wait = GAP;
        knocker.tell();
        knocker.playSound(SoundEvents.STONE_HIT, 1.6F, 0.6F + 0.15F * knocks);
        Level level = knocker.level();
        BlockState roof = level.getBlockState(loose.above());
        if (!roof.isAir()) {
            knocker.puff(new BlockParticleOption(ParticleTypes.FALLING_DUST, roof), Vec3.atCenterOf(loose), 6 * knocks, 0.3);
        }
        level.playSound(null, loose, SoundEvents.STONE_HIT, SoundSource.HOSTILE, 1.0F, 0.5F);
        if (knocks >= KNOCKS) drop();
    }

    /** The stone lets go. */
    void drop() {
        if (loose == null) return;
        Level level = knocker.level();
        knocker.act();
        if (level.getBlockState(loose).isAir() && EventHooks.canEntityGrief(level, knocker)) {
            FallingBlockEntity stone = FallingBlockEntity.fall(level, loose, Blocks.COBBLESTONE.defaultBlockState());
            float blow = (float) knocker.getAttributeValue(Attributes.ATTACK_DAMAGE);
            stone.setHurtsEntities(blow * 0.5F, Math.round(blow * 2.0F));
            level.playSound(null, loose, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 1.2F, 0.7F);
        }
        loose = null;
        rest = REST;
    }

    @Override
    public void stop() {
        loose = null;
        if (rest <= 0) rest = REST / 2; // put off its knock: it tries again sooner
    }

    /** GameTests: how many times it has knocked this time. */
    int knocked() {
        return knocks;
    }
}
