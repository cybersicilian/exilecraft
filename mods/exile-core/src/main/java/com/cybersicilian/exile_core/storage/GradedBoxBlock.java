package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * An item store whose model shows its grade (#3436, docs/plans/graded-storage-and-hearths.md § 1): the wooden crate,
 * and under it the pack's chest and barrel; the basket, the hide sack and the bound chest too (#3441). The grade is a block state ({@link #GRADE}) so each grade's fittings are
 * a model, set from the item when it is placed and from the block entity when its grade changes
 * ({@link StorageBoxBlockEntity#setGrade}). Slots and traits are {@link StorageGrade}'s, by the block entity's grade.
 */
public class GradedBoxBlock extends StorageBoxBlock {
    public static final MapCodec<GradedBoxBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 6).fieldOf("rows").forGetter(StorageBoxBlock::rows),
            Codec.intRange(1, 54).fieldOf("slots").forGetter(StorageBoxBlock::slots),
            Codec.BOOL.optionalFieldOf("carried", false).forGetter(StorageBoxBlock::carried),
            propertiesCodec()).apply(i, GradedBoxBlock::new));

    /** Its grade, a ForgeQuality ordinal (0 Rough .. 4 Masterwork), for the model's fittings. */
    public static final IntegerProperty GRADE = IntegerProperty.create("grade", 0, 4);

    /** A store of {@code rows} rows whose Plain size is {@code slots}. */
    public GradedBoxBlock(int rows, int slots, Properties props) {
        this(rows, slots, false, props);
    }

    /** {@code carried}: picked up with its contents inside at any grade (the hide sack). */
    public GradedBoxBlock(int rows, int slots, boolean carried, Properties props) {
        super(rows, slots, carried, props);
        registerDefaultState(stateDefinition.any().setValue(GRADE, StorageGrade.DEFAULT.ordinal()));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(GRADE); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(GRADE, StorageGrade.of(ctx.getItemInHand()).ordinal());
    }
}
