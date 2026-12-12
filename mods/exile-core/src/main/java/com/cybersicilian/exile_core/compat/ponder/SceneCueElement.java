package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.client.CueRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.AnimatedSceneElementBase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;

/**
 * One world cue ({@link Cue.Show}) in a Ponder scene, drawn by the world's own {@link CueRenderer#draw}: it pops in over
 * its spot, rises a little, faces the viewer however the scene is turned, and shrinks away when its life is up, timed
 * as in play. It counts its life in scene ticks, so it pauses and rewinds with the scene.
 */
final class SceneCueElement extends AnimatedSceneElementBase {
    private final Cue.Show show;
    private final int life;
    private int born = -1;

    SceneCueElement(Cue.Show show) {
        this.show = show;
        long ms = show.kind() == Cue.GLANCE ? CueRenderer.GLANCE_MS : show.named() ? CueRenderer.NAMED_MS : CueRenderer.WANT_MS;
        this.life = (int) (ms / 50);
    }

    /** Starts its clock at the scene's present tick (called by the instruction that adds it). */
    SceneCueElement bornAt(int tick) {
        born = tick;
        return this;
    }

    @Override
    protected void renderLast(PonderLevel world, MultiBufferSource buffers, GuiGraphics graphics, float fade, float pt) {
        PonderScene scene = world.scene;
        if (scene == null || born < 0) return;
        float t = scene.getCurrentTime() - born + pt;
        if (t < 0 || t > life) return;
        long age = (long) (t * 50), left = (long) ((life - t) * 50);
        float scale = age < CueRenderer.POP_MS ? age / (float) CueRenderer.POP_MS
                : left < CueRenderer.POP_MS * 2 ? left / (CueRenderer.POP_MS * 2f) : 1f;
        scale = Mth.clamp(scale, 0f, 1f) * fade;
        float rise = Math.min(1f, age / 500f) * 0.15f;
        float needle = show.kind() == Cue.GLANCE ? show.value() * Math.min(1f, age / 330f) : show.value();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(show.at().x, show.at().y + 0.75 + rise, show.at().z);
        // undo the scene's turn (it applies X, then Y), so the cue faces the viewer as it faces the camera in play
        PonderScene.SceneTransform turn = scene.getTransform();
        pose.mulPose(Axis.YP.rotationDegrees(-turn.yRotation.getValue(pt)));
        pose.mulPose(Axis.XP.rotationDegrees(-turn.xRotation.getValue(pt)));
        pose.scale(scale, scale, scale);
        CueRenderer.draw(pose, buffers, Minecraft.getInstance(), show, age, needle);
        pose.popPose();
    }
}
