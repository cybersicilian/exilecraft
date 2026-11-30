package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.client.BodyClient;
import com.cybersicilian.exile_core.ledger.client.LedgerHud;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The HUD (design bible, The UI kit: "one layout for calories, limbs, stamina, the skill you're training and Curios,
 * in the same corner every time. Vanilla's hearts, hunger and XP bars are hidden"). One instrument in the bottom
 * right corner, the corner chat, the boss bar, effects and toasts leave free:
 *
 * <pre>
 *   ┌───────────────────────────┐
 *   │        ✶ ┄┄┄┄┄┄┄┄┄        │  secondary readings, thin, only while they matter
 *   │ ┌──┐ • ♥ ████████████     │  health
 *   │ │fig│  ϟ ██████████       │  stamina
 *   │ │   │  ◆ ███████          │  mana
 *   │ └──┘   ◍ ██████████████   │  calories
 *   │━━━━━━━━━━━━━━━━━━━━━━━━━━━│  a brass rule
 *   │ ▣ ──┴──▼────┴──────       │  the skill you're training, small
 *   └───────────────────────────┘
 * </pre>
 *
 * Against its left edge a narrow plate of the same face carries what you wear ({@link HudStrip}): armour with its
 * durability, then accessories.
 *
 * <b>Hierarchy:</b> the limbs (where you're hurt) and the four vital bars beside them (how much you have: health,
 * stamina, mana, calories, through {@link #vital}) are the big pieces; secondary readings (adrenaline, air, and other
 * mods' through {@link #gauge}) are thin rows that appear above the vitals only while they matter; the skill is a
 * small scale under the rule. <b>Cohesion:</b> the brass bezel ({@link Bezel}), the layout and the slot each reading
 * sits in never change: a vital with nothing to show is an empty well, not a gap. <b>Diegesis:</b> what fills the bezel is the instrument you carry
 * ({@link HudFace}): chalk on slate by default, dial glass while you carry an item tagged
 * {@code exile_core:hud_face/gauge}, an amber screen for {@code exile_core:hud_face/lamp}. Readings ease toward
 * their values, so needles swing and tallies fill. No words or numbers: exact values are the Ledger's.
 *
 * <p>Nothing shows in creative or spectator. If the window is too narrow for the plate beside the hotbar, it sits
 * above the hotbar's right end. A dev can force a face with {@code -Dexile.hud.face=slate|gauge|lamp}.
 */
public final class HudPlate {
    static final ResourceLocation LAYER = id("plate");
    /**
     * First Aid New's own body overlay: the plate's figure reads the same damage model, so it would be a second one.
     * Its status layer ({@code firstaid:status_overlay}) stays for its vignettes and bars; its words are taken out by
     * a compat mixin ({@code mixin/compat/firstaid}) and its countdown and medicines are drawn on the figure (#283).
     */
    static final ResourceLocation FIRST_AID_FIGURE = ResourceLocation.fromNamespaceAndPath("firstaid", "hud_overlay");
    /** What the plate replaces. The mount's hearts, the jump meter and the hotbar stay vanilla. */
    static final Set<ResourceLocation> HIDDEN = Set.of(VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL,
            VanillaGuiLayers.FOOD_LEVEL, VanillaGuiLayers.AIR_LEVEL, VanillaGuiLayers.EXPERIENCE_BAR,
            VanillaGuiLayers.EXPERIENCE_LEVEL, FIRST_AID_FIGURE);
    public static final TagKey<Item> GAUGE_FACE = ItemTags.create(id("hud_face/gauge"));
    public static final TagKey<Item> LAMP_FACE = ItemTags.create(id("hud_face/lamp"));

    /** Vital bar order, top first: these four slots never move. */
    public static final int ORDER_HEALTH = 0, ORDER_STAMINA = 10, ORDER_MANA = 20, ORDER_CALORIES = 30;
    /** Secondary row order, bottom (nearest the vitals) first. Gaps leave room for other mods' gauges. */
    public static final int ORDER_CASTING = 20, ORDER_ADRENALINE = 30, ORDER_AIR = 40;

    static final int MARGIN = 3, FIG_W = 16, FIG_H = 27, DROP_W = 5, ICON = 8;
    static final int COL_X = FIG_W + 2 + DROP_W + 2;
    /** Air between the bezel and what's in it, and between the plate's tiers, so nothing touches the brass. */
    static final int PAD = 2, TIER_GAP = 2;
    static final int CONTENT_W = COL_X + HudFace.COLUMN_W;
    static final int INNER_W = CONTENT_W + PAD * 2;
    static final int W = INNER_W + Bezel.INSET * 2;
    static final int AIR_COLOUR = 0xFF6FA8D8, HEALTH_COLOUR = 0xFFB8352B;
    /** What an empty vital slot shows: a dry well with a dot for its mark. */
    static final HudGauge.Reading EMPTY = HudGauge.Reading.of(0f, 0xFF808080, HudGlyph.BLANK);
    /** How fast a shown value catches up with its reading, per second. */
    static final float EASE = 8f;

    record Entry(ResourceLocation id, int order, HudGauge gauge) {}

    record Row(ResourceLocation id, HudGauge.Reading reading) {}

    static final List<Entry> GAUGES = new ArrayList<>(), VITALS = new ArrayList<>();
    static final Map<ResourceLocation, Float> SHOWN = new HashMap<>();
    static final ResourceLocation TAPE = id("tape");
    static long lastFrame;
    static int faceTick = -1;
    static HudFace face = HudFace.SLATE;

    private HudPlate() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, HudPlate::render));
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (HIDDEN.contains(e.getName())) e.setCanceled(true);
        });
        vital(id("health"), ORDER_HEALTH, HudPlate::health);
        gauge(id("air"), ORDER_AIR, HudPlate::air);
        HudStrip.add(id("armour"), HudStrip.ORDER_ARMOUR, HudPlate::armour);
    }

    static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Worn armour, head to feet, each with its durability (#326). */
    static List<HudBadge> armour(LocalPlayer p, float partialTick) {
        List<HudBadge> out = new ArrayList<>(ARMOUR.length);
        for (EquipmentSlot slot : ARMOUR) {
            ItemStack s = p.getItemBySlot(slot);
            if (!s.isEmpty()) out.add(HudBadge.worn(s, p.getCooldowns().getCooldownPercent(s.getItem(), partialTick)));
        }
        return out;
    }

    /**
     * Adds (or replaces, by id) a vital bar: health, stamina, mana or calories, the big readings beside the limbs.
     * Each has a fixed slot by {@code order} (the {@code ORDER_} constants); a reading of null leaves its slot an
     * empty well, so the bars never shift. Client side only; call it during client setup.
     */
    public static synchronized void vital(ResourceLocation id, int order, HudGauge gauge) {
        VITALS.removeIf(e -> e.id.equals(id));
        VITALS.add(new Entry(id, order, gauge));
        VITALS.sort(Comparator.comparingInt(Entry::order));
    }

    /**
     * Adds (or replaces, by id) a secondary reading. Rows stack upward from the vitals in {@code order}; see the
     * {@code ORDER_} constants. Client side only; call it during client setup.
     */
    public static synchronized void gauge(ResourceLocation id, int order, HudGauge gauge) {
        GAUGES.removeIf(e -> e.id.equals(id));
        GAUGES.add(new Entry(id, order, gauge));
        GAUGES.sort(Comparator.comparingInt(Entry::order));
    }

    /** Overall health (the limbs show where); shudders for a moment when you're hit. */
    static HudGauge.Reading health(LocalPlayer p, long now) {
        float f = p.getHealth() / Math.max(1f, p.getMaxHealth());
        HudGauge.Signal s = p.hurtTime > 0 ? HudGauge.Signal.SHUDDER : f < 0.25f ? HudGauge.Signal.LOW : HudGauge.Signal.NONE;
        return new HudGauge.Reading(f, HEALTH_COLOUR, HudGlyph.HEART, s);
    }

    /** Air, while it's short: under water, or still refilling after. */
    static HudGauge.Reading air(LocalPlayer p, long now) {
        int max = p.getMaxAirSupply(), air = p.getAirSupply();
        if (air >= max && !p.isEyeInFluid(FluidTags.WATER)) return null;
        float f = Math.max(0, air) / (float) max;
        return new HudGauge.Reading(f, AIR_COLOUR, HudGlyph.BUBBLE, f < 0.2f ? HudGauge.Signal.LOW : HudGauge.Signal.NONE);
    }

    /** The secondary rows that have something to show. */
    static synchronized List<Row> rows(LocalPlayer p, long now) {
        List<Row> rows = new ArrayList<>(GAUGES.size());
        for (Entry e : GAUGES) {
            HudGauge.Reading r = e.gauge.read(p, now);
            if (r != null) rows.add(new Row(e.id, r));
        }
        return rows;
    }

    /** Every vital, in slot order; one with nothing to show reads {@link #EMPTY}. */
    static synchronized List<Row> vitals(LocalPlayer p, long now) {
        List<Row> rows = new ArrayList<>(VITALS.size());
        for (Entry e : VITALS) {
            HudGauge.Reading r = e.gauge.read(p, now);
            rows.add(new Row(e.id, r == null ? EMPTY : r));
        }
        return rows;
    }

    /** The instrument you carry decides the face; checked once a tick. */
    static HudFace face(LocalPlayer p) {
        String forced = System.getProperty("exile.hud.face");
        if (forced != null) {
            return switch (forced.toLowerCase(Locale.ROOT)) {
                case "gauge" -> HudFace.GAUGE;
                case "lamp" -> HudFace.LAMP;
                default -> HudFace.SLATE;
            };
        }
        if (p.tickCount != faceTick) {
            faceTick = p.tickCount;
            face = carries(p, LAMP_FACE) ? HudFace.LAMP : carries(p, GAUGE_FACE) ? HudFace.GAUGE : HudFace.SLATE;
        }
        return face;
    }

    /** Anywhere on you: the hotbar, the pack, worn armour or the off hand. */
    static boolean carries(LocalPlayer p, TagKey<Item> tag) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(tag)) return true;
        return false;
    }

    /** Moves the shown value for {@code id} toward {@code target}, frame-rate independent. */
    static float ease(ResourceLocation id, float target, float dt) {
        float shown = SHOWN.getOrDefault(id, target);
        shown += (target - shown) * Math.min(1f, dt * EASE);
        SHOWN.put(id, shown);
        return shown;
    }

    static int shake(HudGauge.Reading r, long now) {
        return r.signal() == HudGauge.Signal.SHUDDER ? Math.round(Mth.sin(now / 25f) * 1.5f) : 0;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || mc.screen instanceof LedgerScreen) return;
        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;   // creative and spectator
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 1f : Math.min(1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        HudFace f = face(p);
        List<Row> vitals = vitals(p, now), rows = rows(p, now);
        int vitalsH = vitals.isEmpty() ? 0 : vitals.size() * (HudFace.VITAL_H + HudFace.VITAL_GAP) - HudFace.VITAL_GAP;
        int bodyH = Math.max(FIG_H, vitalsH + (rows.isEmpty() ? 0 : rows.size() * HudFace.SECONDARY_H + TIER_GAP));
        int innerH = PAD + bodyH + TIER_GAP + 2 + 1 + HudFace.TAPE_H + PAD;   // body, gap, rule, gap, tape
        int h = innerH + Bezel.INSET * 2;
        List<List<HudBadge>> worn = HudStrip.read(p, delta.getGameTimeDeltaPartialTick(true));
        int stripRows = HudStrip.rows(innerH), stripW = HudStrip.width(HudStrip.columns(worn, stripRows));
        int x = g.guiWidth() - MARGIN - W;
        int bottom = g.guiHeight() - MARGIN;
        if (x - stripW - 1 < g.guiWidth() / 2 + 91 + 4) bottom -= 23;   // too narrow: above the hotbar's right end
        int y = bottom - h;
        int ix = x + Bezel.INSET, iy = y + Bezel.INSET;

        f.plate(g, ix, iy, INNER_W, innerH, now);
        int ox = ix + PAD, oy = iy + PAD;   // the content's top left
        f.figure(g, ox, oy + bodyH - FIG_H, BodyClient.readout(p), now);
        BodyClient.downed(g, ox, oy + bodyH - FIG_H, now);
        BodyClient.sickness(g, ox + FIG_W + 2, oy, now);
        int cx = ox + COL_X;
        int vy = oy + bodyH - vitalsH;
        for (Row r : vitals) {
            f.vital(g, cx + shake(r.reading, now), vy, r.reading, ease(r.id, r.reading.fraction(), dt), now);
            vy += HudFace.VITAL_H + HudFace.VITAL_GAP;
        }
        int ry = oy + bodyH - vitalsH - TIER_GAP - HudFace.SECONDARY_H + 1;
        for (Row r : rows) {
            f.secondary(g, cx + shake(r.reading, now), ry, r.reading, ease(r.id, r.reading.fraction(), dt), now);
            ry -= HudFace.SECONDARY_H;
        }

        int ty = oy + bodyH + TIER_GAP;
        Bezel.rule(g, ix - 1, ty, INNER_W + 2);   // runs into the bezel on both sides, as a joint would
        tape(g, f, ox, ty + 3, dt, now);
        f.overlay(g, ix, iy, INNER_W, innerH, now);
        Bezel.frame(g, x, y, W, h);
        if (stripW > 0) HudStrip.render(g, f, worn, stripRows, x - 1, y, stripW, h, now);
        LedgerHud.renderAbove(g, x, y, W, now);
    }

    /** The skill you're training: its icon, then the face's scale with the pointer at its progress. */
    static void tape(GuiGraphics g, HudFace f, int x, int y, float dt, long now) {
        int sx = x + ICON + 3, sw = CONTENT_W - ICON - 3;
        LedgerHud.Training t = LedgerHud.training(now);
        if (t == null) {
            f.tape(g, sx, y, sw, 0f, false, 110, now);
            return;
        }
        int hop = LedgerHud.hop(t, now);
        LedgerHud.skillIcon(g, t.skill(), x, y - hop, ICON);
        if (t.alpha() < 255) {   // items ignore alpha, so dim the icon under a veil of the face's ground
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x, y - hop, x + ICON, y - hop + ICON, Bezel.fade(f.ground(), 255 - t.alpha()));
            g.pose().popPose();
        }
        f.tape(g, sx, y, sw, ease(TAPE, t.fraction(), dt), t.levelled(), t.alpha(), now);
    }
}
