package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * A boss's bar: its name with the letters set apart between two gilt rules, a long bar between gilt diamonds, notched
 * where the fight has stages, with the last blows' loss left pale behind the fill a moment before it drains, and under
 * it the boss's epithet, a line of its lore. The epithet is the lang key {@code <name key>.epithet} of the first
 * translatable name in the bar's title (so {@code entity.exile_frontier.slag_regent.epithet}, and it works for any
 * mod's boss that ships one); a bar with no such key has no second line. Replaces vanilla's bar for every boss.
 */
final class BossBars {
    static final int W = 240, H = 6;
    /** How long a blow's loss stays pale before it drains, and how fast it drains (bar fractions a second). */
    private static final long HOLD_MS = 650;
    private static final float DRAIN = 0.45f;
    private static final Map<UUID, Trail> TRAILS = new HashMap<>();

    private BossBars() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BossBars::draw);
        NeoForge.EVENT_BUS.addListener(BossFocus::tick);
        NeoForge.EVENT_BUS.addListener(BossFocus::logout);
    }

    private static void draw(CustomizeGuiOverlayEvent.BossEventProgress e) {
        e.setCanceled(true);
        GuiGraphics g = e.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int cx = g.guiWidth() / 2, x = cx - W / 2, y = e.getY() + 2;
        BossEvent boss = e.getBossEvent();
        int rgb = colour(boss.getColor());

        Component name = Component.literal(boss.getName().getString().toUpperCase(Locale.ROOT));
        int nw = DuskArt.spaced(g, font, name, cx, e.getY() - 9, 0xFFF0E4C8, 2);
        int ry = e.getY() - 5, inner = nw / 2 + 7;
        if (cx - inner - (x + 6) > 8) {
            g.fill(x + 6, ry, cx - inner, ry + 1, DuskArt.opaque(Dusk.LINE));
            g.fill(cx + inner, ry, x + W - 6, ry + 1, DuskArt.opaque(Dusk.LINE));
            DuskArt.diamond(g, cx - inner, ry, 1, DuskArt.opaque(Dusk.GILT));
            DuskArt.diamond(g, cx + inner, ry, 1, DuskArt.opaque(Dusk.GILT));
        }

        float progress = boss.getProgress();
        float pale = trail(boss.getId(), progress);
        g.fill(x - 2, y - 2, x + W + 2, y + H + 2, DuskArt.opaque(Dusk.EDGE));
        DuskArt.bar(g, x, y, W, H, pale, DuskArt.shade(rgb, 1.35f, 70) & 0xFFFFFF, false);
        DuskArt.barFill(g, x, y, W, H, progress, rgb, false);
        int stages = switch (boss.getOverlay()) {
            case PROGRESS -> 0;
            case NOTCHED_6 -> 6;
            case NOTCHED_10 -> 10;
            case NOTCHED_12 -> 12;
            case NOTCHED_20 -> 20;
        };
        for (int i = 1; i < stages; i++) g.fill(x + W * i / stages, y, x + W * i / stages + 1, y + H, DuskArt.argb(Dusk.EDGE, 200));
        for (int ex : new int[]{x - 6, x + W + 5}) {
            DuskArt.diamond(g, ex, y + H / 2, 4, DuskArt.opaque(Dusk.EDGE));
            DuskArt.diamond(g, ex, y + H / 2, 3, DuskArt.opaque(Dusk.GILT));
            DuskArt.diamond(g, ex, y + H / 2, 1, DuskArt.shade(rgb, 0.65f, 0));
        }

        String epithet = epithet(boss.getName());
        int below = y + H + 3;
        if (epithet != null) {
            Component line = Component.literal(epithet).withStyle(ChatFormatting.ITALIC);
            g.drawCenteredString(font, line, cx, below, DuskArt.opaque(Dusk.HEADING));
            below += font.lineHeight + 1;
        }
        e.setIncrement(below - e.getY() + 10);
    }

    /** The epithet of the first translatable name in {@code title} that has one, searching its arguments too. */
    static @Nullable String epithet(Component title) {
        if (title.getContents() instanceof TranslatableContents t) {
            String key = t.getKey() + ".epithet";
            if (I18n.exists(key)) return I18n.get(key);
            for (Object arg : t.getArgs()) {
                if (arg instanceof Component c) {
                    String found = epithet(c);
                    if (found != null) return found;
                }
            }
        }
        for (Component sibling : title.getSiblings()) {
            String found = epithet(sibling);
            if (found != null) return found;
        }
        return null;
    }

    /** Where the pale trail ends: up at once with healing, held a moment after a blow, then drained to the fill. */
    private static float trail(UUID id, float progress) {
        long now = System.currentTimeMillis();
        TRAILS.values().removeIf(t -> now - t.seen > 2000);
        Trail t = TRAILS.computeIfAbsent(id, k -> new Trail(progress, progress, now, now));
        float dt = (now - t.seen) / 1000f;
        if (progress < t.last) t.hold = now + HOLD_MS;
        if (progress >= t.shown) t.shown = progress;
        else if (now > t.hold) t.shown = Math.max(progress, t.shown - DRAIN * dt);
        t.last = progress;
        t.seen = now;
        return Mth.clamp(t.shown, 0f, 1f);
    }

    private static final class Trail {
        float shown, last;
        long hold, seen;

        Trail(float shown, float last, long hold, long seen) {
            this.shown = shown;
            this.last = last;
            this.hold = hold;
            this.seen = seen;
        }
    }

    private static int colour(BossEvent.BossBarColor c) {
        return switch (c) {
            case RED, PINK -> Dusk.BOSS;
            case BLUE -> 0x3F6FB8;
            case GREEN -> 0x5C8A3A;
            case YELLOW -> 0xC08A2C;
            case PURPLE -> 0x7A4AA8;
            case WHITE -> 0xB8AE9C;
        };
    }
}
