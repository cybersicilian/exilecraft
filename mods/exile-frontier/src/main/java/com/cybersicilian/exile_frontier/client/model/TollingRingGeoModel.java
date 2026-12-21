package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingRingBells;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Tolling Ring's GeckoLib model ({@code geo/entity/tolling_ring.geo.json}, built by
 * {@code tools/textures/boss_drafts/tolling_ring_rig.py} and {@code bosses.py}). The bells' mouths light through a
 * toll's tell, the hub's window swells on every beat of its clock, and a bell broken off hides ({@link BossWear}) once
 * its fall in the break clip has been seen. A bell humming before a sortie shivers with its lip lit, and one out on a
 * sortie leaves its hook empty (it flies as a {@code tolling_bell}).
 *
 * <p>Its frame reads at night (#2088): a Resonance rim runs along the hoop and the spokes ({@code hoop_N_rim},
 * {@code spoke_N_rim}), dim between pulses; a pulse runs round the hoop once every {@link #RUN} ticks, the spokes
 * breathe on the beat, and the whole frame flares through a toll's or a big swing's tell. In its death (#2084) each bell
 * lights for its last note and goes dark, its rim going out with it; the hoop's forks, the spokes and the hub's window
 * die with the crack; and the ring's turn holds where death found it.
 */
public class TollingRingGeoModel extends DefaultedEntityGeoModel<TollingRingEntity>
        implements BossGeoRenderer.GlowStrength {
    private static final String[] ZONES = breakable();
    /** Ticks a beat: the Ring's clock, as its idle sways. */
    private static final float BEAT = 10.0F;
    /** Ticks the Resonance pulse takes running once round the hoop. */
    private static final float RUN = 40.0F;
    /** The rims' glow between pulses. */
    private static final float RIM_LOW = 0.4F;
    /** Death: ticks a bell's last note shows lit, and the frame's light takes to die after the crack. */
    private static final float NOTE = 3.0F;
    private static final float FADE = 20.0F;

    // The Ring being drawn, this frame (set in setCustomAnimations, read by glow while the glowmask is drawn).
    private float pulse;
    private float swell;
    private boolean flare;
    /** Death ticks with the frame's fraction, or -1 alive. */
    private float dying = -1.0F;

    public TollingRingGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tolling_ring"));
    }

    private static String[] breakable() {
        return java.util.stream.IntStream.range(0, TollingRingBells.COUNT)
                .filter(i -> TollingRingBells.brokenAt(i) != Integer.MAX_VALUE)
                .mapToObj(TollingRingEntity::bell).toArray(String[]::new);
    }

    /** The Last Hour's tenor drop, in model pixels (the plan's 24 px). */
    private static final float TENOR_DROP = 24.0F;

    /** A Hush turns the bells' mouths out 75 degrees (the plan's "hush" row; outward as the drop's flare is). */
    private static final float HUSH_TURN = (float) Math.toRadians(75.0);

    @Override
    public void setCustomAnimations(TollingRingEntity ring, long instanceId, AnimationState<TollingRingEntity> state) {
        super.setCustomAnimations(ring, instanceId, state);
        BossWear.apply(this, ring.parts(), ZONES);
        float t = ring.tickCount + state.getPartialTick();
        dying = ring.isDeadOrDying() ? ring.deathTime + state.getPartialTick() : -1.0F;
        boolean lit = ring.tollDrawing() && dying < 0;
        flare = lit;
        pulse = t / RUN;
        if (dying >= 0) getBone("ring").ifPresent(b -> { // its turn holds where death found it
            if (Float.isNaN(ring.deathTurn)) ring.deathTurn = b.getRotY();
            b.setRotY(ring.deathTurn);
        });
        float hush = dying < 0 ? ring.hushDraw(state.getPartialTick()) : 0.0F;
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            // Every flag both ways, every frame: the model's bones are shared by every Ring drawn.
            String bell = TollingRingEntity.bell(i);
            if (ring.bellFalling(i)) getBone(bell).ifPresent(b -> b.setHidden(false));
            if (ring.bellAway(i)) getBone(bell).ifPresent(b -> b.setHidden(true)); // out on a sortie: its hook is empty
            boolean humming = ring.bellHumming(i);
            boolean lastNote = dying >= 0 && Math.abs(dying - silentAt(i)) < NOTE;
            getBone(bell + "_glow").ifPresent(b -> b.setHidden(!lit && !humming && !lastNote));
            // The hum's shiver, on top of the idle's sway (which sets the bell's rotation afresh every frame).
            // A Hush: the bells turn their mouths out and shiver (#561); the toll clip swings them in its own direction.
            if (hush > 0.0F && !ring.bellAway(i)) getBone(bell).ifPresent(b -> {
                b.setRotX(b.getRotX() + HUSH_TURN * hush * hush * (3.0F - 2.0F * hush) + 0.05F * hush * Mth.sin(t * 1.26F));
            });
            if (humming) getBone(bell).ifPresent(b -> {
                b.setRotX(b.getRotX() + 0.07F * Mth.sin(t * 2.7F));
                b.setRotZ(b.getRotZ() + 0.07F * Mth.cos(t * 3.3F));
            });
        }
        // The rigid extra links unfold from the hub as the tenor falls; reset shared bones for every Ring.
        float drop = ring.tenorDrop(state.getPartialTick());
        getBone("tenor").ifPresent(b -> b.setPosY(-TENOR_DROP * drop));
        for (int i = 2; i <= 5; i++) {
            final int link = i;
            getBone("link_" + i).ifPresent(b -> {
                b.setHidden(ring.hourState() == 0);
                b.setPosY((1.0F - drop) * 5.5F * (link - 2));
            });
        }
        float since = (t % BEAT) / BEAT;
        swell = (1.0F - since) * (1.0F - since);
        float scale = 1.0F + 0.3F * swell;
        getBone("hub_window").ifPresent(b -> {
            b.setScaleX(scale);
            b.setScaleZ(scale);
        });
    }

    /** Death tick at which bell {@code i} rings its last note ({@code TollingRingDeath}'s clock). */
    private static float silentAt(int i) {
        return TollingRingBells.DEATH_SILENT_EVERY * (i + 1);
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.endsWith("_rim")) return rim(name);
        boolean frame = name.startsWith("hoop_") || name.startsWith("spoke_") || name.equals("hub_window");
        if (frame && dying >= 0) return 1.0F - Mth.clamp((dying - TollingRingBells.DEATH_CRACK) / FADE, 0.0F, 1.0F);
        return -1.0F; // as drawn: the bells' mouths, the forks, the embers in the joints
    }

    /** A rim's glow: the pulse round the hoop (the spokes' on the beat), full through a tell, out as its bell dies. */
    private float rim(String name) {
        boolean spoke = name.startsWith("spoke_");
        int i = name.charAt(spoke ? 6 : 5) - '0';
        if (dying >= 0) {
            float since = dying - (spoke ? TollingRingBells.DEATH_CRACK : silentAt(i));
            if (since < 0.0F) return RIM_LOW;
            return since < NOTE ? 1.0F : RIM_LOW * Math.max(0.0F, 1.0F - (since - NOTE) / 6.0F);
        }
        if (flare) return 1.0F;
        if (spoke) return RIM_LOW + 0.5F * swell;
        float behind = Mth.frac(pulse - (0.0625F + 0.125F * i)); // turns since the pulse passed segment i (22.5 + 45i deg)
        float head = 1.0F - behind;
        return RIM_LOW + (1.0F - RIM_LOW) * head * head * head * head * head * head;
    }
}
