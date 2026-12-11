package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.house.RoomCard;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskBanner;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The room you stand in, top left ({@link RoomCard}): a Dusk card with the room's name, whose it is, and one line per
 * thing it does or lacks, each with its icon. It opens in full when you walk in or the room changes, then after a few
 * seconds folds to the name and a row of icons with their figures (icons before words), until you leave the room.
 * Hidden with the HUD, behind a screen and under the debug overlay. Where it stands and whether the folded card stays
 * are each player's ({@link RoomPanelConfig}); its icons are drawn glyphs where the sprite pass has made one
 * ({@link RoomGlyphs}).
 */
public final class RoomPanel {
    private static final int MARGIN = 4, PAD = 7, MIN_W = 120;
    /** How long the card stays open after it changes, how long it takes to fold, and to come in. */
    private static final long OPEN_MS = 7000, FOLD_MS = 250, IN_MS = 200;
    /** Under the banner: below the compass bar and the GPS line ({@code CompassBar}: 3 + 11 + 4 + 10), and boss bars. */
    private static final int UNDER_TOP = 30;
    /** The lowest boss bar's bottom this frame (vanilla draws them before the HUD layers above all). */
    private static int bossBottom;
    private static long bossAt;

    private RoomPanel() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "room_panel"), (g, delta) -> render(g)));
        NeoForge.EVENT_BUS.addListener((CustomizeGuiOverlayEvent.BossEventProgress e) -> {
            bossBottom = e.getY() + e.getIncrement();
            bossAt = System.nanoTime();
        });
        RoomGlyphs.init(modBus);
        RoomPanelConfig.register();
        RoomOutline.init();
    }

    /** The card as it shows this frame: which, open or folded, how opaque. */
    private record Shown(RoomCard card, boolean open, int alpha) {}

    /** What shows this frame, or null: nothing with the HUD hidden, behind a screen, under F3, or out of any room. */
    @Nullable
    private static Shown shown(Minecraft mc) {
        if (mc.player == null || mc.options.hideGui || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return null;
        RoomCard card = RoomCard.current();
        if (card.none()) return null;
        long age = System.currentTimeMillis() - RoomCard.changedAt();
        int alpha = Math.round(230 * Mth.clamp(age / (float) IN_MS, 0f, 1f));
        if (age >= OPEN_MS && RoomPanelConfig.folded() == RoomPanelConfig.Folded.VANISH)
            alpha = Math.round(alpha * Mth.clamp(1f - (age - OPEN_MS) / (float) FOLD_MS, 0f, 1f));
        if (alpha <= 8) return null;
        // An untyped room keeps its checklist open: what it could become is the point of the card there.
        return new Shown(card, age < OPEN_MS + FOLD_MS / 2 || card.facts().isEmpty() || RoomCardLines.untyped(card), alpha);
    }

    /**
     * Where the card stands this frame, in GUI pixels, for what shares its corner to keep clear of (Jade's look-at
     * panel, {@code compat/jade/LookAtFit}); null while it isn't showing.
     */
    @Nullable
    public static Rect2i area() {
        Minecraft mc = Minecraft.getInstance();
        Shown s = shown(mc);
        int gw = mc.getWindow().getGuiScaledWidth();
        return s == null ? null : place(gw, size(mc.font, s, gw));
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Shown s = shown(mc);
        if (s == null) return;
        Rect2i at = place(g.guiWidth(), size(mc.font, s, g.guiWidth()));
        DuskArt.panel(g, at.getX(), at.getY(), at.getWidth(), at.getHeight(), s.alpha());
        int x = at.getX() + PAD, y = at.getY() + PAD, w = at.getWidth() - PAD * 2;
        for (RoomCardLines.Row r : rows(s)) {
            r.draw(g, mc.font, x, y, w);
            y += r.height(mc.font, w);
        }
    }

    /** The card's rows as it shows: open or folded. */
    private static List<RoomCardLines.Row> rows(Shown s) {
        return s.open() ? RoomCardLines.open(s.card()) : RoomCardLines.folded(s.card());
    }

    /**
     * The card's width and height, open or folded: as wide as its widest row, but never wider than {@link
     * RoomCardLines#MAX_W} or half the screen ({@link #MIN_W} at least), so long rows wrap inside the frame; as tall as
     * its rows are at that width.
     */
    private static int[] size(Font font, Shown s, int guiWidth) {
        int max = Math.min(RoomCardLines.MAX_W, Math.max(MIN_W, guiWidth / 2 - PAD * 2));
        List<RoomCardLines.Row> rows = rows(s);
        int w = 0, h = 0;
        for (RoomCardLines.Row r : rows) w = Math.max(w, r.width(font, max));
        for (RoomCardLines.Row r : rows) h += r.height(font, w);
        return new int[] {w + PAD * 2, h + PAD * 2};
    }

    /** The card's place for its {@code size}, as the player's placement puts it on a screen {@code guiWidth} wide. */
    private static Rect2i place(int guiWidth, int[] size) {
        int w = size[0], h = size[1];
        if (RoomPanelConfig.placement() == RoomPanelConfig.Placement.TOP_LEFT) return new Rect2i(MARGIN, MARGIN, w, h);
        int top = UNDER_TOP + (System.nanoTime() - bossAt < 100_000_000L ? bossBottom : 0);
        return new Rect2i((guiWidth - w) / 2, DuskBanner.below(top), w, h);
    }

}
