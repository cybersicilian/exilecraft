package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Cindermoth's verb (docs/plans/mob-rosters.md): <b>smother</b>. It flies to the nearest fire within
 * {@link #SIGHT} blocks (a block of {@code #exile_frontier:moth_fires} that is lit, or has no lit state at all),
 * settles on it and beats its wings against the flame for {@link #BEAT} ticks (the tell: a rattle, and smoke). Then
 * the fire is out: a lit block goes dark, a torch is knocked loose and drops. It ignores the player throughout.
 *
 * <p>One blow fells it, so a fire kept clear of them stays lit; so does a fire they cannot reach (under a roof with
 * no way in). Where mob griefing is off it settles and rattles but puts nothing out.
 */
final class CindermothSmother extends Goal {
    static final int SIGHT = 16, BEAT = 60;
    static final double SETTLE = 1.4;

    private final MothEntity moth;
    private @Nullable BlockPos fire;
    private int beat;

    CindermothSmother(MothEntity moth) {
        this.moth = moth;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Whether {@code state} is a fire it would put out. */
    static boolean burning(BlockState state) {
        return state.is(LandfallFauna.MOTH_FIRES)
                && (!state.hasProperty(BlockStateProperties.LIT) || state.getValue(BlockStateProperties.LIT));
    }

    @Nullable BlockPos nearestFire() {
        Level level = moth.level();
        return LoadedBlockSearch.closest(level, moth.blockPosition(), SIGHT, 8, CindermothSmother::burning).orElse(null);
    }

    @Override
    public boolean canUse() {
        if (moth.getRandom().nextInt(10) != 0) return false;
        fire = nearestFire();
        return fire != null;
    }

    @Override
    public boolean canContinueToUse() {
        return moth.isAlive() && fire != null && moth.level().isLoaded(fire) && burning(moth.level().getBlockState(fire));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        beat = 0;
    }

    /** Makes for {@code at} from now on. The GameTests' way in. */
    void seek(BlockPos at) {
        fire = at;
        beat = 0;
    }

    @Override
    public void tick() {
        if (fire == null) return;
        Vec3 over = Vec3.atCenterOf(fire).add(0.0, 0.6, 0.0);
        moth.flyTo(over, 1.0);
        moth.getLookControl().setLookAt(over);
        if (moth.position().distanceTo(over) > SETTLE) {
            beat = 0;
            return;
        }
        if (beat == 0) {
            moth.tell();
        }
        if (beat % 10 == 0) {
            moth.playSound(SoundEvents.BAT_TAKEOFF, 0.5F, 1.9F);
            moth.puff(ParticleTypes.SMOKE, over, 4, 0.2);
        }
        if (++beat >= BEAT) smother();
    }

    /** Puts {@link #fire} out. */
    void smother() {
        if (fire == null) return;
        Level level = moth.level();
        BlockState state = level.getBlockState(fire);
        moth.act();
        if (burning(state) && EventHooks.canEntityGrief(level, moth)) {
            if (state.hasProperty(BlockStateProperties.LIT)) {
                level.setBlock(fire, state.setValue(BlockStateProperties.LIT, false), 3);
                level.gameEvent(moth, GameEvent.BLOCK_CHANGE, fire);
            } else {
                level.destroyBlock(fire, true, moth);
            }
            level.playSound(null, fire, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
            moth.puff(ParticleTypes.LARGE_SMOKE, Vec3.atCenterOf(fire), 8, 0.25);
        }
        fire = null;
        beat = 0;
    }

    @Override
    public void stop() {
        fire = null;
        beat = 0;
    }

    /** GameTests: whether it is beating at a fire. */
    boolean beating() {
        return beat > 0;
    }
}
