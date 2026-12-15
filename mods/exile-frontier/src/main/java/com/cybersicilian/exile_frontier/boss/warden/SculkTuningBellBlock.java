package com.cybersicilian.exile_frontier.boss.warden;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Sculk Tuning Bell (docs/bosses/09-warden.md § Summon and arena; #2292): echo shards and a shrieker hung in the
 * Tolling Ring's bronze, so rung 1 tunes rung 6. Set down in the Hushed City's plaza and rung with an empty hand it
 * tells the Warden the city is yours: the floor before it cracks for 40 ticks and the Warden comes up to argue. Rung
 * anywhere else it gives a dull knock ({@code Cue.no}). While the fight runs it is the arena's centre and cannot be
 * broken, and ringing it is a decoy: the loudest thing in the plaza for 60 ticks, after which its tongue goes dark
 * ({@link #DARK}) until it can ring again.
 */
public class SculkTuningBellBlock extends Block {
    /** 0 at rest; 1 to 4 while the floor cracks, a step every 10 ticks. */
    public static final IntegerProperty CALL = IntegerProperty.create("call", 0, 4);
    public static final BooleanProperty DARK = BooleanProperty.create("dark");

    public SculkTuningBellBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CALL, 0).setValue(DARK, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CALL, DARK);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer ringer)) return InteractionResult.SUCCESS;
        long now = server.getGameTime();
        WardenFight live = WardenFight.ofBell(server, pos);
        if (live != null) {
            if (live.bellRung(server, now)) {
                toll(server, pos);
                server.setBlock(pos, state.setValue(DARK, true), Block.UPDATE_CLIENTS);
                server.scheduleTick(pos, this, 20);
            } else {
                Cue.no(ringer, pos, Why.TIME);
            }
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(CALL) > 0) return InteractionResult.SUCCESS;
        if (!WardenFight.inCity(server, pos)) {
            knock(server, pos);
            Cue.no(ringer, pos, Why.PLACE);
            return InteractionResult.SUCCESS;
        }
        if (LayerFights.of(server).coolingUntil(pos) > now) {
            knock(server, pos);
            Cue.no(ringer, pos, Why.TIME);
            return InteractionResult.SUCCESS;
        }
        toll(server, pos);
        server.setBlock(pos, state.setValue(CALL, 1), Block.UPDATE_CLIENTS);
        server.scheduleTick(pos, this, 10);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int call = state.getValue(CALL);
        if (call > 0) {
            Vec3 spot = WardenFight.emergence(level, pos);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SCULK.defaultBlockState()),
                    spot.x, spot.y + 0.2, spot.z, 30, 1.0, 0.1, 1.0, 0.05);
            level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, spot.x, spot.y + 0.2, spot.z, 12, 1.0, 0.1, 1.0, 0.02);
            level.playSound(null, BlockPos.containing(spot), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 2.0F, 0.6F);
            if (call >= 4) {
                level.setBlock(pos, state.setValue(CALL, 0), Block.UPDATE_CLIENTS);
                if (WardenFight.ofBell(level, pos) == null) WardenFight.summon(level, pos);
            } else {
                level.setBlock(pos, state.setValue(CALL, call + 1), Block.UPDATE_CLIENTS);
                level.scheduleTick(pos, this, 10);
            }
            return;
        }
        if (state.getValue(DARK)) {
            WardenFight live = WardenFight.ofBell(level, pos);
            if (live == null || level.getGameTime() >= live.bellDarkUntil) {
                level.setBlock(pos, state.setValue(DARK, false), Block.UPDATE_CLIENTS);
            } else {
                level.scheduleTick(pos, this, 20);
            }
        }
    }

    private static void toll(ServerLevel level, BlockPos pos) {
        BossSound.play(level, Vec3.atCenterOf(pos), "block.sculk_bell.toll", 4.0F, 1.0F);
        level.sendParticles(WardenFight.TEAL, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20, 0.4, 0.2, 0.4, 0.0);
    }

    /** Not here, or not yet: a dull knock and dust. */
    private static void knock(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.DEEPSLATE_HIT, SoundSource.BLOCKS, 1.0F, 0.5F);
        level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.3, 0.1, 0.3, 0.0);
    }
}
