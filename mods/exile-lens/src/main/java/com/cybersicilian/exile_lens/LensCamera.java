package com.cybersicilian.exile_lens;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Tour steps that film a fight (tours/boss-trailer.json):
 * <ul>
 *   <li>"@track &lt;entity type&gt; [height]" turns the view, every frame and smoothly, toward the nearest entity of
 *       that type within 160 blocks, aimed at that fraction of its height (default 0.5). The view does not bob or tilt
 *       on a hit while tracking. "@track off" lets go.</li>
 *   <li>"@cam x y z [x2 y2 z2 seconds]" films from a camera standing at x y z, apart from the player (who stays the
 *       fight's target and is drawn in the shot), drifting to x2 y2 z2 over that many game seconds if given. It looks at
 *       what "@track" follows, else at the player. "@cam off" gives the view back to the player. A scene that takes
 *       the camera (a boss's reveal) still wins over it.</li>
 *   <li>"@cam orbit &lt;distance&gt; &lt;lift&gt; &lt;bearing&gt; [degrees a second]" keeps the camera that far from what
 *       "@track" follows (else the player), lift blocks above its feet, at that compass bearing (0 = south of it, 90 =
 *       west), circling it that fast; it trails the target on a spring, so a boss that travels stays large in frame.</li>
 *   <li>"@cam shoulder &lt;distance&gt; &lt;lift&gt; &lt;side&gt;" puts it behind the player, away from what "@track"
 *       follows, side blocks to the right (negative: left), so the shot holds both the player and the boss.</li>
 *   <li>"@useitem" uses the item in the main hand on the air, as a right-click at nothing does (a boss's summon item).</li>
 * </ul>
 * While either is on, the screen overlays drawn from the player's own state (on fire, head in a block or water) are
 * left out: they would cover the shot. Pans and drifts keep to game time, so under a slowed "/tick rate" (to film
 * smoothly on a loaded machine, sped up again in the edit) they slow with everything else. The player must be able to take a target's attention: survival or adventure
 * (a spectator is no one's target).
 */
final class LensCamera {
    /** How fast the player's view closes on the target: the share of the gap left after a second is e^-RATE. */
    private static final double RATE = 7.0;
    /** The standing camera pans more slowly, as a camera operator would. */
    private static final double CAM_RATE = 3.5;
    private static EntityType<?> type;
    private static double height = 0.5;
    /** Game time (ticks and partial) of the last frame: motion keeps to the game, so a slowed tick rate films slow. */
    private static double last = -1;
    private static boolean registered;
    private static Entity cam;
    private static Vec3 from;
    private static Vec3 to;
    private static double camStart;
    private static double camSeconds;
    /** A moving camera ("@cam orbit" / "@cam shoulder"): null for a standing one. */
    private static String mode;
    private static double dist;
    private static double lift;
    private static double bearing;
    private static double spin;
    /** How fast a moving camera closes on where it should be: as {@link #RATE}. */
    private static final double FOLLOW_RATE = 2.5;
    private static boolean warnedDraw;

    private LensCamera() {}

    static void track(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        if (a[0].isEmpty() || a[0].equals("off")) {
            type = null;
            return;
        }
        Optional<EntityType<?>> found = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(a[0]));
        if (found.isEmpty()) {
            ExileLens.LOGGER.warn("Exile Lens: @track: no entity type {}", a[0]);
            return;
        }
        register();
        type = found.get();
        height = a.length > 1 ? Double.parseDouble(a[1]) : 0.5;
        last = -1;
        mc.options.bobView().set(false);
        mc.options.damageTiltStrength().set(0.0);
    }

    /** "@cam x y z [x2 y2 z2 seconds]" or "@cam off". */
    static void cam(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        if (a[0].isEmpty() || a[0].equals("off")) {
            release(mc);
            return;
        }
        if (mc.level == null || mc.player == null) return;
        if (a[0].equals("orbit") || a[0].equals("shoulder")) {
            moving(mc, a);
            return;
        }
        if (a.length != 3 && a.length != 7) {
            ExileLens.LOGGER.warn("Exile Lens: @cam wants x y z [x2 y2 z2 seconds], got {}", args.trim());
            return;
        }
        register();
        from = new Vec3(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]));
        to = a.length == 7 ? new Vec3(Double.parseDouble(a[3]), Double.parseDouble(a[4]), Double.parseDouble(a[5])) : from;
        camSeconds = a.length == 7 ? Math.max(0.1, Double.parseDouble(a[6])) : 0;
        camStart = mc.level.getGameTime();
        mode = null;
        if (!take(mc)) return;
        place(cam, from);
        // Face the player at once, so the first frame of the cut is already on the action.
        Vec3 d = mc.player.getEyePosition().subtract(from);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        turn(cam, yaw, pitch);
        mc.setCameraEntity(cam);
        last = -1;
    }

    /** "@cam orbit d lift bearing [spin]" or "@cam shoulder d lift side": a camera that moves with the fight. */
    private static void moving(Minecraft mc, String[] a) {
        boolean orbit = a[0].equals("orbit");
        if (a.length != 4 && !(orbit && a.length == 5)) {
            ExileLens.LOGGER.warn("Exile Lens: @cam {} wants {}, got {}", a[0],
                    orbit ? "distance lift bearing [degrees a second]" : "distance lift side", String.join(" ", a));
            return;
        }
        register();
        mode = a[0];
        dist = Double.parseDouble(a[1]);
        lift = Double.parseDouble(a[2]);
        bearing = Double.parseDouble(a[3]);
        spin = a.length == 5 ? Double.parseDouble(a[4]) : 0;
        camStart = mc.level.getGameTime();
        Entity target = type == null ? mc.player : nearest(mc, mc.player);
        if (!take(mc)) return;
        place(cam, wanted(mc.player, target == null ? mc.player : target, camStart, 1));
        Vec3 d = (target == null ? mc.player : target).position().subtract(cam.position());
        turn(cam, (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F, 10.0F);
        last = -1;
    }

    /** Makes the camera entity if there is none in this level, and films from it. */
    private static boolean take(Minecraft mc) {
        if (cam == null || cam.level() != mc.level) cam = EntityType.MARKER.create(mc.level);
        if (cam == null) return false;
        mc.setCameraEntity(cam);
        return true;
    }

    /** Where a moving camera should stand this frame. */
    private static Vec3 wanted(Entity player, Entity target, double now, float partial) {
        Vec3 t = target.getPosition(partial);
        if ("shoulder".equals(mode) && target != player) {
            Vec3 p = player.getPosition(partial);
            Vec3 back = new Vec3(p.x - t.x, 0, p.z - t.z);
            back = back.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : back.normalize();
            Vec3 right = new Vec3(back.z, 0, -back.x); // facing the target, its right hand
            return p.add(back.scale(dist)).add(right.scale(bearing)).add(0, lift, 0);
        }
        double deg = bearing + spin * Math.max(0, now - camStart) / 20.0;
        double r = Math.toRadians(deg);
        return t.add(-Math.sin(r) * dist, lift, Math.cos(r) * dist);
    }

    /** Gives the view back to the player (end of a fight, end of the tour). */
    static void release(Minecraft mc) {
        if (cam != null && mc.player != null && mc.getCameraEntity() == cam) mc.setCameraEntity(mc.player);
        cam = null;
        mode = null;
    }

    static void useItem(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null) return;
        mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
    }

    private static void register() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> frame(e.getPartialTick().getGameTimeDeltaPartialTick(true)));
        NeoForge.EVENT_BUS.addListener((RenderBlockScreenEffectEvent e) -> {
            if (type != null || cam != null) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(LensCamera::drawPlayer);
    }

    private static void frame(float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        if (cam != null && (cam.level() != mc.level || mc.getCameraEntity() != cam)) {
            cam = null; // the world changed under it, or something else took the view
        }
        double now = mc.level.getGameTime() + partial;
        if (type == null && cam == null) return;
        Entity target = type == null ? player : nearest(mc, player);
        double dt = last < 0 ? 1.0 : Math.max(0, Math.min(0.25, (now - last) / 20.0));
        if (cam != null && mode == null) {
            double t = camSeconds <= 0 ? 1 : Math.min(1, Math.max(0, now - camStart) / 20.0 / camSeconds);
            double s = t * t * (3 - 2 * t);
            place(cam, from.add(to.subtract(from).scale(s)));
        } else if (cam != null) {
            Vec3 want = wanted(player, target == null ? player : target, now, partial);
            double k = last < 0 ? 1 : 1 - Math.exp(-FOLLOW_RATE * dt);
            place(cam, cam.position().add(want.subtract(cam.position()).scale(k)));
        }
        if (target == null) return;
        last = now;
        Vec3 aim = target.getPosition(partial).add(0, target.getBbHeight() * (target == player ? 0.6 : height), 0);
        if (target != player) aimAt(player, player.getEyePosition(partial), aim, RATE, dt);
        if (cam != null) aimAt(cam, cam.position(), aim, CAM_RATE, dt);
    }

    private static Entity nearest(Minecraft mc, LocalPlayer player) {
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : mc.level.getEntities(player, player.getBoundingBox().inflate(160), e -> e.getType() == type)) {
            double d = e.distanceToSqr(player);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    private static void aimAt(Entity viewer, Vec3 eye, Vec3 aim, double rate, double dt) {
        Vec3 d = aim.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        float k = (float) (1 - Math.exp(-rate * dt));
        turn(viewer, viewer.getYRot() + Mth.wrapDegrees(yaw - viewer.getYRot()) * k,
                viewer.getXRot() + (pitch - viewer.getXRot()) * k);
    }

    private static void turn(Entity e, float yaw, float pitch) {
        e.setYRot(yaw);
        e.setXRot(pitch);
        e.yRotO = yaw;
        e.xRotO = pitch;
        e.setYHeadRot(yaw);
    }

    private static void place(Entity e, Vec3 at) {
        e.setPos(at);
        e.xo = e.xOld = at.x;
        e.yo = e.yOld = at.y;
        e.zo = e.zOld = at.z;
    }

    /**
     * Vanilla draws the local player only when it is the camera (a spectator watching another entity does not see
     * themself), so the standing camera draws them itself, after the other entities, as the level renderer would.
     */
    private static void drawPlayer(RenderLevelStageEvent e) {
        if (cam == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.getCameraEntity() != cam || p.isInvisible()) return;
        try {
            float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
            Vec3 c = e.getCamera().getPosition();
            EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            dispatcher.render(p, Mth.lerp(partial, p.xOld, p.getX()) - c.x, Mth.lerp(partial, p.yOld, p.getY()) - c.y,
                    Mth.lerp(partial, p.zOld, p.getZ()) - c.z, Mth.lerp(partial, p.yRotO, p.getYRot()), partial,
                    e.getPoseStack(), buffers, dispatcher.getPackedLightCoords(p, partial));
            buffers.endBatch();
        } catch (RuntimeException ex) {
            if (!warnedDraw) {
                warnedDraw = true;
                ExileLens.LOGGER.warn("Exile Lens: can't draw the player for the standing camera", ex);
            }
        }
    }
}
