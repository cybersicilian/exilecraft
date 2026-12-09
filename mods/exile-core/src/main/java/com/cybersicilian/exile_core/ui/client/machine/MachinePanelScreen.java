package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.api.CrewAccess;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The machine panel (#2552, docs/multiblock-look-and-panels.md § The machine panel; mockup
 * docs/media/gui/multiblock-look-mock.html 2a): one flat Dusk screen, seven bands (State, Flow, Recipe, Settings,
 * Upgrades, Crew, Record), icons and figures with words on hover. Every click is one {@link MachinePanels.Act}; the
 * server answers with the panel again, and refreshes it while it stays open. The game isn't paused, and walking out of
 * reach closes it.
 *
 * <p>A process hub (#2669, docs/process-command-centers.md) adds an eighth band under the seven, Jobs: one row per job,
 * what it makes and a chip per stage, stopped ones first. A click on the band's filter shows only the stopped jobs (and
 * back), on the client at once; a click on a row ghosts the station it stands at.
 */
public final class MachinePanelScreen extends Screen {
    static final int W = 268, HEAD = 22, BAND = 26, H = HEAD + 7 * BAND + 6, LABEL = 62, ROW = 20;
    private static final String[] BANDS = {"state", "flow", "recipe", "settings", "upgrades", "crew", "record"};

    /**
     * A spot that says something on hover and may do something on a click, a right-click or a shift-click (#2582:
     * the Flow band takes, puts and locks; the Recipe band picks, raises and locks). {@code hint} is a second hover line
     * naming those clicks.
     */
    private record Hit(int x, int y, int w, int h, Component hover, @Nullable Runnable click, @Nullable Runnable right,
                       @Nullable Runnable shift, @Nullable Component hint) {
        Hit(int x, int y, int w, int h, Component hover, @Nullable Runnable click) { this(x, y, w, h, hover, click, null, null, null); }

        boolean over(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }

        @Nullable Runnable on(int button, boolean shifted) {
            if (button == 1) return right;
            return shifted && shift != null ? shift : click;
        }
    }

    private MachinePanel panel;
    private final List<Hit> hits = new ArrayList<>();
    private boolean closed;
    /** The Jobs band shows only stopped jobs: a client view, kept while the panel stays open. */
    private boolean stoppedOnly;

    /** Held while a machine's panel is open: the body stays at the plate (docs/animation.md, #2884). */
    private static final String PANEL = "work/at_plate";

    MachinePanelScreen(MachinePanel panel) {
        super(panel.name());
        this.panel = panel;
    }

    /** Client init: the panels the server sends open here. */
    public static void install() {
        MachinePanels.onShow = MachinePanelScreen::show;
        HostPlateRenderer.install();   // plates on other mods' machines (#2588)
    }

    static void show(MachinePanel p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MachinePanelScreen open && open.panel.at().equals(p.at())) open.panel = p;
        else if (p.opens()) {
            mc.setScreen(new MachinePanelScreen(p));
            Moves.moment(WorkBeat.PLATE.moment());   // a hand to the plate, a lean in to read it (#2884)
            Moves.play(WorkBeat.PLATE.moment());   // its first-person clip (#2884)
            Moves.condition(PANEL, true);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) { g.fill(0, 0, width, height, 0x66000000); }

    @Override
    public void tick() {
        if (minecraft != null && minecraft.player != null
                && minecraft.player.distanceToSqr(Vec3.atCenterOf(panel.at())) > MachinePanels.REACH * MachinePanels.REACH) onClose();
    }

    @Override
    public void removed() {
        if (!closed) PacketDistributor.sendToServer(new MachinePanels.Act(panel.at(), MachinePanels.CLOSE, "", 0));
        if (!closed) Moves.condition(PANEL, false);
        closed = true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        hits.clear();
        int tall = H + jobsHeight();
        int x0 = (width - W) / 2, y0 = (height - tall) / 2;
        DuskArt.panel(g, x0, y0, W, tall, 240);
        DuskArt.spaced(g, font, panel.name(), x0 + W / 2, y0 + 8, DuskArt.opaque(Dusk.HEADING), 1);
        for (int i = 0; i < BANDS.length; i++) {
            int by = y0 + HEAD + i * BAND;
            if (i > 0) g.fill(x0 + 8, by, x0 + W - 8, by + 1, DuskArt.opaque(Dusk.SLOT_EDGE));
            g.drawString(font, Component.translatable("exile_core.machine.band." + BANDS[i]), x0 + 10, by + 9, DuskArt.opaque(Dusk.MUTED), false);
            int x = x0 + LABEL, y = by + 4;
            switch (i) {
                case 0 -> state(g, x, y, mx, my);
                case 1 -> flow(g, x, y);
                case 2 -> recipe(g, x, y);
                case 3 -> settings(g, x, y, mx, my);
                case 4 -> upgrades(g, x, y, mx, my);
                case 5 -> crew(g, x, y, mx, my, x0 + W - 8);
                default -> record(g, x, y);
            }
        }
        if (!panel.jobs().isEmpty()) jobs(g, x0, y0 + HEAD + BANDS.length * BAND, mx, my);
        for (Hit h : hits) {
            if (h.over(mx, my)) {
                if (h.hint() == null) g.renderTooltip(font, h.hover(), mx, my);
                else g.renderComponentTooltip(font, List.of(h.hover(), h.hint()), mx, my);
                break;
            }
        }
    }

