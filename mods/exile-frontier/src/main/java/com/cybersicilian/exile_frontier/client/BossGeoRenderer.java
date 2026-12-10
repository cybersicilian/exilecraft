package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.parts.BodyTurn;
import com.cybersicilian.exile_frontier.boss.parts.Fall;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * How Frontier draws a GeckoLib boss or its parts: the model at the size it was built, its {@code *_glowmask.png}
 * full bright over it (molten seams, star glass), and see-through texels drawn see-through, so a storm glass shows
 * the storm inside. A boss dies by its own death clip, so vanilla's sideways topple and red death tint are left
 * out: it tints red only while hurt. A parted boss also shows its damage cracks ({@link BossCracks}), and a model that
 * is a {@link GlowStrength} sets each bone's glow (molten seams that breathe), and that of its heat sheet if it has
 * one ({@link HeatSheet}: iron that heats, drawn over the skin, never cut from it). A {@link BodyTurn} is drawn turned
 * (a climber on a wall or ceiling). A move cut short on its "action" controller eases into the next pose instead of
 * jumping ({@link CutBlendClient}). A parted mob that has lost legs leans toward that side, and rocks back as a part
 * breaks ({@link Limbs}); one fallen on its face is drawn lying as its hitboxes lie ({@link Gait}). A bone scaled to
 * nothing is not drawn at all ({@link #renderCubesOfBone}). Each boss brings only its {@link GeoModel} and shadow.
 */
public class BossGeoRenderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
    public BossGeoRenderer(EntityRendererProvider.Context context, GeoModel<T> model, float shadow) {
        super(context, model);
        this.shadowRadius = shadow;
        addRenderLayer(new BossCracks.Layer<>(this));
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            public void render(PoseStack pose, T animatable, BakedGeoModel baked, @Nullable RenderType type,
                    MultiBufferSource buffers, @Nullable VertexConsumer buffer, float partial, int light, int overlay) {
                if (!(getGeoModel() instanceof GlowStrength strength)) {
                    super.render(pose, animatable, baked, type, buffers, buffer, partial, light, overlay);
                    return;
                }
                bonePass = glowing(strength);
                try {
                    super.render(pose, animatable, baked, type, buffers, buffer, partial, light, overlay);
                } finally {
                    bonePass = null;
                }
            }
        });
        addRenderLayer(new HeatSheet.Layer<>(this)); // metal that heats, over its intact skin (#2082)
    }

    /**
     * Each bone's glow from {@code strength}, in its alpha, handed down to its children: the glowmask, the heat sheet.
     * A {@link GlowTint} also shifts its colour.
     */
    static BonePass glowing(GlowStrength strength) {
        return (bone, inherited) -> {
            float glow = strength.glow(bone);
            if (glow < 0) return inherited;
            int alpha = Math.round(Math.min(glow, 1.0F) * (inherited >>> 24)); // the glow blends by alpha
            int rgb = inherited & 0xFFFFFF;
            if (strength instanceof GlowTint tint && tint.tint(bone) >= 0) rgb = multiply(rgb, tint.tint(bone));
            return alpha << 24 | rgb;
        };
    }

    private static int multiply(int a, int b) {
        int r = (a >> 16 & 0xFF) * (b >> 16 & 0xFF) / 255, g = (a >> 8 & 0xFF) * (b >> 8 & 0xFF) / 255;
        return r << 16 | g << 8 | (a & 0xFF) * (b & 0xFF) / 255;
    }

    /**
     * A boss model whose glow is not steady: how strongly each bone glows while the glowmask is drawn, so a seam can
     * flare and cool. The model is posed for the entity being drawn, so it may read its bones' animated state.
     */
    public interface GlowStrength {
        /** This frame's glow on {@code bone}, 0 (unlit) to 1 (full bright), or negative to keep its parent's. */
        float glow(GeoBone bone);
    }

    /**
     * A glowing model whose glow also changes colour (the Thrummother's stripes orange in a heat dance, #2652): an RGB
     * the glow is multiplied by on {@code bone} this frame, or negative to leave it as the glowmask draws it.
     */
    public interface GlowTint {
        int tint(GeoBone bone);
    }

    /**
     * While a layer re-draws the model (the cracks, the glow): each bone's colour from its own and its parent's
     * ({@link #renderRecursively}).
     */
    @Nullable BonePass bonePass;

    interface BonePass {
        int colour(GeoBone bone, int inherited);
    }

    /** Set while the model is drawn as posed this frame (not a layer's re-draw), until its first bone eases a cut. */
    private boolean posed;

    @Override
    public void actuallyRender(PoseStack pose, T animatable, BakedGeoModel model, @Nullable RenderType type,
            MultiBufferSource buffers, @Nullable VertexConsumer buffer, boolean isReRender, float partial, int light,
            int overlay, int colour) {
        posed = !isReRender;
        try {
            super.actuallyRender(pose, animatable, model, type, buffers, buffer, isReRender, partial, light, overlay, colour);
        } finally {
            posed = false;
        }
    }

    @Override
    public void renderRecursively(PoseStack pose, T animatable, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, boolean isReRender, float partial, int light, int overlay, int colour) {
        if (posed) { // GeckoLib has just posed the bones: a move cut short eases off before any is drawn
            posed = false;
            CutBlendClient.ease(getGeoModel(), animatable, getInstanceId(animatable));
        }
        BonePass pass = bonePass;
        if (isReRender && pass != null) colour = pass.colour(bone, colour); // its damage or glow rides in its alpha
        super.renderRecursively(pose, animatable, bone, type, buffers, buffer, isReRender, partial, light, overlay, colour);
    }

    /** |det| of a bone's drawn space below which it has collapsed (scaled to about 1/1000 or less on some axis). */
    private static final float COLLAPSED = 1.0E-9F;

    /**
     * A bone a clip has scaled to nothing (the Orrery's resting bolts in its storm glass, the Matriarch's spires and
     * legs through shatter, burst and reform, Vohr's neck flattened at death) is left undrawn, its layers' re-draws too.
     * GeckoLib would still send its quads, collapsed to a point or a plane: with no area a shader pack's per-face
     * tangent comes out NaN, and a non-uniform zero scale makes the normal matrix infinite, so the normals do too; the
     * pack's bloom then spreads each such pixel into a black block (#2082). Its children are posed by it, so they have
     * collapsed with it and are left out by the same test.
     */
    @Override
    public void renderCubesOfBone(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int overlay,
            int colour) {
        if (Math.abs(pose.last().pose().determinant3x3()) < COLLAPSED) return;
        super.renderCubesOfBone(pose, bone, buffer, light, overlay, colour);
    }

    @Override
    public RenderType getRenderType(T animatable, ResourceLocation texture, @Nullable MultiBufferSource buffers,
            float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    /** A body turned off upright ({@link BodyTurn}: on a wall, a ceiling) is turned about its footing before its yaw. */
    @Override
    protected void applyRotations(T animatable, PoseStack pose, float age, float yaw, float partial, float scale) {
        if (animatable instanceof BodyTurn turn) {
            Vec3 f = turn.bodyFooting(partial);
            pose.translate(f.x / scale, f.y / scale, f.z / scale); // the entity's scale is already on the stack
            pose.mulPose(turn.bodyTurn(partial));
        }
        super.applyRotations(animatable, pose, age, yaw, partial, scale);
        if (animatable instanceof Parted parted) applyWounds(parted, pose, partial);
    }

    /** Degrees a part breaking rocks the drawn body back at most. */
    private static final float FLINCH = 7.0F;

    /**
     * A parted mob drawn hurt, about its feet: it leans toward the side it has lost legs on ({@link Limbs#LEAN} a leg),
     * and rocks back as a part breaks ({@code Cracks.flinch}). A biped down on a knee leans on nothing: its crutch arm
     * is planted where {@code kneel.py} solved it with the body upright, and its hitboxes stand upright too (#2738).
     */
    private void applyWounds(Parted parted, PoseStack pose, float partial) {
        Gait gait = parted.gait();
        float lean = 0.0F;
        boolean fallen = gait != null && gait.prone();
        if (fallen) fallen(gait, pose, partial); // lying, it leans on nothing
        boolean crutched = parted.limbs().kneeling(parted.parts()); // on its crutch arm, or on both knees
        for (Limbs.Loss loss : parted.limbs().losses()) {
            if (fallen || crutched || loss.kind() != Limbs.Kind.LEG || !parted.parts().broken(loss.zone())) continue;
            float side = getGeoModel().getBone(loss.zone()).map(GeoBone::getPivotX).orElse(0.0F);
            lean -= Math.signum(side) * Limbs.LEAN; // a turn about +z lifts GeckoLib's +x, so the lost side drops
        }
        lean = Mth.clamp(lean, -Limbs.MOST_LEAN, Limbs.MOST_LEAN);
        float flinch = parted.cracks().flinch(partial) * FLINCH;
        if (lean != 0) pose.mulPose(Axis.ZP.rotationDegrees(lean));
        if (flinch != 0) pose.mulPose(Axis.XP.rotationDegrees(flinch)); // the front is -z, so +x tips the top back
    }

    /**
     * A biped fallen on its face ({@link Gait}), drawn as its hitboxes lie: pitched forward, raised so it rests on the
     * floor and slid to stay centred, its clips posing its arms inside that; a part breaking still jolts it.
     */
    private void fallen(Gait gait, PoseStack pose, float partial) {
        Fall shape = gait.shape();
        if (shape == null || !shape.lies()) return;
        float deg = gait.pitch(partial);
        pose.translate(0.0F, shape.raise(deg, gait.drop(partial)) / 16.0F, shape.shift(deg) / 16.0F);
        pose.mulPose(Axis.XP.rotationDegrees(-deg)); // the front is -z: a negative turn about +x tips the top forward
    }

    @Override
    protected float getDeathMaxRotation(T animatable) {
        return 0.0F;
    }

    @Override
    public int getPackedOverlay(T animatable, float u, float partialTick) {
        boolean hurt = animatable instanceof LivingEntity living && living.hurtTime > 0;
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(hurt));
    }
}
