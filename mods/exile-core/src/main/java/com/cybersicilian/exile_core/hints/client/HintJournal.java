package com.cybersicilian.exile_core.hints.client;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.client.TellRenderer;
import com.cybersicilian.exile_core.hints.HintLog;
import com.cybersicilian.exile_core.house.client.RoomPanel;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.cybersicilian.exile_core.process.Process;
import com.cybersicilian.exile_core.process.client.Processes;
import com.cybersicilian.exile_core.scene.client.Cinematics;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The hint journal (Ian, 2026-12-16: "I'd also like a journal on the side of the screen that kinda helps surface those
 * recent hints too"; docs/feedback.md, "The hint journal"): a slip of the Ledger's paper at the screen's left edge with
 * the last hints you met. The newest is written out, the ones before it a line each. It opens for a new hint for as long
 * as that takes to read, and while you look at a station one of them tells of, with the step you are on; the rest of the
 * time it is a tab with the newest one's name. Sneak and tap the How-to key to turn it ({@link HintJournalConfig}).
 */
public final class HintJournal {
    private static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hint_journal");
    private static final int X = 4, TOP = 36, W = 136, PAD = 6, LINE = 9, HEAD = 11, GAP = 3, ICON = 10;
    /** Least time a new hint keeps it open; how long it stays after you look away from a station; its slide in. */
    private static final long NEW_MS = 10_000, AWAY_MS = 1_500, SLIDE_MS = 220;

    /** One hint: its text key, and the process it teaches if it is a how-to card. */
    private record Entry(String text, @Nullable Process process, List<ItemStack> icons) {
        static Entry of(String text) {
            Process p = Processes.forCard(text, null).orElse(null);
            return new Entry(text, p, p == null ? List.of() : HintCards.stepIcons(p));
        }

        Component head() { return process == null ? Component.translatable(text) : process.name(); }

        /** The step's own icon, else the first step's; a quill for a plain line. */
        ItemStack icon(int step) {
            int i = Math.max(1, step) - 1;
            return i < icons.size() && !icons.get(i).isEmpty() ? icons.get(i) : new ItemStack(Items.FEATHER);
        }
    }

    private static List<String> texts = List.of();
    /** Built from {@link #texts} when first drawn, once the process registry has loaded. */
    @Nullable private static List<Entry> entries;
    private static boolean joined, wasOpen;
    /** Milliseconds still to stay open, counted only with no screen up; when it last opened or folded; the last frame. */
    private static long left, turnedAt, lastFrame;
    /** The entry written out, and the step its station last told (0 for none). */
    private static int front, step;

    private HintJournal() {}

    public static void init(IEventBus modBus) {
        HintJournalConfig.register();
        HintLog.onLog = HintJournal::accept;
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, (g, delta) -> render(g)));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            accept(new HintLog(List.of()));
            joined = false;
        });
    }

    /** The server's list; a hint new since the last one opens the journal, but not the list sent on joining. */
    private static void accept(HintLog log) {
        boolean fresh = joined && !log.texts().isEmpty() && !texts.contains(log.texts().get(0));
        joined = true;
        texts = log.texts();
        entries = null;
        front = 0;
        step = 0;
        left = fresh ? Math.max(NEW_MS, Hint.readingMillis(Hint.words(Component.translatable(texts.get(0)).getString()))) : 0;
    }

    /** Turns it to its next view and saves it; a page turns, as in the Ledger. Called by the How-to key while sneaking. */
    static void turn() {
        HintJournalConfig.set(HintJournalConfig.view().next());
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.6f, 1.1f);
    }

    /** The hints, a process that several cards teach once. */
    private static List<Entry> entries() {
        if (entries != null) return entries;
        List<Entry> out = new ArrayList<>();
        for (String text : texts) {
            Entry e = Entry.of(text);
            if (e.process() == null || out.stream().noneMatch(o -> o.process() == e.process())) out.add(e);
        }
        return entries = out;
    }

    /** Brings forward the hint about the station under the crosshair, with the step it says is next; false for none. */
    private static boolean atStation(Minecraft mc, List<Entry> all) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        var state = mc.level.getBlockState(hit.getBlockPos());
        for (int i = 0; i < all.size(); i++) {
            Process p = all.get(i).process();
            if (p == null || !p.worksAt(state)) continue;
            if (i != front) step = 0;
            front = i;
            String told = TellRenderer.step(hit.getBlockPos());
            int lit = told == null ? 0 : p.litStep(told);
            if (lit > 0) step = lit;
            return true;
        }
        return false;
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis(), dt = Mth.clamp(now - lastFrame, 0, 250);
        lastFrame = now;
        HintJournalConfig.View view = HintJournalConfig.view();
        if (mc.player == null || mc.level == null || texts.isEmpty() || view == HintJournalConfig.View.HIDDEN || mc.options.hideGui
                || Cinematics.guiHidden() || mc.screen instanceof LedgerScreen || mc.getDebugOverlay().showDebugScreen()) return;
        List<Entry> all = entries();
        if (mc.screen == null) {
            if (atStation(mc, all)) left = Math.max(left, AWAY_MS);
            else left = Math.max(0, left - dt);
        }
        // the chat's lines come up the same edge
        boolean open = (view == HintJournalConfig.View.OPEN || left > 0) && !(mc.screen instanceof ChatScreen);
        if (open != wasOpen) {
            wasOpen = open;
            turnedAt = now;
        }
        if (!open && view == HintJournalConfig.View.AUTO && front != 0) {   // folded, the tab names the newest again
            front = 0;
            step = 0;
        }
        Font font = mc.font;
        List<FormattedCharSequence> body = open ? body(font, all.get(front)) : List.of();
        boolean headed = !open || all.get(front).process() != null;
        int others = open ? all.size() - 1 : 0, w = W;
        FormattedCharSequence tab = open ? null : clipped(font, all.get(0).head(), W - 2 * PAD - ICON - GAP);
        if (tab != null) w = 2 * PAD + ICON + GAP + font.width(tab);
        int h = 2 * PAD - 2 + (headed ? HEAD : 0) + body.size() * LINE + (others > 0 ? 2 * GAP + others * HEAD : 0);
        float in = Mth.clamp((now - turnedAt) / (float) SLIDE_MS, 0f, 1f);
        int x = X - Math.round((w + X) * (1 - in) * (1 - in)), y = top(x, w, h);
        LedgerInk.slip(g, x, y, w, h, false);
        int tx = x + PAD, ty = y + PAD;
        if (headed) {
            line(g, font, all.get(front).icon(step), tab != null ? tab : clipped(font, all.get(front).head(), W - 2 * PAD - ICON - GAP), tx, ty, LedgerScreen.RED_INK);
            ty += HEAD;
        }
        for (FormattedCharSequence row : body) {
            g.drawString(font, row, tx, ty, LedgerScreen.INK, false);
            ty += LINE;
        }
        if (others == 0) return;
        ty += GAP;
        g.fill(tx, ty - 1, x + w - PAD, ty, LedgerScreen.FADED);
        ty += GAP;
        for (int i = 0; i < all.size(); i++) {
            if (i == front) continue;
            line(g, font, all.get(i).icon(0), clipped(font, all.get(i).head(), W - 2 * PAD - ICON - GAP), tx, ty, LedgerScreen.FADED);
            ty += HEAD;
        }
    }

    /** Under the room card when that holds the same corner ({@code RoomPanelConfig.Placement.TOP_LEFT}). */
    private static int top(int x, int w, int h) {
        Rect2i room = RoomPanel.area();
        boolean meets = room != null && room.getX() < x + w && room.getY() < TOP + h && room.getY() + room.getHeight() > TOP;
        return meets ? room.getY() + room.getHeight() + GAP : TOP;
    }

    private static void line(GuiGraphics g, Font font, ItemStack icon, FormattedCharSequence words, int x, int y, int colour) {
        LedgerInk.smallItem(g, icon, x, y);
        g.drawString(font, words, x + ICON + GAP, y, colour, false);
    }

    /**
     * What the front hint says: a plain line in full; a process's current step ("2/4") once its station has told it, else
     * what it is for and its first step, or every step where no block can tell which you are on.
     */
    private static List<FormattedCharSequence> body(Font font, Entry e) {
        int wide = W - 2 * PAD;
        Process p = e.process();
        if (p == null) return font.split(Component.translatable(e.text()), wide);
        List<FormattedCharSequence> out = new ArrayList<>();
        if (step == 0) out.addAll(font.split(p.goal(), wide));
        int from = Math.max(1, step), to = step > 0 || !p.lit().isEmpty() ? from : p.steps();
        for (int n = from; n <= to && n <= p.steps(); n++) {
            String number = to > from ? n + ". " : n + "/" + p.steps() + "  ";
            out.addAll(font.split(Component.literal(number).withColor(LedgerScreen.GOLD).append(p.step(n).copy().withColor(LedgerScreen.INK)), wide));
        }
        return out;
    }

    /** {@code words} on one line, cut with an ellipsis where they run past {@code wide}. */
    private static FormattedCharSequence clipped(Font font, Component words, int wide) {
        if (font.width(words) <= wide) return words.getVisualOrderText();
        FormattedText cut = FormattedText.composite(font.substrByWidth(words, wide - font.width("…")), FormattedText.of("…"));
        return Language.getInstance().getVisualOrder(cut);
    }
}
