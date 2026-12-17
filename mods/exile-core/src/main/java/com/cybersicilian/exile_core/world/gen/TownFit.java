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
    private final Map<Long,List<StructureBlockInfo>> slices = new HashMap<>();
    final List<BlockPos> beds = new ArrayList<>();
    final BlockPos middle;

    static List<StructureBlockInfo> blocks(StructureTemplate template) {
        return ((TemplateAccess) template).exileCore$palettes().getFirst().blocks();
    }

    static BlockPos world(ClearedTemplatePiece piece, BlockPos local) {
        return StructureTemplate.calculateRelativePosition(piece.placeSettings(), local).offset(piece.templatePosition());
    }

    record Survey(int[] floors, int[] streets) {}

    static Survey survey(ClearedTemplatePiece piece, Structure.GenerationContext ctx) {
        var size = piece.template().getSize();
        int width=size.getX(), depth=size.getZ(), nx=width/16, nz=depth/16;
        if (width==0 || depth==0 || width%32!=0 || depth%32!=0) return null;
        int[] floors = new int[nx*nz], low = new int[nx*nz], high = new int[nx*nz];
        int sea = ctx.chunkGenerator().getSeaLevel()+1-piece.templatePosition().getY()-2;
        java.util.function.IntBinaryOperator land = (x,z) -> {
            var at = world(piece, new BlockPos(x,2,z));
            return ctx.chunkGenerator().getBaseHeight(at.getX(),at.getZ(),Heightmap.Types.OCEAN_FLOOR_WG,
                    ctx.heightAccessor(),ctx.randomState()) - at.getY();
        };
        boolean[] road = new boolean[width*depth], occupied = new boolean[nx*nz];
        for (var b : blocks(piece.template())) {
            var p = b.pos();
            if (p.getY()!=0 || b.state().isAir()) continue;
            occupied[p.getZ()/16*nx+p.getX()/16] = true;
            if (b.state().is(Blocks.COBBLESTONE)) road[p.getZ()*width+p.getX()] = true;
        }
        for (int i=0;i<floors.length;i++) {
            if (!occupied[i]) {
                low[i]=-1024;
                high[i]=1024;
                continue;
            }
            int x=i%nx*16+8, z=i/nx*16+8;
            int[] sample = {land.applyAsInt(x,z),land.applyAsInt(x-5,z-5),land.applyAsInt(x+5,z-5),
                    land.applyAsInt(x-5,z+5),land.applyAsInt(x+5,z+5)};
            java.util.Arrays.sort(sample);
            // A shallow shoreline is fine. Refuse drowned plots and cut faces taller
            // than a storey, even when the town centre looked buildable.
            low[i] = Math.max(sea,sample[4]-3);
            high[i] = Math.min(sample[0]+5,ctx.heightAccessor().getMaxBuildHeight()-size.getY()-piece.templatePosition().getY());
            if (sample[2]<sea-1 || low[i]>high[i]) return null;
            floors[i] = sample[2];
        }
        // Empty parcels should not pull their uphill neighbours toward the
        // template's origin. The fitted intervals still bound adjacent grades.
        for (int i=0;i<floors.length;i++) if (!occupied[i]) {
            floors[i] = i%nx!=0 ? floors[i-1] : i>=nx ? floors[i-nx] : 0;
        }
        if (!StreetGrades.fit(nx,low,high,floors)) return null;
        int[] grade = grades(width,depth,floors,level(piece.template()));
        return new Survey(floors,StreetGrades.approaches(width,depth,road,(x,z) -> grade[z*width+x],
                (x,z) -> Math.max(sea,land.applyAsInt(x,z))));
    }

    /** The columns a plan wants kept in one piece, marked in its lowest course (wayworks town_build's LEVEL); null for
     * the older plans, whose houses each keep inside a 16-block plot. */
    private static boolean[] level(StructureTemplate template) {
        int width = template.getSize().getX();
        boolean[] level = new boolean[width*template.getSize().getZ()];
        boolean any = false;
        for (var b : blocks(template)) if (b.pos().getY()==0 && b.state().is(Blocks.SMOOTH_STONE))
            any = level[b.pos().getZ()*width+b.pos().getX()] = true;
        return any ? level : null;
    }

    private static int[] grades(int width, int depth, int[] floors, boolean[] level) {
        var grid = new TerraceGrid(width,depth,floors);
        int[] grades = new int[width*depth];
        for (int i=0;i<grades.length;i++) grades[i]=grid.shift(i%width,i/width);
        if (level!=null) HouseGrades.fit(width,level,grades);
        return grades;
    }

    private final int[] grades;
    private final int width;
    private final int[] apron;
    private final boolean marked;

    private int shift(int x,int z) {
        return grades[z*width+x];
    }

    TownFit(ClearedTemplatePiece piece, int[] shifts, int[] streets, boolean inn) {
        var size = piece.template().getSize();
        width = size.getX();
        boolean[] level = level(piece.template());
        marked = level!=null;
        grades = grades(width,size.getZ(),shifts,level);
        for (int i=0;i+2<streets.length;i+=3) {
            int x=streets[i], z=streets[i+1];
            if (x>=0 && x<width && z>=0 && z<size.getZ()) grades[z*width+x]=streets[i+2];
        }
        // Distance from the nearest actual footprint, before rotation. Store
        // only the narrow transition band on the exporter’s vacant yard blocks.
        apron = new int[grades.length];
        java.util.Arrays.fill(apron,4);
        for (var b : blocks(piece.template())) {
            var p = b.pos();
            if (p.getY()==0 && !b.state().isAir() && !b.state().is(Blocks.DIRT))
                apron[p.getZ()*width+p.getX()] = 0;
        }
        for (int i=0;i<apron.length;i++) {
            if (i%width>0) apron[i]=Math.min(apron[i],1+apron[i-1]);
            if (i>=width) apron[i]=Math.min(apron[i],1+apron[i-width]);
        }
        for (int i=apron.length-1;i>=0;i--) {
            if (i%width<width-1) apron[i]=Math.min(apron[i],1+apron[i+1]);
            if (i+width<apron.length) apron[i]=Math.min(apron[i],1+apron[i+width]);
        }
        BlockPos centre = new BlockPos(size.getX()/2, 2, size.getZ()/2);
        BlockPos nearest = null;
        for (var b : WayworksDetails.roofs(level!=null && !inn ? blocks(piece.template()) : TownRooms.prepare(blocks(piece.template()),inn))) {
            var local = b.pos();
            var p = local.above(shift(local.getX(),local.getZ()));
            var at = world(piece,p);
            if (b.state().getBlock() instanceof BedBlock && b.state().getValue(BedBlock.PART) == BedPart.FOOT)
                beds.add(at.above());
            if (local.getY() == 0 && b.state().is(Blocks.COBBLESTONE)
                    && (nearest == null || local.distSqr(centre) < nearest.distSqr(centre))) nearest = local;
            long key = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
            slices.computeIfAbsent(key, k -> new ArrayList<>()).add(new StructureBlockInfo(p,b.state(),b.nbt()));
        }
        BlockPos street = nearest == null ? centre : nearest.above(2);
        middle = world(piece,street.above(shift(street.getX(),street.getZ())));
    }

    /** Carry the biome's own topsoil up or down toward the plinth. Leave
     * streams, dunes, trees and previously placed structures alone. */
    private static void blend(WorldGenLevel level, BlockPos at, int distance) {
        int x=at.getX(), z=at.getZ();
        int y=level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z)-1;
        int delta=at.getY()-y;
        if (Math.abs(delta)<=distance || Math.abs(delta)>6) return;
        var pos=new BlockPos.MutableBlockPos(x,y,z);
        var cap=level.getBlockState(pos);
        if (!cap.is(net.minecraft.tags.BlockTags.DIRT) || cap.is(Blocks.ROOTED_DIRT)) return;
        int target=y+Integer.signum(delta)*Math.min(4-distance,Math.abs(delta)-distance);
        if (target<y) {
            for (int h=target;h<y;h++)
                if (!level.getBlockState(pos.setY(h)).is(net.minecraft.tags.BlockTags.DIRT)) return;
            for (int h=y;h>target;h--) level.setBlock(pos.setY(h),Blocks.AIR.defaultBlockState(),2);
        } else {
            for (int h=y;h<target;h++) level.setBlock(pos.setY(h),Blocks.DIRT.defaultBlockState(),2);
        }
        level.setBlock(pos.setY(target),cap,2);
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
            int shift = shift(p.getX(),p.getZ());
            int y = p.getY()-shift;
            // The exporter pads vacant yards with only dirt and turf. Keep their original
            // biome surface. Under eaves clear headroom but leave gaps between parcels alone.
            if (y==0 && b.state().is(Blocks.DIRT)) {
                int distance=apron[p.getZ()*width+p.getX()];
                if (distance>0 && distance<4) blend(level,world(piece,p.above()),distance);
                continue;
            }
            if (y==1 && b.state().is(Blocks.GRASS_BLOCK) && (!marked || apron[p.getZ()*width+p.getX()]>0)) continue;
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
