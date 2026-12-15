package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Verb;
import com.cybersicilian.exile_core.cue.client.CueRenderer;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import java.util.List;
import javax.annotation.Nullable;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A station's dial and sneak-look slip (docs/diegetic-tells.md, layers 2 and 4) in a Ponder scene, on the side of the
 * block opposite its verb mark ({@link SceneTells}). The reading comes, first match wins, from the beat's own
 * {@code "dial"} and {@code "slip"}; else from the block itself when it is a {@link Tell} (as posed by
 * {@link com.cybersicilian.exile_core.hints.ScenePose}); else from the verb: WAIT turns a progress dial, FUEL fills a
 * fuel dial, over the beat, as the block's own dial would while it works.
 */
final class SceneReadings {
    /** Pixels per block unit for the dial, so its rim (0.2 units) is about 7 px, inside a 16 px icon. */
    private static final float DIAL_SCALE = 36f;
    private static final int ROW = 11, ICON = 9, PAD = 3, GAP = 3;

    /** A beat's own reading: a gauge and how far along, and the slip's lines (icon id, figure). */
    record Reading(@Nullable Cue.Gauge gauge, double share, List<Line> slip) {}

    record Line(String icon, String value) {}

    private SceneReadings() {}

    /** Shows the dial (and slip) at {@code at} for {@code ticks}; nothing when no source gives a reading. */
    static void show(SceneBuilder scene, SceneBuildingUtil util, BlockPos at, @Nullable Verb verb,
                     @Nullable Reading own, int ticks) {
        Cue.Gauge implied = verb == Verb.WAIT ? Cue.Gauge.PROGRESS : verb == Verb.FUEL ? Cue.Gauge.FUEL : null;
        Level[] world = new Level[1];
        scene.addInstruction(s -> world[0] = s.getWorld());   // the scene's own world, to read a posed block
        long[] born = {0};
        scene.overlay().showControls(util.vector().blockSurface(at, Direction.WEST), Pointing.RIGHT, ticks)
                .showing((g, x, y) -> {
                    long now = System.currentTimeMillis();
                    if (born[0] == 0) born[0] = now;
                    float age = Math.min(1f, (now - born[0]) / (ticks * 50f));
                    Tell tell = world[0] != null && world[0].getBlockEntity(at) instanceof Tell t ? t : null;
                    Tell.Dial dial = tell == null ? null : tell.dial();
                    if (own != null && own.gauge() != null) dial(g, x, y, own.gauge().tint, (float) own.share(), ItemStack.EMPTY);
                    else if (dial != null) dial(g, x, y, dial.gauge().tint, (float) dial.share(),
                            dial.holds().isEmpty() ? ItemStack.EMPTY : dial.holds().getFirst());
                    else if (implied != null) dial(g, x, y, implied.tint, age, ItemStack.EMPTY);
                    if (own != null && !own.slip().isEmpty()) slip(g, x, y + 20, own.slip().stream()
                            .map(l -> new Tell.Figure("", ProcessScene.stack(l.icon()), Component.literal(l.value()))).toList());
                    else if (tell != null && !tell.figures().isEmpty()) slip(g, x, y + 20, tell.figures());
                });
    }

    /** Whether a beat would show a dial or slip at all, so a plain beat gets no empty box. */
    static boolean any(@Nullable Verb verb, @Nullable Reading own, boolean posed) {
        return verb == Verb.WAIT || verb == Verb.FUEL || own != null || posed;
    }

    /** The world dial (CueRenderer.dial), drawn flat in the 16 px icon cell at (x, y), its first held thing inside. */
    private static void dial(GuiGraphics g, int x, int y, int tint, float share, ItemStack holds) {
        g.pose().pushPose();
        g.pose().translate(x + 8, y + 8, 0);
        g.pose().scale(DIAL_SCALE, -DIAL_SCALE, 1f);   // the dial's +y is up; the screen's is down
        CueRenderer.dial(g.pose(), g.bufferSource(), Minecraft.getInstance(), tint, List.of(), 0, Math.max(0, Math.min(1, share)));
        g.pose().popPose();
        g.flush();
        if (holds.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x + 4, y + 4, 10);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.renderFakeItem(holds, 0, 0);
        g.pose().popPose();
    }

    /** The slip: Ledger paper, one icon and figure a line, hung under the dial (SlipPaper, flat). */
    private static void slip(GuiGraphics g, int x, int y, List<Tell.Figure> lines) {
        Minecraft mc = Minecraft.getInstance();
        int text = 0;
        for (Tell.Figure f : lines) text = Math.max(text, mc.font.width(f.value()));
        int w = PAD * 2 + ICON + GAP + text, h = PAD * 2 + lines.size() * ROW - 2, left = x + 8 - w / 2;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);   // over the scene's own boxes
        g.fill(left - 1, y - 1, left + w + 1, y + h + 1, LedgerScreen.PAPER_EDGE);
        g.fill(left, y, left + w, y + h, LedgerScreen.PAPER);
        for (int i = 0; i < lines.size(); i++) {
            Tell.Figure f = lines.get(i);
            int ly = y + PAD + i * ROW;
            if (!f.icon().isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(left + PAD, ly - 1, 0);
                g.pose().scale(ICON / 16f, ICON / 16f, 1f);
                g.renderFakeItem(f.icon(), 0, 0);
                g.pose().popPose();
            }
            g.drawString(mc.font, f.value(), left + PAD + ICON + GAP, ly, LedgerScreen.INK, false);
        }
        g.pose().popPose();
    }
}
