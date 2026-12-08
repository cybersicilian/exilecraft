package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile_core.trial.TrialNet;
import com.cybersicilian.exile_core.trial.TrialNet.Verb;
import com.cybersicilian.exile_core.trial.TrialView;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The boss trial screen ({@code /exile trial}, operators): the switches and the character's skills, perks, gear and
 * loadouts as tables you click, the recorded fights to read and copy for balancing, and the bosses to call (#2706). Every click is one
 * {@link TrialNet.Act} or {@link TrialNet.Gear}; the server answers with a fresh {@link TrialView}. The game runs on
 * behind it.
 */
public final class TrialScreen extends Screen {
    private static final int MAX_W = 470, MAX_H = 290, TAB_H = 14;
    /** The tab last open, so the screen opens where you left it. */
    private static int chosen;

    /** One page of the screen. Input reaches the open tab after the click spots have had their turn. */
    interface Tab {
        String name();

        ItemStack icon();

        void update(TrialView v);

        void draw(TrialUi.Ctx c, int x, int y, int w, int h);

        /** A click somewhere: search lines and name boxes let go of the keyboard. */
        default void blur() {}

        default boolean key(int key, int scan, int mods) { return false; }

        default boolean typed(char ch, int mods) { return false; }

        default boolean scrolled(double mx, double my, double dy) { return false; }

        /** A click on no spot. */
        default boolean missed(int button) { return false; }

        /** Escape: true when the tab used it (it was holding something). */
        default boolean escape() { return false; }
    }

    private final List<Tab> tabs;
    private final TrialUi.Spots spots = new TrialUi.Spots();
    private TrialView view;
    private String said = "";
    private boolean failed;

    private TrialScreen(TrialView v) {
        super(Component.literal("Boss trial"));
        tabs = List.of(new SkillsTab(), new PerksTab(), new GearTab(this::note), new LoadoutsTab(), new FightsTab(this::copy), new BossesTab());
        update(v);
    }

    /** A view from the server: opens the screen when asked, else refreshes it if it is open. */
    public static void receive(TrialView v) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TrialScreen open) open.update(v);
        else if (v.open()) mc.setScreen(new TrialScreen(v));
    }

    static void act(Verb verb, String arg, int value) { PacketDistributor.sendToServer(new TrialNet.Act(verb, arg, value)); }

    static void act(Verb verb) { act(verb, "", 0); }

    static void gear(int slot, ItemStack stack) { PacketDistributor.sendToServer(new TrialNet.Gear(slot, stack)); }

    private void update(TrialView v) {
        view = v;
        tabs.forEach(t -> t.update(v));
        if (!v.said().isEmpty()) note(v.said(), v.failed());
    }

    /** A line of the client's own at the foot (a copy made, no room for an item). */
    private void note(String text, boolean bad) {
        said = text;
        failed = bad;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        spots.clear();
        int w = Math.min(width - 12, MAX_W), h = Math.min(height - 12, MAX_H), x = (width - w) / 2, y = (height - h) / 2;
        TrialUi.Ctx c = new TrialUi.Ctx(g, font, mx, my, spots, view);
        DuskArt.panel(g, x, y, w, h, 238);
        DuskArt.spaced(g, font, Component.literal("BOSS TRIAL"), x + w / 2, y + 7, TrialUi.HEAD, 1);
        tabs(c, x + 8, y + 18);
        switches(c, x + 8, y + 18 + TAB_H + 4, w - 16);
        DuskArt.rule(g, x + 8, y + 50, w - 16);
        tabs.get(chosen).draw(c, x + 8, y + 55, w - 16, h - 55 - 16);
        foot(c, x + 8, y + h - 13, w - 16);
        if (spots.item != null && !(tabs.get(chosen) instanceof GearTab gear && gear.holding())) {
            g.renderTooltip(font, spots.item, mx, my);
        } else {
            List<Component> tip = spots.tip(mx, my);
            if (tip != null) g.renderComponentTooltip(font, tip, mx, my);
        }
    }

    private void tabs(TrialUi.Ctx c, int x, int y) {
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            int w = font.width(t.name()) + 20;
            boolean lit = i == chosen, hover = c.over(x, y, w, TAB_H);
            c.g().fill(x, y, x + w, y + TAB_H, lit || hover ? TrialUi.GILT : TrialUi.EDGE);
            c.g().fill(x + 1, y + 1, x + w - 1, y + TAB_H - (lit ? 0 : 1), DuskArt.opaque(lit ? Dusk.BUTTON : Dusk.SLOT));
            c.g().pose().pushPose();
            c.g().pose().translate(x + 3, y + 2, 0);
            c.g().pose().scale(0.625f, 0.625f, 1f);
            c.g().renderItem(t.icon(), 0, 0);
            c.g().pose().popPose();
            c.g().drawString(font, t.name(), x + 16, y + 3, lit ? TrialUi.GILT_HI : TrialUi.MUTED, false);
            int index = i;
            spots.add(x, y, w, TAB_H, () -> chosen = index, null, null);
            x += w + 2;
        }
    }

    /** The trial's own switches, on every tab: immortal, recording, heal, stop, and what is being recorded. */
    private void switches(TrialUi.Ctx c, int x, int y, int w) {
        TrialView.Switches s = view.switches();
        int at = x;
        at += TrialUi.toggle(c, at, y, "Immortal", s.immortal(), TrialUi.tip("Immortal",
                "A killing blow is cancelled, counted and undone.", "Limb damage, hunger and finishers stay real."),
                () -> act(Verb.IMMORTAL, "", s.immortal() ? 0 : 1)) + 3;
        at += TrialUi.toggle(c, at, y, "Record", s.recording(), TrialUi.tip("Record fights",
                "A boss fight is written to exile-trials/fights when it ends.", "Turning it off writes the fight now."),
                () -> act(Verb.RECORD, "", s.recording() ? 0 : 1)) + 3;
        at += TrialUi.button(c, at, y, "Heal", false, TrialUi.tip("Whole again", "Every part healed, fire and harmful effects gone."),
                () -> act(Verb.HEAL)) + 3;
        at += TrialUi.button(c, at, y, "Stop and write", false, TrialUi.tip("End the fight being recorded", "and write its file now."),
                () -> act(Verb.STOP)) + 8;
        String live = view.live().isEmpty() ? (s.recording() ? "Waiting for a boss" : "") : String.join("; ", view.live());
        String right = "Deaths averted " + s.averted();
        int rw = font.width(right);
        c.g().drawString(font, right, x + w - rw, y + 2, s.averted() > 0 ? TrialUi.BAD : TrialUi.MUTED, false);
        TrialUi.clip(c, live, at, y + 2, x + w - rw - 8 - at, view.live().isEmpty() ? TrialUi.MUTED : TrialUi.GOOD);
    }

    private void foot(TrialUi.Ctx c, int x, int y, int w) {
        String files = "Files: " + view.folder();
        int fw = Math.min(font.width(files), w / 2);
        TrialUi.clip(c, files, x + w - fw, y, fw, TrialUi.MUTED);
        spots.add(x + w - fw, y - 1, fw, 10, () -> copy(view.folder(), "Copied the folder's path."), null,
                TrialUi.tip(view.folder(), "Click to copy the path."));
        String kept = view.switches().kept() ? "  Your own character is kept: Restore on Loadouts brings it back." : "";
        TrialUi.clip(c, said.isEmpty() ? kept.strip() : said, x, y, w - fw - 8, failed ? TrialUi.BAD : said.isEmpty() ? TrialUi.MUTED : TrialUi.TEXT);
    }

    /** Puts {@code text} on the clipboard and says so at the foot. */
    void copy(String text, String done) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
        note(done, false);
    }

    private void note(String text) { note(text, false); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        Tab tab = tabs.get(chosen);
        tab.blur();
        if (spots.click(mx, my, button)) return true;
        if (tab.missed(button)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return tabs.get(chosen).scrolled(mx, my, sy) || super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        Tab tab = tabs.get(chosen);
        if (key == GLFW.GLFW_KEY_ESCAPE && tab.escape()) return true;
        if (tab.key(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char ch, int mods) {
        return tabs.get(chosen).typed(ch, mods) || super.charTyped(ch, mods);
    }

    static long now() { return Util.getMillis(); }
}
