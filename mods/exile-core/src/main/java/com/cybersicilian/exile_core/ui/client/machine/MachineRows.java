package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.client.DialFace;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Buffer;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Quantity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.ui.client.GhostIcons;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskSlots;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server readings laid out once per snapshot. Wrap entire controls, retaining their original server indices. */
final class MachineRows {
    static final int GAP = 3;
    static final String KEY = "exile_core.machine.";

    @FunctionalInterface
    interface Paint {
        void draw(GuiGraphics g, int x, int y, boolean lit);
    }

    record Cell(int width, Component name, @Nullable Component hint, @Nullable Runnable click,
                @Nullable Runnable right, @Nullable Runnable shift, Paint paint, ItemStack item, @Nullable BlockPos target) {
        Cell(int width, Component name, @Nullable Component hint, @Nullable Runnable click,
             @Nullable Runnable right, @Nullable Runnable shift, Paint paint) {
            this(width, name, hint, click, right, shift, paint, ItemStack.EMPTY, null);
        }
        Cell withItem(ItemStack stack) { return new Cell(width, name, hint, click, right, shift, paint, stack, target); }
        Cell pointing(@Nullable BlockPos at) { return new Cell(width, name, hint, click, right, shift, paint, item, at); }

        Cell(int width, Component name, @Nullable Runnable click, Paint paint) {
            this(width, name, null, click, null, null, paint);
        }
        @Nullable Runnable action(boolean secondary, boolean shifted) {
            return secondary ? right : shifted && shift != null ? shift : click;
        }
    }

    /** A null label gives the whole line to a fixed-column table. */
    record Row(@Nullable Component label, List<Cell> cells, int gap) {
        Row(@Nullable Component label, List<Cell> cells) { this(label, cells, label == null ? 0 : GAP); }
    }

    static final int LABEL = 54;
    private final Font font;
    private final int room, width;
    private final Dusk.Material metal;
    private final MachinePanel panel;
    private final Consumer<MachinePanels.Act> sender;
    private final List<Row> rows = new ArrayList<>();

    MachineRows(Font font, int width, MachinePanel panel) {
        this(font, width, panel, a -> PacketDistributor.sendToServer(a));
    }

    MachineRows(Font font, int width, MachinePanel panel, Consumer<MachinePanels.Act> sender) {
        this.sender = sender;
        this.font = font;
        this.width = width;
        this.room = width - LABEL;
        this.metal = MachinePlate.material(panel.era());
        this.panel = panel;
    }

    List<Row> work(Consumer<MachinePanel.Port> locate, Runnable allPorts, boolean docked) {
        gauges();
        flow();
        production();
        recipes();
        settings();
        record();
        if (!docked) ports(locate, allPorts);
        if (panel.upgrades().slots() > 0 && (docked || rows.size() < 6 || !MachinePage.hasSetup(panel))) sockets();
        if (rows.isEmpty()) {
            var at = tr("position", panel.at().toShortString());
            band("location", List.of(text(at, room)));
        }
        return List.copyOf(rows);
    }

    List<Row> setup(BiConsumer<BlockPos, Component> locate) {
        production();
        var configured = new ArrayList<Cell>();
        for (var s : panel.settings()) if (!s.options().isEmpty()) configured.add(setting(s, room));
        band("settings", configured);
        if (panel.upgrades().slots() > 0) {
            sockets();
            upgrades(locate);
        }
        crew();
        if (rows.isEmpty()) band("location", List.of(text(tr("position", panel.at().toShortString()), room)));
        return List.copyOf(rows);
    }

    private void band(@Nullable String key, List<Cell> cells) {
        int start = 0, used = 0;
        Component label = key == null ? null : tr("band." + key);
        int available = label == null ? width : room;
        for (int i = 0; i < cells.size(); i++) {
            int w = cells.get(i).width();
            if (i > start && used + w > available) {
                rows.add(new Row(label, List.copyOf(cells.subList(start, i)), GAP));
                start = i;
                used = 0;
            }
            used += w + GAP;
        }
        if (start < cells.size()) rows.add(new Row(label, List.copyOf(cells.subList(start, cells.size())), GAP));
    }

