package com.cybersicilian.exile_core.cosmetics.client;

import com.cybersicilian.exile_core.cosmetics.HeadMugBlock;
import com.cybersicilian.exile_core.cosmetics.HeadMugBlockEntity;
import com.cybersicilian.exile_core.cosmetics.HeadMugs;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.SkullModelBase;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a mug's head with vanilla's own skull models and skins (modded heads included, through NeoForge's
 * CreateSkullModels event), shrunk to mug size; the block model adds the handle and the coffee on top.
 */
public final class HeadMugRenderer implements BlockEntityRenderer<HeadMugBlockEntity> {
    /** An 8-pixel head becomes a 6-pixel mug; the dragon's much larger head is shrunk to about the same size. */
    private static final float SCALE = 0.75f, DRAGON_SCALE = 0.375f;
    private final Map<SkullBlock.Type, SkullModelBase> models;

    HeadMugRenderer(EntityModelSet modelSet) {
        models = SkullBlockRenderer.createSkullRenderers(modelSet);
    }

    @Override
    public void render(HeadMugBlockEntity mug, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = mug.getBlockState().getValue(HeadMugBlock.FACING);
        float yRot = RotationSegment.convertToDegrees(RotationSegment.convertToSegment(facing.getOpposite()));
        drawHead(models, mug.head(), mug.profile(), yRot, pose, buffers, light);
    }

    static void drawHead(Map<SkullBlock.Type, SkullModelBase> models, @Nullable Holder<Item> head,
            @Nullable ResolvableProfile profile, float yRot, PoseStack pose, MultiBufferSource buffers, int light) {
        AbstractSkullBlock skull = head == null ? null : HeadMugs.skullOf(head.value());
        SkullBlock.Type type = skull == null ? SkullBlock.Types.PLAYER : skull.getType();
        SkullModelBase model = models.get(type);
        if (model == null) {
            type = SkullBlock.Types.PLAYER;
            model = models.get(type);
        }
        float scale = type == SkullBlock.Types.DRAGON ? DRAGON_SCALE : SCALE;
        pose.pushPose();
        pose.translate(0.5f, 0f, 0.5f);
        pose.scale(scale, scale, scale);
        pose.translate(-0.5f, 0f, -0.5f);
        SkullBlockRenderer.renderSkull(null, yRot, 0f, pose, buffers, light, model, SkullBlockRenderer.getRenderType(type, profile));
        pose.popPose();
    }

    /** The mug as an item: the block model facing the viewer, then the head, as vanilla draws head items. */
    static final class ItemRenderer extends BlockEntityWithoutLevelRenderer {
        @Nullable private Map<SkullBlock.Type, SkullModelBase> models;

        ItemRenderer() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            Minecraft mc = Minecraft.getInstance();
            if (models == null) models = SkullBlockRenderer.createSkullRenderers(mc.getEntityModels());
            BlockState state = HeadMugs.BLOCK.get().defaultBlockState().setValue(HeadMugBlock.FACING, Direction.SOUTH);
            mc.getBlockRenderer().renderSingleBlock(state, pose, buffers, light, overlay, ModelData.EMPTY, null);
            drawHead(models, stack.get(HeadMugs.HEAD.get()), stack.get(DataComponents.PROFILE), 180f, pose, buffers, light);
        }
    }
}
