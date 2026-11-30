package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Brews drawn as the bottles they are, on a brew shelf or set down on a surface: the flask, draught or coating vessel
 * ({@code models/block/brew_bottle/<kind>}, drawn by tools/textures/brew_bottles.py) with its liquid in the brew's own
 * colour ({@link BrewItem#tint}, the same colour as the item's liquid layer). Anything else a rack holds falls back to
 * its item model.
 */
public final class BrewBottles {
    private static final Map<BrewKind, ModelResourceLocation> MODELS = new EnumMap<>(BrewKind.class);

    static {
        for (BrewKind k : BrewKind.values()) {
            MODELS.put(k, ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,
                    "block/brew_bottle/" + k.name().toLowerCase(java.util.Locale.ROOT))));
        }
    }

    private BrewBottles() {}

    static void register(ModelEvent.RegisterAdditional e) { MODELS.values().forEach(e::register); }

    /** Where the bottles of a group of {@code n} stand, as (x, z) offsets in blocks: one alone, two staggered, three in a cluster. */
    private static final double[][][] GROUPS = {
            {{0, 0}},
            {{-0.045, 0.06}, {0.05, -0.06}},
            {{-0.07, 0.07}, {0.07, 0.07}, {0, -0.08}},
    };

    /**
     * One place's worth: up to three bottles of {@code stack} (more show as three), standing on the pose's origin at
     * {@code scale} of their real size, each turned a little so the group does not look stamped.
     */
    public static void group(ItemStack stack, double scale, PoseStack pose, MultiBufferSource buffers, int light, Level level, int seed) {
        int shown = Math.min(stack.getCount(), GROUPS.length);
        double[][] at = GROUPS[shown - 1];
        for (int i = 0; i < shown; i++) {
            pose.pushPose();
            pose.translate(at[i][0], 0, at[i][1]);
            pose.mulPose(Axis.YP.rotationDegrees(((seed * 31 + i * 47) % 40) - 20));
            bottle(stack, scale, pose, buffers, light, level, seed + i);
            pose.popPose();
        }
    }

    /** One bottle of {@code stack} standing on the pose's origin (its bottom centre), {@code scale} of its real size. */
    public static void bottle(ItemStack stack, double scale, PoseStack pose, MultiBufferSource buffers, int light, Level level, int seed) {
        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        pose.scale((float) scale, (float) scale, (float) scale);
        if (stack.getItem() instanceof BrewItem brew) {
            BakedModel model = mc.getModelManager().getModel(MODELS.get(brew.kind()));
            int tint = BrewItem.tint(stack);
            pose.translate(-0.5, 0, -0.5);
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null,
                    model, ((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, light, OverlayTexture.NO_OVERLAY);
        } else {
            pose.translate(0, 0.25, 0);
            pose.scale(0.5f, 0.5f, 0.5f);
            mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, level, seed);
        }
        pose.popPose();
    }
}