    static Component tr(String key, Object... args) { return Component.translatable(KEY + key, args); }

    static Component fit(Font font, Component c, int width) {
        if (width <= 0) return Component.empty();
        if (font.width(c) <= width) return c;
        int room = width - font.width("…");
        if (room < 0) return Component.empty();
        return Component.literal(font.plainSubstrByWidth(c.getString(), room) + "…");
    }

    private Runnable send(String action, String argument, int value) {
        return () -> sender.accept(new MachinePanels.Act(panel.at(), action, argument, value));
    }

    private Cell chip(ItemStack icon, Component line, Component name, Component hint, Runnable click, boolean selected) {
        var label = fit(font, line, room - MachineKit.chipWidth(font, icon, Component.empty()));
        int w = MachineKit.chipWidth(font, icon, label);
        return new Cell(w, name, hint, click, null, null,
                (g, x, y, lit) -> MachineKit.chip(g, font, x, y, icon, label, lit || selected));
    }

    private record Reading(MachinePanel.Gauge gauge, Component figure, int width) {}

    private void production() {
        var view = panel.recipe().orders();
        if (view != null) new OrderRows(font, width, view, (command, revision) ->
                send(com.cybersicilian.exile_core.multiblock.panel.QueueView.ACTION, command, revision)).append(rows);
    }

    /** Pack by measured figures first, then share the spare bar length among gauges on the same line. */
    private void gauges() {
        var line = new ArrayList<Reading>();
        int used = 0;
        for (var gauge : panel.gauges()) {
            // Keep the same gauge on the physical plate. The panel already shows recovery on its arrow.
            if (gauge.kind() == Cue.Gauge.PROGRESS && !panel.flow().out().isEmpty()
                    && gauge.share() == panel.flow().progress() && gauge.unit().isEmpty()
                    && gauge.figure().equals(Math.round(gauge.share() * 100) + "%")) continue;
            var figure = Component.literal(PanelMeters.faceplate(gauge, 0).figure());
            int w = Math.min(width, Math.max(78, 27 + font.width(figure)));
            if (!line.isEmpty() && used + GAP + w > width) {
                meterRow(line, width - used);
                line.clear();
                used = 0;
            }
            used += (line.isEmpty() ? 0 : GAP) + w;
            line.add(new Reading(gauge, figure, w));
        }
        if (!line.isEmpty()) meterRow(line, width - used);
    }

    private void meterRow(List<Reading> line, int spare) {
        var cells = new ArrayList<Cell>();
        for (var reading : line) {
            var gauge = reading.gauge();
            var icon = new ItemStack(gauge.icon());
            int bonus = spare / (line.size() - cells.size());
            int w = reading.width() + bonus;
            spare -= bonus;
            var title = Component.translatable(gauge.label());
            var label = title.copy().append(" · ").append(reading.figure());
            var figure = reading.figure();
            cells.add(new Cell(w, label, null, (g, x, y, lit) -> {
                // The same resource, pointer and scale as the plate, with room for the exact reading underneath.
                DialFace.icon(g, x, y - 1, 20, gauge.kind().tint, gauge.share(), icon);
                CabinetType.inline(g,font,title,x+23,y,w-25,DuskArt.opaque(metal.accent()),false);
                CabinetType.inline(g,font,figure,x+23,y+10,w-25,DuskArt.opaque(Dusk.TEXT),false);
                int rail = Math.min(72, w - 33 - Math.max(font.width(figure), font.width(title)));
                if (rail >= 24) MachineInstruments.scale(g, x + w - rail - 4, y + 8, rail, gauge.share(), gauge.kind().tint);
            }));
        }
        band(null, cells);
    }

    private Cell text(Component line, int max) {
        var label = fit(font, line, max);
        return new Cell(font.width(label), line, null,
                (g, x, y, lit) -> g.drawString(font, label, x, y + 5, DuskArt.opaque(Dusk.TEXT), false));
    }

    static Component duration(int ticks) {
        return tr("batch.seconds", PhysicalUnits.SECONDS.number(Math.max(0, ticks)));
    }

