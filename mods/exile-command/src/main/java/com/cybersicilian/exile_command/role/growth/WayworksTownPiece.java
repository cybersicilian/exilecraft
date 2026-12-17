package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_core.world.gen.ClearedTemplatePiece;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * A whole Wayworks town (#3488): a street plan of 32-block parcels with its buildings, compiled by Wayworks
 * ({@code flight/town_export.py}) for one settlement size and building tradition, laid on the ground Wayworks levelled
 * for it. It carries its size, so {@link SettlementFounding} founds the town at its middle and settles its beds.
 */
public final class WayworksTownPiece extends ClearedTemplatePiece {
    final Settlements.Size size;

    WayworksTownPiece(StructureTemplateManager templates, ResourceLocation template, BlockPos pos, Rotation rotation,
                      Settlements.Size size) {
        super(Settlements.WAYWORKS_TOWN.get(), templates, template, pos, rotation, true,
                Optional.of(Blocks.DIRT.defaultBlockState()));
        this.size = size;
    }

    public WayworksTownPiece(StructureTemplateManager templates, CompoundTag tag) {
        super(Settlements.WAYWORKS_TOWN.get(), templates, tag);
        this.size = Settlements.Size.valueOf(tag.getString("Size"));
    }

    /** How many towns the compiled library holds for each size and tradition. */
    private static final int VARIANTS = 4;

    /**
     * One of the library's towns of a size and tradition, by the town's seed: {@code <size>/<tradition>}, then
     * {@code <tradition>_2} and so on.
     */
    static ResourceLocation template(Settlements.Size size, String tradition, long seed) {
        long variant = Math.floorMod(seed >> 17, (long) VARIANTS);
        return ResourceLocation.fromNamespaceAndPath("exile_command", "wayworks_town/" + size.getSerializedName() + "/" + tradition
                + (variant == 0 ? "" : "_" + (variant + 1)));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putString("Size", size.name());
    }

    /** The middle of the town on its street grade: where the town is founded. */
    BlockPos middle() {
        var box = getBoundingBox();
        return street(new BlockPos(box.getCenter().getX(), templatePosition.getY() + 2, box.getCenter().getZ()));
    }

    /** The world position over each bed's foot in the template, as placed. */
    List<BlockPos> beds() {
        return bedPositions();
    }
}
