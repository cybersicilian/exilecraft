package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Row;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.multiblock.service.ServiceLink;
import com.cybersicilian.exile_core.multiblock.service.ServiceYards;
import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** A thermal bed or a driven condenser offsets the inspection cabinet's cooling
 * load. Never cool, start or modify the installation being inspected. */
record StationHeat(Row<FrameTool> row, int saved, int pumps, int sections, boolean bank) {
    static final int THERMAL=11;
    private static final StationHeat NONE=new StationHeat(null,0,0,0,false);
    static boolean accepts(String host,FrameTool item) {
        return item.spec.yard() && host.equals(item.spec.host()) && "heat_exchanger".equals(item.spec.rule())
                && (StationPanel.GREENHOUSE.equals(host) && item.series.equals("yard_greenhouse")
                    || StationPanel.RBMK.equals(host) && item.series.equals("yard_rbmk"));
    }

    static int relief(int charge,int age,int sections,boolean radiator,boolean bank,int pumps) {
        if (charge<2 || bank && pumps<3) return 0;
        int stages=1+Math.min(2,sections)+(radiator?1:0);
        return Math.min(charge-1,(bank?2:1)*stages+age/2);
    }

    static StationHeat inspect(NativeAccess access,int charge) {
        String host=access.design().drawing().block();
        if (!StationPanel.exteriorMarker(host)) return NONE;
        var row=StationTools.pick(access,THERMAL);
        if (row==null || !accepts(host,row.tool().value())) return NONE;
        var level=access.level();
        var address=row.face();
        var at=RackGrid.pos(address.at());
        var face=RackGrid.side(address);
        var family=ResourceLocation.parse(host);
        String rule=row.tool().value().spec.rule();
        var yard=ServiceYards.atFace(level,access.root(),family,at,face,rule);
        if (!yard.built()) return NONE;
        boolean bank=StationPanel.RBMK.equals(host);
        int pumps=0;
        if (bank) {
            var link=new ServiceLink(at.relative(face),access.root(),face,family);
            for (var cell:ServiceYards.completeAtFace(level,access.root(),family,at,face,rule)) {
                if (!"F".equals(cell.key())) continue;
                var pos=cell.at(link);
                if (level.hasChunkAt(pos) && level.shouldTickBlocksAt(pos) && KineticSpeed.at(level,pos)>0) pumps++;
            }
        }
        int saved=relief(charge,row.tool().age(),yard.sections(),yard.upgraded(),bank,pumps);
        return new StationHeat(row,saved,pumps,yard.sections(),bank);
    }

    String settle(ServerLevel level) {
        if (row==null) return "";
        RackGrid.report(level,row.face(),saved>0?QueueView.Status.READY:QueueView.Status.POWER);
        // The electric meter belongs to the cabinet. Mechanical drive is measured by Create.
        if (saved>0) RackGrid.paid(level,row,Double.NaN);
        String name=bank?"Condenser bank • "+pumps+"/3 pumps turning":"Thermal bed";
        return "\n"+name+" • "+sections+" extensions • "+saved*EnergyUnits.JOULES_PER_FE+" J saved on inspection";
    }
}
