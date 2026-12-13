package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_core.world.gen.ClearedTemplatePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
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

    /** The template for a size and tradition: {@code exile_command:wayworks_town/<size>/<tradition>}. */
    static ResourceLocation template(Settlements.Size size, String tradition) {
        return ResourceLocation.fromNamespaceAndPath("exile_command", "wayworks_town/" + size.getSerializedName() + "/" + tradition);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putString("Size", size.name());
    }

    /** The middle of the town on its street grade: where the town is founded. */
    BlockPos middle() {
        var box = getBoundingBox();
        return new BlockPos(box.getCenter().getX(), templatePosition.getY() + 2, box.getCenter().getZ());
    }

    /** The world position over each bed's foot in the template, as placed. */
    List<BlockPos> beds() {
        List<BlockPos> out = new ArrayList<>();
        for (var block : BuiltInRegistries.BLOCK) {
            if (!block.defaultBlockState().is(BlockTags.BEDS)) continue;
            for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(templatePosition, placeSettings, block)) {
                if (info.state().hasProperty(BedBlock.PART) && info.state().getValue(BedBlock.PART) == BedPart.FOOT) {
                    out.add(info.pos().above());
                }
            }
        }
        return out;
    }
}
