package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The renderer layer for plates on block entity hosts (#2588): another mod's machine (IE's coke oven and blast
 * furnaces) has no renderer of ours, so its plate, synced in {@code BlockEntityHost.PLATE}, is drawn here after the
 * block entities, with the same look as a formed machine's ({@link MachinePlate}). The single-block hosts' slates and
 * plates (#2589: benches, the Cook's Table, the lab, the smithy) come the same way, and the plates of hosts with no
 * block entity (the carpenter's shop) from their chunks ({@code BlockEntityHost.CELLS}).
 */
public final class HostPlateRenderer {
    private HostPlateRenderer() {}

    /** Client init. */
    static void install() { NeoForge.EVENT_BUS.addListener(HostPlateRenderer::render); }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Set<BlockEntity> plated = BlockPlates.plated();
        Minecraft mc = Minecraft.getInstance();
        Set<LevelChunk> chunks = BlockPlates.platedChunks();
        if ((plated.isEmpty() && chunks.isEmpty()) || mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drew = cells(mc, chunks, cam, pose, buffers);   // true only when a seen plate was drawn: no empty flush
        for (Iterator<BlockEntity> it = plated.iterator(); it.hasNext(); ) {
            BlockEntity be = it.next();
            Optional<MachinePlates.Plate> plate = be.isRemoved() || be.getLevel() != mc.level ? Optional.empty() : BlockPlates.of(be);
            if (plate.isEmpty()) {
                it.remove();   // gone, in another level, or its plate taken away: a new sync adds it again
                continue;
            }
            BlockPos at = be.getBlockPos();
            if (!MachinePlate.seen(at, plate.get())) continue;   // far off or F1: no pose, no flush (#3089)
            pose.pushPose();
            pose.translate(at.getX() - cam.x, at.getY() - cam.y, at.getZ() - cam.z);
            MachinePlate.draw(mc.level, at, plate.get(), pose, buffers);
            pose.popPose();
            drew = true;
        }
        if (drew) buffers.endBatch();
    }

    /** The plates of hosts on blocks with no block entity (#2589), kept in their chunks; drops chunks gone or bare. */
    private static boolean cells(Minecraft mc, Set<LevelChunk> chunks, Vec3 cam, PoseStack pose, MultiBufferSource buffers) {
        boolean drew = false;
        for (Iterator<LevelChunk> it = chunks.iterator(); it.hasNext(); ) {
            LevelChunk chunk = it.next();
            Map<BlockPos, MachinePlates.Plate> plates = chunk.getLevel() != mc.level
                    || mc.level.getChunkSource().getChunk(chunk.getPos().x, chunk.getPos().z, false) != chunk ? Map.of() : BlockPlates.of(chunk);
            if (plates.isEmpty()) {
                it.remove();   // unloaded, in another level, or every plate taken away: a new sync adds it again
                continue;
            }
            for (Map.Entry<BlockPos, MachinePlates.Plate> p : plates.entrySet()) {
                BlockPos at = p.getKey();
                if (!MachinePlate.seen(at, p.getValue())) continue;   // far off or F1: no pose, no flush (#3089)
                if (mc.level.getBlockState(at).isAir()) continue;   // its block went with no break event (a blast)
                pose.pushPose();
                pose.translate(at.getX() - cam.x, at.getY() - cam.y, at.getZ() - cam.z);
                MachinePlate.draw(mc.level, at, p.getValue(), pose, buffers);
                pose.popPose();
                drew = true;
            }
        }
        return drew;
    }
}
