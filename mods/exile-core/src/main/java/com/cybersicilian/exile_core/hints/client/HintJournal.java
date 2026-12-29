package com.cybersicilian.exile_core.hints.client;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.client.TellRenderer;
import com.cybersicilian.exile_core.hints.HintClear;
import com.cybersicilian.exile_core.hints.HintLog;
import com.cybersicilian.exile_core.house.client.RoomPanel;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.cybersicilian.exile_core.process.Process;
import com.cybersicilian.exile_core.process.client.Processes;
import com.cybersicilian.exile_core.scene.client.Cinematics;
import com.cybersicilian.exile_core.ui.client.LookAtArea;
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
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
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
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The hint journal (Ian, 2026-12-16: "I'd also like a journal on the side of the screen that kinda helps surface those
 * recent hints too"; docs/feedback.md, "The hint journal"): a slip of the Ledger's paper at the screen's left edge with
 * the last hints you met. The newest is written out, the ones before it a line each. It opens for a new hint for as long
 * as that takes to read, and while you look at a station one of them tells of, with the step you are on; the rest of the
 * time it is a tab with the newest one's name. Sneak and tap the How-to key to turn it ({@link HintJournalConfig}).
 * <p>Cleaned up (Ian, 2026-12-17: "I also want to be able to clean up the journal"): sneak and hold the How-to key to
 * clear it, or with the chat open click the tab to clear the hint it names ({@link HintClear}).
 * <p>It stands a third of the way down, clear of the look-at panel and the room card in the corner above.
 */
public final class HintJournal {
    private static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hint_journal");
    private static final int X = 4, MIN_TOP = 36, W = 136, PAD = 6, LINE = 9, HEAD = 11, GAP = 3, ICON = 10;
    /** A headline's width beside its icon, and the most lines it takes. */
    private static final int HEAD_W = W - 2 * PAD - ICON - GAP, HEAD_LINES = 2;
    private static final Component CLEAR = Component.literal("×");
    /** Least time a new hint keeps it open; how long it stays after you look away from a station; its slide in. */
    private static final long NEW_MS = 10_000, AWAY_MS = 1_500, SLIDE_MS = 220;

    /** One hint: its text key, and the process it teaches if it is a how-to card. */
    private record Entry(String text, @Nullable Process process, List<ItemStack> icons) {
        static Entry of(String text) {
            Process p = Processes.forCard(text, null).orElse(null);
            return new Entry(text, p, p == null ? List.of() : HintCards.stepIcons(p));
        }

        /** A process's name, or a plain line's first sentence. */
        Component head() {
            if (process != null) return process.name();
            String line = Component.translatable(text).getString();
            int end = line.indexOf(". ");
            return Component.literal(end < 0 ? line : line.substring(0, end + 1));
        }

        /** The step's own icon, else the first step's; a quill for a plain line. */
        ItemStack icon(int step) {
            int i = Math.max(1, step) - 1;
            return i < icons.size() && !icons.get(i).isEmpty() ? icons.get(i) : new ItemStack(Items.FEATHER);
        }
    }

    private static List<String> texts = List.of();
    /** Built from {@link #texts} when first drawn, once the process registry has loaded. */
    @Nullable private static List<Entry> entries;
    // Bounded by the current server list. Widths are fixed in GUI pixels.
    private static final java.util.Map<Entry, List<FormattedCharSequence>> headlines = new java.util.IdentityHashMap<>();
    private static Entry bodyEntry;
    private static int bodyStep;
    private static List<FormattedCharSequence> bodyLines = List.of();

    private static void invalidateLayout() {
        entries = null;
        front = step = 0;
        headlines.clear();
        bodyEntry = null;
        bodyLines = List.of();
    }

    private static boolean joined, wasOpen;
    /** Milliseconds still to stay open, counted only with no screen up; when it last opened or folded; the last frame. */
    private static long left, turnedAt, lastFrame;
    /** The entry written out, and the step its station last told (0 for none). */
    private static int front, step;
    /** The tab as drawn over the open chat, where a click clears its hint; null otherwise. */
    @Nullable private static Rect2i clickable;

    private HintJournal() {}

    public static void init(IEventBus modBus) {
        HintJournalConfig.register();
        modBus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) rm -> invalidateLayout()));
        HintLog.onLog = HintJournal::accept;
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, (g, delta) -> render(g)));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            accept(new HintLog(List.of()));
            joined = false;
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (e.getButton() != 0 || !(e.getScreen() instanceof ChatScreen) || clickable == null || texts.isEmpty()
                    || !clickable.contains((int) e.getMouseX(), (int) e.getMouseY())) return;
            Entry shown = entries().get(0);
            clear(texts.stream().filter(t -> t.equals(shown.text())
                    || shown.process() != null && Entry.of(t).process() == shown.process()).toList());
            e.setCanceled(true);
        });
    }

    /** The server's list; a hint new since the last one opens the journal, but not the list sent on joining. */
    private static void accept(HintLog log) {
        boolean fresh = joined && !log.texts().isEmpty() && !texts.contains(log.texts().get(0));
        joined = true;
        texts = log.texts();
        invalidateLayout();
        left = fresh ? Math.max(NEW_MS, Hint.readingMillis(Hint.words(Component.translatable(texts.get(0)).getString()))) : 0;
    }

    /** Turns it to its next view and saves it; a page turns, as in the Ledger. Called by the How-to key while sneaking. */
    static void turn() {
        HintJournalConfig.set(HintJournalConfig.view().next());
        pageTurns();
    }

    /** Clears every hint it holds. Called by the How-to key held while sneaking; true, as that hold is then spent. */
    static boolean clearAll() {
        if (!texts.isEmpty()) clear(texts);
        return true;
    }

    /** Takes {@code gone} off the journal at once, and has the server remember it. */
    private static void clear(List<String> gone) {
        PacketDistributor.sendToServer(new HintClear(gone));
        accept(new HintLog(texts.stream().filter(t -> !gone.contains(t)).toList()));
        pageTurns();
    }

    private static void pageTurns() {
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
        clickable = null;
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
        Entry shown = all.get(open ? front : 0);
        boolean headed = !open || shown.process() != null, clears = mc.screen instanceof ChatScreen;
        List<FormattedCharSequence> head = headed ? headline(font, shown) : List.of();
        // Keep each wrapped headline for drawing this frame, so measuring the slip only lays it out once.
        record Row(Entry entry, List<FormattedCharSequence> lines) {}
        List<Row> others = List.of();
        int w = W, h = 2 * PAD - 2 + height(head) + body.size() * LINE;
        if (!open) {
            int widest = 0;
            for (FormattedCharSequence line : head) widest = Math.max(widest, font.width(line));
            w = 2 * PAD + ICON + GAP + widest + (clears ? GAP + font.width(CLEAR) : 0);
        } else if (all.size() > 1) {
            others = new ArrayList<>(all.size() - 1);
            for (Entry e : all) {
                if (e == shown) continue;
                List<FormattedCharSequence> rows = headline(font, e);
                others.add(new Row(e, rows));
                h += height(rows);
            }
            if (!others.isEmpty()) h += 2 * GAP;
        }
        float in = Mth.clamp((now - turnedAt) / (float) SLIDE_MS, 0f, 1f);
        int x = X - Math.round((w + X) * (1 - in) * (1 - in)), y = top(w, h, g.guiHeight());
        LedgerInk.slip(g, x, y, w, h, false);
        if (clears) {
            clickable = new Rect2i(x, y, w, h);
            g.drawString(font, CLEAR, x + w - PAD - font.width(CLEAR), y + PAD, LedgerScreen.FADED, false);
        }
        int tx = x + PAD, ty = y + PAD;
        if (headed) ty = lines(g, font, shown.icon(step), head, tx, ty, LedgerScreen.RED_INK);
        for (FormattedCharSequence row : body) {
            g.drawString(font, row, tx, ty, LedgerScreen.INK, false);
            ty += LINE;
        }
        if (others.isEmpty()) return;
        ty += GAP;
        g.fill(tx, ty - 1, x + w - PAD, ty, LedgerScreen.FADED);
        ty += GAP;
        for (Row row : others) ty = lines(g, font, row.entry().icon(0), row.lines(), tx, ty, LedgerScreen.FADED);
    }

    /**
     * A third of the way down, moved up if a long slip would run off the bottom, then down past whatever shows in the
     * corner above: the room card, and the look-at panel (which stands under that card itself).
     */
    private static int top(int w, int h, int screen) {
        int y = Math.max(MIN_TOP, Math.min(screen / 3, screen - h - GAP));
        return under(LookAtArea.get(), w, h, under(RoomPanel.area(), w, h, y));
    }

    /** {@code y}, or just under {@code card} where a slip of this size in its resting place would meet it. */
    private static int under(@Nullable Rect2i card, int w, int h, int y) {
        boolean meets = card != null && card.getX() < X + w && card.getY() < y + h && card.getY() + card.getHeight() + GAP > y;
        return meets ? card.getY() + card.getHeight() + GAP : y;
    }

    /** A hint's headline, wrapped beside its icon; past {@link #HEAD_LINES} it is cut with an ellipsis. */
    private static List<FormattedCharSequence> headline(Font font, Entry e) {
        var cached = headlines.get(e);
        if (cached != null) return cached;
        List<FormattedText> rows = font.getSplitter().splitLines(e.head(), HEAD_W, Style.EMPTY);
        List<FormattedCharSequence> out = new ArrayList<>();
        for (int i = 0; i < rows.size() && i < HEAD_LINES; i++) {
            FormattedText row = rows.get(i);
            if (i == HEAD_LINES - 1 && rows.size() > HEAD_LINES)
                row = FormattedText.composite(font.substrByWidth(row, HEAD_W - font.width("…")), FormattedText.of("…"));
            out.add(Language.getInstance().getVisualOrder(row));
        }
        headlines.put(e, out);
        return out;
    }

    private static int height(List<FormattedCharSequence> head) { return head.isEmpty() ? 0 : HEAD + (head.size() - 1) * LINE; }

    /** Draws a headline by its icon; returns where the next thing starts. */
    private static int lines(GuiGraphics g, Font font, ItemStack icon, List<FormattedCharSequence> head, int x, int y, int colour) {
        LedgerInk.smallItem(g, icon, x, y);
        for (int i = 0; i < head.size(); i++) g.drawString(font, head.get(i), x + ICON + GAP, y + i * LINE, colour, false);
        return y + height(head);
    }

    /**
     * What the front hint says: a plain line in full; a process's current step ("2/4") once its station has told it, else
     * what it is for and its first step, or every step where no block can tell which you are on.
     */
    private static List<FormattedCharSequence> body(Font font, Entry e) {
        if (bodyEntry != e || bodyStep != step) {
            bodyLines = wrapBody(font, e);
            bodyEntry = e;
            bodyStep = step;
        }
        return bodyLines;
    }

    private static List<FormattedCharSequence> wrapBody(Font font, Entry e) {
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
}
