package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.wake.BossLadder;
import com.cybersicilian.exile_frontier.wake.ReckoningBoardBlockEntity;
import com.cybersicilian.exile_frontier.wake.ReckoningBoardBlockEntity.Shown;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Reckoning Board's engraving, read up close: one line per act, the Archon's war plan in order. A boss is named
 * once it has fallen (lit, Resonance blue) or once it stands on the lowest rung not yet cleared (brass: what to face
 * next); further rungs stay dark, as the plate keeps them until the group gets there. Reads the board's block entity
 * live, so a boss falling while the plate is open lights its line.
 */
public class ReckoningBoardScreen extends Screen {
    static final int W = 280;
    static final int PAD = 10;
    static final int LINE = 11;
    static final int PLATE = 0xF02A2218, RIM = 0xFF8A6A2A, RIM_DARK = 0xFF4A3818;
    static final int TITLE = 0xFFE8C67A, FALLEN = 0xFF9FD8FF, NEXT = 0xFFE8C67A, DARK = 0xFF6A6058, NOTE = 0xFFB0A080;

    private final ReckoningBoardBlockEntity board;

    public ReckoningBoardScreen(ReckoningBoardBlockEntity board) {
        super(Component.translatable("exile_frontier.reckoning.title"));
        this.board = board;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        List<Shown> rungs = board.rungs();
        int next = nextAct(rungs);
        List<FormattedCharSequence> body = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        for (int act = 1; act <= BossLadder.ACTS; act++) {
            MutableComponent names = Component.empty();
            boolean any = false;
            for (Shown s : rungs) {
                if (s.act() != act) {
                    continue;
                }
                if (any) {
                    names.append(Component.literal(", "));
                }
                any = true;
                boolean known = s.fallen() || act == next;
                names.append(known ? name(s) : Component.translatable("exile_frontier.reckoning.unread"));
            }
            if (!any) {
                names.append(Component.translatable("exile_frontier.reckoning.unwritten"));
            }
            int lit = board.lit(act);
            int colour = !any ? DARK : lit == 2 ? FALLEN : lit == 1 || act == next ? NEXT : DARK;
            Component line = Component.translatable("exile_frontier.reckoning.act", act, names);
            for (FormattedCharSequence part : font.split(line, W - 2 * PAD)) {
                body.add(part);
                colours.add(colour);
            }
        }
        List<FormattedCharSequence> note = font.split(Component.translatable("exile_frontier.reckoning.note"), W - 2 * PAD);
        int h = PAD + LINE + 4 + body.size() * LINE + 6 + note.size() * LINE + PAD;
        int x = (width - W) / 2;
        int y = (height - h) / 2;
        g.fill(x - 2, y - 2, x + W + 2, y + h + 2, RIM_DARK);
        g.fill(x - 1, y - 1, x + W + 1, y + h + 1, RIM);
        g.fill(x, y, x + W, y + h, PLATE);
        int ty = y + PAD;
        g.drawCenteredString(font, title, x + W / 2, ty, TITLE);
        ty += LINE + 4;
        for (int i = 0; i < body.size(); i++) {
            g.drawString(font, body.get(i), x + PAD, ty, colours.get(i), false);
            ty += LINE;
        }
        ty += 6;
        for (FormattedCharSequence part : note) {
            g.drawString(font, part, x + PAD, ty, NOTE, false);
            ty += LINE;
        }
    }

    /** The lowest act with a boss still standing, or 0 when every rung on the board has fallen. */
    static int nextAct(List<Shown> rungs) {
        int next = 0;
        for (Shown s : rungs) {
            if (!s.fallen() && (next == 0 || s.act() < next)) {
                next = s.act();
            }
        }
        return next;
    }

    private static Component name(Shown s) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(s.entity())
                .<Component>map(t -> t.getDescription())
                .orElse(Component.literal(s.entity().toString()));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
