package com.cybersicilian.exile_wilderness.block.trap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A ram trap (#1878, mechanical): a spring ram that shoves out on a redstone pulse as a piston does, so a temple's piston
 * doors open and its crushers close; the hooked one pulls back what it pushed, as a sticky piston. It works the vanilla
 * piston head and moving block, which take it for their base through {@code mixin.TrapPistonHeadMixin}. A wrench
 * disarms it: the spring is let down and it stays where it stands, out or in, for good. It can't be pushed itself.
 */
public class RamTrapBlock extends PistonBaseBlock {
    public static final MapCodec<PistonBaseBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.fieldOf("sticky").forGetter(b -> ((RamTrapBlock) b).sticky),
            propertiesCodec()).apply(i, RamTrapBlock::new));

    private final boolean sticky;

    public RamTrapBlock(boolean sticky, Properties properties) {
        super(sticky, properties);
        this.sticky = sticky;
        registerDefaultState(defaultBlockState().setValue(Traps.DISARMED, false));
    }

    @Override
    public MapCodec<PistonBaseBlock> codec() {
        return CODEC;
    }

    /** Whether {@code head} is this ram's own head: extended, facing the same way, hooked when the ram is. */
    public boolean fits(BlockState head, BlockState base) {
        return base.getValue(EXTENDED) && base.getValue(FACING) == head.getValue(PistonHeadBlock.FACING)
                && (head.getValue(PistonHeadBlock.TYPE) == PistonType.STICKY) == sticky;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Traps.DISARMED);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return Traps.disarm(stack, state, level, pos, Traps.DISARMS, SoundEvents.IRON_TRAPDOOR_CLOSE);
    }

    // A disarmed ram no longer reads redstone: the three ways a piston checks its signal are passed over.

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!state.getValue(Traps.DISARMED)) {
            super.setPlacedBy(level, pos, state, placer, stack);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        if (!state.getValue(Traps.DISARMED)) {
            super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        if (!state.getValue(Traps.DISARMED)) {
            super.onPlace(state, level, pos, oldState, isMoving);
        }
    }
}
