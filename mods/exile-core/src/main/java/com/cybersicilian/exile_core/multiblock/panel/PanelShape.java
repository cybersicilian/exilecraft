package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** One paid display in the local coordinate system of its face. Only common edges on
 * the same plane join. The whole connected footprint is the server's grip boundary. */
public record PanelShape(int island,int count,int onFace,Direction reference,List<BlockPos> cells,int joins,Role nearest,boolean primary) {
    public static final int LEFT=1, RIGHT=2, TOP=4, BOTTOM=8;
    public static final int TOP_LEFT=16, TOP_RIGHT=32, BOTTOM_LEFT=64, BOTTOM_RIGHT=128;
    public boolean has(int edge) { return (joins&edge)!=0; }
    public boolean joined() { return joins!=0; }
    public boolean console() { return joined() || !primary; }

    public PanelShape {
        cells=List.copyOf(cells);
    }

    record Fitting(BlockPos offset,Direction face,Role role) {}
    private record Island(Direction face,Direction reference,List<BlockPos> cells) {
        BlockPos first() { return cells.getFirst(); }
    }

    private static Direction reference(Direction face,int turn) {
        for(int i=0;i<Math.floorMod(turn,4);i++) face=face.getCounterClockWise();
        return face;
    }

    private static int project(Direction axis,BlockPos p) {
        return axis.getStepX()*p.getX()+axis.getStepZ()*p.getZ();
    }

    static List<PanelWall.Tile> arrange(Iterable<Map<BlockPos,Direction>> planes,List<Fitting> fittings,int turn) {
        var islands=new ArrayList<Island>();
        for(var plane:planes) for(var cells:PanelTopology.groups(plane)) {
            var face=plane.get(cells.getFirst());
            islands.add(new Island(face,reference(face,turn),cells));
        }
        // Resolve ties in the unrotated blueprint. Building the same machine facing east
        // must not exchange the inlet and outlet displays or change the operator cell.
        islands.sort(Comparator.comparingInt((Island g)->g.reference().get2DDataValue())
                .thenComparingInt(g->project(g.face().getCounterClockWise(),g.first()))
                .thenComparingInt(g->-g.first().getY())
                .thenComparingInt(g->project(g.face(),g.first())));
        // The largest island carries the main controls, with ties broken in blueprint
        // coordinates. A second face can instead show its own instruments at a glance.
        int primary=0;
        for(int i=1;i<islands.size();i++)
            if(islands.get(i).cells().size()>islands.get(primary).cells().size()) primary=i;
        var result=new ArrayList<PanelWall.Tile>();
        var perFace=new java.util.EnumMap<Direction,Integer>(Direction.class);
        for(int i=0;i<islands.size();i++) {
            var island=islands.get(i);
            int onFace=perFace.merge(island.reference(),1,Integer::sum)-1;
            var cells=stations(island);
            var adjacent=new HashSet<>(cells);
            var nearest=nearest(island,fittings);
            for(int j=0;j<cells.size();j++) {
                var at=cells.get(j);
                var shape=new PanelShape(i,islands.size(),onFace,island.reference(),cells,
                        edges(adjacent,at,island.face()),nearest,primary==i);
                result.add(new PanelWall.Tile(at,island.face(),j,shape));
            }
        }
        return List.copyOf(result);
    }

    /** Operator and its mechanism share an edge. Horizontal banks read left to right,
     * with the keys at the working end. In a tower keep the handles at the foot.
     * This is shared reach geometry, independent of client artwork or resource packs. */
    private static List<BlockPos> stations(Island island) {
        var cells=island.cells();
        if(cells.size()<2) return cells;
        var right=island.face().getCounterClockWise();
        var left=right.getOpposite();
        var occupied=new HashSet<>(cells);
        var rank=Comparator.comparingInt((BlockPos p)->project(right,p)).reversed()
                .thenComparingInt(BlockPos::getY);
        var end=cells.stream().filter(p->occupied.contains(p.relative(left))).min(rank);
        var station=end.orElseGet(cells::getLast);
        var engine=end.isPresent()?station.relative(left):station.above();
        var ordered=new ArrayList<BlockPos>(cells.size());
        ordered.add(station);
        ordered.add(engine);
        for(var cell:cells) if(!cell.equals(station) && !cell.equals(engine)) ordered.add(cell);
        return List.copyOf(ordered);
    }

    /** Consider visible neighbouring attachments only. A tie between different
     * media has no preferred binding, so the pack's regular order breaks the tie. */
    private static Role nearest(Island island,List<Fitting> fittings) {
        int best=3;
        Role answer=Role.FRAME;
        for(var fit:fittings) {
            if (fit.face()!=island.face() || project(fit.face(),fit.offset())!=project(fit.face(),island.first())) continue;
            for(var cell:island.cells()) {
                int d=cell.distManhattan(fit.offset());
                if(d>2) continue;
                if(d<best) { best=d;answer=fit.role(); }
                else if(d==best && answer!=fit.role()) answer=Role.FRAME;
            }
        }
        return answer;
    }

    static int edges(Set<BlockPos> cells,BlockPos p,Direction face) {
        var l=p.relative(face.getClockWise());
        var r=p.relative(face.getCounterClockWise());
        boolean left=cells.contains(l),right=cells.contains(r);
        boolean top=cells.contains(p.above()),bottom=cells.contains(p.below());
        int result=(left?LEFT:0)|(right?RIGHT:0)|(top?TOP:0)|(bottom?BOTTOM:0);
        // Fill a corner only at the centre of a complete two-by-two patch. The inner
        // corner of an L or of a hole must remain exactly as the player built it.
        if(top && left && cells.contains(l.above())) result|=TOP_LEFT;
        if(top && right && cells.contains(r.above())) result|=TOP_RIGHT;
        if(bottom && left && cells.contains(l.below())) result|=BOTTOM_LEFT;
        if(bottom && right && cells.contains(r.below())) result|=BOTTOM_RIGHT;
        return result;
    }

    /** Remote displays need only a seam mask. The assembly footprint stays server-side. */
    public static PanelShape display(Direction face,int joins) {
        return new PanelShape(0,1,0,face,List.of(BlockPos.ZERO),joins,Role.FRAME,false);
    }
}
