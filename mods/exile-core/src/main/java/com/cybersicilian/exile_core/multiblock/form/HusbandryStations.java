package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.food.husbandry.abattoir.Abattoir;
import com.cybersicilian.exile_core.food.husbandry.parlour.MilkingParlour;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Bounded, physical livestock extensions. Each barrel belongs to exactly one
 * formed owner. Re-read its native capability only while the station is valid.
 * The gate controls production. A closed gate still allows recovery. */
public final class HusbandryStations {
    private HusbandryStations() {}
    public static final String ROWS="separate_stall_racks";

    private static boolean active(FormedMachine m) {
        return m instanceof FormedMasterBlockEntity master && master.sealedStores()
                && !master.isRemoved() && !master.unforming() && master.knownLayout().isPresent();
    }

    public static void refresh(FormedMachine m) {
        if (active(m)) KeptStores.reconcile((FormedMasterBlockEntity)m);
    }

    private static boolean barrel(ServerLevel level,BlockPos pos) {
        return level.hasChunkAt(pos) && level.shouldTickBlocksAt(pos)
                && level.getBlockState(pos).is(Blocks.BARREL);
    }

    private static List<CollectorGeometry.Station> collectors(FormedMachine m,ServerLevel level,boolean open) {
        var result=new ArrayList<CollectorGeometry.Station>(2);
        var outward=Direction.from2DDataValue(m.rotation()).getOpposite();
        for (var cell:m.layout().cellsOf("tables")) {
            var station=CollectorGeometry.exterior(m.worldPos(cell),outward);
            var gate=station.gate();
            if (!level.hasChunkAt(station.table()) || !barrel(level,station.output())
                    || !level.shouldTickBlocksAt(gate) || FormedParts.loadedMaster(level,station.table()).orElse(null)!=m)
                continue;
            var state=level.getBlockState(gate);
            if (state.is(BlockTags.FENCE_GATES)
                    && state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(null)==outward
                    && (!open || state.getOptionalValue(BlockStateProperties.OPEN).orElse(false))) result.add(station);
        }
        return result;
    }

    public static int rows(FormedMachine m) {
        // A conventional pen or an older all-plank extension keeps its shared rack.
        if (!active(m)) return PanelControl.modular(m)?0:Bays.count(m);
        if (m.data().getBoolean(ROWS) && !governor(m)) return 0;
        return Bays.count(m);
    }

    private static boolean governor(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        var row=RackGrid.firstService(level,m.controllerPos(),5);
        return row!=null && row.tool().value().spec.rule().equals("bay");
    }

    public static BlockPos stallRack(FormedMachine m,int number) {
        return Bays.at(m,7*number+1,0,-3);
    }

    private static List<BlockPos> positions(FormedMachine m,ServerLevel level) {
        if (Abattoir.ID.equals(m.definition()))
            return collectors(m,level,false).stream().map(CollectorGeometry.Station::output).toList();
        var positions=new ArrayList<BlockPos>(3);
        if (MilkingParlour.ID.equals(m.definition()) && governor(m)) {
            int count=Bays.count(m);
            for (int i=1;i<=count;i++) {
                var pos=stallRack(m,i);
                if (!barrel(level,pos)) continue;
                positions.add(pos);
            }
        }
        return positions;
    }

    static void claims(FormedMasterBlockEntity m,ServerLevel level,LongSet claims) {
        if (!Abattoir.ID.equals(m.definition()) && !MilkingParlour.ID.equals(m.definition())) return;
        if (active(m)) for (var pos:positions(m,level)) claims.add(pos.asLong());
    }

    public static IItemHandler stall(FormedMachine m,int number,IItemHandler shared) {
        if (!(m.level() instanceof ServerLevel level) || number<=0 || number>rows(m)) return null;
        var pos=stallRack(m,number);
        if (!level.hasChunkAt(pos)) return null;
        if (level.getBlockState(pos).is(BlockTags.PLANKS))
            return m.data().getBoolean(ROWS) && PanelControl.modular(m)?null:shared;
        return active(m) && governor(m) && barrel(level,pos)?KeptStores.access(m,Capabilities.ItemHandler.BLOCK,pos):null;
    }

    public static List<IItemHandler> routes(FormedMachine m,IItemHandler bin) {
        var out=new ArrayList<IItemHandler>();
        if (active(m) && m.level() instanceof ServerLevel level && Abattoir.ID.equals(m.definition())) {
            for (var station:collectors(m,level,true)) {
                var store=KeptStores.access(m,Capabilities.ItemHandler.BLOCK,station.output());
                var original=level.getBlockEntity(station.output());
                if (store==null || original==null) continue;
                // Native events can close the gate or remove the barrel mid-operation.
                out.add(new LivePorts.Items(new LivePorts.Bound<>(store,()->active(m)
                        && !original.isRemoved() && level.hasChunkAt(station.output())
                        && level.getBlockEntity(station.output())==original && collectors(m,level,true).contains(station)
                        && KeptStores.access(m,Capabilities.ItemHandler.BLOCK,station.output())!=null)));
            }
        }
        out.add(bin);
        return out;
    }

    /** Do not silently retarget a cached slot to another barrel when a row changes. */
    static List<BlockEntity> bindings(FormedMachine m) {
        if (!active(m) || !(m.level() instanceof ServerLevel level)
                || !Abattoir.ID.equals(m.definition()) && !MilkingParlour.ID.equals(m.definition())) return List.of();
        var bound=new ArrayList<BlockEntity>(3);
        for (var pos:positions(m,level)) {
            var owner=level.getBlockEntity(pos);
            if (owner!=null && !owner.isRemoved() && KeptStores.access(m,Capabilities.ItemHandler.BLOCK,pos)!=null)
                bound.add(owner);
        }
        return List.copyOf(bound);
    }

    /** A short-lived combined view for this single, authorized hatch or panel operation. */
    public static IItemHandler combined(FormedMachine m,IItemHandler main) {
        if (main==null || !active(m) || !(m.level() instanceof ServerLevel level)
                || !Abattoir.ID.equals(m.definition()) && !MilkingParlour.ID.equals(m.definition())) return main;
        var group=new ArrayList<IItemHandler>();
        group.add(main);
        for (var pos:positions(m,level)) {
            var store=KeptStores.access(m,Capabilities.ItemHandler.BLOCK,pos);
            if (store!=null) group.add(store);
        }
        return group.size()==1?main:new StationInventory(group);
    }
}
