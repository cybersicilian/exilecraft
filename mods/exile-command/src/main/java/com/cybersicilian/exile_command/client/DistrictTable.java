package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.net.DistrictNetwork;
import com.cybersicilian.exile_command.role.work.DistrictPegs;
import com.cybersicilian.exile_command.role.work.DistrictStatus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The roster's Districts tab (docs/plans/districts.md § 4, #2463): one row per district with its tint, name, kind,
 * size, the hands who worked it today, the tool on its ground (icon and durability left), today's units, and what it
 * lacks, and its peg (#2466: a woodlot's species, a field's crop, a pit's depth; click steps it, right-click back).
 * Click a row to fly the camera there; click its name to rename it (type, Enter keeps, Esc drops).
 */
final class DistrictTable {
    private static final int ROW = 11, HEADER = 12;
    private static final int TEXT = 0xFFE8E8E8, DIM = 0xFFA0A0A0, LACK = 0xFFFFB070, HEAD = 0xFFFFD27F, HEAD_BG = 0xD0202830;
    private static final int NAME_MAX = 32;

    private enum Column {
        NAME("name", 96), KIND("kind", 56), SIZE("size", 34), PEG("peg", 50), HANDS("hands", 36), TOOL("tool", 46), YIELD("yield", 38),
        LACKS("lacks", 150);

        final String key;
        final int width;

        Column(String key, int width) {
            this.key = key;
            this.width = width;
        }
    }

    static final int WIDTH = width();

    private int scroll;
    /** The district being renamed (-1 for none) and the name typed so far. */
    private int renaming = -1;
    private final StringBuilder draft = new StringBuilder();

    private static int pegX() {
        return Column.NAME.width + Column.KIND.width + Column.SIZE.width;
    }

    private static int width() {
        int w = 0;
        for (Column c : Column.values()) w += c.width;
        return w;
    }

    int height(int rows) {
        return HEADER + Math.min(rows, DistrictTray.book().size()) * ROW;
    }

    void render(GuiGraphics g, Font font, int x, int top, int rows, int mouseX, int mouseY) {
        List<DistrictTray.Shown> book = DistrictTray.book();
        scroll = Math.max(0, Math.min(scroll, book.size() - rows));
        g.fill(x - 3, top, x - 3 + WIDTH + 6, top + HEADER, HEAD_BG);
        int cx = x;
        for (Column c : Column.values()) {
            g.drawString(font, Component.translatable("roster.exile_command.district_" + c.key), cx, top + 2, HEAD);
            cx += c.width;
        }
        int shown = Math.min(rows, book.size() - scroll);
        for (int i = 0; i < shown; i++) {
            DistrictTray.Shown d = book.get(scroll + i);
            int y = top + HEADER + i * ROW;
            if (mouseY >= y && mouseY < y + ROW && mouseX >= x && mouseX < x + WIDTH) g.fill(x - 3, y, x - 3 + WIDTH + 6, y + ROW, 0x30FFFFFF);
            row(g, font, d, x, y, mouseX, mouseY);
        }
        if (book.isEmpty()) g.drawString(font, Component.translatable("roster.exile_command.no_districts"), x, top + HEADER + 2, DIM);
    }

    private void row(GuiGraphics g, Font font, DistrictTray.Shown d, int x, int y, int mouseX, int mouseY) {
        DistrictStatus.Status s = d.view().status();
        int cx = x;
        g.fill(cx, y + 2, cx + 6, y + 8, 0xFF000000 | d.kind().rgb);
        String name = d.view().id() == renaming ? draft + "_" : d.view().name();
        g.drawString(font, font.plainSubstrByWidth(name, Column.NAME.width - 14), cx + 9, y + 2, d.view().id() == renaming ? HEAD : TEXT);
        cx += Column.NAME.width;
        g.drawString(font, font.plainSubstrByWidth(Component.translatable(DistrictTray.kindKey(d.kind())).getString(), Column.KIND.width - 4), cx, y + 2, DIM);
        cx += Column.KIND.width;
        g.drawString(font, Integer.toString(d.cells().size()), cx, y + 2, TEXT);
        cx += Column.SIZE.width;
        peg(g, font, d, cx, y, mouseX, mouseY);
        cx += Column.PEG.width;
        g.drawString(font, Integer.toString(s.workers()), cx, y + 2, s.workers() == 0 ? DIM : TEXT);
        cx += Column.HANDS.width;
        if (!s.tool().isEmpty()) {
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(s.tool())));
            g.pose().pushPose();
            g.pose().translate(cx, y + 1, 0);
            g.pose().scale(0.56F, 0.56F, 1F);
            g.renderItem(icon, 0, 0);
            g.pose().popPose();
            g.drawString(font, s.wear() + "%", cx + 11, y + 2, s.wear() < 20 ? LACK : TEXT);
            if (mouseX >= cx && mouseX < cx + 10 && mouseY >= y && mouseY < y + ROW) {
                g.renderTooltip(font, icon, mouseX, mouseY);
            }
        } else {
            g.drawString(font, "-", cx, y + 2, DIM);
        }
        cx += Column.TOOL.width;
        g.drawString(font, Long.toString(s.yield()), cx, y + 2, s.yield() == 0 ? DIM : TEXT);
        cx += Column.YIELD.width;
        g.drawString(font, font.plainSubstrByWidth(lacks(s), Column.LACKS.width - 4), cx, y + 2, LACK);
    }

    /** The row's peg: the sapling or seed as an icon, the pit's depth, "any" for the default, "-" for a kind with none. */
    private static void peg(GuiGraphics g, Font font, DistrictTray.Shown d, int x, int y, int mouseX, int mouseY) {
        String peg = d.view().peg();
        if (DistrictPegs.options(d.kind()).size() < 2) {
            g.drawString(font, "-", x, y + 2, DIM);
        } else if (d.kind() == DistrictKind.MINE) {
            int depth = peg.matches("\\d{1,3}") ? Integer.parseInt(peg) : 6;
            g.drawString(font, Component.translatable("roster.exile_command.district_depth", depth), x, y + 2, TEXT);
        } else if (peg.isEmpty()) {
            g.drawString(font, Component.translatable("roster.exile_command.district_any"), x, y + 2, DIM);
        } else {
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(peg)));
            g.pose().pushPose();
            g.pose().translate(x, y + 1, 0);
            g.pose().scale(0.56F, 0.56F, 1F);
            g.renderItem(icon, 0, 0);
            g.pose().popPose();
            if (mouseX >= x && mouseX < x + 10 && mouseY >= y && mouseY < y + ROW) g.renderTooltip(font, icon, mouseX, mouseY);
        }
    }

    /** Steps a row's peg through its kind's options: forward on a left click, back on a right. */
    private static void stepPeg(DistrictTray.Shown d, int step) {
        List<String> options = DistrictPegs.options(d.kind());
        if (options.size() < 2 || Minecraft.getInstance().getConnection() == null) return;
        int at = Math.max(0, options.indexOf(d.view().peg()));
        PacketDistributor.sendToServer(new DistrictNetwork.Peg(d.view().id(), options.get(Math.floorMod(at + step, options.size()))));
    }

    /** "No axe, dry: 12 cells", worded from the lack keys. */
    private static String lacks(DistrictStatus.Status s) {
        List<String> words = new ArrayList<>();
        for (String l : s.lacks()) {
            int colon = l.indexOf(':');
            String key = "district_lack.exile_command." + (colon < 0 ? l : l.substring(0, colon));
            words.add(colon < 0 ? Component.translatable(key).getString() : Component.translatable(key, l.substring(colon + 1)).getString());
        }
        return String.join(", ", words);
    }

    /** A click on the tab's rows: the name renames, anywhere else flies there. True when it hit a row. */
    boolean click(double mx, double my, int x, int top, int rows, int button) {
        if (my < top + HEADER || mx < x || mx >= x + WIDTH) return false;
        int index = scroll + (int) ((my - top - HEADER) / ROW);
        List<DistrictTray.Shown> book = DistrictTray.book();
        if (index < 0 || index >= book.size() || index >= scroll + rows) return false;
        DistrictTray.Shown d = book.get(index);
        if (mx < x + Column.NAME.width) {
            if (renaming != -1) finish(true);
            renaming = d.view().id();
            draft.setLength(0);
            draft.append(d.view().name());
        } else if (mx >= x + pegX() && mx < x + pegX() + Column.PEG.width) {
            stepPeg(d, button == 1 ? -1 : 1);
        } else {
            DistrictTray.fly(d);
        }
        return true;
    }

    boolean typing() {
        return renaming != -1;
    }

    boolean key(int key) {
        if (renaming == -1) return false;
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> finish(true);
            case GLFW.GLFW_KEY_ESCAPE -> finish(false);
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (!draft.isEmpty()) draft.setLength(draft.length() - 1);
            }
            default -> {
            }
        }
        return true;
    }

    boolean typed(char c) {
        if (renaming == -1) return false;
        if (StringUtil.isAllowedChatCharacter(c) && draft.length() < NAME_MAX) draft.append(c);
        return true;
    }

    private void finish(boolean keep) {
        String name = draft.toString().strip();
        if (keep && !name.isEmpty() && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new DistrictNetwork.Rename(renaming, name));
        }
        renaming = -1;
        draft.setLength(0);
    }

    void scroll(double amount) {
        scroll = Math.max(0, scroll - (int) Math.signum(amount));
    }
}
