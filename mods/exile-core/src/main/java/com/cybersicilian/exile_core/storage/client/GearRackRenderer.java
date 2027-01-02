package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.part.client.Arrivals;
import com.cybersicilian.exile_core.storage.AmmoStoreBlock;
import com.cybersicilian.exile_core.storage.ChestLayout;
import com.cybersicilian.exile_core.storage.PackChestBlock;
import net.minecraft.world.phys.BlockHitResult;
import com.cybersicilian.exile_core.part.client.PartRenderer;
import com.cybersicilian.exile_core.part.client.CoreWorks;
import com.cybersicilian.exile_core.alchemy.client.BrewBottles;
import com.cybersicilian.exile_core.storage.GearRackBlock;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.cybersicilian.exile_core.homecraft.ServingBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What a rack holds, drawn where it is kept (#389): a weapon rack's four pieces upright side by side, blade or head
 * up, against its board; an armour rack's set down its post, head to feet, facing out; a brew shelf's places as rows of
 * bottles on its two boards, more as they fill; set-down brews one bottle to a corner ({@link BrewBottles}). The ammo
 * stores draw their contents and the crate's lid through {@link CoreWorks#stores}; other storage boxes draw nothing here.
 */
public final class GearRackRenderer implements BlockEntityRenderer<StorageBoxBlockEntity> {
    private final PartRenderer<StorageBoxBlockEntity> stores = CoreWorks.stores();

    public GearRackRenderer(BlockEntityRendererProvider.Context ctx) {}

    /**
     * Only racks and ammo stores draw here. Crates, baskets and sacks share the block entity type, and without this
     * every one in view still had its light read and its draw set up every frame, to draw nothing (Exilecraft FPS pass,
     * 2 Dec).
     */
    @Override
    public boolean shouldRender(StorageBoxBlockEntity box, Vec3 camera) {
        Block block = box.getBlockState().getBlock();
        return (block instanceof ServingBlock || block instanceof GearRackBlock || block instanceof AmmoStoreBlock || block instanceof PackChestBlock || box.faced())
                && BlockEntityRenderer.super.shouldRender(box, camera);
    }

    @Override
    public void render(StorageBoxBlockEntity box, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = box.getBlockState();
        if (state.getBlock() instanceof AmmoStoreBlock || state.getBlock() instanceof PackChestBlock || box.faced()) stores.render(box, partial, pose, buffers, light, overlay);
        if (state.getBlock() instanceof PackChestBlock && state.getValue(PackChestBlock.OPEN)) {
            contents(box, state, pose, buffers, light);
            return;
        }
        if (state.getBlock() instanceof ServingBlock serving) {
            for (int index = 0; index < box.openSlots(); index++) {
                ItemStack held = box.getItem(index);
                if (held.isEmpty()) continue;
                Vec3 at = serving.place(index);
                pose.pushPose();
                pose.translate(0.5, 0, 0.5);
                pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(ServingBlock.FACING).toYRot()));
                pose.translate(at.x / 16 - 0.5, at.y / 16, at.z / 16 - 0.5);
                float scale = box.openSlots() == 9 ? 0.27f : 0.37f;
                pose.scale(scale, scale, scale);
                item(box, held, pose, buffers, light, index);
                pose.popPose();
            }
            return;
        }
        if (!(state.getBlock() instanceof GearRackBlock rack)) return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(GearRackBlock.FACING).toYRot()));
        GearRackBlock.Kind kind = rack.kind();
        int seed = (int) box.getBlockPos().asLong();
        double now = box.getLevel() == null ? 0 : box.getLevel().getGameTime() + (double) partial;
        Arrivals.Seats seats = Arrivals.seats(box, kind.places(), now);
        for (int i = 0; i < kind.places(); i++) {
            Arrivals.Seat seat = seats.at(i, box.getItem(i));
            if (seat.empty()) continue;
            ItemStack stack = seat.stack();
            float rattle = box.parts().sway(StorageBoxBlockEntity.LID, 9 + i % 3, 9, now) * 2 - 1, size = seat.size();   // each on its own beat
            int col = i % kind.cols, row = i / kind.cols;
            pose.pushPose();
            switch (kind) {
                case WEAPONS -> {
                    // across the board, left to right as you face it; a sword's icon runs corner to corner, so turn it upright
                    pose.translate(-0.375 + col * 0.25, 0.55 + seat.above(), 0.06);
                    pose.mulPose(Axis.ZP.rotationDegrees(45 + 5 * rattle));
                    pose.scale(0.7f * size, 0.7f * size, 0.7f * size);
                    item(box, stack, pose, buffers, light, seed + i);
                }
                case ARMOUR -> {
                    pose.translate(0, 0.86 - row * 0.24 + seat.above(), 0.12);
                    pose.mulPose(Axis.YP.rotationDegrees(8 * rattle));
                    pose.scale(0.42f * size, 0.42f * size, 0.42f * size);
                    item(box, stack, pose, buffers, light, seed + i);
                }
                case BREWS -> {
                    // two places across the 14-pixel inside, on the top board (row 0) or the bottom one; the bottles shown grow
                    // with the count, so a full place (16) stands six
                    pose.translate(((col + 0.5) / kind.cols - 0.5) * 14 / 16.0, (row == 0 ? 8 / 16.0 : 1 / 16.0) + seat.above() / 2, -3.5 / 16.0);
                    pose.mulPose(Axis.ZP.rotationDegrees(2 * rattle));
                    pose.scale(size, size, size);
                    int shown = (int) Math.ceil(stack.getCount() * (double) BrewBottles.MOST / kind.perPlace);
                    BrewBottles.group(stack, shown, 0.5, pose, buffers, light, box.getLevel(), seed + i);
                }
                case SET_DOWN -> {
                    // one to a corner: row 0 is the front, toward the side the group faces
                    pose.translate(col == 0 ? -0.22 : 0.22, seat.above(), row == 0 ? 0.2 : -0.2);
                    pose.mulPose(Axis.ZP.rotationDegrees(3 * rattle));
                    pose.scale(size, size, size);
                    BrewBottles.bottle(stack, 1.0, pose, buffers, light, box.getLevel(), seed + i);
                }
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static void contents(StorageBoxBlockEntity box, BlockState state, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(box.getBlockPos().getCenter()) > 12 * 12) return;
        ChestLayout layout = new ChestLayout(box.openSlots());
        int aimed = mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(box.getBlockPos())
                ? layout.slot(state, hit) : -1;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(PackChestBlock.FACING).toYRot()));
        pose.translate(-0.5, 0, -0.5);
        for (int i = 0; i < box.openSlots(); i++) {
            ItemStack stack = box.getItem(i);
            if (stack.isEmpty()) continue;
            Vec3 at = layout.center(i).scale(1.0 / 16);
            pose.pushPose();
            pose.translate(at.x, at.y + (aimed == i ? 0.025 : 0), at.z);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            float size = layout.size() * (aimed == i ? 1.08f : 0.9f);
            pose.scale(size, size, size);
            item(box, stack, pose, buffers, light, i);
            if (aimed == i && stack.getCount() > 1) {
                String count = Integer.toString(stack.getCount());
                pose.translate(-0.45, -0.15, -0.16);
                pose.scale(-0.035f, -0.035f, 0.035f);
                mc.font.drawInBatch(count, -mc.font.width(count), 0, 0xFFFFF2CF, true,
                        pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static void item(StorageBoxBlockEntity box, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int seed) {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, box.getLevel(), seed);
    }
}
