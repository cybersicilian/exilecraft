package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.work.Step;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * A formed machine's tell when its behaviour gives none for the part looked at (#2627): read off its panel
 * ({@link MachinePanelSource}), the same readings its plate shows. The first gauge is the dial; every gauge is a slip
 * line; the panel's state gives the next step where it names one: starved with a wanted thing asks for it, blocked
 * shows the brass mark at its spot. A behaviour that tells for itself ({@link FormedBehaviour#tell}) wins.
 */
final class FormTells {
    private FormTells() {}

    /** Null when the behaviour has no panel, or the panel has nothing to read. */
    @Nullable
    static Tell fromPanel(FormedBehaviour behaviour, FormedMachine machine) {
        if (!(behaviour instanceof MachinePanelSource panel)) return null;
        List<MachinePanel.Gauge> gauges = panel.gauges(machine);
        Tell.Dial dial = gauges.isEmpty() ? null : dial(gauges.get(0));
        Step next = next(panel.state(machine), machine);
        if (dial == null && next == null) return null;
        List<Tell.Figure> lines = new ArrayList<>();
        for (MachinePanel.Gauge g : gauges) lines.add(figure(g));
        return new Tell.Reading(dial, next, lines);
    }

    static Tell.Dial dial(MachinePanel.Gauge g) {
        return Tell.Dial.of(g.kind(), g.share(), new ItemStack(g.icon()));
    }

    /** A gauge as a slip line: heat, time and fuel by the skills that read them, the rest always read. */
    static Tell.Figure figure(MachinePanel.Gauge g) {
        String line = switch (g.kind()) {
            case HEAT -> Tell.Figure.HEAT;
            case TIME -> Tell.Figure.TIME;
            case FUEL -> Tell.Figure.FUEL;
            default -> Tell.Figure.COUNT;
        };
        MutableComponent value = Component.literal(g.figure());
        if (!g.unit().isEmpty()) value.append(" ").append(Component.translatable(g.unit()));
        return new Tell.Figure(line, new ItemStack(g.icon()), value);
    }

    @Nullable
    static Step next(MachinePanel.State state, FormedMachine machine) {
        return switch (state.kind()) {
            case STARVED -> state.wanted().isEmpty() ? null : Step.Load.of("input",
                    s -> ItemStack.isSameItem(s, state.wanted()), state.wanted().copyWithCount(1));
            case BLOCKED -> new Step.Blocked(List.of(state.at() == null ? machine.controllerPos() : state.at()));
            default -> null;
        };
    }
}
