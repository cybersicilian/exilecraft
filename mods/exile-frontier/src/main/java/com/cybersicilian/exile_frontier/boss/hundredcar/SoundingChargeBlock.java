package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.strike.StrikeGround;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Sounding Charge (docs/bosses/30-hundredcar.md § Summon and arena, #3078): a steel can packed with a fluix
 * sounder crystal and black powder. Set it on the ground and strike it (a blow, not a use): it thumps, the ground
 * answers, and the Hundredcar comes up 40 blocks off. The can goes into the fight: if the train leaves with nobody
 * in its leash it lies on the ground again, whole; a kill spends it.
 *
 * <p>No text. It is refused with a why-mark: by day ({@link Why#TIME}); under a roof, on ground the train cannot swim,
 * or within {@link #CLEAR} blocks of a claim or a town ({@link Why#PLACE}); while a Hundredcar is already up near it
 * ({@link Why#BUSY}).
 */
public class SoundingChargeBlock extends Block {
    public static final MapCodec<SoundingChargeBlock> CODEC = simpleCodec(SoundingChargeBlock::new);
    /** Blocks it keeps from any claim or town, and how far apart the ground is asked. */
    static final int CLEAR = 128, ASK_EVERY = 32;
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 12.0, 12.0);

    public SoundingChargeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** Why the charge at {@code pos} will not sound now, or null when it will. */
    static Why refused(ServerLevel level, BlockPos pos) {
        if (!level.dimensionType().hasSkyLight() || !level.isNight()) return Why.TIME;
        if (!level.canSeeSky(pos.above()) || !level.getBlockState(pos.below()).is(HundredcarEntity.SWIMS)) return Why.PLACE;
        if (!level.getEntitiesOfClass(HundredcarEntity.class, new AABB(pos).inflate(HundredcarEntity.LEASH * 2.0)).isEmpty()) {
            return Why.BUSY;
        }
        for (int dx = -CLEAR; dx <= CLEAR; dx += ASK_EVERY) {
            for (int dz = -CLEAR; dz <= CLEAR; dz += ASK_EVERY) {
                if (dx * dx + dz * dz > CLEAR * CLEAR) continue;
                BlockPos at = pos.offset(dx, 0, dz);
                if (level.hasChunkAt(at) && StrikeGround.at(level, at).isPresent()) return Why.PLACE;
            }
        }
        return null;
    }

    /** Struck: it sounds, and the can goes into the fight. */
    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server)) return;
        Why why = refused(server, pos);
        if (why != null) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, pos, why);
            return;
        }
        if (HundredcarEntity.call(server, pos) != null) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}
