package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Thing;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * The Plan's shopping list, pinned to the screen (#2555, docs/multiblock-look-and-panels.md § Functional, in general): a
 * paper slip at the right edge with what the Plan is for across its top and, under it, each thing still to gather with
 * how many are lacking, gone from the slip as it is picked up. When nothing is lacking the goals show with a tick. Icons
 * and figures, no words. Pinned from a recipe slip's margin or the Plan page's title, and unpinned from either.
 */
final class PinnedList {
    private static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "pinned_list");
    private static final int TOP = 64, CELL = 18, PAD = 4, MOST = 8, WORK_MS = 500, NUMBER = 26;

    private static final PlanSheet SHEET = new PlanSheet();
    private static long worked;

    private PinnedList() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, (g, delta) -> render(g)));
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen instanceof LedgerScreen || !Jotter.pinned()
                || Jotter.goals().isEmpty()) return;
        if (SHEET.stale() || Util.getMillis() - worked > WORK_MS) {
            worked = Util.getMillis();
            SHEET.work(ThingPage.store());
        }
        List<Thing> goals = Jotter.goals().stream().map(goal -> goal.thing().times(goal.amount())).limit(MOST / 2).toList();
        List<Thing> lacking = SHEET.lacking();
        int shown = Math.min(lacking.size(), MOST), more = lacking.size() - shown;
        int cols = Math.max(goals.size(), 1), w = Math.max(cols * CELL, CELL + NUMBER) + 2 * PAD;
        int h = PAD * 2 + CELL + 3 + Math.max(1, shown) * CELL + (more > 0 ? 10 : 0);
        // under the quest tracker when it shows (#2683): taken quests hold the corner
        int x = g.guiWidth() - w - 4, y = Math.max(TOP, com.cybersicilian.exile_core.ask.client.QuestTracker.bottom() + 4);
        int afterGoal = AdvancementTracker.bottom() + 4;
        if (afterGoal > y) {
            if (afterGoal + h <= g.guiHeight() - 4) y = afterGoal;
            else x = 4; // keep the shopping list visible on short screens
        }
        LedgerInk.slip(g, x, y, w, h, false);
        for (int i = 0; i < goals.size(); i++) {
            goals.get(i).draw(g, x + PAD + i * CELL, y + PAD);
            goals.get(i).drawAmount(g, mc.font, x + PAD + i * CELL, y + PAD);
        }
        int line = y + PAD + CELL + 1;
        g.fill(x + PAD, line, x + w - PAD, line + 1, LedgerScreen.FADED);
        int row = line + 2;
        if (lacking.isEmpty()) {
            g.drawString(mc.font, Component.literal("✔"), x + PAD + 4, row + 5, GOLD, false);
            return;
        }
        for (int i = 0; i < shown; i++, row += CELL) {
            Thing t = lacking.get(i);
            t.times(1).draw(g, x + PAD, row);
            g.drawString(mc.font, Component.literal("×" + Thing.short_(t.amount())), x + PAD + CELL + 2, row + 5, INK, false);
        }
        if (more > 0) g.drawString(mc.font, Component.literal("+" + more), x + PAD, row + 1, LedgerScreen.FADED, false);
    }
}
