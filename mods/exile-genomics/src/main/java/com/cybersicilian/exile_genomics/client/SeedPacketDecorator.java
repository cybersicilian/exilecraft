package com.cybersicilian.exile_genomics.client;

import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.packet.SeedPacketContents;
import com.cybersicilian.exile_genomics.packet.SeedPacketItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * A packet shows what it holds, icon and figure (icons before words): the selected seed drawn at half size in the
 * packet's window, and how many seeds it holds where a stack shows its count.
 */
@EventBusSubscriber(modid = ExileGenomics.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SeedPacketDecorator implements IItemDecorator {
    /** The window in the packet sprite, top-left, where the seed sits (8 px). */
    static final int WINDOW_X = 4, WINDOW_Y = 3;

    @SubscribeEvent
    public static void register(RegisterItemDecorationsEvent e) {
        e.register(ExileGenomics.SEED_PACKET.get(), new SeedPacketDecorator());
        SeedPacketItem.lineNote = LoupeTooltip::packetLine;   // tooltip lines name their genes with a loupe carried
    }

    @Override
    public boolean render(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        SeedPacketContents c = SeedPacketItem.contents(stack);
        if (c.isEmpty()) return false;
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x + WINDOW_X, y + WINDOW_Y, 100);
        pose.scale(0.5F, 0.5F, 0.5F);
        g.renderItem(c.selectedSeed(), 0, 0);
        pose.popPose();
        String n = count(c.total());
        pose.pushPose();
        pose.translate(0, 0, 300);
        g.drawString(font, n, x + 19 - 2 - font.width(n), y + 6 + 3, 0xFFFFFF, true);
        pose.popPose();
        return true;
    }

    /** 120, then 1.0k from a thousand, so the figure fits the slot. */
    static String count(int n) {
        return n < 1000 ? Integer.toString(n) : String.format(java.util.Locale.ROOT, "%.1fk", n / 1000.0);
    }
}
