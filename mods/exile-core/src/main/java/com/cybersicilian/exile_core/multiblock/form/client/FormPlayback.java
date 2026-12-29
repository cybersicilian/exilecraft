package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedBody;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Unforming played back (#2547): when a formed master leaves the client's world (not its chunk unloading), its model
 * lifts out of the frame it stood in and shrinks away over {@link FormedBody#FORM_TICKS}, the forming run backwards,
 * while the frame's own blocks, already back, show through. The server sends the dust ({@code FormUnform}). A machine
 * drawn as its frame has nothing to lift, so only the clank plays.
 */
public final class FormPlayback {
    private record Ghost(ResourceKey<Level> dimension, BlockPos pos, BakedModel model, int rotation, AABB box, long start) {}

    private static final List<Ghost> GHOSTS = new ArrayList<>();

    private FormPlayback() {}

    /** Hooks the master's removal and the level's render. Called once from {@link FormClient#init}. */
    static void install() {
        FormedMasterBlockEntity.onUnformedClient = FormPlayback::unformed;
        NeoForge.EVENT_BUS.addListener(FormPlayback::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> GHOSTS.clear());
    }

    private static void unformed(FormedMasterBlockEntity be) {
        Level level = be.getLevel();
        if (level == null) return;
        level.playLocalSound(be.getBlockPos(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.4f, 0.55f, false);
        BakedModel model = FrameMaterials.apply(be, FormedMasterRenderer.model(be.model()));
        if (model != null) GHOSTS.add(new Ghost(level.dimension(), be.getBlockPos(), model, be.rotation(), be.renderBox(), level.getGameTime()));
    }

    private static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || GHOSTS.isEmpty() || mc.level == null) return;
        float now = mc.level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        GHOSTS.removeIf(g -> now - g.start() > FormedBody.FORM_TICKS || !g.dimension().equals(mc.level.dimension()));
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Ghost g : GHOSTS) {
            float p = FormedBodyRenderer.ease(Math.min(1f, (now - g.start()) / FormedBody.FORM_TICKS)), scale = 1f - p;
            Vec3 mid = g.box().getCenter();
            pose.pushPose();
            pose.translate(mid.x - cam.x, g.box().minY + 1 - cam.y + FormedBodyRenderer.DROP * p * p, mid.z - cam.z);
            pose.scale(scale, scale, scale);   // shrinks toward the machine's middle as it lifts
            pose.translate(g.pos().getX() - mid.x, g.pos().getY() - (g.box().minY + 1), g.pos().getZ() - mid.z);
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-90f * g.rotation()));
            pose.translate(-0.5, 0, -0.5);
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, g.model(),
                    1f, 1f, 1f, LevelRenderer.getLightColor(mc.level, g.pos()), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }
}
