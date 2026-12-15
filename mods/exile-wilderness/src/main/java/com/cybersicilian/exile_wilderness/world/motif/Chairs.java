package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * A lone stair with no arms, drawn up to a table (its open side toward the table, the stair's back away from it), is a
 * chair: Handcrafted's chair of the stairs' wood, facing the table. The table is a Handcrafted table, either one
 * {@link Tables} made from a capped fence post or one the template placed. Stairs anywhere else are steps and stay;
 * so is a stair with another stair of its kind beside it (a bench). Stairs with arms are {@link Seats}'.
 */
final class Chairs implements Motif {
    private static final List<String> CHAIR = List.of("handcrafted:{wood}_chair", "everycomp:hc/{ns}/{wood}_chair",
            "mcwfurnitures:{wood}_chair", "furniture:{wood}_desk_chair");

    @Override
    public String id() {
        return "chair";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.getBlock() instanceof StairBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        if (state.getValue(StairBlock.HALF) != Half.BOTTOM || state.getValue(StairBlock.SHAPE) != StairsShape.STRAIGHT
                || state.getValue(BlockStateProperties.WATERLOGGED) || view.isSolid(pos.above())) {
            return;
        }
        Direction face = state.getValue(StairBlock.FACING).getOpposite(); // the stair's tall side is its backrest
        if (!isTable(table(view, pos.relative(face)))) {
            return;
        }
        for (Direction side : new Direction[] {face.getClockWise(), face.getCounterClockWise()}) {
            BlockState beside = view.at(pos.relative(side));
            if (beside != null && beside.getBlock() instanceof StairBlock) {
                return; // a bench, or a stair run
            }
        }
        WoodPieces.find(state.getBlock(), CHAIR).ifPresent(chair -> view.put(pos,
                PieceView.with(chair.defaultBlockState(), "facing", face.getSerializedName())));
    }

    /** What stands at {@code pos} once earlier motifs have run: their table, else the template's block. */
    @Nullable
    private static BlockState table(PieceView view, BlockPos pos) {
        BlockState written = view.written(pos);
        return written != null ? written : view.at(pos);
    }

    private static boolean isTable(@Nullable BlockState state) {
        if (state == null) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("furniture") && id.getPath().endsWith("_desk")
                || (id.getNamespace().equals("mcwfurnitures") || id.getNamespace().equals("handcrafted") || id.getPath().startsWith("hc/"))
                && id.getPath().endsWith("_table");
    }
}
