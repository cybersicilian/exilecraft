package com.cybersicilian.exile_core.world.gen;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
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
 * A whole template laid one chunk at a time on ground made ready for it: vanilla's template piece clips each pass to the
 * chunk being generated. Before its share of the template, a pass clears the plot (the template's box from its base up)
 * in that chunk, so land and water give way; after it, a column whose base block the template filled gets a foundation
 * down to the ground (at most {@link #DEEPEST} blocks), so a site on a slope stands on footings and not on air. Model-made
 * templates (Wayworks, mesh_to_blocks) hold no air of their own: the clearing does that work. Subclasses name their
 * piece type and how a template is turned.
 */
public abstract class ClearedTemplatePiece extends TemplateStructurePiece {
    /** Deepest a foundation reaches below the base before it gives up (a cliff or the sea). */
    public static final int DEEPEST = 48;

    private final boolean clear;
    private int[] terraces;
    private boolean inn;

    public ClearedTemplatePiece asInn() {
        inn=true;
        return this;
    }
    private int[] approaches = new int[0];
    private volatile TownFit fitted;

    /** Save the survey, so a reloaded piece uses exactly the same grades across chunk boundaries. */
    public boolean followLand(net.minecraft.world.level.levelgen.structure.Structure.GenerationContext ctx) {
        if (!GradedSites.terraces(ctx.chunkGenerator())) return true;
        TownFit.Survey survey = TownFit.survey(this,ctx);
        if (survey == null) return false;
        terraces = survey.floors();
        approaches = survey.streets();
        return true;
    }

    private TownFit fit() {
        TownFit value = fitted;
        if (value == null) synchronized (this) {
            if (fitted == null) fitted = new TownFit(this,terraces,approaches,inn);
            value = fitted;
        }
        return value;
    }

    protected BlockPos street(BlockPos fallback) {
        return terraces == null ? fallback : fit().middle;
    }

    protected java.util.List<BlockPos> bedPositions() {
        if (terraces != null) return java.util.List.copyOf(fit().beds);
        var beds = new java.util.ArrayList<BlockPos>();
        for (var info : TownFit.blocks(template)) {
            if (info.state().getBlock() instanceof net.minecraft.world.level.block.BedBlock
                    && info.state().getValue(net.minecraft.world.level.block.BedBlock.PART)
                        == net.minecraft.world.level.block.state.properties.BedPart.FOOT)
                beds.add(TownFit.world(this,info.pos()).above());
        }
        return beds;
    }
    private final Optional<BlockState> foundation;
    /** The loot table its chests and barrels (finds, once laid: docs/loot-finds.md) are given, or null. */
    @org.jetbrains.annotations.Nullable
    private ResourceLocation loot;

    /** Layers of the template under the ground when it is draped over the land column by column, or -1: laid rigid. */
    private int drape = -1;

    /**
     * Drapes the template over the land: each of its columns rides on the ground under it, with {@code depth} layers
     * sunk in, so a boulder field, a wildflower patch or a fallen tree follows a slope instead of standing on a level
     * slab cut through it. For loose natural features only: a building would shear.
     */
    public ClearedTemplatePiece draped(int depth) {
        this.drape = Math.max(0, depth);
        placeSettings.addProcessor(new net.minecraft.world.level.levelgen.structure.templatesystem.GravityProcessor(
                net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, -this.drape));
        return this;
    }

    /** Gives every chest and barrel of the template this loot table, as the piece is laid. */
    public ClearedTemplatePiece withLoot(@org.jetbrains.annotations.Nullable ResourceLocation table) {
        this.loot = table;
        return this;
    }

    protected ClearedTemplatePiece(StructurePieceType type, StructureTemplateManager templates, ResourceLocation template,
                                   BlockPos pos, Rotation rotation, boolean clear, Optional<BlockState> foundation) {
        super(type, 0, templates, template, template.toString(), settings(templates, template, rotation), pos);
        this.clear = clear;
        this.foundation = foundation;
    }

    protected ClearedTemplatePiece(StructurePieceType type, StructureTemplateManager templates, CompoundTag tag) {
        super(type, tag, templates, id -> settings(templates, id, Rotation.valueOf(tag.getString("Rot"))));
        this.clear = tag.getBoolean("Clear");
        inn = tag.getBoolean("Inn");
        approaches = tag.getIntArray("StreetGrades");
        if (tag.contains("Terraces")) terraces = tag.getIntArray("Terraces");
        this.foundation = tag.contains("Foundation") ? Optional.of(NbtUtils.readBlockState(
                BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Foundation"))) : Optional.empty();
        this.loot = tag.contains("Loot") ? ResourceLocation.tryParse(tag.getString("Loot")) : null;
        if (tag.contains("Drape")) draped(tag.getInt("Drape"));
    }

    /** Where a template of this size goes so that its centre stands at {@code centre} (its base at centre's y). */
    public static BlockPos origin(Vec3i size, BlockPos centre) {
        return centre.offset(-size.getX() / 2, 0, -size.getZ() / 2);
    }

    /** Turned about the template's own centre, so every quarter turn covers the same middle. */
    public static StructurePlaceSettings settings(StructureTemplateManager templates, ResourceLocation template, Rotation rotation) {
        Vec3i size = templates.getOrCreate(template).getSize();
        return WayworksDetails.settings(template)
                .setRotation(rotation)
                .setRotationPivot(new BlockPos(size.getX() / 2, 0, size.getZ() / 2))
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.putBoolean("Clear", clear);
        if (inn) tag.putBoolean("Inn",true);
        if (approaches.length > 0) tag.putIntArray("StreetGrades",approaches);
        if (terraces != null) tag.putIntArray("Terraces",terraces);
        foundation.ifPresent(f -> tag.put("Foundation", NbtUtils.writeBlockState(f)));
        if (loot != null) tag.putString("Loot", loot.toString());
        if (drape >= 0) tag.putInt("Drape", drape);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        if (terraces != null) {
            fit().place(this,level,chunkPos,chunkBox,pivot,random);
            return;
        }
        BoundingBox box = template.getBoundingBox(placeSettings, templatePosition);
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
        if (loot != null) {
            var table = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, loot);
            for (var holder : new net.minecraft.world.level.block.Block[]{Blocks.CHEST, Blocks.BARREL}) {
                for (var info : template.filterBlocks(templatePosition, placeSettings, holder)) {
                    // The rewrite stage has made each a find by now (docs/loot-finds.md): the find takes the table.
                    if (chunkBox.isInside(info.pos())) {
                        net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(level, random, info.pos(), table);
                    }
                }
            }
        }
        if (foundation.isEmpty()) {
            return;
        }
        BlockState fill = foundation.get();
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
        // model-made templates carry no data markers
    }
}
