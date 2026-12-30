package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Geometry changes on fitting, removal and chunk boundaries. Gauge changes never move a control.
 * Every island starts with a full operator plate. Further tiles give individual dials room. */
public final class PanelWall {
    private PanelWall() {}
    private record Tile(BlockPos offset,Direction face,int index) {}
    private record Layout(long tick,long revision,List<Tile> tiles) {}
    private static final Map<FormedMasterBlockEntity,Layout> CLIENT=new WeakHashMap<>();

    public static List<MachinePlates.Plate> extensions(FormedMasterBlockEntity m,MachinePlates.Plate base) {
        if (m.frameOffsets().isEmpty()) return List.of();
        var level=m.level();
        long tick=level.getGameTime();
        boolean client=level.isClientSide;
        var saved=client ? CLIENT.get(m) : null;
        if (saved==null || tick<saved.tick || tick-saved.tick>=4 || saved.revision!=m.materialRevision()) {
            saved=new Layout(tick,m.materialRevision(),layout(m));
            if (client) CLIENT.put(m,saved);
        }
        if (saved.tiles.isEmpty()) return List.of();
        var plates=new ArrayList<MachinePlates.Plate>();
        for (var tile:saved.tiles) {
            int i=tile.index-1;
            var dials=i>=0 && i<base.gauges().size()? List.of(base.gauges().get(i)) : base.gauges();
            var lever=tile.index==0 ? base.lever() : MachinePlates.Lever.NONE;
            plates.add(new MachinePlates.Plate(tile.offset,tile.face,base.era(),dials,MachinePlates.Mount.FULL,lever,base.glance()));
        }
        return plates;
    }

    private static List<Tile> layout(FormedMasterBlockEntity m) {
        var level=m.level();
        var cells=new HashMap<BlockPos,Direction>();
        for (var offset:m.frameOffsets()) {
            var at=m.controllerPos().offset(offset);
            if (!level.isLoaded(at)) continue;
            var s=level.getBlockState(at);
            if (s.getBlock() instanceof FrameSocket && s.getValue(FrameSocket.ROLE)==FrameSocket.Role.PANEL
                    && level.getBlockEntity(at) instanceof com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity part
                    && part.masterPos().equals(m.controllerPos())
                    && (level.isClientSide || FrameSocket.allows(m,at,FrameSocket.Role.PANEL,s.getValue(BlockStateProperties.HORIZONTAL_FACING))))
                cells.put(offset,s.getValue(BlockStateProperties.HORIZONTAL_FACING));
        }
        var result=new ArrayList<Tile>();
        for (var group:PanelTopology.groups(cells)) for (int i=0;i<group.size();i++)
            result.add(new Tile(group.get(i),cells.get(group.get(i)),i));
        return List.copyOf(result);
    }

    public static void useExtension(net.minecraft.server.level.ServerPlayer player, FormedMasterBlockEntity master,
                                    net.minecraft.world.phys.BlockHitResult hit) {
        var plate=MachinePlates.of(master.data());
        if (plate.isEmpty()) return;
        var offset=hit.getBlockPos().subtract(master.controllerPos());
        for (var tile:extensions(master,plate.get())) if (tile.control().equals(offset)) {
            MachinePanels.atPlate(player,new FormedHost(master),tile,hit);
            return;
        }
    }
}
