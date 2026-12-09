package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceView;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block of soil against a wall, boxed in by open trapdoors hugging its open sides, is a window box: Supplementaries'
 * flower box hung on that wall, with the flower or sapling that grew on the soil moved inside it (the box's middle
 * slot), and the trapdoors gone. Any other low plant on the soil goes with the soil; a tall flower goes too, both
 * halves. Soil with soil under it is a bed in the ground, and soil with something solid on it (leaves, a block) is
 * not a box: both stay. 313 boxed soils in the pack's templates (2026-12-02 scan, #1865).
 *
 * <p>Supplementaries 4.1.4's {@code FlowerBoxBlock}: {@code face=wall} hangs it on the block behind its
 * {@code facing}, which points out of the wall; its tile is a three-slot container saved as {@code Items}.
 */
final class Planters implements Motif {
    private static final ResourceLocation FLOWER_BOX =
            ResourceLocation.fromNamespaceAndPath("supplementaries", "flower_box");
    private static final int MIDDLE = 1;

    @Override
    public String id() {
        return "planter";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.getBlock() instanceof TrapDoorBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        if (!state.getValue(TrapDoorBlock.OPEN) || state.getValue(TrapDoorBlock.WATERLOGGED)) {
            return;
        }
        Direction in = state.getValue(TrapDoorBlock.FACING).getOpposite(); // the panel hugs the soil on this side
        BlockPos soil = pos.relative(in);
        BlockState ground = view.at(soil);
        if (ground == null || !isSoil(ground) || view.taken(soil) || !view.isSolid(soil.relative(in))) {
            return; // no soil, or soil with no wall behind it to hang a box on
        }
        BlockState under = view.at(soil.below());
        BlockState top = view.at(soil.above());
        if (under != null && isSoil(under) || top != null && !top.isAir() && !(top.getBlock() instanceof BushBlock)) {
            return;
        }
        Block box = BuiltInRegistries.BLOCK.getOptional(FLOWER_BOX).orElse(null);
        if (box == null) {
            return;
        }
        BlockState placed = PieceView.with(box.defaultBlockState(), "facing", in.getOpposite().getSerializedName());
        placed = PieceView.with(PieceView.with(placed, "face", "wall"), "waterlogged", "false");
        view.put(soil, placed, contents(top));
        if (top != null && !top.isAir()) {
            view.put(soil.above(), Blocks.AIR.defaultBlockState());
            if (top.getBlock() instanceof DoublePlantBlock) {
                view.put(soil.above(2), Blocks.AIR.defaultBlockState());
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) { // every trapdoor boxing the soil in, this one too
            BlockState around = view.at(soil.relative(side));
            if (side != in && around != null && around.getBlock() instanceof TrapDoorBlock
                    && around.getValue(TrapDoorBlock.OPEN)
                    && around.getValue(TrapDoorBlock.FACING) == side) {
                view.put(soil.relative(side), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static boolean isSoil(BlockState state) {
        return state.is(BlockTags.DIRT) || state.getBlock() instanceof FarmBlock;
    }

    /** The box's block-entity data: the plant on the soil in its middle slot if it fits a box; null for none. */
    @Nullable
    private static CompoundTag contents(@Nullable BlockState plant) {
        if (plant == null || !(plant.is(BlockTags.SMALL_FLOWERS) || plant.is(BlockTags.SAPLINGS))) {
            return null;
        }
        Item item = plant.getBlock().asItem();
        if (item == Items.AIR) {
            return null;
        }
        CompoundTag slot = new CompoundTag();
        slot.putByte("Slot", (byte) MIDDLE);
        slot.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
        slot.putInt("count", 1);
        ListTag items = new ListTag();
        items.add(slot);
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        return tag;
    }
}
