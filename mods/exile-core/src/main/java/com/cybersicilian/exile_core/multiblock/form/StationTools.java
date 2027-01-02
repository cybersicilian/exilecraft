package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Row;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.greenhouse.GreenhouseStation;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;

/** Extras on a paid external station. Only its service supply is metered here.
 * No native controller, fuel supply, safety setting or room definition is writable. */
final class StationTools {
    private StationTools() {}
    static final int REGULATOR=9, FAN=10;

    static boolean accepts(String station, FrameTool tool) {
        if (!StationPanel.supports(station)) return false;
        if (tool.connector() || tool.series.equals("efficiency_regulator") || StationHeat.accepts(station,tool)) return true;
        if (StationPanel.CLEAN.equals(station)) return tool.series.equals("air_handler");
        return StationPanel.gardening(station) && tool.series.equals("pressure_vessel");
    }

    static Row<FrameTool> pick(NativeAccess link,int bank) {
        var row=RackGrid.firstService(link.level(),link.root(),bank);
        if (row==null || !accepts(link.design().drawing().block(),row.tool().value())) return null;
        var pos=RackGrid.pos(row.face().at());
        if (!link.level().shouldTickBlocksAt(pos)
                || !(link.level().getBlockEntity(pos) instanceof FormedPartBlockEntity part)) return null;
        if (!part.rack().annex() && !part.nativeDesign().equals(link.design().key())) return null;
        return row;
    }

    /** Round discounts only once across cumulative, successful samples. The remainder
     * follows the purchased face across saves and is retired when that part comes off. */
    static int bill(int nominal,long paid,double efficiency) {
        int rate=(int)Math.round(1000*efficiency);
        int previous=(int)Math.floorMod(paid,1000L)*rate%1000;
        return Math.max(1,nominal-(previous+nominal*rate)/1000);
    }
    static int scanCost(ServerLevel level,Row<FrameTool> row,int nominal) {
        if (row==null) return nominal;
        if (!(level.getBlockEntity(RackGrid.pos(row.face().at())) instanceof FormedPartBlockEntity part)) return nominal;
        return bill(nominal,part.rack().worked(RackGrid.side(row.face())),row.tool().value().rating.efficiency());
    }
    static int compression(Row<FrameTool> fan) {
        // A better impeller converts a greater fraction of the same 8 kJ purge into pressure.
        return fan==null?800:800+(int)Math.round(800*fan.tool().value().rating.speed());
    }
    static void paid(ServerLevel level,Row<FrameTool> row,int paid,int nominal) {
        if (row==null || paid<=0) return;
        var at=RackGrid.pos(row.face().at());
        var side=RackGrid.side(row.face());
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                || part.isRemoved() || !part.fitted() || part.rack().module(side)!=row.tool().value()) return;
        if (nominal>0) part.rack().stroke(side,level.getGameTime(),nominal);
        RackGrid.report(level,row.face(),Status.READY);
        RackGrid.paid(level,row,paid*(double)EnergyUnits.JOULES_PER_FE);
    }

    /** One independently paid bed per zone. If a farm is dry, missing a supply,
     * disconnected or protected, completed debits stay completed. Never retry a bed. */
    static int irrigate(ServerPlayer player,NativeAccess link,Row<FrameTool> vessel,int start) {
        var level=player.serverLevel();
        var layout=link.design();
        var out=ServicePosts.outward(layout);
        BlockPos root=link.root();
        int limit=2+vessel.tool().age()/2;
        int count=0;
        for (int i=0;i<limit;i++) {
            if (!link.open() || !ServicePosts.permitted(player,root,layout)
                    || !vessel.equals(pick(link,DockInterlock.FUEL))) break;
            int zone=(start+i)%4;
            var target=StationPanel.GREENHOUSE.equals(layout.drawing().block())
                    ?GreenhouseStation.target(level,root,out,zone):IrrigationStation.irrigationTarget(level,root,out,zone);
            if (target==null || !level.hasChunkAt(target) || !level.mayInteract(player,target)) continue;
            var soil=level.getBlockState(target);
            if (!soil.is(Blocks.FARMLAND) || soil.getValue(FarmBlock.MOISTURE)>=7) continue;
            var supply=StationSupply.find(level,root,layout,FrameSocket.Role.RECEIVER,s->s.getEnergyStored()>=16);
            var water=StationSupply.find(level,root,layout,FrameSocket.Role.FLUID,s->s.water()>=250);
            if (supply==null || water==null) break;
            supply.debit(16,0);
            water.debit(0,250);
            if (!level.setBlock(target,soil.setValue(FarmBlock.MOISTURE,7),Block.UPDATE_CLIENTS)) {
                supply.receiveEnergy(16,false);
                water.refill(250);
                break;
            }
            count++;
            paid(level,vessel,16,0);
        }
        return count;
    }
}
