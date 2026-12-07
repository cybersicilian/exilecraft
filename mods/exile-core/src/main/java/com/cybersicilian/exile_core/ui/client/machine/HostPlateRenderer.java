package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The renderer layer for plates on block entity hosts (#2588): another mod's machine (IE's coke oven and blast
 * furnaces) has no renderer of ours, so its plate, synced in {@code BlockEntityHost.PLATE}, is drawn here after the
 * block entities, with the same look as a formed machine's ({@link MachinePlate}).
 */
public final class HostPlateRenderer {
    private HostPlateRenderer() {}

    /** Client init. */
    static void install() { NeoForge.EVENT_BUS.addListener(HostPlateRenderer::render); }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Set<BlockEntity> plated = BlockPlates.plated();
        Minecraft mc = Minecraft.getInstance();
        if (plated.isEmpty() || mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drew = false;
        for (Iterator<BlockEntity> it = plated.iterator(); it.hasNext(); ) {
            BlockEntity be = it.next();
            Optional<MachinePlates.Plate> plate = be.isRemoved() || be.getLevel() != mc.level ? Optional.empty() : BlockPlates.of(be);
            if (plate.isEmpty()) {
                it.remove();   // gone, in another level, or its plate taken away: a new sync adds it again
                continue;
            }
            BlockPos at = be.getBlockPos();
            pose.pushPose();
            pose.translate(at.getX() - cam.x, at.getY() - cam.y, at.getZ() - cam.z);
            MachinePlate.draw(mc.level, at, plate.get(), pose, buffers);
            pose.popPose();
            drew = true;
        }
        if (drew) buffers.endBatch();
    }
}
