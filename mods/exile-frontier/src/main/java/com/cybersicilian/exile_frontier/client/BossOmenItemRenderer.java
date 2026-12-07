package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * A boss omen's item, drawn as its boss at rest, shrunk into one block (the item model's transforms are a chest's):
 * the icon says which boss it is without a word. A plain omen, naming no boss, draws nothing.
 */
public final class BossOmenItemRenderer extends BlockEntityWithoutLevelRenderer {
    /** One copy of each boss to draw, for the level it was made in. */
    private final Map<EntityType<?>, Entity> shown = new HashMap<>();
    private @Nullable Level shownIn;

    public BossOmenItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        Level level = Minecraft.getInstance().level;
        EntityType<?> type = BossOmenBlock.boss(stack);
        if (level == null || type == null) return;
        if (level != shownIn) {
            shown.clear();
            shownIn = level;
        }
        Entity boss = shown.computeIfAbsent(type, t -> t.create(level));
        if (boss == null) return;
        AABB box = boss.getBoundingBoxForCulling();
        double size = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize()));
        float scale = (float) (1.0 / Math.max(size, 1.0));
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.scale(scale, scale, scale);
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(boss).render(boss, 0.0F, 0.0F, pose, buffers,
                light);
        pose.popPose();
    }
}
