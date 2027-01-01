package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.storage.TableShelf;
import com.mojang.serialization.Codec;
import java.util.List;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A workshop's table (docs/workshops.md), the hub every appliance joins: the Chemist's bench is the lab's. One block
 * class for every workshop; the domain names which. Right-click to open its recipe rack (#1157: lit cards can be made
 * now, dimmed ones are one ingredient short; a pick starts the batch); use its {@link #RETORT} (the flask standing on
 * the top) with an empty hand to make the last recipe again (#1842: a part, not a sneak mode). Under the top, from
 * any side, is its shelf ({@link TableShelf#ROUND}, #1863): what the hand holds goes there, an empty hand takes it back.
 */
public final class WorkshopTableBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<WorkshopTableBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("domain").forGetter(WorkshopTableBlock::domain),
            propertiesCodec()).apply(i, WorkshopTableBlock::new));
    static final String RETORT = "retort";
    /** The top, and the retort standing on it (its body and neck, as the model draws them) so it can be pointed at. */
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 14, 16), box(10, 14, 10, 14, 17, 14), box(11, 17, 11, 13, 19, 13));
    private static final List<Part> PARTS = List.of(TableShelf.ROUND.part(), Part.of(RETORT, 10, 14, 10, 14, 19, 14));

    private final String domain;

    public WorkshopTableBlock(String domain, Properties props) {
        super(props);
        this.domain = domain;
    }

    public String domain() { return domain; }

    @Override
    public List<Part> parts(BlockState state) { return PARTS; }

    /** The shelf's line, as the benches show it (#2831). */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        TableShelf.tip(lines, TableShelf.ROUND);
        if (domain.equals("lab") && com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED)
            lines.add(Component.literal("Lab Bench · Use the retort with a sample to examine it. Hold a second sample to experiment."));
    }

    /** Broken: what stood on its shelf drops (#1863). */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof WorkshopTableBlockEntity table) {
            TableShelf.spill(level, pos, table.shelf());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new WorkshopTableBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Workshops.TABLE_BE.get(), WorkshopTableBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof WorkshopTableBlockEntity table) {
            if (TableShelf.use(sp, state, pos, hit.getLocation(), table.shelf())) return InteractionResult.CONSUME;
            if (domain.equals("lab") && com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED
                    && !sp.getMainHandItem().isEmpty() && Part.is(RETORT, state, pos, hit.getLocation()))
                com.cybersicilian.exile_core.matter.LabBench.open(sp,table);
            else if (sp.getMainHandItem().isEmpty() && Part.is(RETORT, state, pos, hit.getLocation())) table.make(sp);
            else table.openRack(sp);
        }
        return InteractionResult.CONSUME;
    }
}
