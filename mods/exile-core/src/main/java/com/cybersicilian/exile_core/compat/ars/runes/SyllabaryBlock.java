package com.cybersicilian.exile_core.compat.ars.runes;

import net.minecraft.core.*;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

final class SyllabaryBlock extends Block implements EntityBlock {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    SyllabaryBlock() {
        super(Properties.ofFullCopy(Blocks.POLISHED_BLACKSTONE).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override protected void onRemove(BlockState state, Level world, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !world.isClientSide && world.getBlockEntity(pos) instanceof Syllabary desk && desk.ink > 0)
            Containers.dropItemStack(world, pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5, new ItemStack(Runes.INK.get(), desk.ink));
        super.onRemove(state, world, pos, next, moving);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Syllabary(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != Runes.DESK_TYPE.get()) return null;
        return (world, pos, block, entity) -> {
            if (entity instanceof Syllabary desk && world instanceof ServerLevel server) desk.tick(server);
        };
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Syllabary desk)
            interact(p, desk, ItemStack.EMPTY);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Syllabary desk)
            interact(p, desk, stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void interact(ServerPlayer p, Syllabary desk, ItemStack stack) {
        if (!p.mayBuild() || p.isSpectator()) return;
        if (desk.owner == null) {
            desk.owner = p.getUUID();
            desk.setChanged();
        }
        if (!desk.owner.equals(p.getUUID())) {
            Cue.read(p, List.of(Component.literal("This Syllabary belongs to another writer.")));
            return;
        }
        if (stack.is(Runes.INK.get())) {
            int amount = Math.min(stack.getCount(), 64 - desk.ink);
            desk.ink += amount;
            if (!p.isCreative()) stack.shrink(amount);
        } else if (stack.is(Items.AMETHYST_SHARD)) {
            if (desk.tier < 2) {
                desk.tier++;
                if (!p.isCreative()) stack.shrink(1);
            }
        } else if (stack.is(Items.PAPER) && desk.revision != null) {
            if (!p.isCreative()) stack.shrink(1);
            p.getInventory().placeItemBackInInventory(desk.copy());
        } else if (stack.isEmpty() && !p.isShiftKeyDown()) {
            SyllabaryPacket.open(p, desk);
            return;
        }
        desk.setChanged();
        Cue.read(p, List.of(Component.literal(desk.status(p.serverLevel())),
            Component.literal(desk.ink + " ink · " + desk.charge + " R"),
            Component.literal(desk.radius() + " m · " + desk.rate() + " R / 10 s")));
    }
}
