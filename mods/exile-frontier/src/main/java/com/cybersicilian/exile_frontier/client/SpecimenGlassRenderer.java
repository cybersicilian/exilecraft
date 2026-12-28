package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.cybersicilian.exile_core.ledger.client.LedgerClient;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.wake.SpecimenGlassBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Turns a small figure of one of the viewer's studied creatures inside the Specimen Glass, moving on to the next
 * every few seconds. The list is the viewer's own Bestiary from the Ledger's pages; a viewer whose client has none
 * yet asks the server for them once in a while when near a glass, so it fills without opening the book first.
 */
public class SpecimenGlassRenderer implements BlockEntityRenderer<SpecimenGlassBlockEntity> {
    /** Ticks each creature turns in the glass before the next. */
    static final int SHOW_TICKS = 140;
    /** How tall and wide the figure may be, in blocks: inside the case's 12 x 10 px of glass. */
    static final float FIT = 0.5F;
    /** Ticks between asking the server for pages while the client has none. */
    static final int ASK_EVERY = 600;

    private static final Map<ResourceLocation, Optional<Entity>> FIGURES = new HashMap<>();
    private static Level figuresFor;

    static {
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (!e.getLevel().isClientSide() || e.getLevel() != figuresFor) return;
            figuresFor = null;
            FIGURES.clear();
        });
    }
    private static long lastAsk = Long.MIN_VALUE;

    public SpecimenGlassRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(SpecimenGlassBlockEntity glass, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Level level = glass.getLevel();
        if (level == null) {
            return;
        }
        List<BestiaryView.Page> pages = LedgerClient.bestiary().pages();
        long time = level.getGameTime();
        if (pages.isEmpty()) {
            if (time - lastAsk > ASK_EVERY || time < lastAsk) {
                lastAsk = time;
                LedgerClient.requestPages();
            }
            return;
        }
        // Several glasses in sight show different creatures: each starts its turn from its own place.
        int start = Math.floorMod(glass.getBlockPos().hashCode(), pages.size());
        BestiaryView.Page page = pages.get((int) ((time / SHOW_TICKS + start) % pages.size()));
        Entity figure = figure(level, page.entity());
        if (figure == null) {
            return;
        }
        float t = time + partialTick;
        float size = Math.max(figure.getBbWidth(), figure.getBbHeight());
        float scale = FIT / Math.max(size, 0.4F);
        pose.pushPose();
        pose.translate(0.5, 5.0 / 16.0 + 0.02 * Math.sin(t / 20.0), 0.5); // rests just above the base, breathing
        pose.mulPose(Axis.YP.rotationDegrees(t * 1.5F));
        pose.scale(scale, scale, scale);
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        try {
            dispatcher.render(figure, 0.0, 0.0, 0.0, 0.0F, partialTick, pose, buffers, LightTexture.FULL_BRIGHT);
        } catch (RuntimeException e) {
            // A modded renderer that can't draw outside the world: leave the glass empty for it from now on.
            FIGURES.put(ResourceLocation.parse(page.entity()), Optional.empty());
            ExileFrontier.LOG.debug("Specimen Glass can't show {}: {}", page.entity(), e.toString());
        } finally {
            dispatcher.setRenderShadow(true);
        }
        pose.popPose();
    }

    /** One still figure per creature type, made once per world on the client. */
    private static Entity figure(Level level, String entity) {
        if (figuresFor != level) {
            FIGURES.clear();
            figuresFor = level;
        }
        ResourceLocation id = ResourceLocation.tryParse(entity);
        if (id == null) {
            return null;
        }
        return FIGURES.computeIfAbsent(id, key -> {
            Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(key);
            try {
                return type.map(ty -> ty.create(level));
            } catch (RuntimeException e) {
                return Optional.empty();
            }
        }).orElse(null);
    }
}