    private void flow() {
        var f = panel.flow();
        if (f.in().isEmpty() && f.out().isEmpty() && f.progress() == 0) return;
        var cells = new ArrayList<Cell>();
        int count = f.in().size() + f.out().size();
        int span = count > 2 ? 0 : Math.min(104, (width - 82) / Math.max(1, count));
        for (int i = 0; i < f.in().size(); i++) cells.add(buffer(f.in().get(i), MachinePanels.IN, i, span));
        var outputs = new ArrayList<Cell>();
        for (int i = 0; i < f.out().size(); i++) outputs.add(buffer(f.out().get(i), MachinePanels.OUT, i, span));
        float share = Math.clamp(f.progress(), 0f, 1f);
        var batch = panel.recipe().batch();
        if (batch != null || !f.out().isEmpty() || share > 0 && f.in().stream().noneMatch(b -> b.allows(Buffer.ORDER))) {
            int percent = Math.round(share * 100);
            var caption = Component.literal(percent + "%");
            var detail = tr("progress", percent).copy();
            if (batch != null && batch.ticks() > 0) {
                var time = duration(Math.round(batch.ticks() * (1 - share)));
                if (share < 1) caption.append(" · ").append(time);
                detail.append(" · ").append(tr("batch.time", time));
            }
            int used = java.util.stream.Stream.concat(cells.stream(), outputs.stream()).mapToInt(c -> c.width() + GAP).sum();
            int w = Math.clamp(width - used, 48, width);
            Component readout = font.width(caption) <= w - 7 ? caption : Component.literal(percent + "%");
            cells.add(new Cell(w, detail, null, (g, x, y, lit) -> MachineKit.progress(g, font, x, y, w, share, readout)));
        }
        cells.addAll(outputs);
        band(null, cells);
    }

    Cell buffer(Buffer b, String side, int index, int span) {
        if (b.allows(Buffer.ORDER))
            return chip(b.stack(), tr("order"), b.hover(), tr("action.sample"), send(MachinePanels.ORDER, side, index), false);
        var name = tr("side." + side).copy().append(" · ");
        if (!b.stack().isEmpty()) name.append(b.stack().getHoverName()).append(" · ");
        name.append(b.hover());
        var put = b.allows(Buffer.PUT) ? send(MachinePanels.PUT, side, index) : null;
        var take = b.allows(Buffer.TAKE) && !b.stack().isEmpty() ? send(MachinePanels.TAKE, side, index) : null;
        var lock = b.allows(Buffer.LOCK) ? send(MachinePanels.LOCK, side, index) : null;
        var hint = Component.empty();
        if (take != null) hint.append(tr("action.take"));
        if (put != null) hint.append(tr(take == null ? "action.put" : "action.more"));
        if (lock != null) {
            if (take != null || put != null) hint.append(" · ");
            hint.append(tr(b.locked() ? "action.unlock" : "action.lock"));
        }
        boolean detailed = span >= 62;
        var sideName = tr("side." + side);
        var what = b.stack().isEmpty() ? tr("empty") : b.stack().getHoverName();
        var amount = b.quantity().isEmpty() ? what : Component.literal(b.quantity());
        var title = detailed && !b.quantity().isEmpty() && font.width(what) <= span - 22 ? what : sideName;
        int w = detailed ? span : b.quantity().isEmpty() ? 18 : Math.min(width, 22 + font.width(amount));
        var ghost = sample(side, index, b);
        return new Cell(w, name, hint.getString().isEmpty() ? null : hint, take != null ? take : put, put, lock,
                (g, x, y, lit) -> {
                    boolean right = detailed && side.equals(MachinePanels.OUT);
                    int sx = right ? x + w - 18 : x;
                    int tx = right ? x : x + 21;
                    MachineKit.slot(g, font, sx, y, b.stack(), b.fill(), b.tint(), b.locked(), lit);
                    if (!ghost.isEmpty()) GhostIcons.drawSample(g, ghost, sx + 1, y + 1);
                    else if (b.stack().isEmpty() && put != null) MachineKit.ghostSlot(g, font, sx, y, lit);
                    if (detailed) {
                        CabinetType.inline(g,font,title,tx,y,w-22,DuskArt.opaque(metal.accent()),right);
                        CabinetType.inline(g,font,amount,tx,y+10,w-22,DuskArt.opaque(Dusk.TEXT),right);
                    } else if (!b.quantity().isEmpty())
                        CabinetType.inline(g,font,amount,tx,y+5,w-22,DuskArt.opaque(Dusk.TEXT),false);
                }).withItem(b.stack());
    }

