package com.cybersicilian.exile_tinkers.lapidary.client;

import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile_tinkers.lapidary.Lapidary;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Gemcutting's client side (#683): the wheel's renderer and a gem's tooltip line. A rough stone says it is rough and
 * how big it is (its purity in words); a cut gem names its pattern, its grade and who cut it. The gem's own look,
 * rough or cut, is {@code forge/client/GemModels}.
 */
public final class LapidaryClient {
    private LapidaryClient() {
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Renderers {
        private Renderers() {
        }

        @SubscribeEvent
        public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(Lapidary.WHEEL_ENTITY.get(), LapidaryWheelRenderer::new);
        }
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
    public static final class Tooltips {
        private Tooltips() {
        }

        @SubscribeEvent
        public static void onTooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            if (!Lapidary.isGem(stack)) {
                return;
            }
            GemCut cut = stack.get(Lapidary.CUT.get());
            if (cut == null) {
                String size = Lapidary.purity(stack).map(LapGrid.Purity::id).orElse("cracked");
                event.getToolTip().add(1, Component.translatable("exile_tinkers.lapidary.rough",
                        Component.translatable("exile_tinkers.lapidary.size." + size)).withStyle(ChatFormatting.GRAY));
                if (stack.has(Lapidary.WORK.get())) {
                    event.getToolTip().add(2, Component.translatable("exile_tinkers.lapidary.part_cut")
                            .withStyle(ChatFormatting.DARK_GRAY));
                }
                return;
            }
            Component pattern = Component.translatable("exile_tinkers.lapidary.cut." + GemCut.id(cut.cut()));
            Component grade = Component.translatable("exile_tinkers.forging.quality." + cut.grade().id());
            event.getToolTip().add(1, (cut.cutter().isEmpty()
                    ? Component.translatable("exile_tinkers.lapidary.tooltip.cut", grade, pattern)
                    : Component.translatable("exile_tinkers.lapidary.tooltip.cut_by", grade, pattern, cut.cutter()))
                    .withStyle(ChatFormatting.AQUA));
        }
    }
}
