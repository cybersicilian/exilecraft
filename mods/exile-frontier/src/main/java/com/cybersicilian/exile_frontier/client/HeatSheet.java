package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Metal that heats (#2082): a model's heat sheet ({@code <texture>_heat.png}, the {@code heat} finish of
 * {@code tools/textures/skin.py}) drawn full bright over its intact skin, each bone as strongly as its model's
 * {@link BossGeoRenderer.GlowStrength} says, so the Foundry Keeper's iron is grey when cold, warms from its edges and
 * glows whole at white heat. Only a GlowStrength model draws its sheet: one that is none has no heat to read, and drawn
 * at full its iron would stand white-hot through the whole fight (#2166), so a boss baked with the {@code heat} finish
 * shows its heat only once its model says how hot it is.
 *
 * <p>Not the glowmask: GeckoLib's glow layer cuts every glowmask texel out of the skin and draws it from the skin's
 * own colour, so the Keeper's iron, once painted on its glowmask, was drawn only by the glow layer, faded to nothing
 * when cold: its body went unseen. The sheet stands a hair proud of the skin, under the cracks ({@code BossCracks}),
 * so it draws over the skin whichever pass draws first, and the cracks over it.
 *
 * <p>Which skins have a sheet is cached, and the cache is cleared on every resource reload (F3+T, a resource pack
 * switched), so a sheet baked or removed while the game runs is seen (#2166).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HeatSheet {
    private HeatSheet() {}

    /** How far the sheet stands off the skin, in blocks: under the cracks, which stand twice as far. */
    private static final float PROUD = 0.002F;
    /** Each skin's heat sheet, or empty when the model has none. */
    private static final Map<ResourceLocation, Optional<ResourceLocation>> SHEETS = new HashMap<>();

    private static final Map<ResourceLocation, Boolean> GLOW = new HashMap<>();

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            SHEETS.clear();
            GLOW.clear();
        });
    }

    /** Skip only known blank generated masks. GeckoLib still owns metadata and missing-file handling. */
    static boolean hasGlow(ResourceLocation skin) {
        return GLOW.computeIfAbsent(skin, s -> {
            var mask = s.withPath(path -> path.replace(".png", "_glowmask.png"));
            var resource = Minecraft.getInstance().getResourceManager().getResource(mask);
            if (resource.isEmpty()) return true;
            try (var in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        if (image.getPixelRGBA(x, y) >>> 24 != 0) return true;
                    }
                }
                return false;
            } catch (IOException | RuntimeException unreadable) {
                return true;
            }
        });
    }

    /** The heat sheet beside {@code skin}, or null when the model has none. */
    static @Nullable ResourceLocation sheet(ResourceLocation skin) {
        return SHEETS.computeIfAbsent(skin, s -> {
            ResourceLocation at = s.withPath(p -> p.replace(".png", "_heat.png"));
            return Minecraft.getInstance().getResourceManager().getResource(at).map(r -> at);
        }).orElse(null);
    }

    /** Draws a boss's heat sheet over its model; a model with no sheet draws nothing. */
    static final class Layer<T extends Entity & GeoAnimatable> extends GeoRenderLayer<T> {
        private final BossGeoRenderer<T> boss;

        Layer(BossGeoRenderer<T> renderer) {
            super(renderer);
            this.boss = renderer;
        }

        @Override
        public void render(PoseStack pose, T animatable, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
                VertexConsumer buffer, float partial, int light, int overlay) {
            if (animatable.isInvisible() || !(getGeoModel() instanceof BossGeoRenderer.GlowStrength strength)) return;
            ResourceLocation sheet = sheet(getTextureResource(animatable));
            if (sheet == null) return;
            RenderType heat = RenderType.entityTranslucentEmissive(sheet);
            boss.bonePass = BossGeoRenderer.glowing(strength);
            try {
                getRenderer().reRender(model, pose, buffers, animatable, heat,
                        new BossCracks.Proud(buffers.getBuffer(heat), PROUD), partial, LightTexture.FULL_BRIGHT, overlay,
                        0xFFFFFFFF);
            } finally {
                boss.bonePass = null;
            }
        }
    }
}
