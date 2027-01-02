package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.power.fusion.FusionReactor;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Lower service course. These fittings can only restrict the host's existing
 * fuel and beam paths. They never fire the laser, create fuel or ignite plasma. */
public final class FusionServices {
    private static final String KEY="exile_core.fusion_service.";
    static final MachineSettings.Def RESERVE=new MachineSettings.Def("fuel_reserve",Items.GLASS_BOTTLE,KEY+"reserve",4);
    static final MachineSettings.Def SHUTTER=new MachineSettings.Def("beam_shutter",Items.BLAZE_POWDER,KEY+"shutter",3);
    private FusionServices() {}

    public static boolean installed(FormedMachine m) {
        return FusionReactor.ID.equals(m.definition()) && PanelControl.modular(m) && !FramePlans.originalRing(m);
    }

    private static boolean panel(FormedMachine m,int x) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        var face=Direction.from2DDataValue(m.rotation());
        var post=Bays.at(m,x,-1,0);
        if (!level.hasChunkAt(post) || !level.shouldTickBlocksAt(post)
                || !(level.getBlockEntity(post) instanceof FormedPartBlockEntity part)
                || part.isRemoved() || !part.fitted() || !(m instanceof FormedMasterBlockEntity master)
                || FormedParts.loadedMaster(level,post).orElse(null)!=master) return false;
        return part.rack().role(face)==FrameSocket.Role.PANEL && part.rack().enabled(face)
                && FrameSocket.allows(master,post,FrameSocket.Role.PANEL,face) && FrameSocket.clear(level,post,face);
    }

    public static int available(FormedMachine m,int stored) {
        if (!installed(m)) return stored;
        int keep=switch (MachineSettings.get(m,RESERVE)) {
            case 1 -> 1;
            case 2 -> 3;
            case 3 -> 6;
            default -> 0;
        };
        if (keep==0) return stored;
        return panel(m,-2)?Math.max(0,stored-keep):0;
    }

    public static long beamCapacity(FormedMachine m,long base,long oneStart) {
        if (!installed(m)) return base;
        int mode=MachineSettings.get(m,SHUTTER);
        if (mode==0) return base;
        if (mode==2 || !panel(m,2)) return 0;
        return Math.min(base,Math.max(0,oneStart));
    }

    public static MachinePanel.State fault(FormedMachine m) {
        if (!installed(m)) return null;
        if (MachineSettings.get(m,RESERVE)!=0 && !panel(m,-2))
            return PanelReadings.state(MachinePanel.Kind.BLOCKED,"fuel_post")
                    .pointing(Bays.at(m,-2,-1,0),ItemStack.EMPTY);
        if (MachineSettings.get(m,SHUTTER)==1 && !panel(m,2))
            return PanelReadings.state(MachinePanel.Kind.BLOCKED,"laser_post")
                    .pointing(Bays.at(m,2,-1,0),ItemStack.EMPTY);
        return null;
    }
}
