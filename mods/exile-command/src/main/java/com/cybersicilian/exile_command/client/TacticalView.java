package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.logic.BirdsEye;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The tactical camera: while the view is open the camera leaves the player (who stays at the post) and hangs over a
 * point on the ground, looking down at it from {@link #lift} blocks up, turned to any yaw and tilted between
 * {@link BirdsEye#MIN_PITCH} and straight down. The point pans within the post's range. It keeps the frame's matrices
 * so the screen can turn the cursor into a world ray and units into screen points. Every hook returns at once when
 * the view is closed, so first person is untouched for anyone not at a post. The camera itself is moved by
 * {@code mixin/CameraMixin}; what the post can't see is covered by {@link FogOfWar}.
 */
@EventBusSubscriber(modid = ExileCommand.MODID, value = Dist.CLIENT)
public final class TacticalView {
    static boolean active;
    static float yaw, pitch;
    static double lift;

    private static final ViewProjection projection = new ViewProjection();
    private static boolean charter;
    private static double verticalScale = 1;
    private static BlockPos post = BlockPos.ZERO;
    private static int range;
    private static double focusX, focusZ, groundY;

    private TacticalView() {
    }

    static void begin(BlockPos at, int sight, float startYaw, boolean planning) {
        charter=planning;
        active = true;
        UnitBook.clear();
        post = at;
        range = sight;
        yaw = startYaw;
        pitch = BirdsEye.START_PITCH;
        lift = BirdsEye.START_LIFT;
        double[] ahead = BirdsEye.pan(at.getX() + 0.5, at.getZ() + 0.5, startYaw, 0, BirdsEye.START_AHEAD,
                at.getX() + 0.5, at.getZ() + 0.5, sight);
        focusX = ahead[0];
        focusZ = ahead[1];
        if (planning) {
            var start=TownCamera.open(at.getX()+.5,at.getZ()+.5);
            focusX=start.x();
            focusZ=start.z();
            yaw=start.yaw();
            pitch=start.pitch();
            lift=start.lift();
        }
        groundY = ground(planning ? at.getY() : at.getY() - 12);
        projection.clear();
    }

    static void end() {
        active = false;
        charter=false;
        projection.clear();
        UnitBook.clear();
    }

    /** Whether the view is open; for the camera mixin. */
    public static boolean open() {
        return active;
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    /** Where the camera hangs this frame: over the focus, the ground under it eased in so the camera doesn't jolt. */
    public static Vec3 position() {
        groundY += (ground(groundY) - groundY) * 0.15;
        var view=frame();
        if (charter && net.minecraft.client.Minecraft.getInstance().screen instanceof TacticalScreen town
                && town.ground.reading() && town.width>0 && town.height>0)
            view=TownCamera.compose(view,new TownFrame(town.width,town.height));
        double[] c = BirdsEye.camera(view.x(), groundY, view.z(), yaw, pitch, lift);
        return new Vec3(c[0], c[1], c[2]);
    }

    /** The ground height under the focus, or {@code fallback} where the client has no chunk. */
    private static double ground(double fallback) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return fallback;
        if (charter && !level.hasChunkAt(BlockPos.containing(focusX,groundY,focusZ))) return fallback;
        int y = level.getHeight(charter ? Heightmap.Types.MOTION_BLOCKING_NO_LEAVES : Heightmap.Types.MOTION_BLOCKING,
                Mth.floor(focusX), Mth.floor(focusZ));
        return y <= level.getMinBuildHeight() ? fallback : y;
    }

    /** Moves the focus to stand over {@code target}. */
    static void lookAt(Vec3 target) {
        double[] f = BirdsEye.pan(target.x, target.z, yaw, 0, 0, post.getX() + 0.5, post.getZ() + 0.5, range);
        focusX = f[0];
        focusZ = f[1];
    }

    static ZoneFrame frame() { return new ZoneFrame(focusX, focusZ, lift, yaw, pitch); }
    static double verticalScale() { return verticalScale; }

    static void frame(ZoneFrame f) {
        yaw = f.yaw();
        pitch = BirdsEye.clampPitch(f.pitch());
        lift = BirdsEye.clampLift(f.lift());
        lookAt(new Vec3(f.x(), groundY, f.z()));
    }

    /** Pans by {@code right} and {@code forward} screens' worth of blocks scaled by height, so it feels the same zoomed in or out. */
    static void pan(double right, double forward) {
        double[] f = BirdsEye.pan(focusX, focusZ, yaw, right * lift, forward * lift, post.getX() + 0.5, post.getZ() + 0.5, range);
        focusX = f[0];
        focusZ = f[1];
    }

    /** Where the camera is: last frame's position, or the post before the first frame. */
    static Vec3 camera() {
        return projection.ready() ? projection.eye() : Vec3.atCenterOf(post);
    }

    static void turn(float dYaw, float dPitch) {
        yaw = Mth.wrapDegrees(yaw + dYaw);
        pitch = BirdsEye.clampPitch(pitch + dPitch);
    }

    /** Scroll: {@code factor} above 1 comes closer. */
    static void zoom(double factor) {
        lift = BirdsEye.clampLift(lift / factor);
    }

    /** Ray through screen point (x, y) of a {@code w} by {@code h} screen: {origin, unit direction}, or null. */
    @Nullable
    static Vec3[] ray(double x, double y, int w, int h) {
        return projection.ray(x,y,w,h);
    }

    /** Where world point {@code p} falls on a {@code w} by {@code h} screen, or null behind the camera. */
    @Nullable
    static double[] project(Vec3 p, int w, int h) {
        return project(p, w, h, false);
    }

    /** Include reciprocal depth when a projected surface must resolve two overlapping slopes. */
    static double[] project(Vec3 p, int w, int h, boolean depth) {
        return projection.project(p,w,h,depth);
    }

    /** No player setting is changed. Field command, hand rendering and first person retain their own lens. */
    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov e) {
        if (active && charter && e.usedConfiguredFov()) e.setFOV(TownCamera.angle(pitch));
    }

    @SubscribeEvent
    public static void onAngles(ViewportEvent.ComputeCameraAngles e) {
        if (!active) return;
        e.setYaw(yaw);
        e.setPitch(pitch);
        e.setRoll(0);
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent e) {
        if (!active || e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        verticalScale = Math.abs(e.getProjectionMatrix().m11());
        projection.capture(e.getProjectionMatrix(),e.getModelViewMatrix(),e.getCamera().getPosition());
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        if (active) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Pre e) {
        if (active) e.setCanceled(true);
    }

    private static final CharterSurvey SURVEY = new CharterSurvey();

    @SubscribeEvent
    public static void survey(RenderGuiEvent.Post event) { SURVEY.render(event.getGuiGraphics()); }

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block e) {
        if (active) e.setCanceled(true);
    }
}
