package com.cybersicilian.exile_core.critters.client;

import com.cybersicilian.exile_core.bestiary.client.TaxonTooltips;
import com.cybersicilian.exile_core.critters.SpecimenCase;
import com.cybersicilian.exile_core.critters.SpecimenCaseBlock;
import com.cybersicilian.exile_core.critters.SpecimenCaseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Draws a specimen case's pins: each insect lies still on the board, back up, in a 3 by 2 grid, with its Systema name
 * on a slip below it, read from the case's front. Labels show only within a few blocks, as a real slip would.
 */
public class SpecimenCaseRenderer implements BlockEntityRenderer<SpecimenCaseBlockEntity> {
    static final float CELL_W = 4 / 16f, CELL_D = 6 / 16f, BOARD_Y = 1.25f / 16f, FIT = 3.2f / 16f;
    static final double LABEL_RANGE_SQ = 6 * 6;
    /** One still model per pinned kind, made once per level. */
    private static final Map<ResourceLocation, Entity> MODELS = new HashMap<>();
    private static Level modelsOf;

    static {
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (!e.getLevel().isClientSide() || e.getLevel() != modelsOf) return;
            modelsOf = null;
            MODELS.clear();
        });
    }

    private final EntityRenderDispatcher entities;
    private final Font font;

    public SpecimenCaseRenderer(BlockEntityRendererProvider.Context context) {
        this.entities = context.getEntityRenderer();
        this.font = context.getFont();
    }

    @Override
    public void render(SpecimenCaseBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        List<ResourceLocation> pinned = be.pinned();
        if (pinned.isEmpty() || be.getLevel() == null) return;
        float yaw = be.getBlockState().hasProperty(SpecimenCaseBlock.FACING) ? -be.getBlockState().getValue(SpecimenCaseBlock.FACING).toYRot() : 0;
        Minecraft mc = Minecraft.getInstance();
        boolean labels = mc.player != null && mc.player.distanceToSqr(be.getBlockPos().getCenter()) < LABEL_RANGE_SQ;
        pose.pushPose();
        pose.translate(0.5, BOARD_Y, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw + 180));
        for (int i = 0; i < pinned.size() && i < SpecimenCase.SLOTS; i++) {
            float x = ((i % 3) - 1) * CELL_W, z = ((i / 3) - 0.5f) * CELL_D;
            Entity model = model(be.getLevel(), pinned.get(i));
            pose.pushPose();
            pose.translate(x, 0, z - 0.04f);
            if (model != null) pin(model, pose, buffers, light);
            if (labels) label(pinned.get(i), pose, buffers, light);
            pose.popPose();
        }
        pose.popPose();
    }

    /** The insect laid on its belly, seen from above, scaled to its cell. */
    private void pin(Entity model, PoseStack pose, MultiBufferSource buffers, int light) {
        float size = Math.max(model.getBbWidth(), model.getBbHeight());
        float scale = size > 0 ? FIT / size : 1;
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(90));   // lying flat, back to the glass
        try {
            entities.render(model, 0, -model.getBbHeight() / 2, 0, 0, 0, pose, buffers, light);
        } catch (RuntimeException e) {
            // a modded renderer that wants a live world: the slip still shows
        }
        pose.popPose();
    }

    /** The Systema name, else the creature's name, on a slip flat on the board under the insect. */
    private void label(ResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        String latin = type == null ? null : TaxonTooltips.taxon(type);
        Component text = latin != null ? Component.literal(latin).withStyle(s -> s.withItalic(true))
                : type != null ? type.getDescription() : Component.literal(id.getPath());
        float width = font.width(text);
        float scale = Math.min(1 / 320f, (CELL_W - 0.02f) / Math.max(1, width));
        pose.pushPose();
        pose.translate(0, 0.002, CELL_D / 2 - 0.03f);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -width / 2, 0, 0x2A2118, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }

    private static Entity model(Level level, ResourceLocation id) {
        if (level != modelsOf) {
            MODELS.clear();
            modelsOf = level;
        }
        return MODELS.computeIfAbsent(id, k -> BuiltInRegistries.ENTITY_TYPE.getOptional(k).map(t -> {
            try {
                Entity e = t.create(level);
                if (e != null) e.setNoGravity(true);
                return e;
            } catch (RuntimeException ex) {
                return null;
            }
        }).orElse(null));
    }
}
