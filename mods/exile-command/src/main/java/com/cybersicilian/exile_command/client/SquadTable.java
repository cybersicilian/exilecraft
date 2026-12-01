package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.SquadView;
import com.cybersicilian.exile_command.squad.SquadOp;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.util.StringUtil;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The roster's squads table (#1049): one row per squad of the town. Click its number or size to select it (shift
 * adds); its name to rename it (type, Enter keeps, Esc drops); its supply to look at the crate; Split sends every
 * second member to a new squad; Merge, then another squad's row, merges it into that one; Disband, twice, disbands.
 */
final class SquadTable {
    static final int ROW = 11, HEADER = 12;
    private static final int TEXT = 0xFFE8E8E8, DIM = 0xFFA0A0A0, ACTION = 0xFF9FD8FF, WARN = 0xFFFFB070, ARMED = 0x60FFD27F;
    private static final long CONFIRM_MS = 3000;

    private enum Column {
        KEY("key", 16), NAME("squad_name", 120), MEN("men", 44), SUPPLY("supply", 92), SPLIT("split", 40), MERGE("merge", 44),
        DISBAND("disband", 50);

        final String key;
        final int width;

        Column(String key, int width) {
            this.key = key;
            this.width = width;
        }
    }

    private final TacticalScreen screen;
    /** The squad being renamed (0 for none) and the name typed so far. */
    private int renaming;
    private final StringBuilder draft = new StringBuilder();
    /** The squad waiting for the row it merges into (0 for none). */
    private int merging;
    /** The squad whose Disband was clicked once, and until when a second click disbands it. */
    private int disbanding;
    private long disbandUntil;

    SquadTable(TacticalScreen screen) {
        this.screen = screen;
    }

    private static List<SquadView> rows() {
        return UnitBook.squads();
    }

    int height() {
        return rows().isEmpty() ? 0 : HEADER + rows().size() * ROW + 2;
    }

    boolean typing() {
        return renaming != 0;
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int x, int top, int mouseX, int mouseY) {
        List<SquadView> rows = rows();
        if (rows.isEmpty()) return;
        int cx = x;
        for (Column c : Column.values()) {
            g.drawString(font, Component.translatable("roster.exile_command." + c.key), cx, top + 2, TEXT);
            cx += c.width;
        }
        for (int i = 0; i < rows.size(); i++) {
            SquadView s = rows.get(i);
            int y = top + HEADER + i * ROW;
            if (s.number() == merging) g.fill(x - 3, y, x + width() - 3, y + ROW, ARMED);
            else if (mouseY >= y && mouseY < y + ROW && mouseX >= x && mouseX < x + width()) g.fill(x - 3, y, x + width() - 3, y + ROW, 0x30FFFFFF);
            cx = x;
            for (Column c : Column.values()) {
                g.drawString(font, font.plainSubstrByWidth(cell(c, s), c.width - 4), cx, y + 2, color(c, s));
                cx += c.width;
            }
        }
    }

    private String cell(Column c, SquadView s) {
        return switch (c) {
            case KEY -> String.valueOf(s.number());
            case NAME -> s.number() == renaming ? draft + (Util.getMillis() / 400 % 2 == 0 ? "_" : "") : s.name();
            case MEN -> inSight(s) + "/" + s.members().size();
            case SUPPLY -> s.supply().map(p -> Component.translatable("roster.exile_command.crate", p.getX(), p.getY(), p.getZ()).getString())
                    .orElse(Component.translatable("roster.exile_command.stores").getString());
            case SPLIT -> Component.translatable("roster.exile_command.split").getString();
            case MERGE -> Component.translatable(merging == s.number() ? "roster.exile_command.merge_into" : "roster.exile_command.merge").getString();
            case DISBAND -> Component.translatable(confirming(s.number()) ? "roster.exile_command.sure" : "roster.exile_command.disband").getString();
        };
    }

