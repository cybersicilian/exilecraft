package com.cybersicilian.exile_wilderness.world.site;

import com.cybersicilian.exile_core.world.gen.ClearedTemplatePiece;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** A model-made site template, cleared and footed as {@link ClearedTemplatePiece} lays it; its own piece type keeps saves. */
public final class TemplateSitePiece extends ClearedTemplatePiece {
    static final int DEEPEST = ClearedTemplatePiece.DEEPEST;

    public TemplateSitePiece(StructureTemplateManager templates, ResourceLocation template, BlockPos pos, Rotation rotation,
                             boolean clear, Optional<BlockState> foundation) {
        super(TemplateSites.PIECE.get(), templates, template, pos, rotation, clear, foundation);
    }

    public TemplateSitePiece(StructureTemplateManager templates, CompoundTag tag) {
        super(TemplateSites.PIECE.get(), templates, tag);
    }

    /** Wayworks marks where a site's dwellers stand; the marker gives way to air and the creature. */
    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        if (!name.startsWith(SiteDwellers.MARK)) return;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        SiteDwellers.place(name.substring(SiteDwellers.MARK.length()), pos, level, random);
    }

    /** Where a template of this size goes so that its centre stands at {@code centre}. */
    public static BlockPos origin(Vec3i size, BlockPos centre) {
        return ClearedTemplatePiece.origin(size, centre);
    }

    public static StructurePlaceSettings settings(StructureTemplateManager templates, ResourceLocation template, Rotation rotation) {
        return ClearedTemplatePiece.settings(templates, template, rotation);
    }
}
