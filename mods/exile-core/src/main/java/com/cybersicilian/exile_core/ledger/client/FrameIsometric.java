package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerClient.blueprints;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;

import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.ints.Int2CharOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Full-colour, orthographic view. The camera turns independently of the pin and the current layer. */
final class FrameIsometric {
    private static final int MAX_MODELS = 4096;
    private static final float TILT = (float) Math.toDegrees(Math.asin(1 / Math.sqrt(3)));
    private record Cell(int x, int y, int z, BlockState state) {}
    private final List<Cell> cells = new ArrayList<>();
    private final int width, height, depth;
    private final int stride;

    FrameIsometric(FrameGuide f) {
        Map<Character, BlockState> states = new HashMap<>();
        boolean personal = blueprints != null && blueprints.personal(f.id());
        f.palette().forEach((key, material) -> {
            BlockState state = personal ? blueprints.state(f.id(), key) : null;
            var id = ResourceLocation.tryParse(material.chosen());
            if (state == null && id != null) state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            if (state != null && !state.isAir()) states.put(key, state);
        });

        // Keep sparse buildings at full detail. For dense builds only, group neighbouring cells
        // until we can bound both the retained model count and the work on every rendered frame.
        var samples = new Int2CharOpenHashMap();
        int step = 1;
        while (true) {
            samples.clear();
            int columns = Math.ceilDiv(f.width(), step), rows = Math.ceilDiv(f.depth(), step);
            scan: for (int y = 0; y < f.height(); y++) {
                for (int z = 0; z < f.depth(); z++) {
                    String row = f.layers().get(y).get(z);
                    int base = (y / step * rows + z / step) * columns;
                    for (int x = 0; x < row.length(); x++) {
                        char key = row.charAt(x);
                        if (key == ' ' || !states.containsKey(key)) continue;
                        samples.put(base + x / step, key);
                        if (samples.size() > MAX_MODELS) break scan;
                    }
                }
            }
            if (samples.size() <= MAX_MODELS) break;
            step *= 2;
        }
        width = f.width();
        height = f.height();
        depth = f.depth();
        stride = step;
        int columns = Math.ceilDiv(width, step), rows = Math.ceilDiv(depth, step);
        for (var entry : samples.int2CharEntrySet()) {
            int n = entry.getIntKey();
            cells.add(new Cell(n % columns * step, n / columns / rows * step, n / columns % rows * step,
                    states.get(entry.getCharValue())));
        }
    }

    boolean simplified() { return stride > 1; }

    void draw(LedgerCtx c, int top, int bottom, int turn) {
        int h = bottom - top;
        if (cells.isEmpty() || h < 15) {
            c.text(tr("frames.no_model"), c.rx(), top, LedgerScreen.FADED);
            return;
        }
        float across = (width + depth) / (float) Math.sqrt(2);
        float high = (width + depth + 2 * height) / (float) Math.sqrt(6);
        float scale = Math.min(38, Math.min((w() - 12) / across, (h - 10) / high));
        var g = c.g();
        g.flush();
        var pose = g.pose();
        pose.pushPose();
        try {
            pose.translate(c.rx() + w() / 2f, top + h / 2f, 220);
            pose.scale(scale, -scale, scale);
            pose.mulPose(Axis.XP.rotationDegrees(TILT));
            pose.mulPose(Axis.YP.rotationDegrees(-45 + turn * 90));
            pose.translate(-width / 2f, -height / 2f, -depth / 2f);
            Lighting.setupFor3DItems();
            for (Cell cell : cells) {
                pose.pushPose();
                pose.translate(cell.x, cell.y, cell.z);
                if (stride > 1) pose.scale(Math.min(stride, width - cell.x), Math.min(stride, height - cell.y),
                        Math.min(stride, depth - cell.z));
                RoomSketch.block(cell.state, pose, g.bufferSource());
                pose.popPose();
            }
            g.flush();
        } finally {
            pose.popPose();
        }
    }
}