    private void state(GuiGraphics g, int x, int y, int mx, int my) {
        MachinePanel.State s = panel.state();
        MachineKit.stateMark(g, x + 8, y + 9, s.kind());
        Component kind = Component.translatable("exile_core.machine.state." + s.kind().id());
        hits.add(new Hit(x, y, 18, 18, kind.copy().append(": ").append(s.why()), null));
        int gx = x + 22;
        if (s.at() != null) {
            boolean lit = mx >= gx && mx < gx + 11 && my >= y + 3 && my < y + 14;
            MachineKit.whyMark(g, font, gx, y + 3, lit);
            hits.add(new Hit(gx, y + 3, 11, 11, s.why().copy().append(" ").append(Component.translatable("exile_core.machine.why.show")),
                    () -> send(MachinePanels.WHY, "", 0)));
            gx += 16;
        }
        for (MachinePanel.Gauge gauge : panel.gauges()) {
            g.renderItem(new ItemStack(gauge.icon()), gx, y + 1);
            Component fig = figure(gauge);
            g.drawString(font, fig, gx + 18, y + 5, DuskArt.opaque(Dusk.TEXT), false);
            int w = 18 + font.width(fig);
            hits.add(new Hit(gx, y, w, 18, Component.translatable(gauge.label()), null));
            gx += w + 8;
        }
    }

    private void flow(GuiGraphics g, int x, int y) {
        MachinePanel.Flow f = panel.flow();
        if (f.in().isEmpty() && f.out().isEmpty()) {
            none(g, x, y);
            return;
        }
        for (int i = 0; i < f.in().size(); i++) x = buffer(g, x, y, f.in().get(i), MachinePanels.IN, i) + 2;
        DuskArt.bar(g, x + 4, y + 8, 44, 3, f.progress(), Dusk.GILT, false);
        hits.add(new Hit(x + 3, y + 4, 46, 10, Component.translatable("exile_core.machine.progress", Math.round(f.progress() * 100)), null));
        x += 54;
        for (int i = 0; i < f.out().size(); i++) x = buffer(g, x, y, f.out().get(i), MachinePanels.OUT, i) + 2;
    }

    /** One buffer: a click takes its stack, a right-click puts the main-hand stack in, a shift-click locks it (#2582). */
    private int buffer(GuiGraphics g, int x, int y, MachinePanel.Buffer b, String side, int index) {
        MachineKit.slot(g, font, x, y, b.stack(), b.fill(), b.tint(), b.locked(), false);
        Component hover = b.stack().isEmpty() ? b.hover() : b.stack().getHoverName().copy().append(" · ").append(b.hover());
        hits.add(new Hit(x, y, MachineKit.SLOT, MachineKit.SLOT, hover, () -> send(MachinePanels.TAKE, side, index),
                () -> send(MachinePanels.PUT, side, index), () -> send(MachinePanels.LOCK, side, index),
                Component.translatable("exile_core.machine.flow.hint")));
        return x + MachineKit.SLOT;
    }

    private void recipe(GuiGraphics g, int x, int y) {
        MachinePanel.Recipe r = panel.recipe();
        if (r.queue().isEmpty()) {
            none(g, x, y);
            return;
        }
        for (int i = 0; i < r.queue().size() && i < 8; i++) {
            ItemStack s = r.queue().get(i);
            MachineKit.slot(g, font, x, y, s, 0f, 0, i == 0 && r.locked(), i == 0);
            int index = i;   // a click picks it, a right-click raises it a place, a shift-click holds the current one (#2582)
            hits.add(new Hit(x, y, MachineKit.SLOT, MachineKit.SLOT, s.getHoverName(), () -> send(MachinePanels.PICK, "", index),
                    () -> send(MachinePanels.RAISE, "", index), () -> send(MachinePanels.RECIPE_LOCK, "", index),
                    Component.translatable("exile_core.machine.recipe.hint")));
            x += MachineKit.SLOT + 3;
        }
    }

