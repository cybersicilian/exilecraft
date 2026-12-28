package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerClient.blueprints;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;

import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Full-colour, orthographic view. The camera turns independently of the pin and the current layer. */
final class FrameIsometric {
    final BlueprintCamera camera;
    private final BlueprintSlices slices;
    private final Map<Character, BlockState> states = new HashMap<>();
    private final int width, height, depth;
    private List<BlueprintSlices.Cell> cells;
    private int ceiling;

    FrameIsometric(FrameGuide f) {
        boolean personal = blueprints != null && blueprints.personal(f.id());
        f.palette().forEach((key, material) -> {
            BlockState state = personal ? blueprints.state(f.id(), key) : null;
            var id = ResourceLocation.tryParse(material.chosen());
            if (state == null && id != null) state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            if (state != null && !state.isAir()) states.put(key, state);
        });

        width = f.width();
        height = f.height();
        depth = f.depth();
        camera = new BlueprintCamera(height);
        slices = new BlueprintSlices(f.layers(), states.keySet());
    }

    boolean simplified() { return slices.simplified(); }

    void draw(LedgerCtx c, int top, int bottom) {
        int h = bottom - top;
        if (ceiling != camera.visible()) {
            ceiling = camera.visible();
            cells = slices.below(ceiling);
        }
        if (cells.isEmpty() || h < 15) {
            c.text(tr("frames.no_model"), c.rx(), top, LedgerScreen.FADED);
            return;
        }
        // A fixed envelope keeps the floor steady when the roof disappears or the camera turns.
        float span = (float) Math.hypot(width, depth);
        float diagonal = (float) Math.hypot(span, height);
        float scale = camera.zoom() * Math.min(38, Math.min((w() - 12) / span, (h - 10) / diagonal));
        var g = c.g();
        var pose = g.pose();
        var page = pose.last().pose();
        g.flush();
        g.enableScissor(Math.round(page.m30() + c.rx() * page.m00()), Math.round(page.m31() + top * page.m11()),
                Math.round(page.m30() + (c.rx() + w()) * page.m00()), Math.round(page.m31() + bottom * page.m11()));
        pose.pushPose();
        try {
            pose.translate(camera.centerX(), camera.centerY(), 220);
            // Keep the model between the page and tooltips even at maximum zoom.
            pose.scale(scale, -scale, Math.min(scale, 360f / diagonal));
            pose.mulPose(Axis.XP.rotationDegrees(camera.tilt()));
            pose.mulPose(Axis.YP.rotationDegrees(camera.yaw()));
            pose.translate(-width / 2f, -height / 2f, -depth / 2f);
            Lighting.setupFor3DItems();
            for (var cell : cells) {
                pose.pushPose();
                pose.translate(cell.x(), cell.y(), cell.z());
                if (simplified()) pose.scale(cell.width(), cell.height(), cell.depth());
                RoomSketch.block(states.get(cell.symbol()), pose, g.bufferSource());
                pose.popPose();
            }
            g.flush();
        } finally {
            pose.popPose();
            g.disableScissor();
        }
    }
}
