package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerPlayer;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;

/** Geometry changes on fitting, removal and chunk boundaries. Gauge changes never move a control.
 * Every island starts with a full operator plate. Other cells share the mechanism, gauges and stock indicators. */
public final class PanelWall {
    private PanelWall() {}

    /** Extra stand-off from the stock plate to clear the structural face and its trim. */
    public static final float RISE=.032f;
    /** Leave space for the flanges. Joined consoles use their own continuous surface. */
    public static final float SINGLE_HALF_HEIGHT=.45f;
    public static boolean single(PanelShape shape) { return shape!=null && !shape.console(); }

    /** Transform both origin and direction into the standard plate's coordinates.
     * The depth parameter stays unchanged, including on oblique hits on raised parts. */
    public static net.minecraft.world.phys.Vec3 plateSpace(net.minecraft.world.phys.Vec3 v,boolean single) {
        return single?v.multiply(1,MachinePlates.HALF_H/SINGLE_HALF_HEIGHT,1):v;
    }

    public static net.minecraft.world.phys.Vec3 localEye(net.minecraft.world.phys.Vec3 eye,Direction side) {
        return eye.relative(side,-RISE);
    }
    /** A connected wall has one operator. Every tile opens its enlarged readout.
     * The shape is also the server grip boundary. Right and bottom own their shared seams. */
    public record Tile(BlockPos offset,Direction face,int index,int size,boolean right,boolean below,PanelShape shape) {
        public Tile(BlockPos offset,Direction face,int index,PanelShape shape) {
            this(offset,face,index,shape.cells().size(),shape.has(PanelShape.RIGHT),shape.has(PanelShape.BOTTOM),shape);
        }
        public Tile(BlockPos offset,Direction face,int index,int size,boolean right,boolean below) {
            this(offset,face,index,size,right,below,new PanelShape(0,1,0,face,List.of(offset),
                    (right?PanelShape.RIGHT:0)|(below?PanelShape.BOTTOM:0),FrameSocket.Role.FRAME,true));
        }
        public Tile(BlockPos offset,Direction face,int index) {
            this(offset,face,index,index+1,false,false);
        }
        public boolean operator() { return index==0; }
        public Plate mount(Plate base) {
            var all=base.gauges();
            var dials=operator()?all:index<=all.size()?List.of(all.get(index-1)):List.<MachinePanel.Gauge>of();
            var lever=operator()?base.lever():MachinePlates.Lever.NONE;
            return new Plate(offset,face,base.era(),dials,MachinePlates.Mount.FULL,lever,base.glance());
        }
    }
    private record Layout(long tick,long revision,long housing,List<Tile> tiles) {}
    private static final Map<FormedMasterBlockEntity,Layout> CLIENT=new WeakHashMap<>();

    public static List<Plate> extensions(FormedMasterBlockEntity m,Plate base) {
        return tiles(m).stream().map(tile->tile.mount(base)).toList();
    }

    public static List<Tile> tiles(FormedMasterBlockEntity m) {
        if (m.frameOffsets().isEmpty()) return List.of();
        var level=m.level();
        long tick=level.getGameTime();
        boolean client=level.isClientSide;
        var saved=client ? CLIENT.get(m) : null;
        if (saved==null || tick<saved.tick || tick-saved.tick>=4 || saved.revision!=m.materialRevision()
                || saved.housing!=m.housingRevision()) {
            saved=new Layout(tick,m.materialRevision(),m.housingRevision(),layout(m));
            if (client) CLIENT.put(m,saved);
        }
        return saved.tiles();
    }

    /** Any fitted face can open the shared cabinet. Only its operator accepts direct gestures. */
    public static Tile find(List<Tile> tiles,BlockPos offset,Direction side) {
        for (var tile:tiles) if (tile.offset().equals(offset) && tile.face()==side) return tile;
        return null;
    }

    /** Resolve only a currently fitted operator. A passive dial is never an input target. */
    static Plate operator(List<Tile> tiles,Plate base,BlockPos offset) {
        return operator(tiles,base,offset,null);
    }

    static Plate operator(List<Tile> tiles,Plate base,BlockPos offset,Direction side) {
        var tile=active(tiles,offset,side);
        return tile==null?null:tile.mount(base);
    }

    static Tile active(List<Tile> tiles,BlockPos offset,Direction side) {
        for (var tile:tiles) if (tile.operator() && tile.offset().equals(offset)
                && (side==null || tile.face()==side)) return tile;
        return null;
    }

    private static List<Tile> layout(FormedMasterBlockEntity m) {
        var level=m.level();
        var planes=new java.util.EnumMap<Direction,Map<BlockPos,Direction>>(Direction.class);
        var fittings=new ArrayList<PanelShape.Fitting>();
        for (var offset:m.frameOffsets()) {
            var at=m.controllerPos().offset(offset);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !part.masterPos().equals(m.controllerPos())) continue;
            for (var side:part.rack().faces()) {
                var role=part.rack().role(side);
                if (role==FrameSocket.Role.FRAME || !level.isClientSide && !FrameSocket.allows(m,at,role,side)) continue;
                if (role==FrameSocket.Role.PANEL) planes.computeIfAbsent(side,key->new HashMap<>()).put(offset,side);
                else fittings.add(new PanelShape.Fitting(offset,side,role));
            }
        }
        return PanelShape.arrange(planes.values(),fittings,m.rotation());
    }

    static List<Tile> arrange(Map<BlockPos,Direction> cells) {
        return PanelShape.arrange(List.of(cells),List.of(),0);
    }

    public static void useExtension(ServerPlayer player, FormedMasterBlockEntity master,BlockHitResult hit) {
        // FrameSocket checks the empty hand, reach and both claims before dispatch.
        // Never reinterpret an opening click as a hit on the legacy lever.
        var offset=hit.getBlockPos().subtract(master.controllerPos());
        if (MachinePlates.of(master.data()).isPresent() && find(tiles(master),offset,hit.getDirection())!=null)
            MachinePanels.openFitted(player,master.controllerPos(),hit.getBlockPos(),hit.getDirection());
    }
}
