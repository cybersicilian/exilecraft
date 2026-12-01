package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.look.Wearer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a {@link Wearer} on the player model: body texture as the base, then the outfit, then hair tinted by its
 * colour, then the village accent, then anything carried on the back. Female looks use the slim (Alex) arms. A finished skin replaces the
 * layers. Register it for any entity type whose class is a Mob implementing Wearer.
 */
public class FolkRenderer<T extends Mob & Wearer> extends HumanoidMobRenderer<T, PlayerModel<T>> {
    private static final ResourceLocation FALLBACK = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    private final PlayerModel<T> wide;
    private final PlayerModel<T> slim;

    public FolkRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        wide = model;
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        addLayer(new LookLayer<>(this, Part.OUTFIT));
        addLayer(new LookLayer<>(this, Part.HAIR));
        addLayer(new LookLayer<>(this, Part.ACCENT));
        addLayer(new BackLayer<>(this, context.getItemRenderer()));
    }

    /**
     * The person's look. Asked four times a frame per person (texture and three layers) and the same until their trade
     * or town changes, so the last answer is kept per entity and checked against the inputs it was picked from.
     */
    static Looks.Look look(Wearer e) {
        Looks looks = LooksLoader.current();
        UUID seed = e.lookSeed();
        String outfit = e.outfit(), village = e.village();
        Picked last = PICKED.get(e);
        if (last != null && last.looks == looks && last.seed.equals(seed) && Objects.equals(last.outfit, outfit)
                && Objects.equals(last.village, village)) {
            return last.look;
        }
        Looks.Look look = looks.pick(seed, outfit, village);
        PICKED.put(e, new Picked(looks, seed, outfit, village, look));
        return look;
    }

    /** One entity's last look and what it was picked from; weak keys, so unloaded people are dropped. */
    private record Picked(Looks looks, UUID seed, String outfit, String village, Looks.Look look) {}

    private static final Map<Wearer, Picked> PICKED = new WeakHashMap<>();

    static boolean slim(Wearer e) {
        return e.skin().isPresent() ? e.slimSkin() : Looks.female(e.lookSeed());
    }

    @Override
    public void render(T entity, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        model = slim(entity) ? slim : wide;
        super.render(entity, yaw, partialTicks, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return entity.skin().orElseGet(() -> look(entity).body().map(LooksLoader::id).orElse(FALLBACK));
    }

    /** The layers over the body, in drawing order: a village accent (a headscarf, a straw hat) goes over the hair. */
    enum Part { OUTFIT, HAIR, ACCENT }

    /** One {@link Part} of the look over the body; hair is tinted. */
    static final class LookLayer<T extends Mob & Wearer> extends RenderLayer<T, PlayerModel<T>> {
        private final Part part;

        LookLayer(RenderLayerParent<T, PlayerModel<T>> parent, Part part) {
            super(parent);
            this.part = part;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
                           float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            if (entity.isInvisible() || entity.skin().isPresent()) return;
            Looks.Look look = look(entity);
            Optional<String> texture = switch (part) {
                case OUTFIT -> look.outfit();
                case HAIR -> look.hair();
                case ACCENT -> look.accent();
            };
            if (texture.isEmpty()) return;
            int colour = part == Part.HAIR ? 0xFF000000 | look.hairColour() : -1;
            renderColoredCutoutModel(getParentModel(), LooksLoader.id(texture.get()), pose, buffers, light, entity, colour);
        }
    }

    /** A pack, barrel or bundle carried between the shoulders. */
    static final class BackLayer<T extends Mob & Wearer> extends RenderLayer<T, PlayerModel<T>> {
        private final ItemRenderer items;

        BackLayer(RenderLayerParent<T, PlayerModel<T>> parent, ItemRenderer items) {
            super(parent);
            this.items = items;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
                           float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            ItemStack stack = entity.backItem();
            if (stack.isEmpty() || entity.isInvisible() || entity.isSleeping()) return;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            // Model space: y points down, the back faces +z. Sit the pack just behind the shoulders.
            pose.translate(0.0F, 0.38F, 0.36F);
            pose.mulPose(Axis.XP.rotationDegrees(180.0F));
            pose.scale(0.62F, 0.62F, 0.62F);
            items.renderStatic(entity, stack, ItemDisplayContext.FIXED, false, pose, buffers, entity.level(), light,
                    OverlayTexture.NO_OVERLAY, entity.getId());
            pose.popPose();
        }
    }
}
