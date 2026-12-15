package com.cybersicilian.exile_wilderness.world.site;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * A whole template, laid one chunk at a time: vanilla's template piece clips each pass to the chunk being generated.
 * Before its share of the template, a pass clears the plot (the template's box from its base up) in that chunk, so
 * land and water give way; after it, a column whose base block the template filled gets a foundation down to the
 * ground (at most {@link #DEEPEST} blocks), so a site on a slope stands on footings and not on air. Templates hold no
 * air of their own (tools/structures/mesh_to_blocks.py writes it only with --carve): the clearing does that work.
 *
 * <p>A piece with an apron ({@code apron} blocks wide, #3446) also grades the ground round its footprint with
 * {@link SiteApron}, so its edges meet the land as walkable slopes; its bounding box reaches over the apron so every
 * chunk the apron touches gets its pass. A piece saved without one (every site laid before #3446) keeps none.
 */
public final class TemplateSitePiece extends TemplateStructurePiece {
    /** Deepest a foundation reaches below the base before it gives up (a cliff or the sea). */
    static final int DEEPEST = 48;

    private final boolean clear;
    private final Optional<BlockState> foundation;
    private final int apron;

    public TemplateSitePiece(StructureTemplateManager templates, ResourceLocation template, BlockPos pos, Rotation rotation,
                             boolean clear, Optional<BlockState> foundation) {
        this(templates, template, pos, rotation, clear, foundation, 0);
    }

    public TemplateSitePiece(StructureTemplateManager templates, ResourceLocation template, BlockPos pos, Rotation rotation,
                             boolean clear, Optional<BlockState> foundation, int apron) {
        super(TemplateSites.PIECE.get(), 0, templates, template, template.toString(), settings(templates, template, rotation), pos);
        this.clear = clear;
        this.foundation = foundation;
        this.apron = Math.max(0, apron);
    }

    public TemplateSitePiece(StructureTemplateManager templates, CompoundTag tag) {
        super(TemplateSites.PIECE.get(), tag, templates, id -> settings(templates, id, Rotation.valueOf(tag.getString("Rot"))));
        this.clear = tag.getBoolean("Clear");
        this.foundation = tag.contains("Foundation") ? Optional.of(NbtUtils.readBlockState(
                BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Foundation"))) : Optional.empty();
        this.apron = Math.max(0, tag.getInt("Apron"));
    }

    /** Where a template of this size goes so that its centre stands at {@code centre} (its base at centre's y). */
    static BlockPos origin(Vec3i size, BlockPos centre) {
        return centre.offset(-size.getX() / 2, 0, -size.getZ() / 2);
    }

    /** Turned about the template's own centre, so every quarter turn covers the same middle. */
    public static StructurePlaceSettings settings(StructureTemplateManager templates, ResourceLocation template, Rotation rotation) {
        Vec3i size = templates.getOrCreate(template).getSize();
        return new StructurePlaceSettings()
                .setRotation(rotation)
                .setRotationPivot(new BlockPos(size.getX() / 2, 0, size.getZ() / 2))
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.putBoolean("Clear", clear);
        foundation.ifPresent(f -> tag.put("Foundation", NbtUtils.writeBlockState(f)));
        if (apron > 0) {
            tag.putInt("Apron", apron);
        }
    }

    /** The template's own box: the plot it clears and builds on. */
    public BoundingBox footprint() {
        return template.getBoundingBox(placeSettings, templatePosition);
    }

    /**
     * The footprint and its apron. Computed, not stored, so vanilla's resetting of the box on each pass (and the box
     * saved in the piece's tag, the footprint) leaves every chunk the apron reaches still covered.
     */
    @Override
    public BoundingBox getBoundingBox() {
        BoundingBox box = super.getBoundingBox();
        return apron == 0 ? box : box.inflatedBy(apron, 0, apron);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        BoundingBox box = footprint();
        int x0 = Math.max(box.minX(), chunkBox.minX());
        int x1 = Math.min(box.maxX(), chunkBox.maxX());
        int z0 = Math.max(box.minZ(), chunkBox.minZ());
        int z1 = Math.min(box.maxZ(), chunkBox.maxZ());
        int base = templatePosition.getY();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        if (clear) {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    for (int y = base; y <= box.maxY(); y++) {
                        if (!level.getBlockState(at.set(x, y, z)).isAir()) {
                            level.setBlock(at, air, 2);
                        }
                    }
                }
            }
        }
        super.postProcess(level, structures, generator, random, chunkBox, chunkPos, pivot);
        BlockState fill = foundation.orElse(Blocks.STONE.defaultBlockState());
        if (foundation.isPresent()) {
            lay(level, fill, base, x0, x1, z0, z1);
        }
        SiteApron.grade(level, structures, this, box, base, apron, fill, chunkBox, chunkPos);
    }

    /** A foundation under each column whose base block the template filled, down to the ground. */
    private static void lay(WorldGenLevel level, BlockState fill, int base, int x0, int x1, int z0, int z1) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int floor = Math.max(level.getMinBuildHeight(), base - DEEPEST);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                BlockState top = level.getBlockState(at.set(x, base, z));
                if (top.isAir() || !top.getFluidState().isEmpty()) {
                    continue; // the template left this column open
                }
                for (int y = base - 1; y >= floor; y--) {
                    BlockState s = level.getBlockState(at.set(x, y, z));
                    if (!s.isAir() && !s.canBeReplaced()) {
                        break;
                    }
                    level.setBlock(at, fill, 2);
                }
            }
        }
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        // model-made templates carry no data markers; furnishing a site is its own work (#2266)
    }
}
