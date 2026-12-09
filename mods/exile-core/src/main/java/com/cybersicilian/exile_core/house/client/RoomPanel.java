package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.house.RoomCard;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskBanner;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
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
    private static final int MARGIN = 4, PAD = 7, ICON = 10, ROW = 12, GAP = 6, MAX_W = 220;
    /** How long the card stays open after it changes, how long it takes to fold, and to come in. */
    private static final long OPEN_MS = 7000, FOLD_MS = 250, IN_MS = 200;
    private static final int GOOD = Dusk.UNCOMMON, LACK = 0xD86A5A;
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
        return new Shown(card, age < OPEN_MS + FOLD_MS / 2 || card.facts().isEmpty(), alpha);
    }

    /**
     * Where the card stands this frame, in GUI pixels, for what shares its corner to keep clear of (Jade's look-at
     * panel, {@code compat/jade/LookAtFit}); null while it isn't showing.
     */
    @Nullable
    public static Rect2i area() {
        Minecraft mc = Minecraft.getInstance();
        Shown s = shown(mc);
        return s == null ? null : place(mc.getWindow().getGuiScaledWidth(), size(mc.font, s));
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Shown s = shown(mc);
        if (s == null) return;
        Rect2i at = place(g.guiWidth(), size(mc.font, s));
        if (s.open()) open(g, mc.font, s.card(), at, s.alpha());
        else folded(g, mc.font, s.card(), at, s.alpha());
    }

    /** The card's width and height, open or folded. */
    private static int[] size(Font font, Shown s) {
        RoomCard card = s.card();
        Component name = name(card.room());
        if (s.open()) {
            int w = Math.max(font.width(name), font.width(card.owner()));
            for (RoomCard.Fact f : card.facts()) w = Math.max(w, ICON + 3 + font.width(f.line()));
            return new int[] {Math.min(MAX_W, w) + PAD * 2, PAD * 2 + 10 + 10 + (card.facts().isEmpty() ? 0 : 4 + card.facts().size() * ROW)};
        }
        int row = -GAP;
        for (RoomCard.Fact f : card.facts()) row += ICON + (f.figure().isEmpty() ? 0 : 2 + font.width(f.figure())) + GAP;
        return new int[] {Math.max(font.width(name), row) + PAD * 2, PAD * 2 + 10 + ROW};
    }

    /** The card's place for its {@code size}, as the player's placement puts it on a screen {@code guiWidth} wide. */
    private static Rect2i place(int guiWidth, int[] size) {
        int w = size[0], h = size[1];
        if (RoomPanelConfig.placement() == RoomPanelConfig.Placement.TOP_LEFT) return new Rect2i(MARGIN, MARGIN, w, h);
        int top = UNDER_TOP + (System.nanoTime() - bossAt < 100_000_000L ? bossBottom : 0);
        return new Rect2i((guiWidth - w) / 2, DuskBanner.below(top), w, h);
    }

    /** The full card: name, owner, then each fact's icon and line. */
    private static void open(GuiGraphics g, Font font, RoomCard card, Rect2i at, int alpha) {
        Component name = name(card.room());
        int x = at.getX(), y = at.getY();
        DuskArt.panel(g, x, y, at.getWidth(), at.getHeight(), alpha);
        int tx = x + PAD, ty = y + PAD;
        g.drawString(font, name, tx, ty, DuskArt.opaque(Dusk.HEADING), false);
        g.drawString(font, card.owner(), tx, ty + 10, DuskArt.opaque(Dusk.MUTED), false);
        ty += 24;
        for (RoomCard.Fact f : card.facts()) {
            icon(g, f.icon(), tx, ty);
            g.drawString(font, font.substrByWidth(f.line(), MAX_W - ICON - 3).getString(), tx + ICON + 3, ty + 1, DuskArt.opaque(colour(f.tone())), false);
            ty += ROW;
        }
    }

    /** Folded: the name, then the facts as icons with their figures. */
    private static void folded(GuiGraphics g, Font font, RoomCard card, Rect2i at, int alpha) {
        Component name = name(card.room());
        List<RoomCard.Fact> facts = card.facts();
        int x = at.getX(), y = at.getY();
        DuskArt.panel(g, x, y, at.getWidth(), at.getHeight(), alpha);
        int tx = x + PAD, ty = y + PAD;
        g.drawString(font, name, tx, ty, DuskArt.opaque(Dusk.HEADING), false);
        ty += 11;
        for (RoomCard.Fact f : facts) {
            icon(g, f.icon(), tx, ty);
            tx += ICON;
            if (!f.figure().isEmpty()) {
                g.drawString(font, f.figure(), tx + 2, ty + 1, DuskArt.opaque(colour(f.tone())), false);
                tx += 2 + font.width(f.figure());
            }
            tx += GAP;
        }
    }

    private static int colour(RoomCard.Tone tone) {
        return switch (tone) {
            case GOOD -> GOOD;
            case LACK -> LACK;
            case PLAIN -> Dusk.TEXT;
        };
    }

    /** A fact's glyph (or its stand-in item) drawn {@link #ICON} wide. */
    private static void icon(GuiGraphics g, ResourceLocation id, int x, int y) {
        RoomGlyphs.draw(g, id, x, y, ICON);
    }

    /** The room typer's name for the type, as the Ledger's Home page writes it. */
    private static Component name(String type) {
        return Component.translatableWithFallback("exile_core.room." + type,
                type.isEmpty() ? "?" : Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' '));
    }
}
