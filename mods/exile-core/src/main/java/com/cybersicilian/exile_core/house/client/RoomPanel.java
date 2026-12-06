package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.house.RoomCard;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * The room you stand in, top left ({@link RoomCard}): a Dusk card with the room's name, whose it is, and one line per
 * thing it does or lacks, each with its icon. It opens in full when you walk in or the room changes, then after a few
 * seconds folds to the name and a row of icons with their figures (icons before words), until you leave the room.
 * Hidden with the HUD, behind a screen and under the debug overlay.
 */
public final class RoomPanel {
    private static final int MARGIN = 4, PAD = 7, ICON = 10, ROW = 12, GAP = 6, MAX_W = 220;
    /** How long the card stays open after it changes, how long it takes to fold, and to come in. */
    private static final long OPEN_MS = 7000, FOLD_MS = 250, IN_MS = 200;
    private static final int GOOD = Dusk.UNCOMMON, LACK = 0xD86A5A;
    private static final Map<ResourceLocation, ItemStack> ICONS = new HashMap<>();

    private RoomPanel() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "room_panel"), (g, delta) -> render(g)));
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        RoomCard card = RoomCard.current();
        if (card.none()) return;
        long age = System.currentTimeMillis() - RoomCard.changedAt();
        int alpha = Math.round(230 * Mth.clamp(age / (float) IN_MS, 0f, 1f));
        if (alpha <= 8) return;
        if (age < OPEN_MS + FOLD_MS / 2 || card.facts().isEmpty()) open(g, mc.font, card, alpha);
        else folded(g, mc.font, card, alpha);
    }

    /** The full card: name, owner, then each fact's icon and line. */
    private static void open(GuiGraphics g, Font font, RoomCard card, int alpha) {
        Component name = name(card.type());
        int w = Math.max(font.width(name), font.width(card.owner()));
        for (RoomCard.Fact f : card.facts()) w = Math.max(w, ICON + 3 + font.width(f.line()));
        w = Math.min(MAX_W, w) + PAD * 2;
        int h = PAD * 2 + 10 + 10 + (card.facts().isEmpty() ? 0 : 4 + card.facts().size() * ROW);
        int x = MARGIN, y = MARGIN;
        DuskArt.panel(g, x, y, w, h, alpha);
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
    private static void folded(GuiGraphics g, Font font, RoomCard card, int alpha) {
        Component name = name(card.type());
        List<RoomCard.Fact> facts = card.facts();
        int row = 0;
        for (RoomCard.Fact f : facts) row += ICON + (f.figure().isEmpty() ? 0 : 2 + font.width(f.figure())) + GAP;
        row -= GAP;
        int w = Math.max(font.width(name), row) + PAD * 2;
        int h = PAD * 2 + 10 + ROW;
        int x = MARGIN, y = MARGIN;
        DuskArt.panel(g, x, y, w, h, alpha);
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

    /** An item drawn {@link #ICON} wide; nothing for an unknown one. */
    private static void icon(GuiGraphics g, ResourceLocation id, int x, int y) {
        ItemStack stack = ICONS.computeIfAbsent(id, i -> new ItemStack(BuiltInRegistries.ITEM.get(i)));
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(ICON / 16f, ICON / 16f, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    /** The room typer's name for the type, as the Ledger's Home page writes it. */
    private static Component name(String type) {
        return Component.translatableWithFallback("exile_core.room." + type,
                type.isEmpty() ? "?" : Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' '));
    }
}
