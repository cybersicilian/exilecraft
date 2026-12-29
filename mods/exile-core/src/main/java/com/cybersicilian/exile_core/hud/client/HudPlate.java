package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ReserveView;
import com.cybersicilian.exile_core.food.client.FoodClient;
import com.cybersicilian.exile_core.body.client.BodyClient;
import com.cybersicilian.exile_core.body.client.HudFigure;
import com.cybersicilian.exile_core.ledger.client.LedgerHud;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.cybersicilian.exile_core.ledger.client.SkillRows;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile.rules.sense.Fidelity;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The HUD, as a crown over the hotbar (Ian, 2026-12-02: "simpler; more aesthetic"; docs/feedback.md), shaped on
 * 2026-12-10 as angular wings off the hotbar that say which bar is which, a level spine with the level in a centre hex,
 * the meals and home multipliers in two triangles right of it and the drafts waiting in a diamond left of it, all
 * "flush, geometric, and sleek" on {@link CrownLayout}'s grid (one 45-degree slant, one band height, 1 px seams):
 *
 * <pre>
 *   [◍▓]//////                                   \\\\\[▓◍]   secondary bands, while they matter
 *  [♥▓]///////////////// ◇ ‹ 42 › △▽ \\\\\\\\\[▓◆]       health and mana
 *   [ϟ▓]/////////////////  ◇ ‹    › △▽ \\\\\\\\\[▓●]    stamina and calories
 *    ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━      the level's spine
 *    └────────────────────────── hotbar ─────────────────────┘
 * </pre>
 *
 * The four vitals ({@link #vital}) always show, at fixed places: health and mana the upper bands, stamina and calories
 * the lower. Every band's tip is a cell solid in its colour with its glyph cut in dark, and its empty track is its own
 * colour in shadow, so each bar says what it is even when it is empty; its name shows beside it the first time it
 * appears and while Alt is held. Everything else
 * shows only while it matters: thin rows ({@link #gauge}), the limb figure and sickness drops, worn gear that is nearly
 * spent ({@link HudStrip}). Readings ease toward their values. How finely the vitals read is Self Awareness's
 * ({@link Fidelity}, docs/progression/skills-niche-12.md): quarters untrained, exact from 70, and at 99 a faint mark
 * where each is heading. Precision governs the calorie count beside the food band. The
 * skills you are training appear at the right edge ({@link SkillRows}).
 *
 * <p>Nothing shows in creative or spectator. {@link CrownLayout} holds the places.
 */
public final class HudPlate {
    static final ResourceLocation LAYER = id("plate");
    /**
     * First Aid New's own body overlay: the plate's figure reads the same damage model, so it would be a second one.
     * Its status layer ({@code firstaid:status_overlay}) draws only the rescuer's prompt: its words and overlays are
     * taken out by compat mixins ({@code mixin/compat/firstaid}) and its countdown and medicines are drawn on the
     * figure (#283).
     */
    static final ResourceLocation FIRST_AID_FIGURE = ResourceLocation.fromNamespaceAndPath("firstaid", "hud_overlay");
    /** What the crown replaces, the mount's hearts and jump meter included ({@link #mount}, {@link #jump}). */
    static final Set<ResourceLocation> HIDDEN = Stream.of(
            VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.AIR_LEVEL, VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.EXPERIENCE_LEVEL,
            VanillaGuiLayers.VEHICLE_HEALTH, VanillaGuiLayers.JUMP_METER, FIRST_AID_FIGURE)
            .collect(Collectors.toUnmodifiableSet());

    /** Vital order: below {@link #ORDER_MANA} on the left, from it on the right; the first on a side is its tall bar. */
    public static final int ORDER_HEALTH = 0, ORDER_STAMINA = 10, ORDER_MANA = 20, ORDER_CALORIES = 30;
    /** Secondary row order, bottom (nearest the vitals) first. Gaps leave room for other mods' gauges. */
    public static final int ORDER_CASTING = 20, ORDER_CONTINENCE = 25, ORDER_ADRENALINE = 30, ORDER_AIR = 40, ORDER_MOUNT = 50;

    static final int AIR_COLOUR = 0xFF6FA8D8, JUMP_COLOUR = 0xFFC9D8E8;
    /** The figure's colours: whole, hurt, armoured rim, bandage, splint. */
    static final int WHOLE = 0xBEB49E, HURT = 0xBE3C2C, WOOD = 0xFF8B5A2B, CLOTH = 0xFFE8E4D8;
    /** How fast a shown value catches up with its reading, per second. */
    static final float EASE = 8f;

    record Entry(ResourceLocation id, int order, HudSide side, HudGauge gauge) {}

    record Row(ResourceLocation id, @Nullable HudGauge.Reading reading) {}

    /** Room for another mod's HUD piece, in GUI pixels: left edge, the line it stands on, width. */
    public record Bounds(int x, int y, int w) {}

    /**
     * Where another mod's HUD piece can stand (Iron's spell bar, #340): left of the hotbar, or on the crown in a narrow
     * window; null while the crown is hidden (creative, spectator, F1, the Ledger open).
     */
    public static Bounds leftWing() {
        return leftWing;
    }

    static final List<Entry> GAUGES = new ArrayList<>(), VITALS = new ArrayList<>();
    static final Map<ResourceLocation, Float> SHOWN = new HashMap<>();
    static long lastFrame;
    static Bounds leftWing;

    private HudPlate() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            seenFor = null;
            FIRST_SEEN.clear();
            SHOWN.clear();
            TRENDS.clear();
            lastFrame = 0;
            leftWing = null;
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, HudPlate::render));
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (HIDDEN.contains(e.getName())) e.setCanceled(true);
        });
        BossBars.init();
        vital(id("health"), ORDER_HEALTH, HudPlate::health);
        gauge(id("air"), ORDER_AIR, HudPlate::air);
        gauge(id("mount"), ORDER_MOUNT, HudSide.RIGHT, HudPlate::mount);
        gauge(id("jump"), ORDER_MOUNT + 1, HudSide.RIGHT, HudPlate::jump);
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
     * Adds (or replaces, by id) a vital: health, stamina, mana or calories. Each has a fixed place by {@code order} (the
     * {@code ORDER_} constants), which also picks its side; a reading of null leaves its bar empty, so nothing shifts.
     * Client side only; call it during client setup.
     */
    public static synchronized void vital(ResourceLocation id, int order, HudGauge gauge) {
        put(VITALS, new Entry(id, order, order < ORDER_MANA ? HudSide.LEFT : HudSide.RIGHT, gauge));
    }

    /** Adds (or replaces, by id) a secondary reading on the left (body) side; see {@link #gauge(ResourceLocation, int, HudSide, HudGauge)}. */
    public static void gauge(ResourceLocation id, int order, HudGauge gauge) {
        gauge(id, order, HudSide.LEFT, gauge);
    }

    /**
     * Adds (or replaces, by id) a secondary reading on the {@code side} half. Rows stack upward from the vitals in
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
        return new HudGauge.Reading(f, Dusk.HEALTH, HudGlyph.HEART, s);
    }

    /** Air, while it's short: under water, or still refilling after. */
    static HudGauge.Reading air(LocalPlayer p, long now) {
        int max = p.getMaxAirSupply(), air = p.getAirSupply();
        if (air >= max && !p.isEyeInFluid(FluidTags.WATER)) return null;
        float f = Math.max(0, air) / (float) max;
        return new HudGauge.Reading(f, AIR_COLOUR, HudGlyph.BUBBLE, f < 0.2f ? HudGauge.Signal.LOW : HudGauge.Signal.NONE);
    }

    /** What carries you: its health, in place of vanilla's second row of hearts. */
    @Nullable
    static HudGauge.Reading mount(LocalPlayer p, long now) {
        if (!(p.getVehicle() instanceof LivingEntity v) || v.getMaxHealth() <= 0) return null;
        float f = v.getHealth() / v.getMaxHealth();
        return new HudGauge.Reading(f, Dusk.HEALTH, HudGlyph.SADDLE,
                v.hurtTime > 0 ? HudGauge.Signal.SHUDDER : f < 0.25f ? HudGauge.Signal.LOW : HudGauge.Signal.NONE);
    }

    /** A mount's jump while it gathers. */
    @Nullable
    static HudGauge.Reading jump(LocalPlayer p, long now) {
        if (p.jumpableVehicle() == null || p.getJumpRidingScale() <= 0f) return null;
        return new HudGauge.Reading(p.getJumpRidingScale(), JUMP_COLOUR, HudGlyph.LEAP,
                p.getJumpRidingScale() >= 1f ? HudGauge.Signal.READY : HudGauge.Signal.NONE);
    }

    /** The {@code side} half's secondary rows that have something to show. */
    static synchronized List<Row> rows(LocalPlayer p, long now, HudSide side) {
        List<Row> rows = new ArrayList<>(GAUGES.size());
        for (Entry e : GAUGES) {
            if (e.side != side) continue;
            HudGauge.Reading r = e.gauge.read(p, now);
            if (r != null) rows.add(new Row(e.id, r));
        }
        return rows;
    }

    /** The {@code side} half's vitals, in order; one with nothing to show has no reading. */
    static synchronized List<Row> vitals(LocalPlayer p, long now, HudSide side) {
        List<Row> rows = new ArrayList<>(VITALS.size());
        for (Entry e : VITALS) if (e.side == side) rows.add(new Row(e.id, e.gauge.read(p, now)));
        return rows;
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

    /** 0..1, a slow breath for things asking for attention. */
    static float pulse(long now, float periodMs) {
        return 0.5f + 0.5f * (float) Math.sin(now / periodMs * Math.PI * 2);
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
        int w = g.guiWidth(), h = g.guiHeight();
        if (seenFor != p) {   // joined or respawned: name the bars again
            seenFor = p;
            FIRST_SEEN.clear();
        }
        // Sample each gauge once so the frame, bands and quill all use the same readings.
        List<Row> leftRows = rows(p, now, HudSide.LEFT), rightRows = rows(p, now, HudSide.RIGHT);
        HudWing.frame(g, w, h, leftRows.size(), rightRows.size());
        for (HudSide side : HudSide.values()) {
            boolean left = side == HudSide.LEFT;
            List<Row> rows = left ? leftRows : rightRows;
            var labels = CrownLayout.labels(w, h, rows.size());
            List<Row> vitals = vitals(p, now, side);
            // The reserve has its own line directly under Food, including when the names fade out.
            var names = labels;
            for (int i = 0; i < vitals.size() && i < 2; i++) {
                Row row = vitals.get(i);
                if (!row.id.equals(FoodClient.CALORIES) || row.reading == null) continue;
                double reserve = LedgerHud.state().reserve();
                if (reserve >= 0) {
                    int line = i == 0 ? CrownLayout.BAND_BIG : CrownLayout.BAND_THIN;
                    int x = w / 2 + (left ? -labels.offset() : labels.offset());
                    HudWing.tag(g, FoodClient.readout(reserve), x, labels.y(line), left ? -1 : 1, row.reading.colour(), 255);
                    names = labels.aboveReadout();
                }
            }
            for (int i = 0; i < vitals.size() && i < 2; i++) vital(g, vitals.get(i), i == 0, left, w, h, dt, now, names);
            for (int i = 0; i < rows.size(); i++) row(g, rows.get(i), i, left, w, h, dt, now, names);
        }
        middle(g, w, h, dt, now);
        HudWing.ornaments(g, w, h, leftRows.size(), rightRows.size());
        SkillRows.render(g, w, h, now);
        body(g, p, CrownLayout.figureX(w), h - CrownLayout.FIG_H - 2, now);
        HudStrip.render(g, HudStrip.read(p, delta.getGameTimeDeltaPartialTick(true)), CrownLayout.badgesX(w), h - 2);
        int[] quill = CrownLayout.quill(w, h, rightRows.size());
        LedgerHud.quillAbove(g, quill[0], quill[1], now);
        int[] at = CrownLayout.standing(w, h);
        leftWing = new Bounds(at[0], at[1], at[2]);
    }

    /** The glyph each vital last showed, so a bar with nothing to read still says what it is. */
    static final Map<ResourceLocation, HudGlyph> VITAL_GLYPHS = new HashMap<>();

    /**
     * One vital's feather, tall or the thin one under it, with its glyph in the socket at its tip (Ian, 2026-12-04:
     * "small icons indicating what each bar is"; 2026-12-10: "clearly indicate which bar is which"). A low one is
     * ringed and breathes, so it doesn't rest on its colour.
     */
    static void vital(GuiGraphics g, Row row, boolean big, boolean left, int w, int h, float dt, long now, CrownLayout.Labels labels) {
        int band = big ? CrownLayout.BAND_BIG : CrownLayout.BAND_THIN;
        int top = CrownLayout.bandY(h, band);
        HudGauge.Reading r = row.reading;
        if (r == null) {
            HudGlyph last = VITAL_GLYPHS.get(row.id);
            int colour = VITAL_COLOURS.getOrDefault(row.id, Dusk.MARK);
            HudWing.Band b = new HudWing.Band(top, CrownLayout.BAR_W, 0f, colour);
            HudWing.band(g, w, h, left, b, last == null ? HudGlyph.BLANK : last,
                    DuskArt.opaque(Bezel.mix(colour, Dusk.EDGE, 0.5f)), 0);
            if (last != null) HudWing.label(g, w, left, labels, band, b, name(row.id), labelAlpha(row.id, now));
            return;
        }
        VITAL_GLYPHS.put(row.id, r.glyph());
        VITAL_COLOURS.put(row.id, r.colour());
        int dx = shake(r, now), sense = Senses.selfAwareness();
        boolean food = row.id.equals(FoodClient.CALORIES);
        float fraction = food ? ReserveView.visible(r.fraction(), CrownLayout.BAR_W - CrownLayout.CELL_W - 1) : r.fraction();
        float shown = ease(row.id, Fidelity.felt(fraction, sense), dt), breath = r.low() ? pulse(now, 900) : 0f;
        int colour = Bezel.mix(r.colour(), 0xFFE0C8, breath * 0.45f);
        HudWing.Band b = new HudWing.Band(top, CrownLayout.BAR_W, shown, colour);
        HudWing.band(g, w, h, left, b, r.glyph(), cell(r, breath), dx);
        if (food && LedgerHud.state().reserve() >= 0) HudWing.divisions(g, w, h, left, b, dx, Fidelity.steps(sense));
        int alpha = labelAlpha(row.id, now);
        if (alpha > 8) {
            var label = name(row.id);
            if (food) {
                var detail = FoodClient.label();
                if (Minecraft.getInstance().font.width(detail) <= labels.width()) label = detail;
            }
            HudWing.label(g, w, left, labels, band, b, label, alpha);
        }
        float ahead = Fidelity.ahead(r.fraction(), trend(row.id, r.fraction(), now));
        if (Fidelity.foresees(sense) && !Float.isNaN(ahead)) HudWing.mark(g, w, h, left, b, ahead, dx, DuskArt.argb(Dusk.GILT_HI, 150));
    }

    /** Each vital's last colour, so an empty band keeps its own tint. */
    static final Map<ResourceLocation, Integer> VITAL_COLOURS = new HashMap<>();

    /** A band's cell: its colour, flaring toward white with a low reading's breath. */
    static int cell(HudGauge.Reading r, float breath) {
        return Bezel.mix(Bezel.mix(r.colour(), Dusk.TEXT, 0.15f), 0xFFFFFF, breath * 0.6f);
    }

    /** How long a bar's name shows the first time it appears after you join or respawn, and its fade. */
    static final long LABEL_MS = 5000, LABEL_FADE_MS = 600;
    /** When each bar first showed for this player entity; cleared on join and respawn, so the names show again. */
    static final Map<ResourceLocation, Long> FIRST_SEEN = new HashMap<>();
    static final Map<ResourceLocation, net.minecraft.network.chat.Component> NAMES = new HashMap<>();
    static LocalPlayer seenFor;

    /**
     * A bar's name: {@code hud.<namespace>.<path>} in the language file ({@code /} as {@code .}), else its id's last
     * word, so another mod's gauge is named without a key.
     */
    static net.minecraft.network.chat.Component name(ResourceLocation id) {
        return NAMES.computeIfAbsent(id, k -> {
            String path = k.getPath(), last = path.substring(path.lastIndexOf('/') + 1).replace('_', ' ');
            String plain = last.isEmpty() ? path : Character.toUpperCase(last.charAt(0)) + last.substring(1);
            return net.minecraft.network.chat.Component.translatableWithFallback(
                    "hud." + k.getNamespace() + "." + path.replace('/', '.'), plain);
        });
    }

    /**
     * How strongly a bar's name shows: fully while Alt is held (the key that shows words for icons everywhere,
     * {@code IconLine.words}), and for {@link #LABEL_MS} the first time the bar appears after you join or respawn.
     */
    static int labelAlpha(ResourceLocation id, long now) {
        if (com.cybersicilian.exile_core.ui.client.IconLine.words()) return 255;
        long left = FIRST_SEEN.computeIfAbsent(id, k -> now) + LABEL_MS - now;
        return left <= 0 ? 0 : Math.round(255 * Mth.clamp(left / (float) LABEL_FADE_MS, 0f, 1f));
    }

    /** How fast a vital's true value moves, per millisecond, smoothed over a few readings a second. */
    static final class Trend {
        float value, perMs;
        long at;
    }

    static final Map<ResourceLocation, Trend> TRENDS = new HashMap<>();
    static final long TREND_MS = 250;

    /** Self Awareness's Second Nature: the vital's recent change per millisecond, for the mark where it's heading. */
    static float trend(ResourceLocation id, float f, long now) {
        Trend t = TRENDS.get(id);
        if (t == null) {
            t = new Trend();
            t.value = f;
            t.at = now;
            TRENDS.put(id, t);
            return 0f;
        }
        if (now - t.at >= TREND_MS) {
            t.perMs = t.perMs * 0.6f + (f - t.value) / (now - t.at) * 0.4f;
            t.value = f;
            t.at = now;
        }
        return t.perMs;
    }

    /** One secondary band, shorter, its tip on the same slant; a ready one shows a gilt point at its inner end. */
    static void row(GuiGraphics g, Row row, int i, boolean left, int w, int h, float dt, long now, CrownLayout.Labels labels) {
        HudGauge.Reading r = row.reading;
        int dx = shake(r, now);
        float breath = r.low() ? pulse(now, 900) : 0f;
        HudWing.Band b = new HudWing.Band(CrownLayout.rowY(h, i), CrownLayout.ROW_W, ease(row.id, r.fraction(), dt),
                Bezel.mix(r.colour(), 0xFFE0C8, breath * 0.45f));
        HudWing.band(g, w, h, left, b, r.glyph(), cell(r, breath), dx);
        int band = CrownLayout.BAND_ROWS + i;
        if (r.detail() != null && !r.detail().isEmpty()) {
            InstrumentRow.draw(g, w, h, left, b.top(), r.detail(), name(row.id), labels, band);
        } else {
            HudWing.label(g, w, left, labels, band, b, name(row.id), labelAlpha(row.id, now));
        }
        if (r.signal() == HudGauge.Signal.READY) {
            int y = b.top() + CrownLayout.BAND_H / 2, inner = CrownLayout.outer(h, y) - CrownLayout.ROW_W - 3;
            int[] s = CrownLayout.span(w, left, inner, inner + 1);
            DuskArt.diamond(g, s[0], y, 1, DuskArt.argb(Dusk.GILT_HI, Math.round(140 + 115 * pulse(now, 700))));
        }
    }

    /**
     * The level's spine across the hotbar and the pieces on it (Ian, 2026-12-10: "an XP bar ... reworked to show
     * player level and progress towards the next real level"; then "the level in the center hex; two triangles each
     * with the multiplier from calories and from housing on the right, and on the left another diamond"):
     * <ul>
     *   <li>the spine fills toward the next character level, and the hex plaque gives the level, its face tinted by
     *       Self Awareness's Body Clock ({@link InnerEar#bodyClock});</li>
     *   <li>right, the meals multiplier in a triangle rimmed in the calories' colour, the home multiplier in one rimmed
     *       in hearth brown; a figure over 1 is green, under 1 red, and a stomach too empty for XP shows 0;</li>
     *   <li>left, the level-up drafts waiting in a diamond, red and beating when one is new, dim at 0.</li>
     * </ul>
     */
    static void middle(GuiGraphics g, int w, int h, float dt, long now) {
        com.cybersicilian.exile_core.ledger.Ledger.Hud s = LedgerHud.state();
        HudWing.spine(g, w, h, ease(SPINE, s.progress(), dt));
        HudWing.plaque(g, w, h, s.level(), DuskArt.opaque(Dusk.GILT), InnerEar.bodyClock(DuskArt.opaque(Dusk.SLOT_HI)),
                DuskArt.opaque(Dusk.GILT_HI));
        int face = DuskArt.opaque(Dusk.SLOT_HI);
        HudWing.triangle(g, w, h, CrownLayout.TRI_UP_AT, true, DuskArt.opaque(Dusk.CALORIES), face,
                s.noCalories() ? "0" : times(s.meals()), DuskArt.opaque(s.noCalories() ? Dusk.HEALTH : tone(s.meals())));
        HudWing.triangle(g, w, h, CrownLayout.TRI_DOWN_AT, false, DuskArt.opaque(HEARTH), face, times(s.home()),
                DuskArt.opaque(tone(s.home())));
        boolean waiting = s.waiting();
        int gemFace = !waiting ? face : Bezel.mix(0x8A2A22, 0xF06050, LedgerHud.draftFresh(now) ? pulse(now, 800) : 0.15f);
        HudWing.gem(g, w, h, DuskArt.opaque(waiting ? Dusk.GILT_HI : Dusk.GILT_DIM), gemFace,
                Integer.toString(Math.min(9, s.drafts())), DuskArt.opaque(waiting ? Dusk.TEXT : Dusk.MUTED));
        // Their names above the crown, each in its piece's colour (Ian, 2026-12-10: "Yes, add names"): as the bars'
        // names, the first time after you join and while Alt is held.
        int cx = w / 2, y1 = CrownLayout.plateTop(h) - 18, y2 = y1 - 11;
        HudWing.tag(g, name(SPINE), cx, y1, 0, Dusk.GILT_HI, labelAlpha(SPINE, now));
        HudWing.tag(g, name(CHOICES), cx - CrownLayout.GEM_AT + 3, y1, -1, 0xF06050, labelAlpha(CHOICES, now));
        HudWing.tag(g, name(MEALS), cx + CrownLayout.TRI_UP_AT - 3, y1, 1, Dusk.CALORIES, labelAlpha(MEALS, now));
        HudWing.tag(g, name(HOME), cx + CrownLayout.TRI_DOWN_AT - 3, y2, 1, HEARTH, labelAlpha(HOME, now));
    }

    /** The home multiplier's triangle rim: hearth brown. */
    static final int HEARTH = 0xA0703C;

    /** A multiplier as one decimal, 0.0 to 9.9. */
    static String times(float m) { return String.format(java.util.Locale.ROOT, "%.1f", Mth.clamp(m, 0f, 9.9f)); }

    /** A multiplier's colour: green above 1, red below, plain at 1. */
    static int tone(float m) { return m > 1.04f ? Dusk.UNCOMMON : m < 0.96f ? 0xE07060 : Dusk.TEXT; }

    /** The centre pieces' ids, for their names ({@link #name}: "Level", "Choices waiting", "Meals bonus", "Home bonus"). */
    static final ResourceLocation SPINE = id("level"), CHOICES = id("choices_waiting"), MEALS = id("meals_bonus"),
            HOME = id("home_bonus");

    /** The body, when something is wrong with it: the hurt limbs, the sickness drops, the downed countdown. */
    static void body(GuiGraphics g, LocalPlayer p, int x, int y, long now) {
        BodyClient.Readout b = BodyClient.readout(p);
        if (hurt(b) || BodyClient.status.apply(p).downed() >= 0f) figure(g, x, y, b, HudFigure.of(p));
        BodyClient.downed(g, x, y, now);
        BodyClient.sickness(g, x - CrownLayout.DROP_W, y, now);
    }

    /** Whether an empty pixel of the figure lies against the body: the outline. */
    private static boolean touches(HudFigure f, int i, int j) {
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) if (f.part(i + dx, j + dy) != HudFigure.NONE) return true;
        return false;
    }

    /** Whether a part's pixel meets a part that comes before it: one dark seam between two parts, on the later one. */
    private static boolean seam(HudFigure f, int i, int j, int p) {
        return earlier(f.part(i + 1, j), p) || earlier(f.part(i - 1, j), p)
                || earlier(f.part(i, j + 1), p) || earlier(f.part(i, j - 1), p);
    }

    private static boolean earlier(int q, int p) {
        return q != HudFigure.NONE && q < p;
    }

    static boolean hurt(BodyClient.Readout b) {
        for (int i = 0; i < b.health().length; i++) if (b.health()[i] < 0.995f || b.bandaged(i) || b.splinted(i)) return true;
        return false;
    }

    /**
     * The limb figure in the species' shape ({@link HudFigure}): each part's pixels in its health's tint, a dark line
     * round the body and a darker seam where a part meets the one before it, then the marks across each part's box.
     */
    static void figure(GuiGraphics g, int x, int y, BodyClient.Readout b, HudFigure f) {
        int edge = DuskArt.argb(Dusk.EDGE, 210);
        int[] tint = new int[b.health().length];
        for (int i = 0; i < tint.length; i++) tint[i] = Bezel.mix(WHOLE, HURT, 1 - b.health()[i]);
        for (int j = 0; j < HudFigure.H; j++) {
            // Zero denotes untouched background. Body, seams and edge all have nonzero alpha.
            int start = 0, colour = 0;
            for (int i = 0; i < HudFigure.W; i++) {
                int p = f.part(i, j), c;
                if (p == HudFigure.NONE) c = touches(f, i, j) ? edge : 0;
                else c = seam(f, i, j, p) ? Bezel.mix(tint[p], DuskArt.opaque(Dusk.EDGE), 0.45f) : tint[p];
                if (DuskArt.BATCH_HUD && c == colour) continue;
                if (colour != 0) g.fill(x + start, y + j, x + i, y + j + 1, colour);
                start = i;
                colour = c;
            }
            if (colour != 0) g.fill(x + start, y + j, x + HudFigure.W, y + j + 1, colour);
        }
        for (int i = 0; i < b.health().length; i++) {
            int[] box = f.box(i);
            int px = x + box[0], py = y + box[1], w = box[2], h = box[3];
            if (w == 0) continue;
            if (b.armoured(i)) {   // a gilt rim along the part's top
                int rim = 0;
                for (int k = 0; k < w; k++) if (f.part(box[0] + k, box[1]) == i) rim |= 1 << k;
                DuskArt.inkRow(g, px, py, rim, DuskArt.opaque(Dusk.GILT));
            }
            if (b.broken(i)) {
                line(g, px, py, px + w - 1, py + h - 1, DuskArt.opaque(Dusk.EDGE));
                line(g, px + w - 1, py, px, py + h - 1, DuskArt.opaque(Dusk.EDGE));
            }
            if (b.bandaged(i)) g.fill(px, py + h / 2 - 1, px + w, py + h / 2 + 1, CLOTH);
            if (b.splinted(i)) g.fill(px + w / 2, py - 1, px + w / 2 + 1, py + h + 1, WOOD);
        }
    }

    static void glyph(GuiGraphics g, int x, int y, HudGlyph glyph, int c) {
        DuskArt.bitmap(g, x, y, glyph.rows(), HudGlyph.SIZE, HudGlyph.SIZE, c);
    }

    /** A one-pixel line, stepped. */
    static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        int n = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= n; i++) {
            int x = Math.round(x0 + (x1 - x0) * i / (float) n), y = Math.round(y0 + (y1 - y0) * i / (float) n);
            g.fill(x, y, x + 1, y + 1, c);
        }
    }
}
