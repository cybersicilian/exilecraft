package io.github.stainlessstasis.manifold.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;

public final class ModelBoundsUtil {
    private static final Map<ModelPart, Vec3> CACHE = new IdentityHashMap<>();

    private ModelBoundsUtil() {}

    public static Vec3 getOrComputeHorizontalCenter(ModelPart root) {
        return CACHE.computeIfAbsent(root, ModelBoundsUtil::computeHorizontalCenter);
    }

    private static Vec3 computeHorizontalCenter(ModelPart root) {
        // minX, minZ, maxX, maxZ
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

        // 1.21.1 port: no ModelPart.getExtentsForGui here; visit every cube's corners in block units instead.
        org.joml.Vector3f corner = new org.joml.Vector3f();
        root.visit(new PoseStack(), (pose, path, index, cube) -> {
            for (int i = 0; i < 8; i++) {
                float x = ((i & 1) == 0 ? cube.minX : cube.maxX) / 16f;
                float y = ((i & 2) == 0 ? cube.minY : cube.maxY) / 16f;
                float z = ((i & 4) == 0 ? cube.minZ : cube.maxZ) / 16f;
                pose.pose().transformPosition(x, y, z, corner);
                bounds[0] = Math.min(bounds[0], corner.x());
                bounds[1] = Math.min(bounds[1], corner.z());
                bounds[2] = Math.max(bounds[2], corner.x());
                bounds[3] = Math.max(bounds[3], corner.z());
            }
        });

        if (bounds[0] > bounds[2]) {
            return Vec3.ZERO; // no visible geometry
        }

        float centerX = (bounds[0] + bounds[2]) / 2f;
        float centerZ = (bounds[1] + bounds[3]) / 2f;
        return new Vec3(centerX, 0, centerZ);
    }
}