    /** Only the unambiguous job input or product can stand in an empty well. Never copy the ghost to inventory. */
    ItemStack sample(String side, int index, Buffer b) {
        if (!b.stack().isEmpty() || index != 0 || panel.recipe().batch() == null) return ItemStack.EMPTY;
        var batch = panel.recipe().batch();
        var items = side.equals(MachinePanels.IN) ? batch.costs() : batch.products();
        if (items.isEmpty() || side.equals(MachinePanels.OUT) && panel.flow().out().size() != 1) return ItemStack.EMPTY;
        return items.getFirst().icon();
    }

    private void recipes() {
        var r = panel.recipe();
        if (r.batch() != null) {
            batch(r.batch());
            if (!r.selectable()) return;
        }
        var cells = new ArrayList<Cell>();
        for (int i = 0; i < r.queue().size(); i++) {
            var stack = r.queue().get(i);
            boolean first = i == 0;
            cells.add(new Cell(18, stack.getHoverName(), r.selectable() ? tr("action.pick") : null,
                    r.selectable() ? send(MachinePanels.PICK, "", i) : null, null, null,
                    (g, x, y, lit) -> MachineKit.slot(g, font, x, y, stack, 0f, 0, first && r.locked(), first)).withItem(stack));
        }
        if (cells.size() == 1) {
            var first = cells.getFirst();
            var title = fit(font, first.name(), room - 22);
            cells.add(new Cell(font.width(title), first.name(), first.hint(), first.click(), null, null,
                    (g, x, y, lit) -> g.drawString(font, title, x, y + 5, DuskArt.opaque(Dusk.TEXT), false)));
        }
        band("recipe", cells);
    }

    private Cell figure(ItemStack icon, Component line, Component name) {
        Component label = fit(font, line, room - 19);
        return new Cell(19 + font.width(label), name, null, (g, x, y, lit) -> {
            g.renderItem(icon, x, y + 1);
            g.drawString(font, label, x + 18, y + 5, DuskArt.opaque(Dusk.TEXT), false);
        });
    }

    private Cell amount(Quantity q, boolean input) {
        return figure(q.icon(), q.figure(), tr(input ? "batch.cost" : "batch.yield", q.name(), q.figure()));
    }

    private void batch(MachinePanel.Batch batch) {
        var items = new ArrayList<Cell>();
        for (var q : batch.costs()) items.add(amount(q, true));
        if (!batch.products().isEmpty()) {
            items.add(new Cell(12, tr("batch.arrow"), null, (g, x, y, lit) -> MachineKit.arrow(g, x, y)));
            for (var q : batch.products()) items.add(amount(q, false));
        }
        var time = new ArrayList<Cell>();
        if (batch.ticks() > 0) {
            var period = duration(batch.ticks());
            var label = period.copy();
            var name = tr("batch.period", period).copy();
            if (batch.limit() > 1) {
                label.append(" ").append(tr("batch.jobs", batch.limit()));
                name.append(" · ").append(tr("batch.limit", batch.limit()));
            }
            time.add(figure(new ItemStack(Items.CLOCK), label, name));
        }
        int combined = java.util.stream.Stream.concat(items.stream(), time.stream()).mapToInt(c -> c.width() + GAP).sum() - GAP;
        if (combined <= width) items.addAll(time);
        band(combined <= room || combined > width ? "batch" : null, items);
        if (combined > width) band("cycle", time);
    }

    private static boolean mainSwitch(MachinePanel.Setting s) {
        return s.id().equals("run") || s.id().equals("redstone");
    }

