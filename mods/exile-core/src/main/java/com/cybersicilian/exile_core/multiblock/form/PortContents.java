package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;

/** Read the very same faces pipes can use, only while the owning, loaded controller still
 * provides them. No adjacent inventory, kept station, chunk load or simulated transfer. */
public final class PortContents {
    private static final ResourceLocation FE=ResourceLocation.fromNamespaceAndPath("neoforge","energy");
    private PortContents() {}

    public static void read(FormedMachine machine,List<MachinePanel.Port> ports,Consumer<PanelResource> add) {
        var level=machine.level();
        int remaining=PanelResource.MAX;
        // Read vessels and stores before the potentially long list of individual slots.
        // Neither pass visits an unrelated or a non-public handler.
        for (int pass=0;pass<2 && remaining>0;pass++) {
            for(int i=0;i<ports.size() && i<PanelResource.MAX_PORTS && remaining>0;i++) {
                var port=ports.get(i);
                boolean inventory=switch (port.link()) {
                    case ITEM_IN,ITEM_OUT,ITEMS -> true;
                    default -> false;
                };
                if (inventory!=(pass==1) || port.access()!=MachinePanel.Access.DIRECT || !level.isLoaded(port.at())) continue;
                var link=FormedConnection.at(level,port.at());
                if (link==null || link.master()!=machine || !link.part().equals(port.part()) || !link.open()) continue;
                switch(port.link()) {
                    case FLUID,FLUID_IN,FLUID_OUT,ACID,WATER,TRITIUM,FUEL -> {
                        var tanks=FormedFluidFaces.at(level,port.at());
                        if (tanks==null) continue;
                        int n=Math.min(remaining,tanks.getTanks());
                        for(int j=0;j<n;j++) {
                            int cap=tanks.getTankCapacity(j);
                            if (cap<=0) continue;
                            add.accept(PanelResource.tank("tank."+i+"."+j,i,j,tanks.getFluidInTank(j),cap));
                            remaining--;
                        }
                    }
                    case POWER_IN,POWER_OUT,POWER -> {
                        var bank=FormedEnergyFaces.at(level,port.at());
                        if (bank==null || bank.getMaxEnergyStored()<=0) continue;
                        add.accept(PanelResource.energy("charge."+i+".0",i,0,FE,bank.getEnergyStored(),bank.getMaxEnergyStored()));
                        remaining--;
                    }
                    case ITEM_IN,ITEM_OUT,ITEMS -> {
                        var items=FormedItemFaces.at(level,port.at());
                        if (items==null) continue;
                        int n=Math.min(remaining,items.getSlots());
                        for(int j=0;j<n;j++) {
                            var stack=items.getStackInSlot(j);
                            add.accept(PanelResource.item("item."+i+"."+j,i,j,stack,stack.getCount(),items.getSlotLimit(j)));
                            remaining--;
                        }
                    }
                    default -> {}
                }
            }
        }
    }
}
