package com.cybersicilian.exile_core.credits.client;

import com.cybersicilian.exile_core.credits.Credits;
import com.cybersicilian.exile_core.credits.Credits.Line;
import com.cybersicilian.exile_core.credits.Credits.Style;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
import org.lwjgl.glfw.GLFW;

/**
 * The credits as a page (#1257): one long sheet of the pack's parchment that scrolls up the screen like vanilla's end
 * credits, the group's part and the makers' from the server ({@link Credits.Roll}), then every mod this client runs
 * and its authors. Holding Space or Sneak runs it four times as fast; Esc closes it; it closes on its own a screen
 * after its last line.
 */
public final class CreditsScreen extends Screen {
    private static final int PAPER = 0xFFE9DDBA;
    private static final int EDGE = 0xFFA8946A;
    private static final int BACK = 0xFF100A06;
    private static final int INK = 0xFF2A1A0C;
    private static final int FADED = 0xFF6B5A44;
    private static final int RED_INK = 0xFF7A2418;
    private static final int WIDTH = 280;
    private static final int MARGIN = 18;
    private static final int LINE = 11;
    /** Pixels the page climbs each tick; Space or Sneak runs it faster. */
    private static final float SPEED = 0.5F;
    private static final float FAST = 4F;

    private final List<Line> lines;
    private final List<Row> rows = new ArrayList<>();
    private float scroll;
    private float scrollO;
    private boolean fast;

    private record Row(FormattedCharSequence text, Style style) {}

    public static void register() {
        Credits.onClient(roll -> Minecraft.getInstance().setScreen(new CreditsScreen(roll.lines())));
    }

    CreditsScreen(List<Line> lines) {
        super(Component.translatable("exile_core.credits.title"));
        List<Line> all = new ArrayList<>(lines);
        all.addAll(mods());
        this.lines = List.copyOf(all);
    }

    /** Every mod this client runs, by name, each with its authors when its metadata names them. */
    private static List<Line> mods() {
        List<Line> out = new ArrayList<>();
        out.add(new Line(Style.LINE, Component.empty()));
        out.add(new Line(Style.LINE, Component.empty()));
        out.add(new Line(Style.HEADING, Component.translatable("exile_core.credits.mods")));
        List<IModInfo> mods = new ArrayList<>(ModList.get().getMods());
        mods.sort(Comparator.comparing(m -> m.getDisplayName().toLowerCase(java.util.Locale.ROOT)));
        for (IModInfo mod : mods) {
            out.add(new Line(Style.LINE, Component.empty()));
            out.add(new Line(Style.NAME, Component.literal(mod.getDisplayName())));
            mod.getConfig().<Object>getConfigElement("authors").map(Object::toString).filter(a -> !a.isBlank())
                    .ifPresent(a -> out.add(new Line(Style.LINE, Component.literal(a))));
        }
        return out;
    }

    @Override
    protected void init() {
        rows.clear();
        for (Line l : lines) {
            Component text = l.style() == Style.NAME ? l.text().copy().withStyle(ChatFormatting.BOLD) : l.text();
            if (text.getString().isEmpty()) rows.add(new Row(FormattedCharSequence.EMPTY, l.style()));
            else for (FormattedCharSequence s : font.split(text, WIDTH - 2 * MARGIN)) rows.add(new Row(s, l.style()));
        }
    }

    private int pageHeight() {
        int h = 0;
        for (Row r : rows) h += r.style() == Style.TITLE ? LINE * 3 : LINE;
        return h + 2 * MARGIN;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        boolean held = fast || mc.options.keyShift.isDown();
        scrollO = scroll;
        scroll += held ? FAST : SPEED;
        if (scroll > pageHeight() + height) onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_SPACE) {
            fast = true;
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_SPACE) fast = false;
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, BACK);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        float s = scrollO + (scroll - scrollO) * partialTick;
        int x0 = (width - WIDTH) / 2;
        int top = Math.round(height - s);
        int bottom = top + pageHeight();
        g.fill(x0 + 4, Math.max(top + 4, 0), x0 + WIDTH + 4, Math.min(bottom + 4, height), 0x50000000);
        g.fill(x0, Math.max(top, 0), x0 + WIDTH, Math.min(bottom, height), PAPER);
        g.vLine(x0, Math.max(top, 0) - 1, Math.min(bottom, height), EDGE);
        g.vLine(x0 + WIDTH - 1, Math.max(top, 0) - 1, Math.min(bottom, height), EDGE);
        int y = top + MARGIN;
        int cx = width / 2;
        for (Row r : rows) {
            int h = r.style() == Style.TITLE ? LINE * 3 : LINE;
            if (y + h >= 0 && y <= height) draw(g, r, cx, y);
            y += h;
        }
    }

    private void draw(GuiGraphics g, Row r, int cx, int y) {
        switch (r.style()) {
            case TITLE -> {
                g.pose().pushPose();
                g.pose().translate(cx, y + 4, 0);
                g.pose().scale(2F, 2F, 1F);
                g.drawString(font, r.text(), -font.width(r.text()) / 2, 0, INK, false);
                g.pose().popPose();
            }
            case HEADING -> g.drawString(font, r.text(), cx - font.width(r.text()) / 2, y, RED_INK, false);
            case NAME -> g.drawString(font, r.text(), cx - font.width(r.text()) / 2, y, INK, false);
            case LINE -> g.drawString(font, r.text(), cx - font.width(r.text()) / 2, y, FADED, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