    private int color(Column c, SquadView s) {
        return switch (c) {
            case SPLIT, MERGE -> ACTION;
            case DISBAND -> confirming(s.number()) ? WARN : ACTION;
            case SUPPLY -> s.supply().isPresent() ? TEXT : DIM;
            default -> TEXT;
        };
    }

    private int inSight(SquadView s) {
        int n = 0;
        for (PathfinderMob e : screen.inSight) if (s.has(e.getUUID())) n++;
        return n;
    }

    private boolean confirming(int number) {
        return disbanding == number && Util.getMillis() < disbandUntil;
    }

    static int width() {
        int w = 0;
        for (Column c : Column.values()) w += c.width;
        return w;
    }

    // --- input ---

    /** A click at (mx, my) with the table's top at {@code top}; true when it was on the table. */
    boolean click(double mx, double my, int x, int top) {
        if (rows().isEmpty() || my < top || my >= top + height()) return false;
        if (my < top + HEADER) return true;
        int index = (int) ((my - top - HEADER) / ROW);
        if (index < 0 || index >= rows().size()) return true;
        SquadView s = rows().get(index);
        if (merging != 0) {
            if (s.number() != merging) send(new CommandNetwork.SquadEdit(SquadOp.MERGE, merging, s.number(), "", List.of(), BlockPos.ZERO));
            merging = 0;
            return true;
        }
        Column col = columnAt(mx, x);
        if (col == null) return true;
        if (renaming != 0 && col != Column.NAME) finishRename(true);
        switch (col) {
            case KEY, MEN -> screen.input.selectSquad(s.number(), Screen.hasShiftDown());
            case NAME -> {
                renaming = s.number();
                draft.setLength(0);
                draft.append(s.name());
            }
            case SUPPLY -> s.supply().ifPresent(p -> TacticalView.lookAt(Vec3.atCenterOf(p)));
            case SPLIT -> send(CommandNetwork.SquadEdit.of(SquadOp.SPLIT, s.number()));
            case MERGE -> {
                merging = s.number();
                screen.toast(Component.translatable("screen.exile_command.merge_pick", s.name()));
            }
            case DISBAND -> {
                if (confirming(s.number())) {
                    send(CommandNetwork.SquadEdit.of(SquadOp.DISBAND, s.number()));
                    disbanding = 0;
                } else {
                    disbanding = s.number();
                    disbandUntil = Util.getMillis() + CONFIRM_MS;
                }
            }
        }
        return true;
    }

    /** Keys while renaming or merging: Enter keeps the name, Esc drops it (or the merge), Backspace deletes. */
    boolean key(int key) {
        if (merging != 0 && key == GLFW.GLFW_KEY_ESCAPE) {
            merging = 0;
            return true;
        }
        if (renaming == 0) return false;
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> finishRename(true);
            case GLFW.GLFW_KEY_ESCAPE -> finishRename(false);
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (!draft.isEmpty()) draft.setLength(draft.length() - 1);
            }
            default -> {
            }
        }
        return true; // every key is the name's while typing: no digit recalls a squad, no letter gives an order
    }

    boolean typed(char c) {
        if (renaming == 0) return false;
        if (StringUtil.isAllowedChatCharacter(c) && draft.length() < Squads.MAX_NAME) draft.append(c);
        return true;
    }

    private void finishRename(boolean keep) {
        if (keep) send(new CommandNetwork.SquadEdit(SquadOp.RENAME, renaming, 0, draft.toString(), List.of(), BlockPos.ZERO));
        renaming = 0;
        draft.setLength(0);
    }

    @Nullable
    private static Column columnAt(double mx, int x) {
        int cx = x;
        for (Column c : Column.values()) {
            if (mx >= cx && mx < cx + c.width) return c;
            cx += c.width;
        }
        return null;
    }

    private static void send(CommandNetwork.SquadEdit edit) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(edit);
    }
}
