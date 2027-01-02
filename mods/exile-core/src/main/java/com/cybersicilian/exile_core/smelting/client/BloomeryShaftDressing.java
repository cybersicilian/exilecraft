package com.cybersicilian.exile_core.smelting.client;

import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.client.FormedDressings;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import com.cybersicilian.exile_core.ui.client.machine.ThermalMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The charge going down a formed bloomery's shaft (#2306): the ore the hearth holds, drawn as a column of it inside the
 * shaft, as high as the charge fills the shaft's room. Each layer follows
 * the hearth's actual smelting progress, including residual heat, stops
 * and speed upgrades. The hearth is the kept cell under the shaft. Its block
 * entity's charge is synced with it, so the client needs nothing more. The bricks' glow is {@code FormedGlow}'s.
 */
public final class BloomeryShaftDressing implements FormedDressings.Dressing {
    private static final float SCALE = 0.7f;

    private BloomeryShaftDressing() {}

    /** Registers itself for every bloomery height on the client's mod bus. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {
        private ClientEvents() {}

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            BloomeryShaftDressing dressing = new BloomeryShaftDressing();
            for (int h = BlastRules.MIN_HEIGHT; h <= BlastRules.MAX_HEIGHT; h++)
                FormedDressings.register(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bloomery_" + h), dressing);
        }
    }

    @Override
    public void draw(FormedMasterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || be.originals().isEmpty()) return;
        // the shaft's lowest ring (the bellows ring) centres on the shaft; the hearth stands one below it
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (BlockPos o : be.originals().keySet()) {
            low = Math.min(low, o.getY());
            high = Math.max(high, o.getY());
        }
        double sx = 0, sz = 0;
        int n = 0;
        for (BlockPos o : be.originals().keySet()) {
            if (o.getY() != low) continue;
            sx += o.getX();
            sz += o.getZ();
            n++;
        }
        int cx = (int) Math.round(sx / n), cz = (int) Math.round(sz / n);
        BlockPos origin = be.getBlockPos();
        if (!level.hasChunkAt(origin.offset(cx, low - 1, cz))) return;
        if (!(level.getBlockEntity(origin.offset(cx, low - 1, cz)) instanceof BlastFurnaceBlockEntity hearth)) return;
        if (ThermalMotion.column(be,hearth)) return;
        List<ItemStack> charge = hearth.chargeView();
        if (charge.isEmpty()) return;
        int count = 0;
        for (ItemStack s : charge) count += s.getCount();
        int height = high - low + 1;
        int layers = Math.min(height, (int) Math.ceil(count * (double) height / Math.max(1, BlastRules.capacity(height))));
        boolean working = be.body().state() == MachinePanel.Kind.WORKING;
        float sink = hearth.visibleProgress();
        var items = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < layers; i++) {
            ItemStack shown = charge.get(i % charge.size());
            BlockPos cell = new BlockPos(cx, low + i, cz);
            int lit = LevelRenderer.getLightColor(level, origin.offset(cell));
            if (working) lit = LightTexture.pack(Math.max(LightTexture.block(lit), 13), LightTexture.sky(lit));
            pose.pushPose();
            pose.translate(cx + 0.5f, low + i + 0.5f - sink, cz + 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(37f * i));   // each layer lies a little turned, as tipped ore does
            pose.mulPose(Axis.XP.rotationDegrees(90f));
            pose.scale(SCALE, SCALE, SCALE);
            items.renderStatic(shown, ItemDisplayContext.FIXED, lit, OverlayTexture.NO_OVERLAY, pose, buffers, level, i);
            pose.popPose();
        }
    }
}
