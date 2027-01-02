package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile_core.part.client.Arrivals;
import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.larder.CuringRack;
import com.cybersicilian.exile_core.food.larder.LarderBlockEntity;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The cuts on a larder's hooks (docs/food-systems.md § The slice): each hangs under its bone hook, facing out of the
 * frame. A raw cut turns in the draught, less and less as it cures, and a cured one hangs still, so the frame shows at a
 * glance how far each has come. A cheese wheel (#2362) hangs in its net a little lower and still. The hook positions match the block
 * model's ({@code models/block/larder.json}). {@link #hang} draws one hook for the curing chamber too.
 */
public final class LarderRenderer implements BlockEntityRenderer<LarderBlockEntity> {
    private static final float[] HOOK_X = {0.2f, 0.4f, 0.6f, 0.8f};
    /** Where the hooks hold a cut, the degrees a jog of the rail swings it, and the ticks of a swing and of its fading. */
    private static final float HOOK_Y = 10 / 16f, SWING = 14, PERIOD = 18, FADE = 20;
    private static final float HANG_Y = 0.45f, SCALE = 0.35f, NET_DROP = 0.06f;
    private final ItemRenderer items;

    private LarderRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ExileFood.LARDER_BE.get(), LarderRenderer::new);
    }

    @Override
    public void render(LarderBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        float t = level.getGameTime() + partialTick;
        int seed = (int) be.getBlockPos().asLong();
        float yaw = 180f - be.getBlockState().getValue(FacingEntityBlock.FACING).toYRot();
        CuringRack rack = be.rack();
        Arrivals.Seats seats = Arrivals.seats(be, Curing.HOOKS, t);
        for (int i = 0; i < Curing.HOOKS; i++) {
            Arrivals.Seat seat = seats.at(i, rack.cut(i));
            if (seat.empty()) continue;
            pose.pushPose();
            pose.translate(0.5f, 0f, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(HOOK_X[i] - 0.5f, HOOK_Y, 0f);
            float swing = be.parts().sway(LarderBlockEntity.RAIL, PERIOD + i, FADE, t) * 2 - 1;   // each on its own beat
            pose.mulPose(Axis.XP.rotationDegrees(SWING * swing));
            pose.translate(0f, HANG_Y - HOOK_Y, 0f);
            hang(items, seat, rack, i, t, pose, buffers, light, overlay, level, seed + i);
            pose.popPose();
        }
    }

    /**
     * One hook's cut at the pose's hook point, facing the pose's +Z: it turns in the draught, less as it cures; a wheel
     * hangs lower, in its net, and still. {@code seat}: the cut as it comes onto the hook or goes off it. Shared with the curing chamber's chains.
     */
    static void hang(ItemRenderer items, Arrivals.Seat seat, CuringRack rack, int i, float t, PoseStack pose, MultiBufferSource buffers,
                     int light, int overlay, Level level, int seed) {
        hang(items, seat, rack, i, t, pose, buffers, light, overlay, level, seed, 1, 0);
    }

    static void hang(ItemRenderer items, Arrivals.Seat seat, CuringRack rack, int i, float t, PoseStack pose, MultiBufferSource buffers,
                     int light, int overlay, Level level, int seed, float draft, float dry) {
        ItemStack cut = seat.stack();
        pose.translate(0f, -seat.above(), 0f);   // up onto the hook, and down off it
        if (CuringRack.cheese(cut)) pose.translate(0f, -NET_DROP, 0f);
        if (draft > 0 && rack.curing(i)) pose.mulPose(Axis.YP.rotationDegrees(12f * draft * (1 - 0.8f * rack.cure(i)) * (float) Math.sin(t / 30f + i * 1.7f)));
        if (dry > 0 && !CuringRack.cheese(cut)) {
            float loss = .13f * Math.clamp(dry, 0f, 1f);
            pose.translate(0, SCALE * loss * .22f, 0);
            pose.scale(1 - loss, 1 - loss * .44f, 1 - loss);
        }
        float scale = SCALE * seat.size();
        pose.scale(scale, scale, scale);
        items.renderStatic(cut, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, seed);
    }
}
