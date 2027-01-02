package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Extrude each moving section once from the live item atlas, including the edges exposed by opening it. */
public record ToolParts(ToolJoint joint, float angle) {
    private record Layer(ToolJoint joint, TextureAtlasSprite sprite, int tint) {}
    private record Part(Leaf leaf, List<BakedQuad> faces) {}
    private static final LinkedHashMap<Layer, List<Part>> CACHE = new LinkedHashMap<>(32, .75f, true);

    static void clear() {
        CACHE.clear();
    }

    /** A false result leaves unfamiliar geometry to its own renderer. Never replace only half a pass. */
    public boolean draw(ItemRenderer renderer, BakedModel model, ItemStack stack, int light, int overlay,
                        PoseStack pose, VertexConsumer buffer) {
        if (angle == 0) return false;
        List<Layer> layers = new ArrayList<>(3);
        for (BakedQuad face : model.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)) {
            if (face.getDirection() != Direction.SOUTH) continue;
            var sprite = face.getSprite();
            var pixels = sprite.contents();
            if (pixels.width() != 16 || pixels.height() != 16) return false;
            String path = pixels.name().getPath();
            if (joint == ToolJoint.CUTTERS && !path.contains("/wire_cutters/")) return false;
            Layer layer = new Layer(joint, sprite, face.getTintIndex());
            if (!layers.contains(layer)) layers.add(layer);
        }
        if (layers.isEmpty()) return false;
        for (Layer layer : layers) {
            var parts = CACHE.computeIfAbsent(layer, ToolParts::bake);
            if (CACHE.size() > 64) CACHE.pollFirstEntry();
            for (Part part : parts) {
                pose.pushPose();
                try {
                    float x = joint.x / 16, y = 1 - joint.y / 16;
                    pose.translate(x, y, part.leaf.depth * Math.abs(angle) / (16 * joint.travel));
                    pose.mulPose(Axis.ZP.rotationDegrees(part.leaf.turn * angle));
                    pose.translate(-x, -y, 0);
                    renderer.renderQuadList(pose, buffer, part.faces, stack, light, overlay);
                } finally {
                    pose.popPose();
                }
            }
        }
        return true;
    }

    private static List<Part> bake(Layer layer) {
        var pixels = layer.sprite.contents();
        Leaf[][] grid = new Leaf[18][18]; // transparent border for edge tests
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (!pixels.isTransparent(0, x, y))
                grid[y + 1][x + 1] = layer.joint.leaf(x, y, pixels.name().getPath());
        }
        Map<Leaf, List<BakedQuad>> mesh = new EnumMap<>(Leaf.class);
        for (int y = 1; y <= 16; y++) for (int x = 1; x <= 16; x++) {
            Leaf leaf = grid[y][x];
            if (leaf == null) continue;
            var faces = mesh.computeIfAbsent(leaf, key -> new ArrayList<>());
            if (grid[y][x - 1] != leaf) {
                int end = x;
                while (grid[y][end + 1] == leaf) end++;
                faces.add(face(layer, x - 1, y - 1, end, Direction.NORTH));
                faces.add(face(layer, x - 1, y - 1, end, Direction.SOUTH));
                faces.add(face(layer, x - 1, y - 1, x, Direction.WEST));
            }
            if (grid[y][x + 1] != leaf) faces.add(face(layer, x - 1, y - 1, x, Direction.EAST));
            if (grid[y - 1][x] != leaf) faces.add(face(layer, x - 1, y - 1, x, Direction.UP));
            if (grid[y + 1][x] != leaf) faces.add(face(layer, x - 1, y - 1, x, Direction.DOWN));
        }
        return mesh.entrySet().stream().map(e -> new Part(e.getKey(), List.copyOf(e.getValue()))).toList();
    }

    private static BakedQuad face(Layer layer, int x, int y, int end, Direction dir) {
        int[] data = new int[4 * IQuadTransformer.STRIDE];
        FaceInfo winding = FaceInfo.fromFacing(dir);
        for (int i = 0; i < 4; i++) {
            var corner = winding.getVertexInfo(i);
            boolean right = corner.xFace == FaceInfo.Constants.MAX_X;
            boolean top = corner.yFace == FaceInfo.Constants.MAX_Y;
            boolean front = corner.zFace == FaceInfo.Constants.MAX_Z;
            int offset = i * IQuadTransformer.STRIDE;
            int pos = offset + IQuadTransformer.POSITION;
            data[pos] = Float.floatToRawIntBits((right ? end : x) / 16f);
            data[pos + 1] = Float.floatToRawIntBits((top ? 16 - y : 15 - y) / 16f);
            data[pos + 2] = Float.floatToRawIntBits((front ? 8.5f : 7.5f) / 16f);
            data[offset + IQuadTransformer.COLOR] = -1;
            // Inset the UVs on each strip. Edge faces sample their own texel, never the neighbouring leaf.
            float u = dir.getStepX() != 0 ? x + .5f : right ? end - .01f : x + .01f;
            float v = dir.getStepY() != 0 ? y + .5f : top ? y + .01f : y + .99f;
            int uv = offset + IQuadTransformer.UV0;
            data[uv] = Float.floatToRawIntBits(layer.sprite.getU(u / 16));
            data[uv + 1] = Float.floatToRawIntBits(layer.sprite.getV(v / 16));
        }
        return new BakedQuad(data, layer.tint, dir, layer.sprite, true);
    }
}
