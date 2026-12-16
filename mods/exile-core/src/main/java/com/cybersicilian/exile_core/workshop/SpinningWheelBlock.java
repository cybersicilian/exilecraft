package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.HandStationBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The spinning wheel (#2909): the textile room's tier 3 part beside the sewing kit and the drying rack
 * ({@code exile_core:workshop/textile/wheel}, station_ladders/textile.json), and a verb of its own: wool used on it is
 * spun into yarn, three string a wool, which is what the power loom (tier 4) weaves back into cloth. Four string make a
 * wool there, so spinning and weaving never make wool from nothing.
 */
public final class SpinningWheelBlock extends HandStationBlock {
    public static final MapCodec<SpinningWheelBlock> CODEC = simpleCodec(SpinningWheelBlock::new);
    /** String spun from one wool. */
    static final int YARN = 3;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 4, 14, 4, 12), Block.box(6, 4, 3, 10, 15, 13),
            Block.box(10.5, 4, 8.5, 12.5, 14, 10.5), Block.box(2.5, 4, 7, 5, 10.25, 9));
    /** The wheel: each handful of wool spins it. */
    public static final int WHEEL = 0;

    public SpinningWheelBlock(Properties props) {
        super(SHAPE, 1, () -> Workshops.SPINNING_WHEEL_BE.get(), props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!held.is(ItemTags.WOOL)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        FixtureBlockEntity.pulse(level, pos, WHEEL);
        Vec3 fibre = Turned.spot(pos, state, 4, 9.5, 8);
        ((ServerLevel) level).sendParticles(new ItemParticleOption(ParticleTypes.ITEM, held.copyWithCount(1)), fibre.x, fibre.y, fibre.z,
                4, 0.08, 0.05, 0.08, 0.02);
        held.consume(1, player);
        player.getInventory().placeItemBackInInventory(new ItemStack(Items.STRING, YARN));
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8f, 0.7f);
        level.playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 0.6f, 1.2f);
        return ItemInteractionResult.CONSUME;
    }
}
