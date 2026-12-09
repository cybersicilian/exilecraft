package com.cybersicilian.exile_core.body.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.BodyClientState;
import com.cybersicilian.exile_core.body.BodyInit;
import com.cybersicilian.exile_core.body.GeigerCounterItem;
import com.cybersicilian.exile_core.body.BodySync;
import com.cybersicilian.exile_core.client.SprintGate;
import com.cybersicilian.exile_core.hud.client.Bezel;
import java.util.function.Function;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * The body on the HUD (Design tab: The UI kit, HUD; The body). The HUD plate ({@code hud/client/HudPlate}) draws the
 * limb figure from {@link #readout} in its face's material (chalk, enamel or amber) and the sickness drops from
 * {@link #sickness}; this class's own layer only darkens the edges of the view while the head is hurt. No screen: the
 * Ledger's Body page names parts, sicknesses and cures.
 *
 * <p>The figure always shows, since it replaces the hearts. Worn armour marks the parts it covers, which replaces
 * the vanilla armour bar.
 */
public final class BodyClient {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "body");
    static final int SAGE = 0x7A9A5A, OCHRE = 0xC89A3A, RUST = 0xB03A2A;

    private BodyClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, BodyClient::render));
        SprintGate.add(p -> BodyClientState.get().noSprint());
        // The Geiger counter's needle (#2769): its model overrides read the dial's reading in units.
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(
                BodyInit.GEIGER_COUNTER.get(), GeigerCounterItem.READING_PROPERTY,
                (stack, level, entity, seed) -> GeigerCounterItem.dial(stack))));
    }

    /**
     * What the health mod adds to the figure (#283): the part of a downed countdown still to run ({@code downed},
     * 0..1; below 0 when not downed) and one colour per medicine or withdrawal in effect. Set by
     * {@code body/compat/client/FirstAidStatus} when First Aid is loaded.
     */
    public record Status(float downed, int[] drops) {
        public static final Status NONE = new Status(-1f, new int[0]);
    }

    public static volatile Function<Player, Status> status = p -> Status.NONE;

    /** Food poisoning green, lung sickness grey, infection red, Resonance sickness blue, radiation yellow, pressure violet. */
    static final int[] SICK_COLOURS = {0x7AA040, 0x9A9A90, 0xB04030, 0x4A80D0, 0xC8C030, 0x6A5AA0};

    /** x, y, width, height of each part in the 16 x 27 figure, in {@link BodyPart} order (seen from behind). */
    private static final int[][] BOXES = {
            {5, 0, 6, 6},    // head
            {5, 7, 6, 9},    // torso
            {1, 7, 3, 9},    // left arm
            {12, 7, 3, 9},   // right arm
            {5, 17, 3, 10},  // left leg
            {8, 17, 3, 10},  // right leg
    };

    /** The armour slot that covers each part, in {@link BodyPart} order (boots count for the legs too). */
    private static final EquipmentSlot[] COVER = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.CHEST,
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.LEGS};

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        BodySync s = BodyClientState.get();
        if (s.blur() > 0.01f) vignette(g, s.blur());
    }

    /**
     * What the HUD faces draw the figure from: health per part (0..1, in {@link BodyPart} order) and bit masks, by
     * part ordinal, of the parts covered by worn armour, bandaged and splinted.
     */
    public record Readout(float[] health, int armoured, int bandaged, int splinted) {
        public boolean armoured(int part) { return (armoured & 1 << part) != 0; }

        public boolean bandaged(int part) { return (bandaged & 1 << part) != 0; }

        public boolean splinted(int part) { return (splinted & 1 << part) != 0; }

        public boolean broken(int part) { return health[part] <= 0.001f; }
    }

    /** The body now. Without First Aid (no part health) every part reads the player's overall health. */
    public static Readout readout(Player player) {
        BodySync s = BodyClientState.get();
        float overall = player.getMaxHealth() > 0 ? player.getHealth() / player.getMaxHealth() : 1f;
        float[] health = new float[BodyPart.values().length];
        int armoured = 0;
        for (int i = 0; i < health.length; i++) {
            health[i] = s.present() ? s.fractions()[i] : overall;
            boolean worn = !player.getItemBySlot(COVER[i]).isEmpty()
                    || (COVER[i] == EquipmentSlot.LEGS && !player.getItemBySlot(EquipmentSlot.FEET).isEmpty());
            if (worn) armoured |= 1 << i;
        }
        return new Readout(health, armoured, s.bandaged(), s.splinted());
    }

    /** x, y, width, height of a part in the 16 x 27 figure (seen from behind). */
    public static int[] box(int part) {
        return BOXES[part];
    }

    /**
     * One small coloured drop per active sickness, stacked down from x, y and pulsing slowly (no names on the HUD;
     * the Ledger's Body page names them and their cures).
     */
    public static void sickness(GuiGraphics g, int x, int y, long now) {
        int sick = BodyClientState.get().sick();
        int a = Math.round((0.7f + 0.3f * (float) Math.sin(now / 500.0)) * 255) << 24;
        for (Sickness k : Sickness.values()) {
            if ((sick & 1 << k.ordinal()) == 0) continue;
            drop(g, x, y, a, SICK_COLOURS[k.ordinal() % SICK_COLOURS.length]);
            y += 7;
        }
        Player p = Minecraft.getInstance().player;
        if (p == null) return;
        for (int c : status.apply(p).drops()) {   // then medicines in effect, in their own colours, steady
            drop(g, x, y, 0xFF000000, c);
            y += 7;
        }
    }

    /** A sickness' drop, steady: the Ledger's Body page names it. */
    public static void drop(GuiGraphics g, int x, int y, Sickness k) { drop(g, x, y, 0xFF000000, SICK_COLOURS[k.ordinal() % SICK_COLOURS.length]); }

    private static void drop(GuiGraphics g, int x, int y, int alpha, int rgb) {
        int c = alpha | rgb;
        g.fill(x + 1, y, x + 4, y + 1, c);
        g.fill(x, y + 1, x + 5, y + 5, c);
        g.fill(x + 1, y + 5, x + 4, y + 6, c);
        g.fill(x + 1, y + 2, x + 2, y + 3, alpha | 0xFFFFFF);   // the glint
    }

    /**
     * Downed (#283): over the figure whose top left is x, y, the torso becomes a vial of blood draining as the
     * countdown runs, beating faster toward its end. No words or numbers; nothing when not downed.
     */
    public static void downed(GuiGraphics g, int x, int y, long now) {
        Player p = Minecraft.getInstance().player;
        float left = p == null ? -1f : status.apply(p).downed();
        if (left < 0f) return;
        int[] b = BOXES[BodyPart.TORSO.ordinal()];
        int bx = x + b[0], by = y + b[1], bw = b[2], bh = b[3];
        float period = 450f + 900f * left;   // a slowing heart: fast when little is left
        float beat = (float) Math.pow(Math.max(0, Math.sin(now / period * Math.PI * 2)), 6);
        g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF1E120A);
        g.fill(bx, by, bx + bw, by + bh, 0xFF3A1A14);
        int fill = Math.round(bh * Math.min(1f, left));
        g.fill(bx, by + bh - fill, bx + bw, by + bh, Bezel.mix(RUST, 0xF05040, beat));
    }

    /** The kit's health tint: sage at full, ochre at half, rust at zero (opaque ARGB). The Ledger's Body page uses it too. */
    public static int tint(float f) {
        f = Math.max(0, Math.min(1, f));
        return f > 0.5f ? Bezel.mix(OCHRE, SAGE, (f - 0.5f) * 2) : Bezel.mix(RUST, OCHRE, f * 2);
    }

    private static void vignette(GuiGraphics g, float blur) {
        int w = g.guiWidth(), h = g.guiHeight();
        int a = (int) (Math.min(1f, blur) * 200) << 24;
        int band = Math.max(8, (int) (Math.min(w, h) * 0.25f * blur));
        g.fillGradient(0, 0, w, band, a, 0);
        g.fillGradient(0, h - band, w, h, 0, a);
    }
}
