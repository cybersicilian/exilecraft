package com.cybersicilian.exile_core.world.gen;

import com.cybersicilian.exile_core.mixin.world.PaletteAccess;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Resolve details in template space so rotation, chunk clipping and the normal find rewrites
 * all operate on the finished design. Handles both generated and shipped single palettes. */
final class WayworksDetails {
    private WayworksDetails() {}

    static StructurePlaceSettings settings(ResourceLocation id) {
        String path = id.getPath();
        boolean fort = site(path,"keep") || site(path,"tower");
        boolean dungeon = site(path,"dungeon");
        boolean camp = site(path,"camp");
        if (!fort && !dungeon && !camp) return new StructurePlaceSettings();
        return new StructurePlaceSettings() {
            private StructureTemplate.Palette made;

            @Override public synchronized StructureTemplate.Palette getRandomPalette(
                    List<StructureTemplate.Palette> choices, BlockPos pos) {
                if (made == null) {
                    var src = super.getRandomPalette(choices,pos);
                    made = PaletteAccess.exileCore$palette(camp ? tents(src.blocks()) : entries(src.blocks(),dungeon));
                }
                return made;
            }
        };
    }

    /** The tents have two low wool courses either side of a one-block ridge.
     * Add pitched canvas over the eaves without changing bed space or the vent. */
    private static List<StructureBlockInfo> tents(List<StructureBlockInfo> src) {
        var slope=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("framedblocks:framed_slope"));
        if (slope.isEmpty()) return src;
        Map<BlockPos,BlockState> cells=new HashMap<>();
        for (var b : src) cells.put(b.pos(),b.state());
        var result=new ArrayList<>(src);
        for (var b : src) {
            var p=b.pos();
            if (p.getY()!=0 || !b.state().is(net.minecraft.tags.BlockTags.WOOL) || cells.containsKey(p.above())) continue;
            for (var d : Direction.Plane.HORIZONTAL) {
                var ridge=cells.get(p.above().relative(d));
                var opposite=cells.get(p.relative(d,2));
                if (ridge==null || opposite==null || !ridge.is(b.state().getBlock()) || !opposite.is(b.state().getBlock())) continue;
                var state=PieceView.with(slope.get().defaultBlockState(),"facing",d.getSerializedName());
                state=PieceView.with(PieceView.with(state,"type","bottom"),"yslope","true");
                result.add(framed(new StructureBlockInfo(p.above(),b.state(),null),state));
                break;
            }
        }
        return result;
    }

    private static boolean site(String path, String kind) {
        return path.startsWith("wayworks_site/"+kind+"/") || path.startsWith("wayworks_live/site_"+kind+"_");
    }

    private static List<StructureBlockInfo> entries(List<StructureBlockInfo> src, boolean dungeon) {
        Map<BlockPos,BlockState> cells = new HashMap<>();
        for (var b : src) cells.put(b.pos(),b.state());
        Map<BlockPos,BlockState> changes = new HashMap<>();
        var rooms = new TownRooms(cells,changes);
        for (var b : src) {
            BlockPos p = b.pos();
            if (p.getY()!=1 || !air(cells,p) || !air(cells,p.above()) || !air(cells,p.above(2))
                    || !solid(cells,p.below()) || !solid(cells,p.above(3))) continue;
            if (dungeon) {
                // Vaulted cells have an eight-block pitch and three-wide internal arches.
                Direction along = p.getX()%8==0 && p.getZ()%8==4 ? Direction.SOUTH
                        : p.getZ()%8==0 && p.getX()%8==4 ? Direction.EAST : null;
                if (along == null || !solid(cells,p.relative(along,2)) || !solid(cells,p.relative(along,-2))) continue;
                BlockState jamb = cells.get(p.relative(along,2));
                for (int d : new int[]{-1,1}) for (int h=0; h<=1; h++)
                    changes.put(p.relative(along,d).above(h),jamb);
                door(changes,p,along.getClockWise(),cells.get(p.above(3)));
            } else {
                for (var face : Direction.Plane.HORIZONTAL) {
                    BlockPos out = p.relative(face), in = p.relative(face.getOpposite());
                    if (air(cells,out) && air(cells,out.above()) && !cells.containsKey(out.below())
                            && air(cells,in) && solid(cells,in.below())) {
                        door(changes,p,face.getOpposite(),cells.get(p.above(3)));
                        rooms.guardRoom(p,face);
                        break;
                    }
                }
            }
        }
        List<StructureBlockInfo> result = new ArrayList<>(src.size());
        for (var b : src) {
            var next = changes.get(b.pos());
            result.add(next == null ? b : new StructureBlockInfo(b.pos(),next,null));
        }
        return result;
    }

    private static void door(Map<BlockPos,BlockState> changes, BlockPos p, Direction facing, BlockState beam) {
        var leaf = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,facing);
        changes.put(p,leaf);
        changes.put(p.above(),leaf.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        changes.put(p.above(2),beam);
    }

    private static boolean air(Map<BlockPos,BlockState> cells, BlockPos p) {
        return cells.containsKey(p) && cells.get(p).isAir();
    }

    private static boolean solid(Map<BlockPos,BlockState> cells, BlockPos p) {
        return cells.containsKey(p) && !cells.get(p).isAir();
    }

    /** Only change exposed roof courses. Keep ridges, corners, chimneys and walkable
     * stairs intact. Sample both sides before chunk slicing so seams get the same pitch. */
    static List<StructureBlockInfo> roofs(List<StructureBlockInfo> src) {
        var slope = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("framedblocks:framed_slope"));
        var slab = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("framedblocks:framed_slab"));
        if (slope.isEmpty()) return src;
        Map<BlockPos,StructureBlockInfo> top = new HashMap<>();
        for (var b : src) if (b.pos().getY()>=5 && !b.state().isAir())
            top.merge(b.pos().atY(0),b,(a,c) -> a.pos().getY()>c.pos().getY() ? a : c);
        List<StructureBlockInfo> result = new ArrayList<>(src.size());
        for (var b : src) {
            BlockPos at = b.pos().atY(0);
            if (b != top.get(at) || b.nbt()!=null || !material(b.state())) {
                result.add(b);
                continue;
            }
            Direction uphill = null;
            int rises = 0, peers = 0, falls = 0;
            for (var side : Direction.Plane.HORIZONTAL) {
                var other = top.get(at.relative(side));
                if (other == null) { falls++; continue; }
                int dy = other.pos().getY() - b.pos().getY();
                if (dy == 1 && material(other.state())) { uphill = side; rises++; }
                if (dy == 0 && other.state().is(b.state().getBlock())) peers++;
                if (dy<0) falls++;
            }
            if (rises==1 && peers>0 && falls>0) {
                var state = PieceView.with(slope.get().defaultBlockState(),"facing",uphill.getSerializedName());
                state = PieceView.with(PieceView.with(state,"type","bottom"),"yslope","true");
                result.add(framed(b,state));
            } else if (rises==0 && peers==2 && falls==2 && slab.isPresent()
                    && top.containsKey(at.north()) && top.containsKey(at.south())
                    && top.containsKey(at.east()) && top.containsKey(at.west())) {
                result.add(framed(b,PieceView.with(slab.get().defaultBlockState(),"top","false")));
            } else result.add(b);
        }
        return result;
    }

    private static boolean material(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals("minecraft")) return false;
        String path = id.getPath();
        return path.endsWith("_planks") || path.endsWith("terracotta") || path.endsWith("bricks")
                || state.is(Blocks.STONE) || state.is(Blocks.COBBLESTONE);
    }

    private static StructureBlockInfo framed(StructureBlockInfo b, BlockState shape) {
        CompoundTag nbt = new CompoundTag(), camo = new CompoundTag();
        nbt.putString("id","framedblocks:framed_tile");
        camo.putString("type","framedblocks:block");
        camo.put("state",NbtUtils.writeBlockState(b.state()));
        nbt.put("camo",camo);
        return new StructureBlockInfo(b.pos(),shape,nbt);
    }
}
