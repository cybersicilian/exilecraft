package com.cybersicilian.exile_core.multiblock.works.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The beam a Works row puts on its machine (#2553): a gilt column rising from the machine, seen through walls, for this
 * player alone, until it is clicked off on the page, the player walks up to the machine, or {@link #LASTS} runs out.
 * Kept while the game is joined. Client side.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class WorksBeam {
    /** How long a mark stands, in game ticks: five minutes. */
    static final long LASTS = 6000;
    /** Walking this near puts the beam out: you are there. */
    static final double ARRIVED = 4;
    private static final float HIGH = 160, CORE = 0.12f, GLOW = 0.35f;

    /** Marked machines and the game tick each beam goes out. */
    private static final Map<GlobalPos, Long> MARKED = new HashMap<>();

    private static GlobalPos part;
    private static long until;

    private WorksBeam() {}

    /** Pin one exact connection long enough to close the panel and walk around to the far side. */
    public static void showPart(BlockPos at) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        part = GlobalPos.of(level.dimension(), at.immutable());
        until = level.getGameTime() + 200;
    }

    public static boolean marked(GlobalPos at) { return MARKED.containsKey(at); }

    /** Marks the machine, or puts its beam out. */
    public static void toggle(GlobalPos at) {
        Minecraft mc = Minecraft.getInstance();
        if (MARKED.remove(at) == null && mc.level != null) MARKED.put(at, mc.level.getGameTime() + LASTS);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) { MARKED.clear(); part = null; }

    @SubscribeEvent
    static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || (MARKED.isEmpty() && part == null) || mc.level == null
                || mc.player == null || mc.options.hideGui) return;
        long now = mc.level.getGameTime();
        MARKED.entrySet().removeIf(mark -> mark.getValue() < now || mark.getKey().dimension().equals(mc.level.dimension())
                && mc.player.distanceToSqr(Vec3.atCenterOf(mark.getKey().pos())) < ARRIVED * ARRIVED);
        if (part != null && (now >= until || !part.dimension().equals(mc.level.dimension()))) part = null;
        if (MARKED.isEmpty() && part == null) return;
        Vec3 cam = e.getCamera().getPosition();
        Vector3f look = e.getCamera().getLookVector();
        Vector3f side = new Vector3f(-look.z(), 0, look.x());
        if (side.lengthSquared() < 1e-4f) side.set(1, 0, 0);
        side.normalize();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        int pulse = 150 + (int) (60 * Mth.sin((now + pt) * 0.15f));
        Matrix4f m = e.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        for (GlobalPos at : MARKED.keySet()) {
            if (!at.dimension().equals(mc.level.dimension())) continue;
            float x = (float) (at.pos().getX() + 0.5 - cam.x), y = (float) (at.pos().getY() + 0.5 - cam.y), z = (float) (at.pos().getZ() + 0.5 - cam.z);
            column(out, m, side, x, y, z, GLOW, DuskArt.argb(Dusk.GILT, pulse / 3));
            column(out, m, side, x, y, z, CORE, DuskArt.argb(Dusk.GILT_HI, pulse));
        }
        if (part != null) outline(out, m, Vec3.atLowerCornerOf(part.pos()).subtract(cam));
        buffers.endBatch(RenderType.textBackgroundSeeThrough());
    }

    /** A flat column {@code half} wide each side of (x, y, z), turned to the camera, both faces drawn. */
    private static void column(VertexConsumer out, Matrix4f m, Vector3f side, float x, float y, float z, float half, int argb) {
        float ax = x - side.x() * half, az = z - side.z() * half, bx = x + side.x() * half, bz = z + side.z() * half;
        vertex(out, m, ax, y, az, argb);
        vertex(out, m, bx, y, bz, argb);
        vertex(out, m, bx, y + HIGH, bz, argb);
        vertex(out, m, ax, y + HIGH, az, argb);
        vertex(out, m, ax, y + HIGH, az, argb);
        vertex(out, m, bx, y + HIGH, bz, argb);
        vertex(out, m, bx, y, bz, argb);
        vertex(out, m, ax, y, az, argb);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z, int argb) {
        out.addVertex(m, x, y, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }

    /** Three sets of four narrow strips. A short block outline stays distinct from long-range beams. */
    private static void outline(VertexConsumer out, Matrix4f m, Vec3 origin) {
        int ink = DuskArt.argb(Dusk.GILT_HI, 215);
        Vec3[] axes = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};
        for (int i = 0; i < 3; i++) {
            var across = axes[(i + 1) % 3];
            var depth = axes[(i + 2) % 3];
            for (int edge = 0; edge < 4; edge++) {
                var a = origin.add(across.scale(edge & 1)).add(depth.scale(edge >> 1));
                var b = a.add(axes[i]);
                var w = across.scale((edge & 1) == 0 ? .035 : -.035);
                var corners = new Vec3[] {a, b, b.add(w), a.add(w)};
                for (int j = 0; j < 8; j++) {
                    var v = corners[j < 4 ? j : 7 - j];
                    vertex(out, m, (float) v.x, (float) v.y, (float) v.z, ink);
                }
            }
        }
    }
}
