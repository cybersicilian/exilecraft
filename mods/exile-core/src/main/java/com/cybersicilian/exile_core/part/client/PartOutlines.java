package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.Turned;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Pointing at a block's part outlines the part, as vanilla outlines a block: you see what a use would do it to. */
public final class PartOutlines {
    private PartOutlines() {}

    public static void init() { NeoForge.EVENT_BUS.addListener(PartOutlines::draw); }

    private static void draw(RenderHighlightEvent.Block e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockPos pos = e.getTarget().getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        Part.at(state, pos, e.getTarget().getLocation()).ifPresent(part -> {
            Vec3 eye = e.getCamera().getPosition();
            AABB box = Turned.box(part.box(), Turned.facing(state)).inflate(0.002).move(pos.getX() - eye.x, pos.getY() - eye.y, pos.getZ() - eye.z);
            LevelRenderer.renderLineBox(e.getPoseStack(), e.getMultiBufferSource().getBuffer(RenderType.lines()), box, 0, 0, 0, 0.5f);
            e.setCanceled(true);
        });
    }
}
