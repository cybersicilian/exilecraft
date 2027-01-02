package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Short, read-only instrument line for a service frame. A closed port is
 * different from an empty port. Never infer power from stored charge. */
final class ServiceInstrument {
    private ServiceInstrument() {}
    static String read(ServerLevel world,ServicePosts.Contact contact,NativeFrames.Drawing drawing) {
        var target=contact.target();
        var pos=contact.port();
        var side=contact.side();
        var state=world.getBlockState(target);
        var mode=drawing.site().instrument();
        var parts=new java.util.ArrayList<String>();
        for (String key:mode.split(",")) {
            switch (key) {
                case "rpm" -> parts.add(String.format(java.util.Locale.ROOT,"↻ %.1f rpm",KineticSpeed.at(world,target)));
                case "charge" -> {
                    var port=world.getCapability(Capabilities.EnergyStorage.BLOCK,pos,side);
                    if (port!=null && port.getMaxEnergyStored()>0)
                        parts.add("⚡ "+(long)port.getEnergyStored()*EnergyUnits.JOULES_PER_FE+" J");
                    else parts.add("⚠ Power port closed");
                }
                case "liquid" -> {
                    var port=world.getCapability(Capabilities.FluidHandler.BLOCK,pos,side);
                    if (port==null || port.getTanks()<=0) parts.add("⚠ Fluid port closed");
                    else {
                        long amount=0;
                        int end=Math.min(32,port.getTanks());
                        for (int i=0;i<end;i++) amount+=port.getFluidInTank(i).getAmount();
                        parts.add("≋ "+amount+(end<port.getTanks()?"+":"")+" mB");
                    }
                }
                case "items" -> {
                    var port=world.getCapability(Capabilities.ItemHandler.BLOCK,pos,side);
                    if (port==null || port.getSlots()==0) parts.add("⚠ Item port closed");
                    else {
                        long total=0;
                        int end=Math.min(128,port.getSlots());
                        for (int i=0;i<end;i++) total+=port.getStackInSlot(i).getCount();
                        parts.add("▤ "+total+(end<port.getSlots()?"+":"")+" items");
                    }
                }
                case "contact" -> parts.add("✓ "+drawing.site().witnesses().size()+" checks • "+side.getName());
                case "signal" -> {
                    if (state.hasAnalogOutputSignal()) parts.add("◇ "+state.getAnalogOutputSignal(world,target)+"/15");
                }
                default -> {
                    String value=ServiceSite.property(state,key);
                    if (!value.isBlank()) parts.add(key.replace('_',' ')+" "+value.replace('_',' '));
                }
            }
        }
        return parts.isEmpty() ? drawing.site().guidance() : String.join("  •  ",parts);
    }
}
