package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Access;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Port;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Locate connections from the same rotated layout and fittings that route the actual work. */
final class MachinePorts {
    private MachinePorts() {}

    static List<Port> of(FormedMachine m) {
        List<Port> ports = new ArrayList<>();
        if (FormBehaviours.of(m.definition()).orElse(null) instanceof StockMachine machine) {
            var stock = machine.ports(m);
            add(ports, m, stock.inlet(), Link.ITEM_IN);
            if (!stock.outlet().isEmpty()) add(ports, m, stock.outlet(), Link.ITEM_OUT);
        }
        var profile = Fittings.of(m);
        for (var port : profile.ports()) add(ports, m, port.part(), port.link());
        for (var mount : profile.mounts()) {
            var link = switch (mount.role()) {
                case "deliver", "dispatch" -> Link.CHUTE;
                default -> Link.valueOf(mount.role().toUpperCase(java.util.Locale.ROOT));
            };
            Fittings.site(m, mount).ifPresent(site -> {
                var access = Access.UNLOADED;
                if (m.level() != null && m.level().isLoaded(site.at())) {
                    var state = m.level().getBlockState(site.at());
                    access = mount.matches(state) ? Access.FITTED : state.canBeReplaced() ? Access.OPEN : Access.OBSTRUCTED;
                }
                ports.add(new Port(link, site.at(), mount.part(), access, site.face()));
            });
        }
        if (!profile.instrument().isEmpty()) add(ports, m, profile.instrument(), Link.DIAL);
        // Stable native indices keep resource samples and the transfer governor independent of refits.
        if (m instanceof FormedMasterBlockEntity master) ports.addAll(FrameTelemetry.connections(master));
        return List.copyOf(ports);
    }

    private static void add(List<Port> ports, FormedMachine m, String part, Link link) {
        var layout = m.layout();
        // A kept station can share a name with its surrounding skin (the Grand Assembly).
        if (link == Link.STATION || link == Link.SHELF || link == Link.ITEMS) for (var cell : layout.kept()) {
            if (cell.part().equals(part)) {
                ports.add(direct(m, link, part, m.worldPos(cell)));
                return;
            }
        }
        var bounds = layout.bounds();
        FormLayout.PartCell best = null;
        int bestScore = -1;
        for (var cell : layout.cellsOf(part)) {
            int score = 0;
            for (var side : Direction.values()) {
                if (layout.partAt(cell.dx() + side.getStepX(), cell.dy() + side.getStepY(), cell.dz() + side.getStepZ()).isPresent())
                    continue;
                // Prefer an outside face. A gap in a stroke or a kept machine is not a good place for a pipe.
                boolean outer = switch (side) {
                    case DOWN -> cell.dy() == bounds.minY();
                    case UP -> cell.dy() == bounds.maxY();
                    case NORTH -> cell.dz() == bounds.minZ();
                    case SOUTH -> cell.dz() == bounds.maxZ();
                    case WEST -> cell.dx() == bounds.minX();
                    case EAST -> cell.dx() == bounds.maxX();
                };
                if (!outer) continue;
                boolean hopper = side == Direction.DOWN && link == Link.ITEM_OUT || side == Direction.UP && link == Link.ITEM_IN;
                score += hopper ? 16 : side.getAxis().isHorizontal() ? 2 : 1;
            }
            if (score > bestScore) {
                best = cell;
                bestScore = score;
            }
        }
        if (best != null) ports.add(direct(m, link, part, m.worldPos(best)));
    }

    private static Port direct(FormedMachine m, Link link, String part, BlockPos at) {
        var access = m.level() != null && m.level().isLoaded(at) ? Access.DIRECT : Access.UNLOADED;
        return new Port(link, at, part, access, null);
    }

    /** Only item paths we own. Kept stations and general storage keep their own access rules. */
    static List<MachineSettings.Def> withValves(FormedMachine m, List<MachineSettings.Def> settings) {
        var links = Fittings.of(m).ports();
        boolean feed = links.stream().anyMatch(p -> p.link() == Link.ITEM_IN);
        boolean eject = links.stream().anyMatch(p -> p.link() == Link.ITEM_OUT);
        if (FormBehaviours.of(m.definition()).orElse(null) instanceof StockMachine processor) {
            var ports = processor.ports(m);
            feed |= !ports.inlet().isEmpty();
            eject |= !ports.outlet().isEmpty();
        }
        if (!feed && !eject) return settings;
        var result = new ArrayList<>(settings);
        if (feed) result.add(MachineSettings.FEED);
        if (eject) result.add(MachineSettings.EJECT);
        return List.copyOf(result);
    }
}
