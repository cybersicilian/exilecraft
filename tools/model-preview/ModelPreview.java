import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.joml.Vector3f;

/**
 * Bakes entity models without a game client, poses them with their keyframe animations, and writes every quad as
 * world-space vertices with UVs, for raster.py to draw. A model qualifies if it extends HierarchicalModel, has a
 * public constructor taking its root ModelPart and a static createBodyLayer().
 *
 * <pre>java -cp CLASSPATH:. ModelPreview quads.txt LABEL=MODEL_CLASS[@ANIM_CLASS#FIELD@SECONDS][*SCALE] ...</pre>
 *
 * The pose matches a LivingEntityRenderer at yaw 0 (flip, 1.501 lift, then SCALE). Animation classes must not need
 * a bootstrapped game in their static initialiser.
 */
public final class ModelPreview {
    private static final class Collect implements VertexConsumer {
        final List<float[]> verts = new ArrayList<>();
        private float[] cur;

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            cur = new float[] {x, y, z, 0, 0};
            verts.add(cur);
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) {
            cur[3] = u;
            cur[4] = v;
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    public static void main(String[] args) throws Exception {
        try (PrintWriter out = new PrintWriter(new FileWriter(args[0]))) {
            for (int i = 1; i < args.length; i++) {
                String[] labelSpec = args[i].split("=", 2);
                String spec = labelSpec[1];
                float scale = 1.0F;
                if (spec.contains("*")) {
                    scale = Float.parseFloat(spec.substring(spec.indexOf('*') + 1));
                    spec = spec.substring(0, spec.indexOf('*'));
                }
                String[] parts = spec.split("@");
                Class<?> type = Class.forName(parts[0]);
                LayerDefinition layer = (LayerDefinition) type.getMethod("createBodyLayer").invoke(null);
                HierarchicalModel<?> model = (HierarchicalModel<?>) type.getConstructor(ModelPart.class)
                        .newInstance(layer.bakeRoot());
                model.root().getAllParts().forEach(ModelPart::resetPose);
                if (parts.length == 3) {
                    String[] field = parts[1].split("#");
                    AnimationDefinition anim = (AnimationDefinition) Class.forName(field[0]).getField(field[1]).get(null);
                    long millis = (long) (Float.parseFloat(parts[2]) * 1000.0F);
                    KeyframeAnimations.animate(model, anim, millis, 1.0F, new Vector3f());
                }
                PoseStack pose = new PoseStack();
                pose.scale(scale, scale, scale);
                pose.scale(-1.0F, -1.0F, 1.0F);
                pose.translate(0.0F, -1.501F, 0.0F);
                Collect quads = new Collect();
                model.root().render(pose, quads, 0xF000F0, 0, -1);
                out.println("# " + labelSpec[0] + " " + quads.verts.size() / 4);
                for (float[] v : quads.verts) {
                    out.printf(Locale.ROOT, "%.4f %.4f %.4f %.5f %.5f%n", v[0], v[1], v[2], v[3], v[4]);
                }
            }
        }
    }
}
