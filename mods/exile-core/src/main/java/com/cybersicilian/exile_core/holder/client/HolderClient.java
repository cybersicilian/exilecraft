package com.cybersicilian.exile_core.holder.client;

import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.holder.Holders;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * Holders on the client (docs/holders.md): every holder shows what it holds, icon and figure (icons before words),
 * the selected item at half size in the holder's window and how many it holds where a stack shows its count.
 */
public final class HolderClient implements IItemDecorator {
    /** The window in every holder sprite, top-left, where the selected item sits (8 px). */
    public static final int WINDOW_X = 4, WINDOW_Y = 3;

    private HolderClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(HolderClient::decorators);
        modBus.addListener(HolderBelt::addLayers);
        CritterJarRenderer.init(modBus);   // the critter jar draws its critters alive (#2714)
        HolderItem.READ = HolderClient::read;
    }

    /** A letter from a letter bundle: the book page, as a held written book opens. */
    static void read(ItemStack book) {
        var access = net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(book);
        if (access != null) net.minecraft.client.Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.BookViewScreen(access));
    }

    static void decorators(RegisterItemDecorationsEvent e) {
        HolderClient d = new HolderClient();
        for (Item item : BuiltInRegistries.ITEM) if (item instanceof HolderItem) e.register(item, d);
    }

    @Override
    public boolean render(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        HolderLines c = HolderItem.lines(stack);
        if (c.isEmpty()) return false;
        PoseStack pose = g.pose();
        ItemStack selected = c.selectedItem();
        if (!(stack.is(Holders.CRITTER_JAR.get()) && CritterJarRenderer.live(selected))) {   // a live critter is drawn in the glass
            pose.pushPose();
            pose.translate(x + WINDOW_X, y + WINDOW_Y, 100);
            pose.scale(0.5F, 0.5F, 0.5F);
            g.renderItem(selected, 0, 0);
            pose.popPose();
        }
        String n = count(c.total());
        pose.pushPose();
        pose.translate(0, 0, 300);
        g.drawString(font, n, x + 19 - 2 - font.width(n), y + 6 + 3, 0xFFFFFF, true);
        pose.popPose();
        return true;
    }

    /** 120, then 1.0k from a thousand, so the figure fits the slot. */
    static String count(int n) {
        return n < 1000 ? Integer.toString(n) : String.format(Locale.ROOT, "%.1fk", n / 1000.0);
    }
}
