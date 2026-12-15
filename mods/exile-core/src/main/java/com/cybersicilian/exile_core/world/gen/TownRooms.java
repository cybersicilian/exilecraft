package com.cybersicilian.exile_core.world.gen;

import com.cybersicilian.exile_core.world.decor.WoodPieces;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Furnish in local coordinates before the census, rotation or chunk slicing.
 * Explicit air is room space. Never treat an omitted column as an empty room. */
final class TownRooms {
    private static final List<String> TABLE = List.of("handcrafted:{wood}_table","everycomp:hc/{ns}/{wood}_table",
            "mcwfurnitures:{wood}_table","furniture:{wood}_desk");
    private static final List<String> CHAIR = List.of("handcrafted:{wood}_chair","everycomp:hc/{ns}/{wood}_chair",
            "mcwfurnitures:{wood}_chair","furniture:{wood}_desk_chair");
    private static final List<String> COUNTER = List.of("handcrafted:{wood}_counter",
            "everycomp:hc/{ns}/{wood}_counter","mcwfurnitures:{wood}_counter");
    private final Map<BlockPos,BlockState> cells;
    private final Map<BlockPos,BlockState> changes;

    TownRooms(Map<BlockPos,BlockState> cells, Map<BlockPos,BlockState> changes) {
        this.cells=cells;
        this.changes=changes;
    }

