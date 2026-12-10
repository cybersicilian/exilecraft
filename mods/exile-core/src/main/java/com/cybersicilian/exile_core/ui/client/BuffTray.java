package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.purse.client.PurseClient;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Your buffs on the inventory: a dark tray hung under the panel ({@link BuffLayout}), one well each with its icon,
 * its level and its time, harmful ones last in red wells; point at one for its name and what it does. On every
 * inventory view ({@link InventoryViews}) and every screen vanilla draws effects on (creative, Curios'), in place of
 * vanilla's frames ({@code mixin/EffectsInTrayMixin}).
 */
public final class BuffTray {
    private static final ResourceLocation SHEET = sprite("sheet"), SLOT = sprite("slot");
    private static final ResourceLocation PAPER_SLOT = ResourceLocation.fromNamespaceAndPath("exile_core", "nearby/slot");
    private static final int INK = 0xFFE8DCC0, PAPER_INK = 0xFF3A2A1A, HARM = 0xFFE0604A, PAPER_HARM = 0xFF8A2A22, ICON = 18, LAST_SECONDS = 10;
    /** The creative screen's tabs reach this far under its panel. */
    private static final int CREATIVE_TABS = 28;

    private BuffTray() {}

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "dusk/" + name);
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BuffTray::render);
        NeoForge.EVENT_BUS.addListener(BuffTray::click);
    }

    /** The screen as one the tray hangs on, or null. */
    @Nullable
    private static AbstractContainerScreen<?> of(Screen screen) {
        return screen instanceof EffectRenderingInventoryScreen<?> s ? s : InventoryViews.of(screen);
    }

    /** Good first, then neutral, then harmful; the longest lasting first in each. */
    public static List<MobEffectInstance> buffs() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return List.of();
        return mc.player.getActiveEffects().stream().filter(ClientHooks::shouldRenderEffect)
                .sorted(Comparator.comparingInt(BuffTray::rank)
                        .thenComparing(Comparator.comparingInt(BuffTray::ticks).reversed())
                        .thenComparing(MobEffectInstance::getDescriptionId))
                .toList();
    }

    private static int rank(MobEffectInstance e) {
        MobEffectCategory c = e.getEffect().value().getCategory();
        return c == MobEffectCategory.BENEFICIAL ? 0 : c == MobEffectCategory.NEUTRAL ? 1 : 2;
    }

    /**
     * Whether it has no end to count down to: infinite, or ambient, which a trait, a tool or a beacon keeps topping up
     * for as long as it holds. An effect that does run out is never added ambient.
     */
    private static boolean held(MobEffectInstance e) { return e.isInfiniteDuration() || e.isAmbient(); }

    private static Component forever() { return Component.translatable("effect.duration.infinite"); }

    private static int ticks(MobEffectInstance e) { return held(e) ? Integer.MAX_VALUE : e.getDuration(); }

    @Nullable
    private static BuffLayout layout(AbstractContainerScreen<?> s, int n) {
        int top = InventoryViews.top(s), under = s instanceof CreativeModeInventoryScreen ? CREATIVE_TABS : 0;
        BuffLayout.Panel panel = new BuffLayout.Panel(s.getGuiLeft(), top, s.getXSize(), s.getGuiTop() + s.getYSize() + under - top);
        int left = com.cybersicilian.exile_core.ui.client.creative.CreativeTabList.left(s, PurseClient.edge(s));   // clear of creative's tab list
        return BuffLayout.of(n, panel, left, NearbyPanel.right(s), s.width, s.height);
    }

    /** The tray's place on this screen, for a recipe viewer to keep clear of; null with none. */
    @Nullable
    public static Rect2i area(Screen screen) {
        AbstractContainerScreen<?> s = of(screen);
        BuffLayout at = s == null ? null : layout(s, buffs().size());
        return at == null ? null : new Rect2i(at.x(), at.y(), at.width(), at.height());
    }

    private static void render(ScreenEvent.Render.Post event) {
        AbstractContainerScreen<?> s = of(event.getScreen());
        List<MobEffectInstance> buffs = s == null ? List.of() : buffs();
        BuffLayout at = s == null ? null : layout(s, buffs.size());
        if (at == null) return;
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        g.fill(at.x() + 1, at.y() + 1, at.x() + at.width() + 1, at.y() + at.height() + 1, 0x40000000);   // shadow
        g.blitSprite(SHEET, at.x(), at.y(), at.width(), at.height());
        int whole = buffs.size() > at.cells() ? at.cells() - 1 : at.cells();   // the last cell counts what has no room
        for (int i = 0; i < whole; i++) cell(g, buffs.get(i), at.cellX(i), at.cellY(i), false);
        Font font = Minecraft.getInstance().font;
        if (whole < at.cells()) {
            String rest = "+" + (buffs.size() - whole);
            g.drawString(font, rest, at.cellX(whole) + (BuffLayout.CELL_W - font.width(rest)) / 2, at.cellY(whole) + 7, INK, false);
        }
        g.pose().popPose();

        int over = at.cellAt(event.getMouseX(), event.getMouseY());
        if (over < 0) return;
        List<Component> tip = new ArrayList<>();
        if (over < whole) tip.addAll(tooltip(s, buffs.get(over)));
        else for (MobEffectInstance e : buffs.subList(whole, buffs.size())) tip.add(title(e).append(" ").append(clock(e)));
        g.renderTooltip(font, tip, Optional.empty(), event.getMouseX(), event.getMouseY());
    }

    /** A buff in its well with its time under it, at the top left of its cell, as a page of the Ledger shows it. */
    public static void cell(GuiGraphics g, MobEffectInstance e, int cx, int cy) { cell(g, e, cx, cy, true); }

    private static void cell(GuiGraphics g, MobEffectInstance e, int cx, int cy, boolean paper) {
        int ink = paper ? PAPER_INK : INK, harmInk = paper ? PAPER_HARM : HARM;
        Minecraft mc = Minecraft.getInstance();
        int x = cx + (BuffLayout.CELL_W - BuffLayout.WELL) / 2, y = cy;
        boolean harm = rank(e) == 2;
        g.blitSprite(paper ? PAPER_SLOT : SLOT, x, y, BuffLayout.WELL, BuffLayout.WELL);
        if (harm) g.renderOutline(x, y, BuffLayout.WELL, BuffLayout.WELL, harmInk);
        int ix = x + (BuffLayout.WELL - ICON) / 2, iy = y + (BuffLayout.WELL - ICON) / 2;
        // the HUD's hook (its frame starts 3 px out), since the inventory's needs vanilla's own screen
        if (!IClientMobEffectExtensions.of(e).renderGuiIcon(e, mc.gui, g, ix - 3, iy - 3, 0, 1f)) {
            g.blit(ix, iy, 0, ICON, ICON, mc.getMobEffectTextures().get(e.getEffect()));
        }
        if (e.getAmplifier() > 0) {
            String level = Integer.toString(e.getAmplifier() + 1);
            g.pose().pushPose();
            g.pose().translate(0, 0, 10);
            g.drawString(mc.font, level, x + BuffLayout.WELL - mc.font.width(level), y + BuffLayout.WELL - 8, 0xFFFFFFFF, true);
            g.pose().popPose();
        }
        float rate = rate();
        String time = held(e) ? forever().getString() : BuffLayout.time(e.getDuration(), rate);
        boolean ending = !held(e) && e.getDuration() <= LAST_SECONDS * rate;
        g.drawString(mc.font, time, cx + (BuffLayout.CELL_W - mc.font.width(time) + 1) / 2, y + BuffLayout.WELL + 1,
                ending ? harmInk : ink, false);
    }

    private static float rate() { return Minecraft.getInstance().level.tickRateManager().tickrate(); }

    private static MutableComponent title(MobEffectInstance e) {
        MutableComponent name = e.getEffect().value().getDisplayName().copy();
        if (e.getAmplifier() > 0) name = Component.translatable("potion.withAmplifier", name, level(e.getAmplifier() + 1));
        return name.withStyle(rank(e) == 2 ? ChatFormatting.RED : ChatFormatting.WHITE);
    }

    private static Component level(int n) {
        return n <= 10 ? Component.translatable("enchantment.level." + n) : Component.literal(Integer.toString(n));
    }

    private static MutableComponent clock(MobEffectInstance e) {
        return (held(e) ? forever() : MobEffectUtil.formatDuration(e, 1f, rate())).copy().withStyle(ChatFormatting.GRAY);
    }

    /** Its name and level, its time, then each attribute it changes. */
    public static List<Component> lines(MobEffectInstance e) {
        List<Component> lines = new ArrayList<>(List.of(title(e), clock(e)));
        MobEffect effect = e.getEffect().value();
        effect.createModifiers(e.getAmplifier(), (attribute, modifier) ->
                lines.add(attribute.value().toComponent(modifier, TooltipFlag.NORMAL)));
        return lines;
    }

    /** Its {@link #lines}, with whatever other mods add. */
    private static List<Component> tooltip(AbstractContainerScreen<?> s, MobEffectInstance e) {
        List<Component> lines = lines(e);
        return s instanceof EffectRenderingInventoryScreen<?> v ? ClientHooks.getEffectTooltip(v, e, lines) : lines;
    }

    /** A click on the tray is not a click outside the window, which would drop what the cursor holds. */
    private static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        Rect2i tray = area(event.getScreen());
        if (tray != null && tray.contains((int) event.getMouseX(), (int) event.getMouseY())) event.setCanceled(true);
    }
}