    private Cell setting(MachinePanel.Setting s, int max) {
        var option = s.options().get(Math.floorMod(s.chosen(), s.options().size()));
        var next = s.options().get(Math.floorMod(s.chosen() + 1, s.options().size()));
        var label = fit(font, option, max - MachineKit.chipWidth(font, s.icon(), Component.empty()));
        int w = MachineKit.chipWidth(font, s.icon(), label);
        boolean run = s.id().equals("run");
        int index = Math.floorMod(s.chosen(), s.options().size());
        var hint = tr("action.next", next).copy();
        return new Cell(w, s.label().copy().append(" · ").append(option), hint,
                send(MachinePanels.SETTING, s.id(), (index + 1) % s.options().size()), null, null, (g, x, y, lit) -> {
                    if (run) MachineInstruments.lever(g, font, x, y, w, metal, label, index == 0, lit);
                    else {
                        MachineKit.chip(g, font, x, y, s.icon(), label, lit);
                        if (s.options().size() <= 6) MachineInstruments.selector(g, x, y + 16, w, index, s.options().size(), metal.accent());
                    }
                });
    }

    List<Cell> switches(int max) {
        var switches = panel.settings().stream().filter(MachineRows::mainSwitch).filter(s -> !s.options().isEmpty()).toList();
        return switches.stream().map(s -> setting(s, max / switches.size() - GAP)).toList();
    }

    private void settings() {
        var cells = new ArrayList<Cell>();
        for (var s : panel.settings()) if (!mainSwitch(s) && !s.options().isEmpty()) cells.add(setting(s, room));
        band("settings", cells);
    }

    private void ports(Consumer<MachinePanel.Port> locate, Runnable all) {
        var cells = new ArrayList<Cell>();
        int used = 0;
        var ports = panel.ports();
        for (int i = 0; i < ports.size(); i++) {
            var port = ports.get(i);
            var key = "port." + port.link().id();
            Cell link = chip(new ItemStack(MachineKit.icon(port.link())), tr(key), PortTable.name(port),
                    PortTable.help(port), () -> locate.accept(port), false);
            int left = ports.size() - i;
            int rest = left == 1 ? 0 : 39;
            if (used + link.width() + rest > room) {
                cells.add(chip(ItemStack.EMPTY, Component.literal("+" + left), tr("port.more", ports.size()), null, all, false));
                break;
            }
            cells.add(link.pointing(port.at()));
            used += link.width() + GAP;
        }
        band("ports", cells);
    }

    private void sockets() {
        var u = panel.upgrades();
        var cells = new ArrayList<Cell>();
        String count = u.fitted().size() + "/" + u.slots();
        var grade = tr("summary.grade", u.grade());
        int w = Math.min(room, font.width(grade) + 18 + font.width(count));
        cells.add(new Cell(w, tr("upgrade.grade", u.grade(), u.fitted().size(), u.slots()),
                null, (g, x, y, lit) -> {
                    int left = x + w - font.width(count) - 2;
                    DuskArt.diamond(g, x + 3, y + 9, 3, DuskArt.opaque(metal.accent()));
                    DuskArt.diamond(g, x + 3, y + 9, 1, DuskArt.opaque(Dusk.PANEL));
                    g.drawString(font, fit(font, grade, left - x - 12), x + 9, y + 5, DuskArt.opaque(metal.accent()), false);
                    g.drawString(font, count, left, y + 5, DuskArt.opaque(Dusk.TEXT), false);
                }));
        if (u.open() > 0 && u.fitted().size() < u.slots()) {
            var label = tr("summary.open", u.open());
            cells.add(new Cell(22 + font.width(label), tr("upgrade.ghost"), send(MachinePanels.GHOST, "", 0),
                    (g, x, y, lit) -> {
                        MachineKit.ghostSlot(g, font, x, y, lit);
                        g.drawString(font, label, x + 21, y + 5, DuskArt.opaque(Dusk.TEXT), false);
                    }));
        }
        band("upgrades", cells);
    }

    private void upgrades(BiConsumer<BlockPos, Component> locate) {
        var u = panel.upgrades();
        if (!u.accepts().isEmpty()) {
            var kinds = new ArrayList<Cell>();
            for (var kind : u.accepts()) {
                var label = fit(font, kind, room - 10);
                kinds.add(new Cell(font.width(label) + 10, kind, null, (g, x, y, lit) -> {
                    DuskArt.diamond(g, x + 3, y + 9, 2, DuskArt.opaque(metal.accent()));
                    g.drawString(font, label, x + 9, y + 5, DuskArt.opaque(Dusk.TEXT), false);
                }));
            }
            band("accepts", kinds);
        }
        for (var f : u.fitted()) upgrade(f, false, locate);
        for (var f : u.aboveGrade()) upgrade(f, true, locate);
    }

