package com.cybersicilian.exile_core.food.kitchen;

import net.minecraft.world.phys.shapes.Shapes;
import java.util.List;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.storage.TableShelf;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.food.ExileFood;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Cook's Table, the kitchen's hub (food tab: Building a kitchen). It reads every appliance that touches it or
 * touches one that does. Use the cutting board to cook the last dish again; use the rest of the table to open the
 * recipe rack (for choosing: a pick cooks the dish). The knife works while a dish cooks, and the dish lies on the board.
 * The plate on the top's front edge opens the kitchen's machine panel ({@link KitchenPanel}, #2556). Under the top, on
 * the front, is its shelf ({@link TableShelf#FRONT}, #1863): what the hand holds goes there, an empty hand takes it back.
 */
public final class CooksTableBlock extends FacingEntityBlock implements Part.Parted {
    public static final MapCodec<CooksTableBlock> CODEC = simpleCodec(CooksTableBlock::new);

    /** The kitchen's plate, on the front edge of the top (#2556). */
    public static final String PLATE = "plate";
    private static final List<Part> PARTS = List.of(TableShelf.FRONT.part(), Part.of("board", 5, 14, 3, 14, 15, 12),
            Part.of(PLATE, 5, 11, 0, 11, 15, 1));

    public CooksTableBlock(Properties props) {
        super(Shapes.or(box(0, 11, 0, 16, 15, 16), box(1, 0, 1, 15, 11, 15)), props);
    }

    @Override
    public List<Part> parts(BlockState state) { return PARTS; }

    /** The shelf's line, as the benches show it (#2831). */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        TableShelf.tip(lines, TableShelf.FRONT);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CooksTableBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ExileFood.COOKS_TABLE_BE.get(), CooksTableBlockEntity::serverTick);
    }

    /** Broken: what stood on its shelf drops (#1863). */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CooksTableBlockEntity table) {
            TableShelf.spill(level, pos, table.shelf());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof CooksTableBlockEntity table) {
            if (TableShelf.use(sp, state, pos, hit.getLocation(), table.shelf())) return InteractionResult.CONSUME;
            if (Part.is(PLATE, state, pos, hit.getLocation())) com.cybersicilian.exile_core.multiblock.panel.MachinePanels.open(sp, pos);
            else if (Part.is("board", state, pos, hit.getLocation())) table.cook(sp);
            else table.openRack(sp);
        }
        return InteractionResult.CONSUME;
    }
}
