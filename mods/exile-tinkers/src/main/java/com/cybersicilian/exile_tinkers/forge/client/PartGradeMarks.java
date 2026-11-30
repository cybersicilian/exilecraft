package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * A graded part shows its grade in the slot (#393), so parts can be picked out for a tool without reading tooltips:
 * small marks in the slot's top-left corner, the way the tool shows its grade as an overlay. Rough is one dark mark,
 * Fine one light, Superior two light, Masterwork three gold (the tool overlay's maker's-mark gold). Plain shows none.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PartGradeMarks implements IItemDecorator {
    private static final int DARK = 0xFF3B3532;
    private static final int LIGHT = 0xFFF2EEE4;
    private static final int GOLD = 0xFFFFD65C;
    private static final PartGradeMarks INSTANCE = new PartGradeMarks();

    private PartGradeMarks() {
    }

    @SubscribeEvent
    public static void register(RegisterItemDecorationsEvent event) {
        BuiltInRegistries.ITEM.stream().filter(item -> item instanceof IToolPart)
                .forEach(item -> event.register(item, INSTANCE));
    }

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        Forged forged = stack.get(Forge.FORGED.get());
        if (forged == null || forged.quality() == ForgeQuality.PLAIN) {
            return false;
        }
        ForgeQuality q = forged.quality();
        int colour = q == ForgeQuality.ROUGH ? DARK : q == ForgeQuality.MASTERWORK ? GOLD : LIGHT;
        int marks = switch (q) {
            case SUPERIOR -> 2;
            case MASTERWORK -> 3;
            default -> 1;
        };
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);   // over the item, as vanilla's durability bar
        for (int i = 0; i < marks; i++) {
            graphics.fill(x + 1 + 3 * i, y + 1, x + 3 + 3 * i, y + 3, colour);
        }
        graphics.pose().popPose();
        return false;
    }
}