    private void upgrade(MachinePanel.Fitted f, boolean inactive, BiConsumer<BlockPos, Component> locate) {
        var name = f.kind().copy().append(" · ").append(f.block().getHoverName());
        var mark = f.at() == null ? null : tr("action.locate", f.at().toShortString());
        Runnable show = f.at() == null ? null : () -> locate.accept(f.at(), name);
        var effects = new ArrayList<Cell>();
        if (inactive) {
            var required = tr("upgrade.above", f.grade());
            var copy = fit(font, required, width / 2);
            effects.add(new Cell(font.width(copy), tr("upgrade.inactive", f.grade()), mark, show, null, null,
                    (g, x, y, lit) -> g.drawString(font, copy, x, y + 5, DuskArt.opaque(Dusk.CALORIES), false)));
        } else for (var q : f.effects()) {
            var metric = figure(q.icon(), q.figure(), q.name().copy().append(" ").append(q.figure()));
            effects.add(new Cell(metric.width(), metric.name(), mark, show, null, null, metric.paint()));
        }
        int right = effects.stream().mapToInt(c -> c.width() + GAP).sum();
        int w = Math.max(92, width - right - 15);
        var kind = fit(font, f.kind(), w - 22);
        var title = fit(font, f.block().getHoverName(), w - 22);
        var line = new ArrayList<Cell>();
        line.add(new Cell(w, name, mark, show, null, null, (g, x, y, lit) -> {
            DuskSlots.stack(g, font, x + 1, y + 1, f.block(), false, lit);
            g.drawString(font, kind, x + 21, y, DuskArt.opaque(inactive ? Dusk.MUTED : metal.accent()), false);
            g.drawString(font, title, x + 21, y + 10, DuskArt.opaque(Dusk.TEXT), false);
        }).withItem(f.block()));
        line.addAll(effects);
        if (show != null) line.add(new Cell(12, name, mark, show, null, null,
                (g, x, y, lit) -> MachineInstruments.eye(g, x + 3, y + 6, lit)));
        band(null, line.stream().map(cell -> cell.pointing(f.at())).toList());
    }

    private void crew() {
        var cells = new ArrayList<Cell>();
        for (var h : panel.crew()) {
            var line = Component.literal(h.on() ? "" : "+ ").append(h.name()).append(" · " + h.skill());
            cells.add(chip(ItemStack.EMPTY, line, tr(h.on() ? "crew.on" : "crew.free", h.name(), h.skill()),
                    tr(h.on() ? "crew.release" : "crew.assign"),
                    send(h.on() ? MachinePanels.CREW_OFF : MachinePanels.CREW_ON, h.id().toString(), 0), h.on()));
        }
        if (cells.isEmpty() && panel.worked()) {
            var none = tr("crew.none");
            cells.add(new Cell(room, none, null,
                    (g, x, y, lit) -> g.drawString(font, fit(font, none, room), x, y + 5, DuskArt.opaque(Dusk.MUTED), false)));
        }
        band("crew", cells);
    }

    private void record() {
        var history = panel.record();
        if (history.stream().noneMatch(v -> v > 0)) return;
        long total = history.stream().mapToLong(Integer::longValue).sum();
        int current = history.getLast();
        int peak = history.stream().mapToInt(Integer::intValue).max().orElse(0);
        var now = tr("current", current);
        var line = now.copy().append(" · ").append(tr("total", total, history.size()));
        var detail = tr("trend", current, total, peak).copy().append(" · ").append(tr("record.hover", history.size()));
        int dx = history.size() * 4 + 6;
        var withPeak = line.copy().append(" · ").append(tr("peak", peak));
        var label = font.width(withPeak) <= width - dx ? withPeak : fit(font, line, width - dx);
        band(null, List.of(new Cell(width, detail, null, (g, x, y, lit) -> {
            MachineKit.spark(g, x + 1, y + 1, 15, history);
            g.drawString(font, label, x + dx, y + 5, DuskArt.opaque(Dusk.TEXT), false);
        })));
    }

