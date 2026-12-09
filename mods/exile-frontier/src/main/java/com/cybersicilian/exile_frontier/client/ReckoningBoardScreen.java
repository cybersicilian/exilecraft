package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.wake.BossLadder;
import com.cybersicilian.exile_frontier.wake.ReckoningBoardBlockEntity;
import com.cybersicilian.exile_frontier.wake.ReckoningBoardBlockEntity.Shown;
import com.cybersicilian.exile_frontier.wake.ReckoningNet;
import com.cybersicilian.exile_core.multiblock.works.client.WorksBeam;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.neoforged.neoforge.network.PacketDistributor;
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
 *
 * <p>The brass line is one click from going there: a click asks the server where its bosses wait ({@link ReckoningNet})
 * and stands the Works beam on each arena the world has seen; the line under the engraving says what came of it.
 */
public class ReckoningBoardScreen extends Screen {
    static final int W = 280;
    static final int PAD = 10;
    static final int LINE = 11;
    static final int PLATE = 0xF02A2218, RIM = 0xFF8A6A2A, RIM_DARK = 0xFF4A3818;
    static final int TITLE = 0xFFE8C67A, FALLEN = 0xFF9FD8FF, NEXT = 0xFFE8C67A, DARK = 0xFF6A6058;

    private final ReckoningBoardBlockEntity board;
    /** The brass lines' rows on screen, from the last frame: top y, bottom y; and the act they belong to. */
    private int nextTop, nextBottom, nextAct;
    /** What the last click came to, shown under the engraving; null before any. */
    @Nullable private static Component said;

    public ReckoningBoardScreen(ReckoningBoardBlockEntity board) {
        super(Component.translatable("exile_frontier.reckoning.title"));
        this.board = board;
        said = null;
        ReckoningNet.onFound = ReckoningBoardScreen::found;
    }

    /** The server's answer: a beam on each arena it knows (a second click puts them out), and a line saying so. */
    static void found(ReckoningNet.Found f) {
        if (f.at().isEmpty()) {
            said = Component.translatable(f.bosses() == 0 ? "exile_frontier.reckoning.none" : "exile_frontier.reckoning.unseen");
            return;
        }
        int lit = 0;
        for (GlobalPos at : f.at()) {
            WorksBeam.toggle(at);
            if (WorksBeam.marked(at)) lit++;
        }
        said = lit == 0 ? Component.translatable("exile_frontier.reckoning.unmarked")
                : Component.translatable("exile_frontier.reckoning.marked", lit, f.bosses());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && nextAct > 0 && mouseY >= nextTop && mouseY < nextBottom && Math.abs(mouseX - width / 2.0) <= W / 2.0) {
            PacketDistributor.sendToServer(new ReckoningNet.Find(nextAct));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        List<Shown> rungs = board.rungs();
        int next = nextAct(rungs);
        List<FormattedCharSequence> body = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        int firstNext = -1, nextLines = 0;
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
                if (act == next && any) {
                    if (firstNext < 0) firstNext = body.size();
                    nextLines++;
                }
                body.add(part);
                colours.add(colour);
            }
        }
        int h = PAD + LINE + 4 + body.size() * LINE + (said == null ? 0 : LINE + 4) + PAD;
        int x = (width - W) / 2;
        int y = (height - h) / 2;
        g.fill(x - 2, y - 2, x + W + 2, y + h + 2, RIM_DARK);
        g.fill(x - 1, y - 1, x + W + 1, y + h + 1, RIM);
        g.fill(x, y, x + W, y + h, PLATE);
        int ty = y + PAD;
        g.drawCenteredString(font, title, x + W / 2, ty, TITLE);
        ty += LINE + 4;
        nextAct = firstNext < 0 ? 0 : next;
        nextTop = ty + Math.max(0, firstNext) * LINE - 1;
        nextBottom = nextTop + nextLines * LINE;
        boolean over = nextAct > 0 && mouseY >= nextTop && mouseY < nextBottom && Math.abs(mouseX - width / 2.0) <= W / 2.0;
        if (over) g.fill(x + PAD - 3, nextTop, x + W - PAD + 3, nextBottom, 0x30E8C67A);   // the brass line answers the hand
        for (int i = 0; i < body.size(); i++) {
            g.drawString(font, body.get(i), x + PAD, ty, colours.get(i), false);
            ty += LINE;
        }
        if (said != null) g.drawCenteredString(font, said, x + W / 2, ty + 4, DARK + 0x303030);
        if (over) g.renderTooltip(font, Component.translatable("exile_frontier.reckoning.mark_tip"), mouseX, mouseY);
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