    private void settings(GuiGraphics g, int x, int y, int mx, int my) {
        if (panel.settings().isEmpty()) {
            none(g, x, y);
            return;
        }
        for (MachinePanel.Setting s : panel.settings()) {
            Component option = s.options().isEmpty() ? Component.empty() : s.options().get(Math.floorMod(s.chosen(), s.options().size()));
            int w = MachineKit.chipWidth(font, s.icon(), option);
            boolean lit = mx >= x && mx < x + w && my >= y && my < y + MachineKit.CHIP_H;
            MachineKit.chip(g, font, x, y, s.icon(), option, lit);
            hits.add(new Hit(x, y, w, MachineKit.CHIP_H, s.label().copy().append(": ").append(option),
                    () -> send(MachinePanels.SETTING, s.id(), s.chosen() + 1)));
            x += w + 4;
        }
    }

    private void upgrades(GuiGraphics g, int x, int y, int mx, int my) {
        MachinePanel.Upgrades u = panel.upgrades();
        if (u.slots() == 0) {
            none(g, x, y);
            return;
        }
        for (MachinePanel.Fitted f : u.fitted()) {
            MachineKit.slot(g, font, x, y, f.block(), 0f, 0, false, false);
            hits.add(new Hit(x, y, MachineKit.SLOT, MachineKit.SLOT, f.kind().copy().append(" " + f.figure()), null));
            x += MachineKit.SLOT + 2;
        }
        int ghosts = Math.min(4, Math.min(u.open(), Math.max(0, u.slots() - u.fitted().size())));
        for (int i = 0; i < ghosts; i++) {
            boolean lit = mx >= x && mx < x + MachineKit.SLOT && my >= y && my < y + MachineKit.SLOT;
            MachineKit.ghostSlot(g, font, x, y, lit);
            hits.add(new Hit(x, y, MachineKit.SLOT, MachineKit.SLOT, Component.translatable("exile_core.machine.upgrade.ghost"),
                    () -> send(MachinePanels.GHOST, "", 0)));
            x += MachineKit.SLOT + 2;
        }
        x += 4;
        int gw = MachineKit.grade(g, x, y + 9, u.grade());
        String count = u.fitted().size() + "/" + u.slots();
        g.drawString(font, count, x + gw + 4, y + 5, DuskArt.opaque(Dusk.TEXT), false);
        hits.add(new Hit(x, y, gw + 4 + font.width(count), 18, Component.translatable("exile_core.machine.upgrade.grade", u.grade(),
                u.fitted().size(), u.slots()), null));
    }

    /**
     * The Crew band (#2583): a chip for each hand working the machine, then a "+" chip for each free hand nearby. One
     * click releases a hand, or puts a free one to work, through the post's own assign path ({@link CrewAccess}).
     */
    private void crew(GuiGraphics g, int x, int y, int mx, int my, int right) {
        if (panel.crew().isEmpty()) {
            none(g, x, y);
            hits.add(new Hit(x, y, 18, 18, Component.translatable(panel.worked() ? "exile_core.machine.crew.none"
                    : "exile_core.machine.crew.unworked"), null));
            return;
        }
        for (CrewAccess.Hand h : panel.crew()) {
            Component line = Component.literal(h.on() ? "" : "+ ").append(h.name()).append(" · " + h.skill());
            int w = MachineKit.chipWidth(font, ItemStack.EMPTY, line);
            if (x + w > right) break;
            boolean lit = mx >= x && mx < x + w && my >= y && my < y + MachineKit.CHIP_H;
            MachineKit.chip(g, font, x, y, ItemStack.EMPTY, line, lit || h.on());
            String id = h.id().toString();
            hits.add(new Hit(x, y, w, MachineKit.CHIP_H,
                    Component.translatable(h.on() ? "exile_core.machine.crew.on" : "exile_core.machine.crew.free", h.name(), h.skill()),
                    () -> send(h.on() ? MachinePanels.CREW_OFF : MachinePanels.CREW_ON, id, 0), null, null,
                    Component.translatable(h.on() ? "exile_core.machine.crew.release" : "exile_core.machine.crew.assign")));
            x += w + 4;
        }
    }

    private void record(GuiGraphics g, int x, int y) {
        List<Integer> r = panel.record();
        if (r.isEmpty()) {
            none(g, x, y);
            return;
        }
        MachineKit.spark(g, x, y + 1, 15, r);
        int last = r.get(r.size() - 1);
        Component fig = Component.translatable("exile_core.machine.record.rate", last);
        int fx = x + r.size() * 4 + 6;
        g.drawString(font, fig, fx, y + 5, DuskArt.opaque(Dusk.TEXT), false);
        hits.add(new Hit(x, y, fx - x + font.width(fig), 18, Component.translatable("exile_core.machine.record.hover", r.size()), null));
    }

