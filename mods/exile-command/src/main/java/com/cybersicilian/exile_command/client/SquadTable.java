package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.RosterGrid.*;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.SquadView;
import com.cybersicilian.exile_command.squad.SquadOp;
import java.util.List;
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
    private static final int ACTION = PALE, TEXT = INK;
    private final TableIntent<SquadView, SquadView> intent = new TableIntent<>(row -> row);
    private int scroll;
    private SquadView mergeFrom, disband, nameBefore;
    private static final long CONFIRM_MS = 3000;

    private enum Column {
        KEY("key"), NAME("squad_name"), MEN("men"), SUPPLY("supply"), SPLIT("split"), MERGE("merge"),
        DISBAND("disband");

        final String key;

        Column(String key) {
            this.key = key;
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

    void leave() {
        if (typing()) finishRename(false);
        merging = disbanding = 0;
        mergeFrom = disband = null;
        intent.reset();
    }

    void scroll(RosterGrid grid, double wheel) {
        if (typing() || wheel == 0) return;
        scroll = Math.clamp(scroll - (int)Math.signum(wheel), 0, Math.max(0, rows().size() - grid.squadRows()));
        intent.reset();
    }

    boolean typing() {
        return renaming != 0;
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, RosterGrid grid, int mouseX, int mouseY) {
        List<SquadView> rows = rows();
        if (mergeFrom != null && !rows.contains(mergeFrom)) { mergeFrom = null; merging = 0; }
        if (disband != null && !rows.contains(disband)) { disband = null; disbanding = 0; }
        if (nameBefore != null && !rows.contains(nameBefore)) finishRename(false);
        if (rows.isEmpty()) { intent.reset(); return; }
        int x = X + PAD, top = grid.squadY(), width = grid.width();
        int shown = grid.squadRows();
        scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - shown));
        int column = grid.at(true, mouseX - x);
        int hover = column < 0 ? -1 : TableIntent.at(scroll, shown, ROW, mouseY - top - HEADER);
        intent.paint(rows, scroll, shown, hover, mouseX, mouseY);
        g.fill(x, top, x + width, top + HEADER - 1, HEAD);
        for (Column c : Column.values()) {
            int i = c.ordinal(), dx = grid.edge(true, i);
            var title = Component.translatable("roster.exile_command." + c.key);
            label(g, font, title.getString(), x + dx + 1, top + 3, grid.edge(true, i+1) - dx - 2, INK);
        }
        for (int i = 0; i < shown; i++) {
            SquadView s = rows.get(i + scroll);
            int y = top + HEADER + i * ROW;
            row(g, x, y, width, ROW - 1, i, hover == scroll + i, s.number() == merging || confirming(s.number()));
            for (Column c : Column.values()) {
                int k = c.ordinal(), dx = grid.edge(true,k);
                var value = cell(c, s);
                int room = grid.edge(true, k+1) - dx - 3;
                if (c == Column.NAME && s.number() == renaming) {
                    while (value.length() > 1 && font.width(value) > room) value = value.substring(1);
                }
                label(g, font, value, x + dx + 1, y + 3, room, color(c, s));
                if (hover == i + scroll && column == k) {
                    var title = Component.translatable("roster.exile_command." + c.key);
                    g.renderComponentTooltip(font, List.of(Component.literal(s.name()), title.copy().append("   ").append(value)),mouseX,mouseY);
                }
            }
        }
        if (shown < rows.size()) {
            int span = shown * ROW, room = span - 3;
            int h = Math.max(3, room * shown / rows.size());
            int y = top + HEADER + (room - h) * scroll / (rows.size() - shown);
            g.fill(x + width, y, x + width + 1, y + h, GOLD);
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

    boolean click(double mx, double my, RosterGrid grid) {
        int top = grid.squadY();
        if (rows().isEmpty() || my < top || my >= grid.unitsY()) return false;
        int index = TableIntent.at(scroll, grid.squadRows(), ROW, (int)my - top - HEADER);
        int k = grid.at(true, mx - X - PAD);
        if (index < 0 || index >= rows().size() || k < 0) return true;
        SquadView s = rows().get(index);
        if (!intent.accept(index, s)) {
            screen.toast(word("pick_again"));
            return true;
        }
        if (merging != 0) {
            if (s.number() != merging && mergeFrom != null && rows().contains(mergeFrom))
                send(new CommandNetwork.SquadEdit(SquadOp.MERGE, merging, s.number(), "", List.of(), BlockPos.ZERO));
            merging = 0;
            mergeFrom = null;
            return true;
        }
        Column col = Column.values()[k];
        if (col != Column.DISBAND) { disband = null; disbanding = 0; }
        if (renaming != 0 && col != Column.NAME) finishRename(true);
        switch (col) {
            case KEY, MEN -> screen.input.selectSquad(s.number(), Screen.hasShiftDown());
            case NAME -> {
                nameBefore = s;
                renaming = s.number();
                draft.setLength(0);
                draft.append(s.name());
            }
            case SUPPLY -> s.supply().ifPresent(p -> TacticalView.lookAt(Vec3.atCenterOf(p)));
            case SPLIT -> send(CommandNetwork.SquadEdit.of(SquadOp.SPLIT, s.number()));
            case MERGE -> {
                mergeFrom = s;
                merging = s.number();
                screen.toast(Component.translatable("screen.exile_command.merge_pick", s.name()));
            }
            case DISBAND -> {
                if (confirming(s.number()) && s.equals(disband)) {
                    send(CommandNetwork.SquadEdit.of(SquadOp.DISBAND, s.number()));
                    disband = null;
                    disbanding = 0;
                } else {
                    disband = s;
                    disbanding = s.number();
                    disbandUntil = Util.getMillis() + CONFIRM_MS;
                }
            }
        }
        return true;
    }

    /** Keys while renaming or merging: Enter keeps the name, Esc drops it (or the merge), Backspace deletes. */
    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE && (merging != 0 || confirming(disbanding) && disbanding != 0)) {
            mergeFrom = disband = null;
            merging = disbanding = 0;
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
        if (keep && nameBefore != null && rows().contains(nameBefore)) send(new CommandNetwork.SquadEdit(SquadOp.RENAME, renaming, 0, draft.toString(), List.of(), BlockPos.ZERO));
        renaming = 0;
        nameBefore = null;
        draft.setLength(0);
    }

    private static void send(CommandNetwork.SquadEdit edit) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(edit);
    }
}