    static List<StructureBlockInfo> prepare(List<StructureBlockInfo> src, boolean inn) {
        var cells = new HashMap<BlockPos,BlockState>();
        var feet = new ArrayList<BlockPos>();
        for (var b : src) {
            cells.put(b.pos(),b.state());
            if (b.state().getBlock() instanceof BedBlock && b.state().getValue(BedBlock.PART)==BedPart.FOOT)
                feet.add(b.pos());
        }
        var edits = new LinkedHashMap<BlockPos,BlockState>();
        var rooms = new TownRooms(cells,edits);
        for (var foot : feet) rooms.repair(foot,feet);
        for (var b : src) {
            if (b.nbt()!=null) continue;
            var state=b.state();
            if (state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE)==SlabType.TOP)
                rooms.dining(b.pos(),state);
            if (inn && b.pos().getY()==2 && state.getBlock() instanceof DoorBlock
                    && state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER
                    && rooms.taproom(b.pos(),state.getValue(DoorBlock.FACING),state.getBlock())) inn=false;
        }
        if (edits.isEmpty()) return src;
        var result=new ArrayList<StructureBlockInfo>(src.size());
        for (var b : src) {
            var next=edits.remove(b.pos());
            if (next==null) result.add(b);
            else if (!next.isAir()) result.add(new StructureBlockInfo(b.pos(),next,null));
        }
        edits.forEach((p,s)->result.add(new StructureBlockInfo(p,s,null)));
        return result;
    }

    private static boolean inside(BlockPos p) {
        int x=p.getX()&15, z=p.getZ()&15;
        return x>=2 && x<=13 && z>=2 && z<=13;
    }

    private boolean supported(BlockPos p) {
        var floor=cells.get(p.below());
        return floor!=null && !floor.isAir() && !floor.is(Blocks.GRASS_BLOCK) && !floor.is(Blocks.DIRT)
                && !floor.is(Blocks.FARMLAND) && floor.getFluidState().isEmpty();
    }

    private boolean free(BlockPos p) {
        if (changes.containsKey(p) || !supported(p) || !cells.containsKey(p) || !cells.get(p).isAir()
                || !cells.containsKey(p.above()) || !cells.get(p.above()).isAir()) return false;
        for (var d : Direction.Plane.HORIZONTAL) {
            var b=cells.get(p.relative(d));
            if (b!=null && (b.is(Blocks.LADDER) || b.getBlock() instanceof DoorBlock)) return false;
        }
        return true;
    }

    private void repair(BlockPos foot, List<BlockPos> feet) {
        var bed=cells.get(foot);
        var head=foot.relative(bed.getValue(BedBlock.FACING));
        if (inside(foot) && inside(head) && supported(foot) && supported(head)) return;
        var pillow=cells.get(head);
        if (pillow==null || !pillow.is(bed.getBlock()) || pillow.getValue(BedBlock.PART)!=BedPart.HEAD) return;
        // Use an existing bedroom as evidence. Move both halves together and
        // leave the original yard untouched, even if the plan is sparse.
        for (var other : feet) {
            if (foot.equals(other) || !inside(other) || !supported(other) || changes.containsKey(other)) continue;
            var facing=cells.get(other).getValue(BedBlock.FACING);
            for (var side : List.of(facing.getClockWise(),facing.getCounterClockWise())) {
                var a=other.relative(side);
                var b=a.relative(facing);
                if (!inside(a) || !inside(b) || !free(a) || !free(b)) continue;
                changes.put(foot,Blocks.AIR.defaultBlockState());
                changes.put(head,Blocks.AIR.defaultBlockState());
                changes.put(a,bed.setValue(BedBlock.FACING,facing));
                changes.put(b,pillow.setValue(BedBlock.FACING,facing));
                return;
            }
        }
    }

    private static BlockState face(Block block, Direction d) {
        return PieceView.with(block.defaultBlockState(),"facing",d.getSerializedName());
    }

    private void dining(BlockPos p, BlockState slab) {
        var table=WoodPieces.find(slab.getBlock(),TABLE);
        if (table.isEmpty() || !supported(p) || !inside(p)) return;
        for (var side : Direction.Plane.HORIZONTAL) {
            var seat=p.relative(side);
            var s=cells.get(seat);
            if (s==null || !(s.getBlock() instanceof StairBlock) || s.getValue(StairBlock.HALF)!=Half.BOTTOM
                    || s.getValue(StairBlock.SHAPE)!=StairsShape.STRAIGHT || s.getValue(StairBlock.FACING)!=side
                    || !supported(seat) || !inside(seat) || !airAbove(seat) || !airAbove(p)) continue;
            var chair=WoodPieces.find(s.getBlock(),CHAIR);
            if (chair.isEmpty() || !WoodPieces.find(s.getBlock(),TABLE).equals(table)) continue;
            changes.put(p,table.get().defaultBlockState());
            changes.put(seat,face(chair.get(),side.getOpposite()));
        }
    }

    private boolean airAbove(BlockPos p) {
        return cells.containsKey(p.above()) && cells.get(p.above()).isAir();
    }

    /** The public room has a straight entry aisle and solid wall posts on
     * either side of its window. Reserve the aisle and both ends of the bar. */
    private boolean taproom(BlockPos door, Direction into, Block wood) {
        var middle=door.relative(into,4);
        var side=into.getClockWise();
        var bar=middle.relative(side,2);
        if (!inside(bar) || !inside(middle)) return false;
        for (int i=-2;i<=2;i++) for (int j=0;j<3;j++)
            if (!free(middle.relative(into,i).relative(side,j))) return false;
        for (int i : new int[]{-1,1}) {
            var post=cells.get(bar.relative(into,i).relative(side));
            if (post==null || post.isAir() || post.getBlock() instanceof DoorBlock) return false;
        }
        var counter=WoodPieces.find(wood,COUNTER).or(()->WoodPieces.find(wood,TABLE))
                .map(b->face(b,side.getOpposite()))
                .orElseGet(()->Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP));
        for (int i=-1;i<=1;i++) changes.put(bar.relative(into,i),counter);
        for (int i : new int[]{-1,1}) changes.put(middle.relative(into,i).relative(side),chair(wood,side));
        return true;
    }

    private static BlockState chair(Block wood, Direction facing) {
        return WoodPieces.find(wood,CHAIR).map(b->face(b,facing))
                .orElseGet(()->face(Blocks.SPRUCE_STAIRS,facing.getOpposite()));
    }

    void guardRoom(BlockPos door, Direction out) {
        for (var side : List.of(out.getClockWise(),out.getCounterClockWise())) for (int depth=2;depth<=4;depth++) {
            var table=door.relative(out.getOpposite(),depth).relative(side,4);
            var seat=table.relative(side.getOpposite());
            if (!free(table) || !free(seat)) continue;
            var floor=cells.get(table.below()).getBlock();
            var wood=WoodPieces.find(floor,TABLE).isPresent() ? floor : Blocks.SPRUCE_PLANKS;
            changes.put(table,WoodPieces.find(wood,TABLE).map(Block::defaultBlockState)
                    .orElseGet(()->Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP)));
            changes.put(seat,chair(wood,side));
            return;
        }
    }
}
