package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_core.vanity.dye.client.ShaderPacks;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.Cracks;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * A parted mob's damage, spreading across its model as it is hurt: cracks, and wounds on living tissue. The model's
 * damage map ({@code <texture>_cracks.png}, cut by {@code tools/textures/geo_cracks.py}) gives every damage texel the
 * damage it shows at, in its alpha; the model is drawn once more through it, each bone carrying its own damage
 * ({@link Cracks}: the body's by health, each zone's by its own hits) in its vertex alpha, and the shader keeps the
 * texels that damage has reached. As a level eases up the damage grows outward from where it starts, its newest
 * texels glinting.
 *
 * <p>The shader ({@code exile_frontier:rendertype_boss_cracks}) keeps vanilla's entity light, hurt flash and fog, lets
 * molten fissures glow, and glints fresh blood red. Under an Iris shader pack, which replaces core shaders and draws
 * vanilla's dragon dissolve without its alpha test (#2098), and without the shader, the map is drawn in steps instead
 * ({@link CrackSteps}: plain cutout sheets cut on the CPU, each bone through its own step), lit by the pack. The damage
 * geometry sits a hair proud of the skin, so it wins the depth test whichever pass draws first.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BossCracks {
    private BossCracks() {}

    private static final ResourceLocation SHADER = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID,
            "rendertype_boss_cracks");
    /** How far the cracks stand off the skin, in blocks. */
    private static final float PROUD = 0.004F;

    private static @Nullable ShaderInstance shader;
    private static final RenderStateShard.ShaderStateShard STATE = new RenderStateShard.ShaderStateShard(() -> shader);
    private static final Map<ResourceLocation, RenderType> TYPES = new HashMap<>();
    /** Each skin's crack map, or none when the model has no map. */
    private static final Map<ResourceLocation, @Nullable ResourceLocation> MAPS = new HashMap<>();

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), SHADER, DefaultVertexFormat.NEW_ENTITY),
                    s -> shader = s);
        } catch (IOException e) { // no shader: the damage draws in steps (CrackSteps)
            ExileFrontier.LOG.warn("Could not load the boss crack shader: {}", e.getMessage());
            shader = null;
        }
    }

    /** Forgets which skins have crack maps, and their steps, on a resource reload, as {@link HeatSheet} does (#2166). */
    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            MAPS.clear();
            CrackSteps.clear();
        });
    }

    /** The crack map beside {@code skin}, or null when the model has none. */
    static @Nullable ResourceLocation map(ResourceLocation skin) {
        return MAPS.computeIfAbsent(skin, s -> {
            ResourceLocation at = s.withPath(p -> p.replace(".png", "_cracks.png"));
            return Minecraft.getInstance().getResourceManager().getResource(at).isPresent() ? at : null;
        });
    }

    /** Whether the damage draws through its own shader: not under a shader pack, nor when the shader failed to load. */
    static boolean shaded() {
        return shader != null && !ShaderPacks.inUse();
    }

    static RenderType type(ResourceLocation map) {
        return TYPES.computeIfAbsent(map, m -> RenderType.create("exile_frontier_boss_cracks",
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
                RenderType.CompositeState.builder()
                        .setShaderState(STATE)
                        .setTextureState(new RenderStateShard.TextureStateShard(m, false, false))
                        .setTransparencyState(RenderStateShard.NO_TRANSPARENCY)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setLightmapState(RenderStateShard.LIGHTMAP)
                        .setOverlayState(RenderStateShard.OVERLAY)
                        .createCompositeState(true)));
    }

    /** White, with a damage's threshold in the alpha: a texel shows once its own alpha reaches it (never at 0). */
    static int colour(float damage) {
        int alpha = Mth.clamp(Math.round((1.0F - damage) * 255.0F), 1, 255);
        return alpha << 24 | 0xFFFFFF;
    }

    /** Draws a {@link Parted} mob's damage over its model; any other animatable draws none. */
    static final class Layer<T extends Entity & GeoAnimatable> extends GeoRenderLayer<T> {
        private final BossGeoRenderer<T> boss;

        Layer(BossGeoRenderer<T> renderer) {
            super(renderer);
            this.boss = renderer;
        }

        @Override
        public void render(PoseStack pose, T animatable, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
                VertexConsumer buffer, float partial, int light, int overlay) {
            if (!(animatable instanceof Parted parted) || animatable.isInvisible()) return;
            Cracks cracks = parted.cracks();
            ResourceLocation map = cracks.any() ? map(getTextureResource(animatable)) : null;
            if (map == null) return;
            if (!shaded()) {
                stepped(pose, animatable, model, buffers, map, cracks, partial, light, overlay);
                return;
            }
            RenderType crackType = type(map);
            boss.bonePass = (bone, inherited) -> {
                float zone = cracks.zone(bone.getName(), partial);
                return zone < 0 ? inherited : colour(zone);
            };
            try {
                getRenderer().reRender(model, pose, buffers, animatable, crackType,
                        new Proud(buffers.getBuffer(crackType), PROUD), partial, light, overlay, colour(cracks.body(partial)));
            } finally {
                boss.bonePass = null;
            }
        }

        /** The damage in {@link CrackSteps}: one pass for each step a bone has reached, the other bones clear in it. */
        private void stepped(PoseStack pose, T animatable, BakedGeoModel model, MultiBufferSource buffers,
                ResourceLocation map, Cracks cracks, float partial, int light, int overlay) {
            Map<GeoBone, Integer> steps = CrackSteps.steps(model, cracks, partial);
            for (int k = 1; k <= CrackSteps.LEVELS; k++) {
                if (!steps.containsValue(k)) continue;
                RenderType stepType = CrackSteps.type(map, k);
                if (stepType == null) return;
                int step = k;
                boss.bonePass = (bone, inherited) -> steps.getOrDefault(bone, 0) == step ? 0xFFFFFFFF : 0x00FFFFFF;
                try {
                    getRenderer().reRender(model, pose, buffers, animatable, stepType,
                            new Proud(buffers.getBuffer(stepType), PROUD), partial, light, overlay, 0xFFFFFFFF);
                } finally {
                    boss.bonePass = null;
                }
            }
        }
    }

    /** Passes vertices on, each moved {@code by} blocks along its normal (the cracks {@link #PROUD}, {@link HeatSheet}). */
    record Proud(VertexConsumer out, float by) implements VertexConsumer {
        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                float nx, float ny, float nz) {
            float n = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            float k = n > 1.0E-6F ? by / n : 0.0F;
            out.addVertex(x + nx * k, y + ny * k, z + nz * k, color, u, v, overlay, light, nx, ny, nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            out.setColor(r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }
    }
}
