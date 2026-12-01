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
 * in the same place every time. Vanilla's hearts, hunger and XP bars are hidden"). Two brass wings flank the hotbar,
 * level with it, so every reading sits where the eye already rests (Ian, 2026-11-30: the corner plate was hard to
 * read at a glance and in the wrong place; it also sat on the minimap):
 *
 * <pre>
 *  ┌──┐┌──────────────────────┐                      ┌──────────────────────┐┌──┐
 *  │▣ ││ fig • ✶ ┄┄┄┄┄┄┄┄┄┄┄  │   ┌──┐┌──hotbar──┐┌─┐ │ ▣ ──┴──▼────┴──────  ││▣ │
 *  │▣ ││     • ♥ ███████████  │   │  ││1 2 ... 9 ││ │ │━━━━━━━━━━━━━━━━━━━━━━││▣ │
 *  │  ││       ϟ ████████     │   └──┘└──────────┘└─┘ │ ◆ █████████          ││  │
 *  └──┘└──────────────────────┘                      │ ◍ ██████████████     │└──┘
 *  armour   the body: limbs, health,  off-hand   attack  └──────────────────────┘ accessories
 *           stamina, air, adrenaline                     the skill, mana, calories, casts
 * </pre>
 *
 * <b>Hierarchy:</b> the vital bars (through {@link #vital}) are the big pieces and sit level across both wings;
 * secondary readings (through {@link #gauge}) are thin rows that appear above them only while they matter; the skill
 * you're training is a small scale over a brass rule in the right wing; what you wear stands in a narrow strip on each
 * wing's outer edge ({@link HudStrip}). <b>Cohesion:</b> the brass bezel ({@link Bezel}), the layout and the slot each
 * reading sits in never change: a vital with nothing to show is an empty well, not a gap. <b>Diegesis:</b> what fills
 * the bezels is the instrument you carry ({@link HudFace}): chalk on slate by default, dial glass while you carry an
 * item tagged {@code exile_core:hud_face/gauge}, an amber screen for {@code exile_core:hud_face/lamp}. Readings ease
 * toward their values, so needles swing and tallies fill. No words or numbers: exact values are the Ledger's.
 *
 * <p>Nothing shows in creative or spectator. Bars stretch with the room beside the hotbar; a window too narrow stacks
 * the wings just above it ({@link HudWingLayout}). A dev can force a face with {@code -Dexile.hud.face=slate|gauge|lamp}.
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

    /**
     * Vital bar order, top first within a wing: these slots never move. Below {@link #ORDER_MANA} a vital sits in the
     * left wing, from it on in the right.
     */
    public static final int ORDER_HEALTH = 0, ORDER_STAMINA = 10, ORDER_MANA = 20, ORDER_CALORIES = 30;
    /** Secondary row order, bottom (nearest the vitals) first. Gaps leave room for other mods' gauges. */
    public static final int ORDER_CASTING = 20, ORDER_CONTINENCE = 25, ORDER_ADRENALINE = 30, ORDER_AIR = 40;

    static final int FIG_W = 16, FIG_H = 27, DROP_W = 5, ICON = 8;
    /** Where the left wing's column of bars starts, after the limbs and the sickness drops. */
    static final int COL_X = FIG_W + 2 + DROP_W + 2;
    /** Air between the bezel and what's in it, and between a wing's tiers, so nothing touches the brass. */
    static final int PAD = 2, TIER_GAP = 2;
    /** The skill tape over its brass rule, at the top of the right wing. */
    static final int TAPE_TIER = HudFace.TAPE_H + 1 + 2 + TIER_GAP;
    static final int FRAME = Bezel.INSET * 2 + PAD * 2;
    static final int AIR_COLOUR = 0xFF6FA8D8, HEALTH_COLOUR = 0xFFB8352B;
    /** What an empty vital slot shows: a dry well with a dot for its mark. */
    static final HudGauge.Reading EMPTY = HudGauge.Reading.of(0f, 0xFF808080, HudGlyph.BLANK);
    /** How fast a shown value catches up with its reading, per second. */
    static final float EASE = 8f;

    record Entry(ResourceLocation id, int order, HudSide side, HudGauge gauge) {}

    record Row(ResourceLocation id, HudGauge.Reading reading) {}

    /** A wing's box in GUI pixels: left edge, top, width. */
    public record Bounds(int x, int y, int w) {}

    /**
     * Where the left wing stood last frame, so another mod's HUD piece can stand on it (Iron's spell bar, #340), or
     * null while the plate is hidden (creative, spectator, F1, the Ledger open).
     */
    public static Bounds leftWing() {
        return leftWing;
    }

    static final List<Entry> GAUGES = new ArrayList<>(), VITALS = new ArrayList<>();
    static final Map<ResourceLocation, Float> SHOWN = new HashMap<>();
    static final ResourceLocation TAPE = id("tape");
    static long lastFrame;
    /** The left wing, strip included, as drawn last frame; null while the plate is hidden. */
    static Bounds leftWing;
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
        HudStrip.add(id("armour"), HudStrip.ORDER_ARMOUR, HudSide.LEFT, HudPlate::armour);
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
     * Adds (or replaces, by id) a vital bar: health, stamina, mana or calories, the big readings. Each has a fixed
     * slot by {@code order} (the {@code ORDER_} constants), which also picks its wing; a reading of null leaves its slot
     * an empty well, so the bars never shift. Client side only; call it during client setup.
     */
    public static synchronized void vital(ResourceLocation id, int order, HudGauge gauge) {
        put(VITALS, new Entry(id, order, order < ORDER_MANA ? HudSide.LEFT : HudSide.RIGHT, gauge));
    }

    /** Adds (or replaces, by id) a secondary reading in the left (body) wing; see {@link #gauge(ResourceLocation, int, HudSide, HudGauge)}. */
    public static void gauge(ResourceLocation id, int order, HudGauge gauge) {
        gauge(id, order, HudSide.LEFT, gauge);
    }

    /**
     * Adds (or replaces, by id) a secondary reading in the {@code side} wing. Rows stack upward from the vitals in
     * {@code order}; see the {@code ORDER_} constants. Client side only; call it during client setup.
     */
    public static synchronized void gauge(ResourceLocation id, int order, HudSide side, HudGauge gauge) {
        put(GAUGES, new Entry(id, order, side, gauge));
    }

    static void put(List<Entry> list, Entry e) {
        list.removeIf(o -> o.id.equals(e.id));
        list.add(e);
        list.sort(Comparator.comparingInt(Entry::order));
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

    /** The {@code side} wing's secondary rows that have something to show. */
    static synchronized List<Row> rows(LocalPlayer p, long now, HudSide side) {
        List<Row> rows = new ArrayList<>(GAUGES.size());
        for (Entry e : GAUGES) {
            if (e.side != side) continue;
            HudGauge.Reading r = e.gauge.read(p, now);
            if (r != null) rows.add(new Row(e.id, r));
        }
        return rows;
    }

    /** The {@code side} wing's vitals, in slot order; one with nothing to show reads {@link #EMPTY}. */
    static synchronized List<Row> vitals(LocalPlayer p, long now, HudSide side) {
        List<Row> rows = new ArrayList<>(VITALS.size());
        for (Entry e : VITALS) {
            if (e.side != side) continue;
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

    /** One wing's readings for this frame: its vitals, its secondary rows and its worn strip. */
    record Wing(List<Row> vitals, List<Row> rows, List<List<HudBadge>> worn) {
        int vitalsH() {
            return HudWingLayout.stack(vitals.size(), HudFace.VITAL_H, HudFace.VITAL_GAP);
        }

        int rowsH() {
            return rows.isEmpty() ? 0 : rows.size() * HudFace.SECONDARY_H + TIER_GAP;
        }
    }

    static Wing wing(LocalPlayer p, long now, float partialTick, HudSide side) {
        return new Wing(vitals(p, now, side), rows(p, now, side), HudStrip.read(p, partialTick, side));
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        leftWing = null;
        if (p == null || mc.options.hideGui || mc.screen instanceof LedgerScreen) return;
        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;   // creative and spectator
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 1f : Math.min(1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        HudFace f = face(p);
        float pt = delta.getGameTimeDeltaPartialTick(true);
        Wing left = wing(p, now, pt, HudSide.LEFT), right = wing(p, now, pt, HudSide.RIGHT);
        // Both wings share one height, so their bezels and their vitals stand level.
        int bodyH = Math.max(Math.max(FIG_H, left.vitalsH() + left.rowsH()), TAPE_TIER + right.rowsH() + right.vitalsH());
        int innerH = PAD * 2 + bodyH, h = innerH + Bezel.INSET * 2, stripRows = HudStrip.rows(innerH);
        int leftStrip = HudStrip.width(HudStrip.columns(left.worn, stripRows));
        int rightStrip = HudStrip.width(HudStrip.columns(right.worn, stripRows));
        HudWingLayout.Placement at = HudWingLayout.place(g.guiWidth(), g.guiHeight(),
                FRAME + COL_X + HudFace.BAR_X + stripGap(leftStrip), FRAME + HudFace.BAR_X + stripGap(rightStrip));
        int colW = HudFace.BAR_X + at.barW(), y = at.bottom() - h;

        int lw = FRAME + COL_X + colW, lx = at.leftEdge() - lw;
        int ox = lx + Bezel.INSET + PAD, oy = y + Bezel.INSET + PAD;   // the left wing's content, top left
        f.plate(g, lx + Bezel.INSET, y + Bezel.INSET, lw - Bezel.INSET * 2, innerH, now);
        int figY = oy + bodyH - FIG_H;
        f.figure(g, ox, figY, BodyClient.readout(p), now);
        BodyClient.downed(g, ox, figY, now);
        BodyClient.sickness(g, ox + FIG_W + 2, figY, now);
        column(g, f, left, ox + COL_X, oy + bodyH, at.barW(), dt, now);
        f.overlay(g, lx + Bezel.INSET, y + Bezel.INSET, lw - Bezel.INSET * 2, innerH, now);
        Bezel.frame(g, lx, y, lw, h);
        if (leftStrip > 0) HudStrip.render(g, f, left.worn, stripRows, HudSide.LEFT, lx - 1 - leftStrip, y, leftStrip, h, now);
        leftWing = new Bounds(lx - stripGap(leftStrip), y, lw + stripGap(leftStrip));

        int rw = FRAME + colW, rx = at.rightEdge(), rix = rx + Bezel.INSET, rox = rix + PAD;
        f.plate(g, rix, y + Bezel.INSET, rw - Bezel.INSET * 2, innerH, now);
        tape(g, f, rox, oy, colW, dt, now);
        Bezel.rule(g, rix - 1, oy + HudFace.TAPE_H + 1, rw - Bezel.INSET * 2 + 2);   // runs into the bezel, as a joint would
        column(g, f, right, rox, oy + bodyH, at.barW(), dt, now);
        f.overlay(g, rix, y + Bezel.INSET, rw - Bezel.INSET * 2, innerH, now);
        Bezel.frame(g, rx, y, rw, h);
        if (rightStrip > 0) HudStrip.render(g, f, right.worn, stripRows, HudSide.RIGHT, rx + rw + 1, y, rightStrip, h, now);
        LedgerHud.renderAbove(g, rx, y, rw, now);
    }

    /** A strip's width plus the pixel between it and its wing; 0 with no strip. */
    static int stripGap(int stripW) {
        return stripW == 0 ? 0 : stripW + 1;
    }

    /** One wing's vitals, standing on {@code bottom}, with its secondary rows stacked above them. */
    static void column(GuiGraphics g, HudFace f, Wing w, int x, int bottom, int barW, float dt, long now) {
        int vy = bottom - w.vitalsH();
        for (Row r : w.vitals) {
            f.vital(g, x + shake(r.reading, now), vy, barW, r.reading, ease(r.id, r.reading.fraction(), dt), now);
            vy += HudFace.VITAL_H + HudFace.VITAL_GAP;
        }
        int ry = bottom - w.vitalsH() - TIER_GAP - HudFace.SECONDARY_H + 1;
        for (Row r : w.rows) {
            f.secondary(g, x + shake(r.reading, now), ry, barW, r.reading, ease(r.id, r.reading.fraction(), dt), now);
            ry -= HudFace.SECONDARY_H;
        }
    }

    /** The skill you're training, {@code w} wide: its icon, then the face's scale with the pointer at its progress. */
    static void tape(GuiGraphics g, HudFace f, int x, int y, int w, float dt, long now) {
        int sx = x + ICON + 3, sw = w - ICON - 3;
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
