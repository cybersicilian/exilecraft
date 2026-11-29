package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Ledger and the HUD on the client. Minimal and contextual (Design tab: HUD): nothing new stays on screen.
 * <ul>
 *   <li><b>The gain ticker</b>, right of the hotbar: each skill you train shows for a few seconds as "Mining 23 +14"
 *       with the meals x home multiplier it was earned at and a thin bar to the next level; gains to the same skill
 *       merge. A level-up holds a little longer, in gold.</li>
 *   <li><b>A reminder</b> under the ticker for a few seconds when a perk point, attribute pick or feat becomes free,
 *       naming the Ledger's key.</li>
 *   <li><b>A ribbon</b> on top of the inventory window opens the Ledger, with a brass dot while something waits to be
 *       chosen.</li>
 * </ul>
 */
public final class LedgerClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ledger_ticker");
    public static final KeyMapping OPEN = new KeyMapping("key.exile_core.ledger", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J, "key.categories.exile_core");

    static final long SHOW_MS = 3500, LEVEL_MS = 6000, REMIND_MS = 8000, FADE_MS = 600;
    static final int MAX_LINES = 3;

    /** One line of the ticker. */
    static final class Line {
        final Skill skill;
        long amount;
        int level;
        float fraction, multiplier;
        boolean leveled;
        long until;

        Line(Skill skill) { this.skill = skill; }
    }

    static final Deque<Line> LINES = new ArrayDeque<>();
    static Ledger.Hud hud = Ledger.Hud.EMPTY;
    static long remindUntil;
    static LedgerView latest;

    private LedgerClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, LedgerClient::render));
        Ledger.onPages = p -> {
            latest = LedgerView.read(p.data());
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) s.update(latest);
        };
        Ledger.onGain = LedgerClient::gain;
        Ledger.onHud = h -> {
            boolean more = h.perkFree() > hud.perkFree() || h.picksFree() > hud.picksFree() || h.featsFree() > hud.featsFree();
            if (more && h.waiting()) remindUntil = System.currentTimeMillis() + REMIND_MS;
            hud = h;
        };
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN.consumeClick()) if (mc.player != null && mc.screen == null) open();
        });
        NeoForge.EVENT_BUS.addListener(LedgerClient::ribbon);
        NeoForge.EVENT_BUS.addListener(LedgerClient::ribbonClick);
        NearbyPanel.init();
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new LedgerScreen(latest));
        PacketDistributor.sendToServer(new Ledger.Open());
    }

    static void gain(Ledger.Gain g) {
        long now = System.currentTimeMillis();
        Line line = LINES.stream().filter(l -> l.skill == g.skillEnum() && l.until > now).findFirst().orElse(null);
        if (line == null) {
            line = new Line(g.skillEnum());
            LINES.addFirst(line);
            while (LINES.size() > MAX_LINES) LINES.removeLast();
        } else {
            LINES.remove(line);
            LINES.addFirst(line);
        }
        line.amount += g.amount();
        line.level = g.level();
        line.fraction = g.fraction();
        line.multiplier = g.multiplier();
        line.leveled |= g.leveled();
        line.until = now + (line.leveled ? LEVEL_MS : SHOW_MS);
    }

    // ---- HUD --------------------------------------------------------------------------------------------------

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.screen instanceof LedgerScreen) return;
        long now = System.currentTimeMillis();
        LINES.removeIf(l -> l.until <= now);
        int x = g.guiWidth() / 2 + 91 + 8;   // right of the hotbar, where nothing else sits
        int y = g.guiHeight() - 12;
        for (Line l : LINES) {
            float alpha = Mth.clamp((l.until - now) / (float) FADE_MS, 0f, 1f);
            int a = Math.max(8, (int) (alpha * 255)) << 24;
            String name = Component.translatable("exile_core.skill." + l.skill.id()).getString();
            String text = name + " " + l.level + "  +" + l.amount;
            String mult = String.format(Locale.ROOT, " ×%.2f", l.multiplier);
            int colour = l.leveled ? 0xFFD27A : 0xF0E6CC;
            g.drawString(mc.font, text, x, y - 8, a | colour, true);
            g.drawString(mc.font, mult, x + mc.font.width(text), y - 8, a | 0x9CC8F0, true);
            int w = mc.font.width(text);
            g.fill(x, y + 1, x + w, y + 3, a | 0x1A1208);
            g.fill(x, y + 1, x + Math.round(w * l.fraction), y + 3, a | (l.leveled ? 0xFFD27A : 0x6FA8D8));
            y -= 14;
        }
        if (now < remindUntil && hud.waiting()) {
            float alpha = Mth.clamp((remindUntil - now) / (float) FADE_MS, 0f, 1f);
            int a = Math.max(8, (int) (alpha * 255)) << 24;
            Component c = Component.translatable("exile_core.ledger.remind", OPEN.getTranslatedKeyMessage());
            g.drawString(mc.font, c, x, y - 8, a | 0xFFD27A, true);
        }
        if (hud.noCalories()) {   // the one thing that stops all progress says so over the calorie bar
            Component c = Component.translatable("exile_core.ledger.no_xp");
            int right = g.guiWidth() / 2 + 91;
            g.drawString(mc.font, c, right - mc.font.width(c), g.guiHeight() - 49 - 10, 0xFFE07A5A, true);
        }
    }

    // ---- The ribbon on the inventory --------------------------------------------------------------------------

    static final int RIBBON_W = 18, RIBBON_H = 16;

    static int[] ribbonAt(InventoryScreen s) {
        return new int[] {s.getGuiLeft() + s.getXSize() - RIBBON_W - 8, s.getGuiTop() - RIBBON_H + 3};
    }

    static void ribbon(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen s)) return;
        GuiGraphics g = e.getGuiGraphics();
        int[] at = ribbonAt(s);
        int x = at[0], y = at[1];
        boolean hover = e.getMouseX() >= x && e.getMouseX() < x + RIBBON_W && e.getMouseY() >= y && e.getMouseY() < y + RIBBON_H;
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);
        g.fill(x, y - (hover ? 2 : 0), x + RIBBON_W, y + RIBBON_H, hover ? 0xFF9A3428 : 0xFF8A2A22);
        g.fill(x + 3, y + 3 - (hover ? 2 : 0), x + RIBBON_W - 3, y + 11, 0xFFEADCB8);   // a tiny open book
        g.fill(x + RIBBON_W / 2, y + 3 - (hover ? 2 : 0), x + RIBBON_W / 2 + 1, y + 11, 0xFFB8913E);
        if (hud.waiting()) {
            g.fill(x + RIBBON_W - 5, y - 1, x + RIBBON_W, y + 4, 0xFF7A5A22);
            g.fill(x + RIBBON_W - 4, y, x + RIBBON_W - 1, y + 3, 0xFFFFD27A);
        }
        g.pose().popPose();
        if (hover) {
            g.renderTooltip(Minecraft.getInstance().font, Component.translatable("exile_core.ledger.ribbon", OPEN.getTranslatedKeyMessage()),
                    e.getMouseX(), e.getMouseY());
        }
    }

    static void ribbonClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof InventoryScreen s) || e.getButton() != 0) return;
        int[] at = ribbonAt(s);
        if (e.getMouseX() >= at[0] && e.getMouseX() < at[0] + RIBBON_W && e.getMouseY() >= at[1] - 2 && e.getMouseY() < at[1] + RIBBON_H) {
            e.setCanceled(true);
            open();
        }
    }
}
