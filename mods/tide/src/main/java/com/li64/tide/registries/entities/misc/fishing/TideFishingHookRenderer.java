package com.li64.tide.registries.entities.misc.fishing;

import com.li64.tide.registries.TideItems;
import com.li64.tide.registries.items.FishingHookItem;
import com.li64.tide.registries.items.FishingLineItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import com.li64.tide.Tide;
import com.li64.tide.client.FightCues;
import com.li64.tide.compat.ForeignRods;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.util.Map;

public class TideFishingHookRenderer extends EntityRenderer<TideFishingHook> implements RenderLayerParent<TideFishingHook, TideFishingHookModel<TideFishingHook>> {
    private final TideFishingHookModel<TideFishingHook> model;
    private final TideFishingBobberLayer bobberLayer;
    private static final ResourceLocation HOOK_TEX_LOCATION = Tide.resource("textures/entity/fishing_hook/fishing_hook.png");

    public static final Map<Item, Vec2> OFFSETS = Map.of(
            TideItems.STONE_FISHING_ROD, new Vec2(0.05f, -0.1f),
            TideItems.HONEYCOMB_FISHING_ROD, new Vec2(0.05f, -0.1f),
            TideItems.IRON_FISHING_ROD, new Vec2(0.05f, -0.02f),
            TideItems.PRISMARINE_FISHING_ROD, new Vec2(0f, -0.05f),
            TideItems.BLAZING_FISHING_ROD, new Vec2(0f, -0.1f),
            TideItems.SUNFLOWER_FISHING_ROD, new Vec2(0.05f, -0.1f)
    );

