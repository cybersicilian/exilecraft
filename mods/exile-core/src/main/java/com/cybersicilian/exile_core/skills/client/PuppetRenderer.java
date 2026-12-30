package com.cybersicilian.exile_core.skills.client;

import com.cybersicilian.exile_core.skills.ShadowPuppet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Sample the installed renderer once and project its side elevation onto the touched wall. */
public final class PuppetRenderer {
    private record Wall(BlockPos pos, Direction side) {}
    private record Shadow(long until, float[] xy) {}
    private static final LinkedHashMap<Wall, Shadow> shadows = new LinkedHashMap<>();

    private PuppetRenderer() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PuppetRenderer::draw);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ClientLevel) shadows.clear();
        });
    }

    public static void show(ShadowPuppet message) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || !level.hasChunkAt(message.wall()) || !message.face().getAxis().isHorizontal()) return;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(message.beast());
        if (type.isEmpty() || !(type.get().create(level) instanceof Mob model)) return;
        model.setPos(message.wall().getCenter());
        model.yBodyRot = model.yBodyRotO = model.yHeadRot = model.yHeadRotO = 90;
        var mesh = new Profile();
        var renderer = mc.getEntityRenderDispatcher().getRenderer(model);
        renderer.render(model, 90, 0, new PoseStack(), material -> mesh, 0xf000f0);
        var points = mesh.fit();
        if (points.length == 0) return;
        var wall = new Wall(message.wall(), message.face());
        shadows.remove(wall);
        if (shadows.size() >= 16) shadows.pollFirstEntry();
        shadows.put(wall, new Shadow(level.getGameTime() + 160, points));
    }

    private static void draw(RenderLevelStageEvent event) {
        if (shadows.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        var layer = RenderType.debugQuads();
        var sink = buffers.getBuffer(layer);
        var pose = event.getPoseStack().last().pose();
        Vec3 camera = event.getCamera().getPosition();
        shadows.entrySet().removeIf(entry -> {
            var wall = entry.getKey();
            var side = wall.side();
            if (entry.getValue().until() <= level.getGameTime() || !level.hasChunkAt(wall.pos())
                    || !level.getBlockState(wall.pos()).isFaceSturdy(level, wall.pos(), side)) return true;
            Vec3 origin = wall.pos().getCenter().subtract(camera).add(Vec3.atLowerCornerOf(side.getNormal()).scale(.502));
            float[] xy = entry.getValue().xy();
            for (int i = 0; i < xy.length; i += 2)
                sink.addVertex(pose, (float) origin.x + xy[i] * side.getStepZ(), (float) origin.y + xy[i + 1],
                        (float) origin.z - xy[i] * side.getStepX()).setColor(9, 7, 13, 170);
            return false;
        });
        buffers.endBatch(layer);
    }

    private static final class Profile implements VertexConsumer {
        private final float[] xy = new float[32768];
        private int used;
        private float left = Float.MAX_VALUE, right = -Float.MAX_VALUE;
        private float bottom = Float.MAX_VALUE, top = -Float.MAX_VALUE;

        public VertexConsumer addVertex(float x, float y, float z) {
            if (used == xy.length || !Float.isFinite(x) || !Float.isFinite(y)) return this;
            xy[used++] = x;
            xy[used++] = y;
            left = Math.min(left, x);
            right = Math.max(right, x);
            bottom = Math.min(bottom, y);
            top = Math.max(top, y);
            return this;
        }

        float[] fit() {
            if (right <= left || top <= bottom) return new float[0];
            float scale = .92f / Math.max(right - left, top - bottom);
            float[] result = new float[used - used % 8];
            for (int i = 0; i < result.length; i += 2) {
                result[i] = (xy[i] - (left + right) / 2) * scale;
                result[i + 1] = (xy[i + 1] - (bottom + top) / 2) * scale;
            }
            return result;
        }

        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        public VertexConsumer setUv(float u, float v) { return this; }
        public VertexConsumer setUv1(int u, int v) { return this; }
        public VertexConsumer setUv2(int u, int v) { return this; }
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
