package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.Work;
import com.cybersicilian.exile.rules.forging.ForgeHeat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Forging's client side: the workpiece renderer and the heat, work and quality lines on tooltips. */
public final class ForgeClient {
    private ForgeClient() {
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Renderers {
        private Renderers() {
        }

        @SubscribeEvent
        public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(Forge.WORKPIECE_ENTITY.get(), WorkpieceRenderer::new);
        }

        /** Hot metal glows in its slot (#300). */
        @SubscribeEvent
        public static void decorators(RegisterItemDecorationsEvent event) {
            HeatGlow.decorators(event);
        }
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
    public static final class Tooltips {
        private Tooltips() {
        }

        @SubscribeEvent
        public static void onTooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            var level = Minecraft.getInstance().level;
            Heat heat = stack.get(Forge.HEAT.get());
            if (heat != null && level != null) {
                double temp = heat.at(level.getGameTime());
                if (temp >= ForgeHeat.COLD) {
                    event.getToolTip().add(Component.translatable("exile_tinkers.forging.tooltip.heat", (int) temp)
                            .withStyle(temp >= 550 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                }
            }
            ForgeTable.metalFor(stack).ifPresent(metal -> event.getToolTip().add(Component.translatable(
                    "exile_tinkers.forging.tooltip.working_heat", (int) metal.workTemp())
                    .withStyle(ChatFormatting.GRAY)));
            if (ToolPlans.isPart(stack)) {
                event.getToolTip().add(Component.translatable("exile_tinkers.forging.tooltip.assemble")
                        .withStyle(ChatFormatting.GRAY));
            } else if (heat != null && !stack.has(Forge.FORGED.get())) {
                event.getToolTip().add(Component.translatable("exile_tinkers.forging.tooltip.lay")
                        .withStyle(ChatFormatting.GRAY));
            }
            Work work = stack.get(Forge.WORK.get());
            if (work != null) {
                event.getToolTip().add(Component.translatable("exile_tinkers.forging.tooltip.work",
                        work.draw().metal().count(), work.draw().piece().count()).withStyle(ChatFormatting.GRAY));
            }
            Forged forged = stack.get(Forge.FORGED.get());
            if (forged != null) {
                Component grade = Component.translatable("exile_tinkers.forging.quality." + forged.quality().id());
                event.getToolTip().add(forged.smith().isEmpty() ? grade.copy().withStyle(ChatFormatting.AQUA)
                        : Component.translatable("exile_tinkers.forging.tooltip." + forged.craft().id(), grade, forged.smith())
                        .withStyle(ChatFormatting.AQUA));
                forged.profile().ifPresent(p -> event.getToolTip().add(Component.translatable(
                        "exile_tinkers.forging.profile." + p.id()).withStyle(ChatFormatting.GRAY)));
                if (forged.differential()) event.getToolTip().add(Component.translatable(
                        "exile_tinkers.forging.tooltip.temper",
                        Component.translatable("exile_tinkers.forging.temper.blue")).withStyle(ChatFormatting.AQUA));
                forged.temper().ifPresent(t -> event.getToolTip().add(Component.translatable(
                        "exile_tinkers.forging.tooltip.temper",
                        Component.translatable("exile_tinkers.forging.temper." + t.id()))
                        .withStyle(ChatFormatting.GRAY)));
            }
        }
    }
}
