package com.cybersicilian.exile_core.ui.client.machine;

import net.minecraft.resources.ResourceLocation;
import com.cybersicilian.exile_core.alchemy.WaterSupply;
import com.cybersicilian.exile_core.chemistry.dissolving.DissolvingPlant;
import com.cybersicilian.exile_core.chemistry.gaswash.GasWashPlant;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Gauge;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.cybersicilian.exile_core.smelting.SinteringFurnace;
import com.cybersicilian.exile_core.world.capture.SpringHouse;
import java.util.Map;
import java.util.function.Function;

/** Client adapters for tanks already present on synchronized bodies. A texture
 * pack cannot name arbitrary saved fields, query a capability or publish a slot.
 * A remote line's total is never attributed to one local vessel. */
final class PublicVessels {
    private PublicVessels() {}

    record Source(int port,String label,Function<FormedMachine,FormedFluidFaces.Tank> read) {
        String key() { return "tank."+port+".0"; }
        boolean allows(String slot,Gauge g) {
            // A spring exposes the same tank at the spout and the collection basin.
            return label.equals(g.label()) && (key().equals(slot)
                    || port==0 && label.equals(BASIN) && slot.equals("tank.1.0")
                    || !label.equals(BASIN) && slot.equals("tank"));
        }
    }

    private static final ResourceLocation FE=ResourceLocation.fromNamespaceAndPath("neoforge","energy");
    private static final String DIAL="exile_core.machine.reading.";
    private static final String BASIN="exile_core.spring_house.panel.gauge.basin";
    private static final Map<String,Source> VESSELS=Map.of(
            "exile_core:sintering_furnace",new Source(2,DIAL+"argon",SinteringFurnace::gasTank),
            "exile_core:dissolving_plant",new Source(2,DIAL+"acid",DissolvingPlant::tank),
            "exile_core:gas_wash_plant",new Source(2,"exile_core.gas_wash.panel.gas",GasWashPlant::manifold),
            "exile_core:great_cauldron",new Source(0,DIAL+"supply",WaterSupply::tank),
            "exile_core:spring_house",new Source(0,BASIN,SpringHouse::tank));

    static Source source(String id,String key,Gauge gauge) {
        var s=VESSELS.get(id);
        return s!=null && s.allows(key,gauge)?s:null;
    }

    static PanelResource sample(FormedMasterBlockEntity master,String key,Gauge gauge) {
        if(master==null)return null;
        var host=master.definition().toString();
        if(key.startsWith("charge"))return charge(host,key,gauge);
        var source=source(host,key,gauge);
        if(source==null)return null;
        var tank=source.read().apply(master);
        int port=source.label().equals(BASIN) && key.equals("tank.1.0")?1:source.port();
        return PanelResource.tank("tank."+port+".0",port,0,tank.getFluidInTank(0),tank.getTankCapacity(0));
    }

    static boolean volume(Gauge g) {
        return g.unit().equals("exile_core.machine.unit.mb")
                || g.label().equals(BASIN)
                    && g.unit().equals("exile_core.spring_house.panel.unit.mb");
    }

    /** Public FE gauges already carry two integral numbers. This is strictly
     * a view of those numbers, never a read through a neighbour or power link. */
    static PanelResource charge(String host,String key,Gauge g) {
        if(!key.equals("charge.3.0") && !key.equals("charge"))return null;
        boolean eligible=switch(host) {
            case "exile_core:sintering_furnace","exile_core:dissolving_plant" ->
                    g.label().equals(DIAL+"power") && g.unit().equals("exile_core.machine.unit.fe");
            case "exile_core:gas_wash_plant" -> g.label().equals("exile_core.machine_shop.panel.gauge.charge")
                    && g.unit().equals("exile_core.machine_shop.panel.unit.fe");
            default -> false;
        };
        if(!eligible)return null;
        String text=g.figure();
        int cut=text.indexOf('/');
        if(cut<=0 || cut>10 || text.length()-cut>11)return null;
        try {
            int amount=Integer.parseInt(text,0,cut,10);
            int capacity=Integer.parseInt(text,cut+1,text.length(),10);
            if(amount<0 || amount>capacity || capacity<=0)return null;
            var s=PanelResource.energy("charge.3.0",3,0,FE,amount,capacity);
            return matches(s,g)?s:null;
        } catch(NumberFormatException bad) { return null; }
    }

    static boolean matches(PanelResource s,Gauge g) {
        if(s==null || s.capacity()<=0 || !Float.isFinite(g.share()) ||
                Math.abs(g.share()-Math.min(1.,(double)s.amount()/s.capacity()))>.5/255+1e-6)return false;
        if(s.kind()==PanelResource.Kind.ENERGY) return FittingNames.type(g).equals("charge")
                && g.figure().equals(s.amount()+"/"+s.capacity());
        if(s.kind()!=PanelResource.Kind.FLUID || !volume(g))return false;
        if(g.unit().equals("exile_core.machine.unit.mb"))
            return g.figure().equals(s.amount()+"/"+s.capacity());
        // The spring also has a rate dial. Only its stored-volume counter
        // names the single tank, and the tank capacity is fixed by the host.
        return g.figure().equals(Integer.toString(s.amount()));
    }
}