    /**
     * Exilecraft fork (FORK.md, change 19): where the line leaves other mods' rods, by item id, as {@link #OFFSETS}
     * (first person: screen fractions right and up from vanilla's rod tip). Tide cannot name these items, so ids.
     * The Tinkers rod's tip sits further in and a touch lower than vanilla's: its pole arcs over to the left.
     */
    public static final Map<ResourceLocation, Vec2> FOREIGN_OFFSETS = Map.of(
            ResourceLocation.fromNamespaceAndPath("tconstruct", "fishing_rod"), new Vec2(-0.135f, -0.01f),
            // Change 22: the pack's rod kinds are drawn on the Tinkers rod's own model, so their tips sit where its does.
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "cane_pole"), new Vec2(-0.135f, -0.01f),
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "jig_rod"), new Vec2(-0.135f, -0.01f),
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "surf_rod"), new Vec2(-0.135f, -0.01f),
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "tandem_rod"), new Vec2(-0.135f, -0.01f)
    );

    /** Whether {@code stack} is a rod whose line this renderer draws: vanilla's or Tide's, or another mod's (change 5). */
    static boolean isRod(ItemStack stack) {
        return stack.getItem() instanceof FishingRodItem || ForeignRods.isForeign(stack);
    }

    static Vec2 tipOffset(ItemStack rod) {
        Vec2 own = OFFSETS.get(rod.getItem());
        if (own != null) return own;
        return FOREIGN_OFFSETS.getOrDefault(BuiltInRegistries.ITEM.getKey(rod.getItem()), Vec2.ZERO);
    }

    public TideFishingHookRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new TideFishingHookModel<>(context.bakeLayer(TideFishingHookModel.MODEL_LOCATION));
        this.bobberLayer = new TideFishingBobberLayer(this, context.getModelSet(), context.getItemRenderer());
        this.shadowRadius = 0.1f;
    }

    @Override
    public void render(TideFishingHook hookEntity, float entityYaw, float partialTick, @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        Player player = hookEntity.getPlayerOwner();
        if (player == null) return;

        // Exilecraft fork (FORK.md, change 21): a fish being fought runs the bobber from side to side and under.
        Vec3 pull = FightCues.pull(hookEntity, player, partialTick);

        poseStack.pushPose();
        poseStack.translate(pull.x, pull.y, pull.z);
        poseStack.pushPose();

        poseStack.translate((1f / 16f) / 2f, 0, (1f / 16f) / 2f);
        poseStack.mulPose(Axis.YP.rotationDegrees(180f - hookEntity.getInitialYaw()));

        poseStack.scale(-1.0F, -1.0F, 1.0F);

        model.setupAnim(hookEntity, partialTick, 0.0F, -0.1F, 0.0F, 0.0F);
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(hookEntity)));

        /*? if >=1.21 {*/model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, 255, 255, 255));
        /*?} else*//*model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);*/
        bobberLayer.render(poseStack, buffer, packedLight, hookEntity, 0, 0, 0, 0, 0, 0);

        poseStack.popPose();

        renderConnectingString(hookEntity, partialTick, poseStack, buffer, player, pull);

        poseStack.popPose();

        super.render(hookEntity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void renderConnectingString(TideFishingHook hookEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffer, Player player, Vec3 pull) {
        float f = player.getAttackAnim(partialTick);
        float f1 = Mth.sin(Mth.sqrt(f) * (float) Math.PI);
        Vec3 vec3 = this.getPlayerHandPos(player, f1, partialTick);
        Vec3 vec31 = hookEntity.getPosition(partialTick).add(0.0, 0.25, 0.0).add(pull); // the line ends where the bobber is drawn
        float f2 = (float)(vec3.x - vec31.x);
        float f3 = (float)(vec3.y - vec31.y);
        float f4 = (float)(vec3.z - vec31.z);
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.lineStrip());
        PoseStack.Pose pose = poseStack.last();
        // Exilecraft fork (FORK.md, change 20): a waiting line hangs slack, a bitten one snaps taut.
        float tension = hookEntity.getLineTension(partialTick);
        float droop = (1f - tension) * Math.min(0.6f, 0.03f * Mth.sqrt(f2 * f2 + f4 * f4));

        for (int k = 0; k <= 16; k++) {
            stringVertex(f2, f3, f4, vertexConsumer, pose, fraction(k),
                    fraction(k + 1), player, FishingLineItem.getColor(hookEntity.getLine()), partialTick, tension, droop);
        }

        // Iris's hacky fix for a bug where fishing lines connect
        // https://github.com/IrisShaders/Iris/blob/multiloader-new/common/src/main/java/net/irisshaders/batchedentityrendering/mixin/MixinFishingHookRenderer.java
        if (Tide.PLATFORM.isModLoaded("iris") || Tide.PLATFORM.isModLoaded("oculus")) {
            //? if >=1.21 {
            vertexConsumer.addVertex(0, 0, 0)
                    .setColor(0, 0, 0, 255)
                    .setNormal(0, 0, 0);
            //?} else {
            /*vertexConsumer.vertex(0, 0, 0)
                    .color(0, 0, 0, 255)
                    .normal(0, 0, 0);
            *///?}
        }
    }

    private Vec3 getPlayerHandPos(Player player, float anim, float partialTick) {
        int i = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        // Exilecraft fork (FORK.md, change 19): upstream knew a rod only as a FishingRodItem, so another mod's rod (the
        // pack's Tinkers rod) sent the line to the empty hand. The rod is whichever hand holds one, main hand first.
        ItemStack stack = player.getMainHandItem();
        if (!isRod(stack)) {
            ItemStack off = player.getItemInHand(InteractionHand.OFF_HAND);
            i = -i;
            if (isRod(off)) stack = off;
        }
        Vec2 stringOffset = tipOffset(stack);

        if (!Tide.PLATFORM.isModLoaded("firstperson")
                && this.entityRenderDispatcher.options.getCameraType().isFirstPerson()
                && player == Minecraft.getInstance().player) {
            double fovOption = this.entityRenderDispatcher.options.fov().get().doubleValue();
            double d4 = 960.0 / (fovOption);
            double fovScalar = (Minecraft.getInstance().gameRenderer.getFov(this.entityRenderDispatcher.camera, partialTick, true) / fovOption - 1.0) * 2.5 + 1.0;
            Vec3 vec3 = this.entityRenderDispatcher.camera
                    .getNearPlane()
                    .getPointOnPlane(
                            i * (0.525F + stringOffset.x) * (float) fovScalar,
                            (-0.1F + stringOffset.y) * (float) fovScalar)
                    .scale(d4)
                    .yRot(anim * 0.5F)
                    .xRot(-anim * 0.7F);
            return player.getEyePosition(partialTick).add(vec3);
        }
        else {
            float f = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * (float) (Math.PI / 180.0);
            double d0 = Mth.sin(f);
            double d1 = Mth.cos(f);
            float f1 = player.getScale();
            double d2 = (double)i * 0.35 * (double)f1;
            double d3 = 0.8 * (double)f1;
            float f2 = player.isCrouching() ? -0.1875F : 0.0F;
            return player.getEyePosition(partialTick).add(-d1 * d2 - d0 * d3, (double)f2 - 0.45 * (double)f1, -d0 * d2 + d1 * d3);
        }
    }

    private static float fraction(int pNumerator) {
        return (float)pNumerator / (float) 16;
    }

    /** Height of the line at {@code frac} of the way from hook to hand: upstream's curve, pulled straight by tension. */
    private static float lineY(float y, float frac, float tension, float droop) {
        float curve = y * (frac * frac + frac) * 0.5F;
        float straight = y * frac;
        return Mth.lerp(tension, curve, straight) - droop * 4f * frac * (1f - frac) + 0.25F;
    }

    private static void stringVertex(float x, float y, float z, VertexConsumer vertexConsumer, PoseStack.Pose pose, float frac1, float frac2, Player player, String colorHex, float partialTick, float tension, float droop) {
        float f = x * frac1;
        float f1 = lineY(y, frac1, tension, droop);
        float f2 = z * frac1;
        float f3 = x * frac2 - f;
        float f4 = lineY(y, frac2, tension, droop) - f1;
        float f5 = z * frac2 - f2;
        float f6 = Mth.sqrt(f3 * f3 + f4 * f4 + f5 * f5);

        f3 /= f6;
        f4 /= f6;
        f5 /= f6;

        Color color = Color.decode(colorHex);
        BlockPos samplePos = player.blockPosition().above();

        float skyDarken = (1 - ((ClientLevel) player.level()).getSkyDarken(partialTick)) * 15;
        float blockBrightness = player.level().getBrightness(LightLayer.BLOCK, samplePos);
        float skyBrightness = player.level().getBrightness(LightLayer.SKY, samplePos) - skyDarken + 1;

        float colorBrightness = Tide.CLIENT_CONFIG.general.defaultLineColor ? 0.0f : Mth.clamp(
                Math.max(blockBrightness, skyBrightness) / 15f,
                player.level().dimensionType().ambientLight(), 1f);

        int r = (int) (color.getRed() * colorBrightness);
        int g = (int) (color.getGreen() * colorBrightness);
        int b = (int) (color.getBlue() * colorBrightness);

        //? if >=1.21 {
        vertexConsumer.addVertex(pose.pose(), f, f1, f2)
                .setColor(FastColor.ARGB32.color(255, r, g, b))
                .setNormal(pose, f3, f4, f5);
        //?} else {
        /*vertexConsumer.vertex(pose.pose(), f, f1, f2)
                .color(FastColor.ARGB32.color(255, r, g, b))
                .normal(pose.normal(), f3, f4, f5)
                .endVertex();
        *///?}
    }

    @Override
    public @NotNull TideFishingHookModel<TideFishingHook> getModel() {
        return this.model;
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull TideFishingHook hookEntity) {
        if (!allowModifiers()) return HOOK_TEX_LOCATION;
        return FishingHookItem.getTexture(hookEntity.getHook());
    }

    /** Override this to disable bobber, hook, and line modifiers */
    protected boolean allowModifiers() { return true; }
}