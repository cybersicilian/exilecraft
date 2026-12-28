package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/**
 * What a formed machine holds, drawn over its model or frame (#2374): a curing chamber's cuts on their chains, a
 * kiln's glow. One per definition id, registered on the client during setup by the mod that owns the machine;
 * {@link FormedMasterRenderer} calls it after drawing the machine, with the pose at the controller cell.
 */
public final class FormedDressings {
    /** Draws what the machine holds; the pose is at the controller cell's corner, world axes (not turned). */
    @FunctionalInterface
    public interface Dressing {
        default AABB bounds(FormedMasterBlockEntity be, AABB box) { return box; }
        void draw(FormedMasterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay);
    }

    private static final Map<ResourceLocation, Dressing> BY_DEFINITION = new ConcurrentHashMap<>();

    private FormedDressings() {}

    public static void register(ResourceLocation definition, Dressing dressing) { BY_DEFINITION.put(definition, dressing); }

    static AABB bounds(FormedMasterBlockEntity be) {
        Dressing d = BY_DEFINITION.get(be.definition());
        return d == null ? be.renderBox() : d.bounds(be,be.renderBox());
    }

    static void draw(FormedMasterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Dressing d = BY_DEFINITION.get(be.definition());
        if (d != null) d.draw(be, partial, pose, buffers, light, overlay);
    }
}