    /** One order per line. Wrap a very long chain between stages, repeating its product and the reason it stopped. */
    List<Row> orders(boolean stoppedOnly, Runnable filter, BiConsumer<BlockPos, Component> locate) {
        long count = panel.jobs().stream().filter(MachinePanel.Job::stopped).count();
        Component caption = Component.translatable(stoppedOnly ? "exile_core.hub.filter.stopped" : "exile_core.hub.filter.all", count);
        band("jobs", List.of(chip(ItemStack.EMPTY, caption, caption, Component.translatable("exile_core.hub.filter.hint"),
                filter, stoppedOnly)));
        if (stoppedOnly && count == 0) band(null, List.of(text(tr("jobs.empty"), width)));
        int product = Math.min(94, width / 3);
        int across = Math.max(1, (width - product - 96) / 21);
        for (int i = 0; i < panel.jobs().size(); i++) {
            var job = panel.jobs().get(i);
            if (stoppedOnly && !job.stopped()) continue;
            var station = send(MachinePanels.JOB, "", i);
            var item = job.product().getHoverName();
            var title = tr("jobs.order", i + 1).copy().append(" · ").append(item);
            Runnable show = job.at() == null ? null : () -> {
                station.run();
                locate.accept(job.at(), item);
            };
            var hint = show == null ? null : Component.translatable("exile_core.hub.job.hint");
            var active = job.chips().stream().filter(c -> c.status() == ProcessJob.Status.STOPPED).findFirst()
                    .or(() -> job.chips().stream().filter(c -> c.status() == ProcessJob.Status.RUNNING).findFirst())
                    .orElse(job.chips().isEmpty() ? null : job.chips().getLast());
            Component reason = active == null ? item : state(active);
            for (int from = 0; from < Math.max(1, job.chips().size()); from += across) {
                var cells = new ArrayList<Cell>();
                var label = fit(font, item, product - 23);
                cells.add(new Cell(product, title, hint, show, null, null, (g, x, y, lit) -> {
                    DuskSlots.stack(g, font, x + 1, y + 1, job.product(), false, lit);
                    g.drawString(font, label, x + 21, y + 5, DuskArt.opaque(Dusk.TEXT), false);
                }).withItem(job.product()));
                int to = Math.min(job.chips().size(), from + across);
                for (var stage : job.chips().subList(from, to)) {
                    var icon = new MachinePanel.Chip(stage.icon(), stage.kind(), stage.status(), "", stage.why());
                    cells.add(new Cell(21, stageName(stage), hint, show, null, null,
                            (g, x, y, lit) -> MachineKit.stage(g, font, x + 2, y, icon)));
                }
                int rest = width - product - (to - from) * 21;
                int ink = DuskArt.opaque(job.stopped() ? Dusk.GILT_HI : Dusk.TEXT);
                cells.add(new Cell(rest, reason, hint, show, null, null, (g, x, y, lit) -> {
                    MachineKit.twoLines(g, font, reason, x + 3, y, rest - 16, ink);
                    if (show != null) MachineInstruments.eye(g, x + rest - 9, y + 6, lit);
                }));
                rows.add(new Row(null, cells.stream().map(cell -> cell.pointing(job.at())).toList()));
            }
        }
        return List.copyOf(rows);
    }

    private static Component state(MachinePanel.Chip c) {
        if (c.status() == ProcessJob.Status.STOPPED && !c.why().getString().isBlank()) return c.why();
        var name = Component.translatable("exile_core.hub.stage." + c.kind().name().toLowerCase(Locale.ROOT));
        return c.figure().isEmpty() ? name : name.append(" · " + c.figure());
    }

    private static Component stageName(MachinePanel.Chip c) {
        var label = Component.translatable("exile_core.hub.stage." + c.kind().name().toLowerCase(Locale.ROOT))
                .append(" · ").append(Component.translatable("exile_core.hub.status." + c.status().name().toLowerCase(Locale.ROOT)));
        if (!c.figure().isEmpty()) label.append(" · " + c.figure());
        if (!c.why().getString().isEmpty()) label.append(" · ").append(c.why());
        return label;
    }
}
