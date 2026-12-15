package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_core.character.client.LookKitLoader;
import com.cybersicilian.exile_core.character.client.SpeciesBody;
import com.cybersicilian.exile_core.forms.client.VampireLook;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a {@link Wearer} as players' own characters are drawn (docs/characters.md): their look from Exile Core's look
 * kit baked into one texture ({@link LookBaker}), then what stands off the body ({@link FolkLayer}: hair, beards, hats,
 * and within {@link #NEAR} blocks the overlays at their thickness), then anything carried on the back. Slender people
 * have the slim (Alex) arms. Register {@link #of} for any entity type whose class is a Mob implementing Wearer; a mob
 * that can't (vanilla's own) says who it is drawn as, as {@link ZombieFolkRenderer} does.
 *
 * <p>The look used to be three cutout layers drawn over the body on the same geometry, which relied on draw order:
 * with ImmediatelyFast's batching the translucent body was drawn last, over its own clothes and hair, and every
 * townsperson and traveller showed bare.
 */
public class FolkRenderer<T extends Mob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
    private static final ResourceLocation FALLBACK = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    /** Blocks within which overlays are drawn at their thickness; further off they are the model's own flat ones. */
    private static final double NEAR = 16;
    private final PlayerModel<T> wide;
    private final PlayerModel<T> slim;

    private final Function<T, ? extends Wearer> wearers;

    /** Draws mobs that are {@link Wearer}s themselves. */
    public static <E extends Mob & Wearer> FolkRenderer<E> of(EntityRendererProvider.Context context) {
        return new FolkRenderer<>(context, e -> e);
    }

    protected FolkRenderer(EntityRendererProvider.Context context, Function<T, ? extends Wearer> wearers) {
        this(context, wearers, com.cybersicilian.exile_core.anim.client.WorkingModel::new);   // folk play work beats (#2884)
    }

    /** {@code models} makes the body, wide and slim. */
    protected FolkRenderer(EntityRendererProvider.Context context, Function<T, ? extends Wearer> wearers,
                           BiFunction<ModelPart, Boolean, PlayerModel<T>> models) {
        super(context, models.apply(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wearers = wearers;
        wide = model;
        slim = models.apply(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        addLayer(new FolkLayer<>(this));
        addLayer(new BackLayer<>(this, context.getItemRenderer()));
    }

    /**
     * A person's look as drawn: its texture layers, its parts' shapes, those and its garments' as one list to cut each
     * other by (LookKit.around), and its build: the species' own times its physique.
     */
    record Dressed(LookKit kit, Looks looks, Looks.Who who, String affliction, Looks.Look look, Layers layers,
                   List<LookKit.Worn> shapes, List<LookKit.Worn> worn, Build build) {}

    /**
     * The person's look. Asked every frame and the same until their trade or town changes, so the last answer is kept
     * per entity and checked against the inputs it was picked from.
     */
    Dressed dressed(T e) {
        if (e == drawing && drawingLook != null) return drawingLook;   // asked 3-5 times while one person is drawn
        Wearer w = wearer(e);
        LookKit kit = LookKitLoader.current();
        Looks looks = LooksLoader.current();
        Looks.Who who = new Looks.Who(w.lookSeed(), w.slender(), e.isBaby(), w.species(), w.person(), w.outfit(), w.village());
        Dressed last = dressed.get(e);
        String affliction = w.affliction();
        if (last != null && last.kit == kit && last.looks == looks && last.who.equals(who) && last.affliction.equals(affliction)) return last;
        Looks.Look look = look(looks.pick(kit, who));
        boolean vampire = Wearer.VAMPIRE.equals(affliction);   // drawn as a vampire player is (#3059)
        if (vampire) look = new Looks.Look(VampireLook.pale(kit, look.body()), look.wears());
        List<LookKit.Worn> shapes = kit.shapes(look.body());
        List<LookKit.Worn> worn = Stream.concat(shapes.stream(), look.wears().stream().map(g -> LookKit.garment(g.shape()))).toList();
        Layers layers = kit.layers(look.body()).orElseGet(() -> new Layers("", List.of()));
        if (vampire && !layers.base().isEmpty()) layers = VampireLook.marked(kit, layers);
        Dressed now = new Dressed(kit, looks, who, affliction, look, layers, shapes, worn, kit.build(w.species(), look.body()));
        dressed.put(e, now);
        return now;
    }

    /** Weak keys, so unloaded people are dropped. */
    private final Map<T, Dressed> dressed = new WeakHashMap<>();

    /**
     * The person being drawn and their look, worked out once for the draw: the renderer, its render type, the texture and
     * each layer (twice for a child) all ask, and each ask built a fresh {@code Looks.Who} (FPS pass, #1880).
     */
    private T drawing;
    private Dressed drawingLook;

    @Override
    public void render(T entity, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        model = wearer(entity).slender() ? slim : wide;
        boolean flat = !near(entity);
        model.hat.visible = flat;
        model.jacket.visible = flat;
        model.rightSleeve.visible = flat;
        model.leftSleeve.visible = flat;
        model.rightPants.visible = flat;
        model.leftPants.visible = flat;
        model.rightLeg.visible = true;   // the last person drawn may have stood on a tail (Legless hides the legs)
        model.leftLeg.visible = true;
        drawing = null;
        Dressed look = dressed(entity);
        drawing = entity;
        drawingLook = look;
        try {
            // the body mixin shapes the model to this build, and hides the legs under a tail, while it is drawn
            SpeciesBody.drawing(entity, look.build(), look.shapes(), () -> super.render(entity, yaw, partialTicks, pose, buffers, light));
        } finally {
            drawing = null;
            drawingLook = null;
        }
    }

    /** Distance past which garment overlays and small 3D shapes are skipped (#1880). */
    private static final double FAR = 32;

    /** Whether someone is near enough that their overlays are drawn thick. */
    boolean near(T entity) {
        return entityRenderDispatcher.distanceToSqr(entity) < NEAR * NEAR;
    }

    /** Whether someone is far enough that 3D garment/shape layers are skipped in favour of the baked body texture (#1880). */
    boolean far(T entity) {
        return entityRenderDispatcher.distanceToSqr(entity) >= FAR * FAR;
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        ResourceLocation tex = LookBaker.textureBudgeted(dressed(entity).layers(), FALLBACK);
        return tex != null ? tex : FALLBACK;
    }

    Wearer wearer(T entity) {
        return wearers.apply(entity);
    }

    /** The look drawn for the one cast. */
    protected Looks.Look look(Looks.Look cast) {
        return cast;
    }

    /** How what stands off the body is drawn. */
    protected RenderType wornType(T entity, ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    /**
     * A visible body is drawn as what stands off it is ({@link #wornType}), so the body and its thick overlays are one
     * render type and one draw, not two, and the body isn't sorted as translucent every frame (Exilecraft FPS pass,
     * 2 Dec). The baked look is opaque ({@link LookBaker}), so the cutout draws it as vanilla's translucent type did.
     * Invisible, see-through and glowing bodies keep vanilla's types.
     */
    @Override
    protected RenderType getRenderType(T entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible && !translucent) return wornType(entity, getTextureLocation(entity));
        return super.getRenderType(entity, bodyVisible, translucent, glowing);
    }

    /** A pack, barrel or bundle carried between the shoulders. */
    static final class BackLayer<T extends Mob> extends RenderLayer<T, PlayerModel<T>> {
        private final ItemRenderer items;

        private final FolkRenderer<T> renderer;

        BackLayer(FolkRenderer<T> parent, ItemRenderer items) {
            super(parent);
            renderer = parent;
            this.items = items;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
                           float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            ItemStack stack = renderer.wearer(entity).backItem();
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
