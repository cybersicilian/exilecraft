package com.cybersicilian.exile_core.wiring;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An actuated block that has stepped aside (#3388; {@link Actuators}): Terraria's inactive block. Passable and
 * see-through; drawn only for whoever reveals wires (a wrench in hand or the wiring lens, {@link WireReveal}), who can
 * also aim at it. When its wire goes dark it turns back into the block it holds ({@link ActuatedBlockEntity#held}).
 * Should it be destroyed while a ghost (an explosion), it drops that block's item and the actuator.
 */
public final class ActuatedBlock extends BaseEntityBlock {
    public static final MapCodec<ActuatedBlock> CODEC = simpleCodec(ActuatedBlock::new);

    public ActuatedBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ActuatedBlockEntity(pos, state); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ctx instanceof EntityCollisionContext e && e.getEntity() instanceof Player p && WireReveal.reveals(p)
                ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return true; }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1f; }

    /** A wire beside it changed (cut, re-moded, gone dark): settle. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, from, fromPos, moving);
        if (level instanceof ServerLevel sl) Actuators.settle(sl, pos);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>();
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ActuatedBlockEntity ghost
                && !ghost.held().getBlock().asItem().getDefaultInstance().isEmpty()) {
            out.add(new ItemStack(ghost.held().getBlock().asItem()));
        }
        out.add(new ItemStack(Wiring.ACTUATOR.get()));
        return out;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        // turning back into its own block keeps the actuator; anything else (blown up, replaced) takes it out
        if (level instanceof ServerLevel sl && !next.is(this) && level.getBlockEntity(pos) instanceof ActuatedBlockEntity ghost
                && next != ghost.held()) {
            Actuators.get(sl).remove(pos);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof ActuatedBlockEntity ghost ? new ItemStack(ghost.held().getBlock()) : ItemStack.EMPTY;
    }
}
