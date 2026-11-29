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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 *   <li><b>The gain ticker</b>, right of the hotbar: each skill you train shows for a few seconds as its icon and a
 *       thin bar to the next level (no words or numbers); gains to the same skill merge. A level-up holds a little
 *       longer, in gold, with a hop.</li>
 *   <li><b>A bookmark</b> flutters above the ticker for a few seconds when a perk point, attribute pick or feat
 *       becomes free; a quill mark shows when a note is written.</li>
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
        Ledger.onNoted = LedgerClient::noted;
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

    /** Stand-in icons per skill until the Ledger's skill sprites land (#218): {@code ledger/skill/<id>} wins when present. */
    static final java.util.Map<Skill, net.minecraft.world.item.Item> ICONS = new java.util.EnumMap<>(Skill.class);

    static {
        ICONS.put(Skill.MINING, Items.IRON_PICKAXE);
        ICONS.put(Skill.LOGGING, Items.IRON_AXE);
        ICONS.put(Skill.FARMING, Items.WHEAT);
        ICONS.put(Skill.FISHING, Items.FISHING_ROD);
        ICONS.put(Skill.EXPLORATION, Items.COMPASS);
        ICONS.put(Skill.TRADE, Items.EMERALD);
        ICONS.put(Skill.AGILITY, Items.FEATHER);
        ICONS.put(Skill.SMITHING, Items.ANVIL);
        ICONS.put(Skill.ENGINEERING, Items.PISTON);
        ICONS.put(Skill.ARCANA, Items.AMETHYST_SHARD);
        ICONS.put(Skill.ALCHEMY, Items.GLASS_BOTTLE);
        ICONS.put(Skill.COOKING, Items.BREAD);
        ICONS.put(Skill.CONSTRUCTION, Items.BRICKS);
        ICONS.put(Skill.TAILORING, Items.STRING);
        ICONS.put(Skill.BLADES, Items.IRON_SWORD);
        ICONS.put(Skill.BLUNT, Items.MACE);
        ICONS.put(Skill.POLEARMS, Items.TRIDENT);
        ICONS.put(Skill.ARCHERY, Items.BOW);
        ICONS.put(Skill.CHANNELING, Items.BLAZE_ROD);
        ICONS.put(Skill.SUMMONING, Items.BONE);
        ICONS.put(Skill.DEFENSE, Items.SHIELD);
    }

    static final int BAR_W = 34;
    static final long NOTE_MS = 4000;
    static long noteUntil;
    /** A note was written and the Notes page has not been opened since: the inventory bookmark shows a quill dot. */
    static boolean notesUnread;

    static void noted() {
        noteUntil = System.currentTimeMillis() + NOTE_MS;
        notesUnread = true;
    }

    /** Called when the Ledger shows its Notes page. */
    static void notesRead() { notesUnread = false; }

    /**
     * The HUD, with no words or numbers (one-mod rule: feedback is diegetic): each skill being trained shows as its
     * icon and a thin bar filling toward the next level (gold, with a little hop, on a level-up); a red bookmark
     * flutters above them while a perk, pick or feat waits in the Ledger; a quill mark shows for a moment when a
     * note is written. Exact XP, levels and multipliers are the Ledger's.
     */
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
            int hop = l.leveled ? Math.round(Math.abs(Mth.sin((now % 700) / 700f * Mth.PI)) * 2) : 0;
            ResourceLocation sprite = LedgerScreen.sprite("skill/" + l.skill.id());
            g.pose().pushPose();
            g.pose().translate(x, y - 9 - hop, 0);
            g.pose().scale(0.625f, 0.625f, 1f);
            if (hasSprite(sprite)) g.blitSprite(sprite, 0, 0, 16, 16);
            else g.renderItem(new ItemStack(ICONS.getOrDefault(l.skill, Items.BOOK)), 0, 0);
            g.pose().popPose();
            int bx = x + 13;
            g.fill(bx, y - 5, bx + BAR_W, y - 2, a | 0x1A1208);
            g.fill(bx, y - 5, bx + Math.round(BAR_W * l.fraction), y - 2, a | (l.leveled ? 0xFFD27A : 0x6FA8D8));
            y -= 13;
        }
        if (hud.waiting() && now < remindUntil) {   // the Ledger's bookmark, fluttering
            float sway = Mth.sin((now % 1600) / 1600f * Mth.TWO_PI);
            int bx = x + 2 + Math.round(sway), by = y - 10;
            g.fill(bx, by, bx + 6, by + 9, 0xFF8A2A22);
            g.fill(bx, by + 9, bx + 2, by + 11, 0xFF8A2A22);
            g.fill(bx + 4, by + 9, bx + 6, by + 11, 0xFF8A2A22);
            g.fill(bx + 2, by + 1, bx + 4, by + 3, 0xFFFFD27A);
            y -= 14;
        }
        if (now < noteUntil) {   // a quill mark: a note was written in the Ledger
            float alpha = Mth.clamp((noteUntil - now) / (float) FADE_MS, 0f, 1f);
            int a = Math.max(8, (int) (alpha * 255)) << 24;
            int qx = x + 2, qy = y - 10;
            g.fill(qx, qy + 2, qx + 8, qy + 10, a | 0xEADCB8);   // a slip of paper
            g.fill(qx + 1, qy + 5, qx + 7, qy + 6, a | 0x8C785A);
            g.fill(qx + 1, qy + 7, qx + 5, qy + 8, a | 0x8C785A);
            for (int i = 0; i < 5; i++) g.fill(qx + 6 + i, qy + 4 - i, qx + 7 + i, qy + 5 - i, a | 0xF4E8C8);   // the quill
        }
    }

    static boolean hasSprite(ResourceLocation id) {
        return !Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name()
                .equals(net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation());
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
        if (notesUnread) {   // a new note: a pale quill dot at the ribbon's foot
            g.fill(x + 1, y + RIBBON_H - 5, x + 5, y + RIBBON_H - 1, 0xFF8C785A);
            g.fill(x + 2, y + RIBBON_H - 4, x + 4, y + RIBBON_H - 2, 0xFFF4E8C8);
        }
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
