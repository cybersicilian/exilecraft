package com.cybersicilian.exile_core.world.gen;

import com.cybersicilian.exile_core.mixin.world.PaletteAccess;
import com.cybersicilian.exile_core.mixin.world.TemplateAccess;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** A single-palette town split into world chunks once. Never mutate the shared source template
 * or the piece's shared clip: adjacent worldgen workers can place different slices concurrently. */
final class TownFit {
    private final TerraceGrid grid;
    private final Map<Long,List<StructureBlockInfo>> slices = new HashMap<>();
    final List<BlockPos> beds = new ArrayList<>();
    final BlockPos middle;

    static List<StructureBlockInfo> blocks(StructureTemplate template) {
        return ((TemplateAccess) template).exileCore$palettes().getFirst().blocks();
    }

    static BlockPos world(ClearedTemplatePiece piece, BlockPos local) {
        return StructureTemplate.calculateRelativePosition(piece.placeSettings(), local).offset(piece.templatePosition());
    }

    static int[] survey(ClearedTemplatePiece piece, Structure.GenerationContext ctx) {
        var size = piece.template().getSize();
        int nx = size.getX()/16, nz = size.getZ()/16;
        int[] heights = new int[nx*nz];
        for (int j = 0; j < nz; j++) for (int i = 0; i < nx; i++) {
            var at = world(piece, new BlockPos(16*i+8, 2, 16*j+8));
            int floor = ctx.chunkGenerator().getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG,
                    ctx.heightAccessor(), ctx.randomState());
            heights[j*nx+i] = Math.max(ctx.chunkGenerator().getSeaLevel()+1, floor) - at.getY();
        }
        new TerraceGrid(size.getX(),size.getZ(),heights).limit();
        return heights;
    }

    TownFit(ClearedTemplatePiece piece, int[] shifts) {
        var size = piece.template().getSize();
        grid = new TerraceGrid(size.getX(),size.getZ(),shifts);
        BlockPos centre = new BlockPos(size.getX()/2, 2, size.getZ()/2);
        BlockPos nearest = null;
        for (var b : WayworksDetails.roofs(blocks(piece.template()))) {
            var local = b.pos();
            var p = local.above(grid.shift(local.getX(),local.getZ()));
            var at = world(piece,p);
            if (b.state().getBlock() instanceof BedBlock && b.state().getValue(BedBlock.PART) == BedPart.FOOT)
                beds.add(at.above());
            if (local.getY() == 0 && b.state().is(Blocks.COBBLESTONE)
                    && (nearest == null || local.distSqr(centre) < nearest.distSqr(centre))) nearest = local;
            long key = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
            slices.computeIfAbsent(key, k -> new ArrayList<>()).add(new StructureBlockInfo(p,b.state(),b.nbt()));
        }
        BlockPos street = nearest == null ? centre : nearest.above(2);
        middle = world(piece,street.above(grid.shift(street.getX(),street.getZ())));
    }

    void place(ClearedTemplatePiece piece, WorldGenLevel level, ChunkPos chunk,
               net.minecraft.world.level.levelgen.structure.BoundingBox box, BlockPos pivot,
               net.minecraft.util.RandomSource random) {
        var slice = slices.get(chunk.toLong());
        if (slice == null) return;
        var building = new ArrayList<StructureBlockInfo>(slice.size());
        var column = new BlockPos.MutableBlockPos();
        for (var b : slice) {
            var p = b.pos();
            int shift = grid.shift(p.getX(),p.getZ());
            int y = p.getY()-shift;
            // The exporter pads vacant yards with only dirt and turf. Keep their original
            // biome surface. Under eaves clear headroom but leave gaps between parcels alone.
            if ((y == 0 && b.state().is(Blocks.DIRT)) || (y == 1 && b.state().is(Blocks.GRASS_BLOCK))) continue;
            building.add(b);
            if (y != 0) continue;
            var at = world(piece,p);
            int x = at.getX(), z = at.getZ(), base = at.getY();
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z);
            for (int h = base + 2; h < Math.min(top,base+piece.template().getSize().getY()); h++) {
                if (!level.getBlockState(column.set(x,h,z)).isAir()) level.setBlock(column,Blocks.AIR.defaultBlockState(),2);
            }
            for (int h = base-1; h >= Math.max(level.getMinBuildHeight(),base-ClearedTemplatePiece.DEEPEST); h--) {
                var state = level.getBlockState(column.set(x,h,z));
                if (state.isSolidRender(level,column) && state.getFluidState().isEmpty()) break;
                level.setBlock(column,(h >= base-2 ? Blocks.COBBLESTONE : Blocks.STONE).defaultBlockState(),2);
            }
        }
        var palette = PaletteAccess.exileCore$palette(building);
        var settings = new StructurePlaceSettings() {
            @Override public StructureTemplate.Palette getRandomPalette(List<StructureTemplate.Palette> choices, BlockPos origin) {
                return palette;
            }
        }.setRotation(piece.getRotation()).setRotationPivot(piece.placeSettings().getRotationPivot())
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).setBoundingBox(box);
        piece.template().placeInWorld(level,piece.templatePosition(),pivot,settings,random,2);
    }
}
