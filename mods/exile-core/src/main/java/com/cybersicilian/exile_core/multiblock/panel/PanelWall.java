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
 * Every island starts with a full operator plate. Further tiles give individual dials room. */
public final class PanelWall {
    private PanelWall() {}
    /** A wall's first cell carries the working desk. Other cells enlarge one public reading.
     * Keep the original gauge index through projection and calibration. */
    public record Tile(BlockPos offset,Direction face,int index) {
        public boolean operator() { return index==0; }
        public Plate mount(Plate base) {
            var all=base.gauges();
            var dials=operator()?all:index<=all.size()?List.of(all.get(index-1)):List.<MachinePanel.Gauge>of();
            var lever=operator()?base.lever():MachinePlates.Lever.NONE;
            return new Plate(offset,face,base.era(),dials,MachinePlates.Mount.FULL,lever,base.glance());
        }
    }
    private record Layout(long tick,long revision,List<Tile> tiles) {}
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
        if (saved==null || tick<saved.tick || tick-saved.tick>=4 || saved.revision!=m.materialRevision()) {
            saved=new Layout(tick,m.materialRevision(),layout(m));
            if (client) CLIENT.put(m,saved);
        }
        return saved.tiles();
    }

    /** Resolve only a currently fitted operator. A passive dial is never an input target. */
    static Plate operator(List<Tile> tiles,Plate base,BlockPos offset) {
        return operator(tiles,base,offset,null);
    }

    static Plate operator(List<Tile> tiles,Plate base,BlockPos offset,Direction side) {
        for (var tile:tiles) if (tile.operator() && tile.offset().equals(offset)
                && (side==null || tile.face()==side)) return tile.mount(base);
        return null;
    }

    private static List<Tile> layout(FormedMasterBlockEntity m) {
        var level=m.level();
        var planes=new java.util.EnumMap<Direction,Map<BlockPos,Direction>>(Direction.class);
        for (var offset:m.frameOffsets()) {
            var at=m.controllerPos().offset(offset);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !part.masterPos().equals(m.controllerPos())) continue;
            for (var side:part.rack().faces()) {
                if (part.rack().role(side)==FrameSocket.Role.PANEL
                        && (level.isClientSide || FrameSocket.allows(m,at,FrameSocket.Role.PANEL,side)))
                    planes.computeIfAbsent(side,key->new HashMap<>()).put(offset,side);
            }
        }
        return planes.values().stream().flatMap(cells->arrange(cells).stream()).toList();
    }

    static List<Tile> arrange(Map<BlockPos,Direction> cells) {
        var result=new ArrayList<Tile>();
        for (var group:PanelTopology.groups(cells)) for (int i=0;i<group.size();i++)
            result.add(new Tile(group.get(i),cells.get(group.get(i)),i));
        return List.copyOf(result);
    }

    public static void useExtension(ServerPlayer player, FormedMasterBlockEntity master,BlockHitResult hit) {
        var plate=MachinePlates.of(master.data());
        if (plate.isEmpty()) return;
        var offset=hit.getBlockPos().subtract(master.controllerPos());
        for (var tile:tiles(master)) if (tile.offset().equals(offset) && tile.face()==hit.getDirection()) {
            MachinePanels.atPlate(player,new FormedHost(master),tile.mount(plate.get()),hit);
            return;
        }
    }
}
