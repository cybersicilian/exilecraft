package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.fit;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Access;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Port;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Row;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Positions are signed block offsets from the controller, in world axes even after rotation. */
final class PortTable {
    enum Column { TYPE, PART, MODE, POSITION }

    record Sort(Column column, boolean descending) {
        Sort by(Column next) { return new Sort(next, next == column && !descending); }
    }

    private final Font font;
    private final int width, type, part, mode, axes;
    private final boolean feed, eject;
    private final BlockPos origin;
    private final Consumer<Port> locate;

    PortTable(Font font, int width, BlockPos origin, Consumer<Port> locate) {
        this(font,width,origin,locate,true,true);
    }

    PortTable(Font font, int width, BlockPos origin, Consumer<Port> locate, boolean feed, boolean eject) {
        this.feed=feed;
        this.eject=eject;
        this.font = font;
        this.width = width;
        this.origin = origin;
        this.locate = locate;
        type = Math.clamp(width / 4, 61, 77);
        mode = Math.clamp(width / 5, 46, 62);
        axes = Math.clamp(width / 4, 57, 87);
        part = width - type - mode - axes - 14;
    }

    private String currentMode(Port port) {
        if ((port.access() == Access.DIRECT || port.access() == Access.FITTED)
                && (!feed && port.link() == MachinePanel.Link.ITEM_IN
                || !eject && (port.link() == MachinePanel.Link.ITEM_OUT || port.link() == MachinePanel.Link.CHUTE))) return "closed";
        return mode(port);
    }

    private static String mode(Port p) {
        if (p.access() != Access.DIRECT && p.access() != Access.PAIRED)
            return p.access().name().toLowerCase(Locale.ROOT);
        return switch (p.link()) {
            case ITEM_IN, FLUID_IN, POWER_IN, FUEL, WATER, BEAM -> "in";
            case ITEM_OUT, FLUID_OUT, POWER_OUT -> "out";
            case ITEMS, FLUID, POWER, STORAGE, SHELF -> "both";
            case DIAL -> "read";
            case SHAFT, TRITIUM -> "link";
            default -> "use";
        };
    }

    private static Component type(Port p) {
        return switch (p.link()) {
            case ITEM_IN, ITEM_OUT, ITEMS -> tr("port.items.name");
            case FLUID_IN, FLUID_OUT, FLUID -> tr("port.fluid.name");
            case POWER_IN, POWER_OUT, POWER -> tr("port.power.name");
            case TRITIUM -> tr("port.tritium.name");
            default -> tr("port." + p.link().id());
        };
    }

    private static Component part(Port p) {
        if (p.part().isBlank()) return type(p);
        var words = new StringBuilder();
        for (var word : p.part().split("_")) if (!word.isEmpty()) {
            if (!words.isEmpty()) words.append(" ");
            words.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return Component.translatableWithFallback(MachineRows.KEY + "part." + p.part(), words.toString());
    }

    static Component name(Port p) {
        var result = part(p).copy().append(" · ").append(type(p)).append(" · ").append(tr("mode." + mode(p)));
        if (p.face() != null) result.append(" · ").append(tr("face." + p.face().getSerializedName()));
        if (p.access() == Access.PAIRED) result.append(" · ").append(tr("mode.paired"));
        return result;
    }

    static Component help(Port p) {
        return tr("port." + p.link().id() + ".help").copy().append(" ").append(tr("action.locate", p.at().toShortString()));
    }

    List<Row> arrange(List<Port> ports, Sort sort, Consumer<Sort> choose) {
        var result = new ArrayList<Row>();
        var head = new ArrayList<Cell>();
        head.add(header(Column.TYPE, type, sort, choose));
        head.add(header(Column.PART, part, sort, choose));
        head.add(header(Column.MODE, mode, sort, choose));
        head.add(header(Column.POSITION, axes + 14, sort, choose));
        result.add(new Row(null, head));
        var sorted = new ArrayList<>(ports);
        Comparator<Port> order = switch (sort.column()) {
            case TYPE -> Comparator.comparing(Port::link);
            case PART -> Comparator.comparing(p -> part(p).getString(), String.CASE_INSENSITIVE_ORDER);
            case MODE -> Comparator.comparing(this::currentMode);
            case POSITION -> Comparator.comparingInt(p -> p.at().distManhattan(origin));
        };
        sorted.sort(sort.descending() ? order.reversed() : order);
        for (var p : sorted) result.add(new Row(null, List.of(entry(p))));
        return result;
    }

    private Cell header(Column column, int w, Sort sort, Consumer<Sort> choose) {
        var name = tr("port.column." + column.name().toLowerCase(Locale.ROOT));
        boolean active = column == sort.column();
        var title = fit(font, name, w - (active ? 14 : 4));
        return new Cell(w, name, column == Column.POSITION ? tr("port.offset", origin.toShortString()) : tr("port.sort"),
                () -> choose.accept(sort.by(column)), null, null, (g, x, y, lit) -> {
                    int colour = DuskArt.opaque(lit || active ? Dusk.GILT_HI : Dusk.HEADING);
                    if (column == Column.POSITION) {
                        int edge = x + axes;
                        for (int i = 0; i < 3; i++) {
                            String axis = "XYZ".substring(i, i + 1);
                            g.drawString(font, axis, edge - (2 - i) * (axes / 3) - font.width(axis), y + 5, colour, false);
                        }
                    } else g.drawString(font, title, x + 2, y + 5, colour, false);
                    if (active) MachineKit.caret(g, x + w - 8, y + 9, sort.descending(), colour);
                });
    }

    private Cell entry(Port p) {
        var icon = new ItemStack(MachineKit.icon(p.link()));
        var resource = fit(font, type(p), type - 21);
        var partName = fit(font, part(p), part - 4);
        var label = fit(font, tr("mode." + currentMode(p)), mode - 4);
        var d = p.at().subtract(origin);
        boolean fault = p.access() == Access.OBSTRUCTED || p.access() == Access.UNLOADED || p.access() == Access.UNPAIRED;
        var caption = currentMode(p).equals("closed") ? name(p).copy().append(" · ").append(tr("mode.closed")) : name(p);
        return new Cell(width, caption, help(p), () -> locate.accept(p), null, null, (g, x, y, lit) -> {
            if (lit) g.fill(x, y, x + width, y + 18, DuskArt.opaque(Dusk.BUTTON_LIT));
            int cream = DuskArt.opaque(Dusk.TEXT);
            g.renderItem(icon, x, y + 1);
            g.drawString(font, resource, x + 18, y + 5, cream, false);
            g.drawString(font, partName, x + type + 2, y + 5, cream, false);
            g.drawString(font, label, x + type + part + 2, y + 5,
                    DuskArt.opaque(fault ? Dusk.CALORIES : p.access() == Access.FITTED ? Dusk.STAMINA : Dusk.GILT_HI), false);
            int end = x + width - 14;
            coordinate(g, end - 2 * (axes / 3), y, d.getX());
            coordinate(g, end - axes / 3, y, d.getY());
            coordinate(g, end, y, d.getZ());
            DuskArt.bitmap(g, end + 5, y + 6, HudGlyph.EYE.rows(), 5, 5, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.GILT));
        }).pointing(p.at());
    }

    private void coordinate(GuiGraphics g, int edge, int y, int n) {
        String s = n > 0 ? "+" + n : Integer.toString(n);
        g.drawString(font, s, edge - font.width(s), y + 5, DuskArt.opaque(n == 0 ? Dusk.MUTED : Dusk.TEXT), false);
    }
}
