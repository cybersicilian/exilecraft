package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskBanner;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * The banner for a level gained (Ian, 2026-12-02: "We need banners for level ups"; docs/feedback.md): a
 * {@link DuskBanner} under the compass with the skill's icon, its name and the level reached. A skill at its last level
 * says so in brighter gilt; a character level has the crown's diamond and says how many level-ups wait to be chosen. It
 * keeps below a location banner that is showing, gliding down and back up. Sounds are the server's
 * ({@code ExileXp.report}).
 */
final class LevelBanner {
    private static final int ICON = 16, TOP = 56;
    private static final long FADE_MS = 350;
    /** How quickly the banner glides to its place when a banner above it comes or goes. */
    private static final float GLIDE_MS = 90f;
    private static final BannerQueue QUEUE = new BannerQueue();
    private static float glideY = -1;
    private static long drawnAt;
    private static BannerQueue.Banner shownFor;
    private static DuskBanner.Banner shown;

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
        float out = Mth.clamp((BannerQueue.SHOW_MS - age) / (float) FADE_MS, 0f, 1f);
        // the banner's words are built once per banner (#1880); a character level's line reads the drafts, so it is rebuilt
        if (b != shownFor || b.kind() == BannerQueue.Kind.CHARACTER) {
            shown = banner(b);
            shownFor = b;
        }
        DuskBanner.draw(g, mc.font, shown, g.guiWidth() / 2, glide(DuskBanner.below(Math.max(TOP, g.guiHeight() / 5)), now), age, age, out);
    }

    /** Eases toward {@code target}, snapping to it when the banner starts showing after a pause. */
    private static int glide(int target, long now) {
        float dt = now - drawnAt;
        drawnAt = now;
        glideY = glideY < 0 || dt > 250 ? target : glideY + (target - glideY) * (1f - (float) Math.exp(-dt / GLIDE_MS));
        return Math.round(glideY);
    }

    private static DuskBanner.Banner banner(BannerQueue.Banner b) {
        boolean skill = b.kind() != BannerQueue.Kind.CHARACTER, grand = b.kind() != BannerQueue.Kind.SKILL;
        Component level = Component.translatable("exile_core.banner.level", b.level());
        Component over = skill ? SkillPages.skillName(b.skill()) : level;
        Component under = switch (b.kind()) {
            case SKILL -> level;
            case MASTERED -> Component.translatable("exile_core.banner.mastered", b.level());
            case CHARACTER -> LedgerHud.hud.waiting()
                    ? Component.translatable("exile_core.ledger.drafts_waiting", LedgerHud.hud.drafts()) : Component.empty();
        };
        return new DuskBanner.Banner(emblem(b, grand), over, List.of(DuskBanner.Line.plain(under)), grand);
    }

    /** A skill's icon in its diamond, or for a character level the crown's red diamond. */
    private static DuskBanner.Emblem emblem(BannerQueue.Banner b, boolean grand) {
        return (g, cx, cy, a) -> {
            DuskArt.diamond(g, cx, cy, grand ? 10 : 9, DuskArt.argb(Dusk.EDGE, a));
            if (b.kind() == BannerQueue.Kind.CHARACTER) {
                DuskArt.diamond(g, cx, cy, 8, DuskArt.argb(Dusk.GILT_HI, a));
                DuskArt.diamond(g, cx, cy, 6, DuskArt.argb(0xF06050, a));
                return;
            }
            RenderSystem.enableBlend();
            g.setColor(1f, 1f, 1f, a / 255f);
            LedgerHud.skillIcon(g, b.skill(), cx - ICON / 2, cy - ICON / 2, ICON);
            g.setColor(1f, 1f, 1f, 1f);
        };
    }
}