    /** The Jobs band's height: none without jobs, else its filter line and a row per job shown. */
    private int jobsHeight() {
        if (panel.jobs().isEmpty()) return 0;
        return BAND + ROW * shownRows();
    }

    /** The rows shown: the jobs the filter lets through, as many as fit the screen (stopped ones come first). */
    private int shownRows() {
        int fit = Math.max(1, (height - H - BAND - 8) / ROW);
        return (int) Math.min(fit, panel.jobs().stream().filter(j -> !stoppedOnly || j.stopped()).count());
    }

    /** The Jobs band (#2669): the filter chip, then a row per job: what it makes, a chip per stage, its time left. */
    private void jobs(GuiGraphics g, int x0, int by, int mx, int my) {
        g.fill(x0 + 8, by, x0 + W - 8, by + 1, DuskArt.opaque(Dusk.SLOT_EDGE));
        g.drawString(font, Component.translatable("exile_core.machine.band.jobs"), x0 + 10, by + 9, DuskArt.opaque(Dusk.MUTED), false);
        long stopped = panel.jobs().stream().filter(MachinePanel.Job::stopped).count();
        Component filter = Component.translatable(stoppedOnly ? "exile_core.hub.filter.stopped" : "exile_core.hub.filter.all", stopped);
        int fx = x0 + LABEL, fy = by + 4;
        int fw = MachineKit.chipWidth(font, ItemStack.EMPTY, filter);
        MachineKit.chip(g, font, fx, fy, ItemStack.EMPTY, filter, stoppedOnly || mx >= fx && mx < fx + fw && my >= fy && my < fy + MachineKit.CHIP_H);
        hits.add(new Hit(fx, fy, fw, MachineKit.CHIP_H, Component.translatable("exile_core.hub.filter.hint"), () -> stoppedOnly = !stoppedOnly));
        int y = by + BAND, shown = 0, fit = shownRows();
        for (int i = 0; i < panel.jobs().size() && shown < fit; i++) {
            MachinePanel.Job job = panel.jobs().get(i);
            if (stoppedOnly && !job.stopped()) continue;
            int index = i;   // the server's row: a click ghosts its station
            Runnable show = job.at() == null ? null : () -> send(MachinePanels.JOB, "", index);
            g.renderItem(job.product(), x0 + 12, y + 1);
            hits.add(new Hit(x0 + 10, y, 20, ROW, job.product().getHoverName(), show, null, null,
                    job.at() == null ? null : Component.translatable("exile_core.hub.job.hint")));
            int x = x0 + LABEL;
            for (int c = 0; c < job.chips().size(); c++) {
                MachinePanel.Chip chip = job.chips().get(c);
                int w = MachineKit.stageWidth(font, chip);
                if (x + w > x0 + W - 8) break;
                MachineKit.stage(g, font, x, y, chip);
                Component hover = Component.translatable("exile_core.hub.stage." + chip.kind().name().toLowerCase(java.util.Locale.ROOT))
                        .append(" · ").append(Component.translatable("exile_core.hub.status." + chip.status().name().toLowerCase(java.util.Locale.ROOT)));
                if (!chip.figure().isEmpty()) hover = hover.copy().append(" · " + chip.figure());
                if (!chip.why().getString().isEmpty()) hover = hover.copy().append(": ").append(chip.why());
                hits.add(new Hit(x, y, w, ROW, hover, show));
                x += w;
                if (c < job.chips().size() - 1) {
                    g.drawString(font, "\u203A", x + 2, y + 5, DuskArt.opaque(Dusk.MARK), false);
                    x += 9;
                }
            }
            y += ROW;
            shown++;
        }
    }

    private void none(GuiGraphics g, int x, int y) {
        g.drawString(font, "-", x + 4, y + 5, DuskArt.opaque(Dusk.MARK), false);
    }

    private static Component figure(MachinePanel.Gauge gauge) {
        return gauge.unit().isEmpty() ? Component.literal(gauge.figure())
                : Component.literal(gauge.figure() + " ").append(Component.translatable(gauge.unit()));
    }

    private void send(String action, String arg, int value) {
        PacketDistributor.sendToServer(new MachinePanels.Act(panel.at(), action, arg, value));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 || button == 1) {
            for (Hit h : hits) {
                Runnable act = h.on(button, hasShiftDown());
                if (act != null && h.over(mx, my)) {
                    act.run();
                    if (minecraft != null) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance
                            .forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }
}
