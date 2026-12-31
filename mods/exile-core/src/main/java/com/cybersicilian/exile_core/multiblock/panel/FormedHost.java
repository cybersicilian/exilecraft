package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * A formed machine as a panel host (#2556): its definition names it and gives its era and upgrade slots, its
 * behaviour's {@link MachinePanelSource} fills the bands, its control part carries the plate. What the panel kit did
 * for formed machines before hosts, unchanged.
 */
public record FormedHost(FormedMachine machine) implements MachineHost {
    private Optional<MachinePanelSource> source() { return MachinePanels.source(machine); }

    @Override
    public Level level() { return machine.level(); }

    @Override
    public BlockPos controllerPos() { return machine.controllerPos(); }

    @Override
    public CompoundTag data() { return machine.data(); }

    @Override
    public void changed() { machine.changed(); }

    @Override
    public List<BlockPos> signalCells() { return machine.signalCells(); }

    @Override
    public Component name() { return MachinePanels.name(machine); }

    @Override
    public MachinePanel.Era era() { return MachinePlates.era(machine); }

    @Override
    public List<MachinePanel.Gauge> gauges() { return PanelControl.gauges(machine, source().map(s -> s.gauges(machine)).orElse(List.of())); }

    @Override
    public MachinePanel.State state() {
        return source().map(s -> s.state(machine)).orElseGet(() -> {
            if (machine instanceof FormedMasterBlockEntity be && be.getLevel()!=null) {
                var body=be.body();
                if (body.moving(be,be.level().getGameTime()))
                    return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.empty());
                if (body.state()!=MachinePanel.Kind.IDLE)
                    return MachinePanel.State.of(body.state(),Component.empty());
            }
            return MachinePanel.State.of(MachinePanel.Kind.IDLE,Component.translatable("exile_core.machine.why.unknown"));
        });
    }

    @Override
    public MachinePanel.Flow flow() {
        return BatchClock.display(machine.data(), source().map(s -> s.flow(machine)).orElse(MachinePanel.Flow.NONE));
    }

    @Override
    public MachinePanel.Recipe recipe() {
        var manual = OrderBook.enabled(machine) ? MachinePanel.Recipe.NONE
                : source().map(s -> s.recipe(machine)).orElse(MachinePanel.Recipe.NONE);
        return OrderBook.show(machine, manual);
    }

    @Override
    public List<PanelSignals.Point> instruments() {
        return source().map(s -> s.instruments(machine)).orElse(List.of());
    }

    @Override
    public List<PanelResource> panelContents() {
        return source().map(s -> s.panelContents(machine)).orElse(List.of());
    }

    @Override
    public List<MachinePanel.Job> jobs() { return source().map(s -> s.jobs(machine)).orElse(List.of()); }

    @Override
    public List<MachinePanel.Port> ports() { return MachinePorts.of(machine); }

    @Override
    public List<MachineSettings.Def> settings() {
        return PanelControl.settings(machine, MachinePorts.withValves(machine, source().map(MachinePanelSource::settings).orElse(List.of())));
    }

    @Override
    public MultiblockDefinition.UpgradeSpec upgradeSpec() { return MachinePanels.spec(machine); }

    @Override
    public List<BlockPos> footprint() { return MachinePanels.footprint(machine); }

    @Override
    public Optional<BlockPos> workCell() { return MachinePanels.workCell(machine); }

    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        return source().map(s -> s.act(machine, player, action, arg, value)).orElse(false);
    }

    @Override
    public void refreshPlate() { MachinePlates.refresh(machine); }
}
