package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * The banner for a level gained (Ian, 2026-12-02: "We need banners for level ups"; docs/feedback.md): a dusk band under
 * the compass with the skill's icon, its name and the level reached. A skill at its last level says so in brighter gilt;
 * a character level has the crown's diamond and says how many level-ups wait to be chosen. Sounds are the server's
 * ({@code ExileXp.report}).
 */
final class LevelBanner {
    private static final int HALF = 96, TALL = 34, ICON = 16, TOP = 56;
    private static final long FADE_MS = 350;
    private static final BannerQueue QUEUE = new BannerQueue();

    private LevelBanner() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "level_banner"), (g, delta) -> render(g)));
    }

    static void skill(Skill skill, int level) {
        QUEUE.add(new BannerQueue.Banner(level >= XpCurve.MAX_LEVEL ? BannerQueue.Kind.MASTERED : BannerQueue.Kind.SKILL, skill, level));
    }

    static void character(int level) {
        QUEUE.add(new BannerQueue.Banner(BannerQueue.Kind.CHARACTER, null, level));
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen instanceof LedgerScreen) return;
        long now = System.currentTimeMillis();
        BannerQueue.Banner b = QUEUE.at(now);
        if (b == null) return;
        long age = QUEUE.age(now);
        float in = Mth.clamp(Math.min(age, BannerQueue.SHOW_MS - age) / (float) FADE_MS, 0f, 1f);
        int a = Math.round(255 * in);
        if (a <= 8) return;
        draw(g, mc.font, b, g.guiWidth() / 2, Math.max(TOP, g.guiHeight() / 5), a, in);
    }

    private static void draw(GuiGraphics g, Font font, BannerQueue.Banner b, int cx, int y, int a, float in) {
        boolean skill = b.kind() != BannerQueue.Kind.CHARACTER, grand = b.kind() != BannerQueue.Kind.SKILL;
        int half = Math.round(HALF * (0.6f + 0.4f * in)), gilt = grand ? Dusk.GILT_HI : Dusk.GILT;
        band(g, cx, y, half, TALL, Dusk.PANEL, a * 205 / 255);
        band(g, cx, y, half, 1, gilt, a);
        band(g, cx, y + TALL - 1, half, 1, gilt, a);
        DuskArt.diamond(g, cx, y, grand ? 10 : 9, DuskArt.argb(Dusk.EDGE, a));
        if (skill) {
            RenderSystem.enableBlend();
            g.setColor(1f, 1f, 1f, a / 255f);
            LedgerHud.skillIcon(g, b.skill(), cx - ICON / 2, y - ICON / 2, ICON);
            g.setColor(1f, 1f, 1f, 1f);
        } else {
            DuskArt.diamond(g, cx, y, 8, DuskArt.argb(Dusk.GILT_HI, a));
            DuskArt.diamond(g, cx, y, 6, DuskArt.argb(0xF06050, a));
        }
        Component level = Component.translatable("exile_core.banner.level", b.level());
        Component over = skill ? SkillPages.skillName(b.skill()) : level;
        Component under = switch (b.kind()) {
            case SKILL -> level;
            case MASTERED -> Component.translatable("exile_core.banner.mastered", b.level());
            case CHARACTER -> LedgerHud.hud.waiting()
                    ? Component.translatable("exile_core.ledger.drafts_waiting", LedgerHud.hud.drafts()) : Component.empty();
        };
        DuskArt.spaced(g, font, over, cx, y + 11, DuskArt.argb(grand ? Dusk.GILT_HI : Dusk.HEADING, a), 2);
        g.drawString(font, under, cx - font.width(under) / 2, y + 22, DuskArt.argb(Dusk.TEXT, a), true);
    }

    /** A bar {@code half} pixels each way from {@code cx} that thins out to nothing at both ends. */
    private static void band(GuiGraphics g, int cx, int y, int half, int h, int rgb, int alpha) {
        int step = 4;
        for (int d = 0; d < half; d += step) {
            int c = DuskArt.argb(rgb, Math.round(alpha * Math.min(1f, 1.6f * (1f - d / (float) half))));
            g.fill(cx + d, y, cx + d + step, y + h, c);
            g.fill(cx - d - step, y, cx - d, y + h, c);
        }
    }
}
