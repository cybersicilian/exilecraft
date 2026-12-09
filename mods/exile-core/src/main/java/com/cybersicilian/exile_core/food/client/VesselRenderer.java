package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile_core.food.Vessels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What an in-world vessel holds, floating over it as on the stump (docs/kitchen-by-hand.md, the vessel rule; #1097):
 * the ingredients laid in through its top, in a slow ring over the rim. It reads the vessel's own item handler from
 * above ({@code Capabilities.ItemHandler.BLOCK}, {@link Direction#UP}), which the mod already syncs, and draws only the
 * slots that side fills, so a finished meal or a serving bowl stays the mod's to show. Draws only while the block is in
 * {@link Vessels#IN_WORLD}.
 *
 * <p>Renderers attach to block entity types before tags load, so each vessel's type is named in {@link #TYPES}; a
 * type that already has a renderer (the mod's own, as Farm & Charm's stove has) must not be listed.
 */
public final class VesselRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    /** The block entity types drawn; a missing mod's are skipped. */
    static final List<ResourceLocation> TYPES = List.of(
            ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking_pot"),
            ResourceLocation.fromNamespaceAndPath("brewinandchewin", "keg"),
            ResourceLocation.fromNamespaceAndPath("vinery", "fermentation_barrel"),
            ResourceLocation.fromNamespaceAndPath("herbalbrews", "tea_kettle"));
    /** The ring floats at least this high, and this far over a taller vessel's top (a keg or barrel fills its block). */
    private static final float HEIGHT = 0.85f, CLEAR = 0.2f, RADIUS = 0.2f, SCALE = 0.28f;
    private final ItemRenderer items;

    private VesselRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    static void register(EntityRenderersEvent.RegisterRenderers e) {
        for (ResourceLocation id : TYPES) BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(id).ifPresent(t -> attach(e, t));
    }

    private static <T extends BlockEntity> void attach(EntityRenderersEvent.RegisterRenderers e, BlockEntityType<T> type) {
        e.registerBlockEntityRenderer(type, VesselRenderer::new);
    }

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || !be.getBlockState().is(Vessels.IN_WORLD)) return;
        IItemHandler top =
                level.getCapability(Capabilities.ItemHandler.BLOCK, be.getBlockPos(), be.getBlockState(), be, Direction.UP);
        if (top == null) return;
        List<ItemStack> held = new ArrayList<>();
        for (int i = 0; i < top.getSlots(); i++) {
            ItemStack s = top.getStackInSlot(i);
            // an input slot takes one more of what it holds from above; a meal or bowl slot refuses it
            if (!s.isEmpty() && top.insertItem(i, s.copyWithCount(1), true).isEmpty()) held.add(s);
        }
        float t = level.getGameTime() + partialTick;
        float shapeTop = (float) be.getBlockState().getShape(level, be.getBlockPos()).max(Direction.Axis.Y);
        float height = Math.max(HEIGHT, shapeTop + CLEAR);
        int seed = (int) be.getBlockPos().asLong();
        for (int i = 0; i < held.size(); i++) {
            float a = (float) (2 * Math.PI * i / held.size()) + t / 40f, r = held.size() == 1 ? 0 : RADIUS;
            pose.pushPose();
            pose.translate(0.5f + r * (float) Math.cos(a), height + 0.03f * (float) Math.sin(t / 10f + i),
                    0.5f + r * (float) Math.sin(a));
            pose.mulPose(Axis.YP.rotationDegrees(t * 2f + i * 60f));
            pose.scale(SCALE, SCALE, SCALE);
            items.renderStatic(held.get(i), ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, seed + i);
            pose.popPose();
        }
    }
}
