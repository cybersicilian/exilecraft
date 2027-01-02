package com.cybersicilian.exile_core.smelting;

import static com.cybersicilian.exile_core.smelting.SinteringFurnace.*;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.StrokeDrive;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** The crown performs real work in addition to electrical heating. The hot
 * tray is separate from the cold inventory already exposed on the chute. */
final class SinterTools {
    private static final String HOT="sinter_cooling", HEAT="sinter_heat";
    private static final int COOL=100;

    private SinterTools() {}

    private static StrokeDrive crown(FormedMachine m,int jobs) {
        return new StrokeDrive("ram_work",Bays.at(m,0,2,-2),Direction.UP,Math.clamp(jobs,1,8)*2,8);
    }
    private static int jobs(FormedMachine m) {
        return Math.clamp(PanelControl.jobs(m,MachinePanels.upgrades(m).stats().jobs()),1,8);
    }
    private static BlockPos vent(FormedMachine m) { return Bays.at(m,2,3,-2); }

    /** The vent is above the casing on the outlet side. Keep the chute accessible below. */
    static int cooling(FormedMachine m) {
        var at=vent(m);
        var l=m.level();
        if (l.isOutsideBuildHeight(at) || !l.hasChunkAt(at) || !l.shouldTickBlocksAt(at)) return 0;
        var state=l.getBlockState(at);
        if (state.isAir()) return 1;
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("create:encased_fan")
                || state.getOptionalValue(BlockStateProperties.FACING).orElse(null)!=Direction.UP
                || l.isOutsideBuildHeight(at.above()) || !l.getBlockState(at.above()).isAir()) return 0;
        float rpm=KineticSpeed.at(l,at);
        return Float.isFinite(rpm) && rpm>=16?4:0;
    }

    private static boolean ram(FormedMachine m) {
        var at=Bays.at(m,0,1,-2);
        return m.level().hasChunkAt(at) && FormedParts.loadedMaster(m.level(),at).orElse(null)==m;
    }

    static void release(FormedMachine m) {
        crown(m,1).release(m);
    }

    static void tick(FormedMachine m,ServerLevel level) {
        if (!PanelControl.modular(m) && !m.data().contains(HOT)) {
            release(m);
            return;
        }
        if (m.data().contains(HOT)) {
            release(m);
            int loss=cooling(m);
            if (loss==0) return;
            int previous=m.data().getInt(HEAT);
            int remaining=Math.max(0,previous-loss);
            m.data().putInt(HEAT,remaining);
            if (remaining>0) {
                if (level.getGameTime()%8==0) {
                    var p=vent(m);
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,p.getX()+.5,p.getY()+1,p.getZ()+.5,
                            1,.07,.08,.07,.01);
                    m.changed();
                }
                return;
            }
            var cold=stock(m);
            var items=hot(m).table();
            if (!cold.fits(items)) {
                // Report the final cooling step once, even when nothing can unload.
                if (previous>0) m.changed();
                return;
            }
            for (var item:items) cold.lay(item);
            m.data().remove(HOT);
            m.data().remove(HEAT);
            save(m,cold);
            return;
        }
        // The selected tooling count determines how many full strokes the
        // gearbox must wind. Upgrading mid-cycle cannot issue extra work.
        if (m.data().getCompound(STOCK).isEmpty() || !MachineSettings.running(m)) { release(m); return; }
        if (level.getGameTime()%10==0 || !m.data().contains("ram_load")) {
            int load=stock(m).total()>0 && ram(m) && cooling(m)>0?jobs(m):0;
            m.data().putInt("ram_load",load);
        }
        int load=m.data().getInt("ram_load");
        crown(m,load).tick(m,load>0);
    }

    static FormedStock hot(FormedMachine m) {
        return FormedStock.read(m.data(),HOT,OUTPUT_SLOTS,m.level().registryAccess());
    }

    static MachinePanel.State issue(FormedMachine m) {
        if (!PanelControl.modular(m)) return null;
        if (cooling(m)==0) return PanelReadings.state(MachinePanel.Kind.BLOCKED,"ram_vent")
                .pointing(vent(m),ItemStack.EMPTY);
        if (m.data().contains(HOT)) return m.data().getInt(HEAT)<=0?PanelReadings.full(m,OUTPUT)
                :PanelReadings.state(MachinePanel.Kind.WORKING,"ram_hot");
        if (stock(m).total()>0 && (!ram(m) || !crown(m,jobs(m)).ready(m)))
            return PanelReadings.state(MachinePanel.Kind.STARVED,"ram_shaft")
                    .pointing(crown(m,1).shaft(),new ItemStack(Items.PISTON));
        return null;
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m,List<MachinePanel.Gauge> base) {
        if (!PanelControl.modular(m)) return base;
        var all=new ArrayList<>(base);
        float ram=crown(m,jobs(m)).progress(m);
        float heat=Math.clamp((float)m.data().getInt(HEAT)/COOL,0,1);
        all.add(new MachinePanel.Gauge(Cue.Gauge.PROGRESS,Items.PISTON,ram,Integer.toString(Math.round(ram*100)),
                "%","exile_core.machine.reading.ram"));
        all.add(new MachinePanel.Gauge(Cue.Gauge.HEAT,Items.BLAZE_POWDER,heat,Integer.toString(Math.round(heat*100)),
                "%","exile_core.machine.reading.tray"));
        return List.copyOf(all);
    }

    /** One short-lived session per work deadline. Read-only quotes do not
     * release a stroke or put anything on the tray. */
    static final class Stroke {
        final FormedMachine machine;
        final List<ItemStack> prior;
        final int limit;
        int spent;

        Stroke(FormedMachine m,FormedStock stock) {
            machine=m;
            prior=PanelControl.modular(m)?stock.table().stream().map(ItemStack::copy).toList():null;
            limit=prior==null?Integer.MAX_VALUE:jobs(m);
        }

        Status admit(boolean execute) {
            // A frame change cannot clear a paid tray or let a later stroke replace it.
            if (machine.data().contains(HOT)) return Status.FULL;
            if (prior==null) return Status.READY;
            if (!MachineSettings.running(machine)) return Status.SIGNAL;
            if (cooling(machine)==0) return Status.FULL;
            if (spent>=limit || !ram(machine)) return Status.CHAMBER;
            var drive=crown(machine,limit);
            if (spent==0 && !(execute?drive.take(machine):drive.ready(machine))) return Status.POWER;
            if (execute) spent++;
            return Status.READY;
        }

        void finish(FormedStock stock) {
            if (prior==null || spent==0) return;
            // Keep previously cooled stacks, including merges into a partly full stack.
            // Subtract exact item components before publishing the paid hot inventory.
            var now=stock.lift(-1);
            for (var old:prior) {
                int n=old.getCount();
                for (var item:now) {
                    if (!ItemStack.isSameItemSameComponents(old,item)) continue;
                    int take=Math.min(n,item.getCount());
                    item.shrink(take);
                    n-=take;
                    if (n==0) break;
                }
                stock.lay(old);
            }
            var tray=FormedStock.empty(OUTPUT_SLOTS);
            for (var stack:now) if (!stack.isEmpty()) tray.lay(stack);
            tray.write(machine.data(),HOT,machine.level().registryAccess());
            machine.data().putInt(HEAT,COOL);
            machine.data().remove("ram_load");
        }
    }
}
