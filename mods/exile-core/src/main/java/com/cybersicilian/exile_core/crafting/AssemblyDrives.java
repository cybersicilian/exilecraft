package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.StrokeDrive;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Optional powered tooling on the two ends of a framed Grand Assembly. */
record AssemblyDrives(StrokeDrive arm,StrokeDrive press) {
    static final String KEY="exile_core.grand_assembly.";
    static final MachineSettings.Def MODE=new MachineSettings.Def("tooling",Items.PISTON,KEY+"tooling",2);

    static AssemblyDrives at(FormedMachine m) {
        var right=Direction.from2DDataValue(m.rotation()).getCounterClockWise();
        return new AssemblyDrives(
            new StrokeDrive("arm_work",Bays.at(m,2,1,0),right,1,4),
            new StrokeDrive("press_work",Bays.at(m,0,1,0),right.getOpposite(),2,8));
    }

    static boolean powered(FormedMachine m) {
        return PanelControl.modular(m) && MachineSettings.get(m,MODE)==1;
    }

    void tick(FormedMachine m) {
        boolean run=powered(m) && MachineSettings.running(m);
        arm.tick(m,run);
        press.tick(m,run);
    }
    void disconnect(FormedMachine m) { arm.release(m); press.release(m); }

    List<MachinePanel.Gauge> gauges(FormedMachine m,List<MachinePanel.Gauge> base) {
        var gauges=new ArrayList<MachinePanel.Gauge>();
        for (var drive:List.of(arm,press)) {
            boolean isArm=drive==arm;
            var progress=drive.progress(m);
            gauges.add(new MachinePanel.Gauge(Cue.Gauge.PROGRESS,isArm?Items.HOPPER:Items.PISTON,
                    progress,drive.ready(m)?"✓":progress>=1?"×":Integer.toString(Math.round(progress*100)),
                    progress>=1?"":"%",KEY+(isArm?"arm":"press")));
        }
        gauges.addAll(base);
        return List.copyOf(gauges);
    }

    /** Pressing an empty grid requests exactly one matched set through the arm.
     * A prepared grid skips the arm. Manual bench operation remains independent. */
    void use(FormedMachine m,ServerPlayer player,CraftingStumpBlockEntity table,boolean supply) {
        if (!MachineSettings.running(m)) { Cue.no(player,table.getBlockPos(),Why.BUSY); return; }
        if (supply && !table.gridEmpty()) { Cue.no(player,table.getBlockPos(),Why.FULL); return; }
        if (!supply && !press.ready(m)) { Cue.no(player,press.shaft(),Why.TURNED); return; }
        if (table.gridEmpty()) {
            if (table.last()==null) { Cue.no(player,table.getBlockPos(),Why.MISSING); return; }
            if (!arm.take(m)) { Cue.no(player,arm.shaft(),Why.TURNED); return; }
            if (RecipeRack.layOut(player,table,table.last(),supply?RecipeRack.MAX_SETS:1)==0) {
                Cue.no(player,table.getBlockPos(),Why.MISSING);
                return;
            }
        }
        if (!supply && !table.gridEmpty() && !table.isRemoved()
                && m.level().isLoaded(table.getBlockPos()) && m.level().getBlockEntity(table.getBlockPos())==table
                && m.level().mayInteract(player,table.getBlockPos()) && MachineSettings.running(m)) {
            if (press.take(m)) table.craft(player,false);
            else Cue.no(player,press.shaft(),Why.TURNED);
        }
    }
}
