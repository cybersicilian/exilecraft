package com.cybersicilian.terramity.item;

import com.cybersicilian.terramity.Terramity;
import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plain items the port keeps (block items live in PortBlocks). tools/keep.json "items" lists the same ids. */
public final class PortItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Terramity.MOD_ID);

    /** Shed by fairies now and then; the fairystone's ingredient. */
    public static final DeferredItem<Item> FAIRY_DUST = ITEMS.registerSimpleItem("fairy_dust", new Item.Properties());

    private PortItems() {
    }

    /** For the creative tab. */
    public static void accept(Consumer<ItemStack> out) {
        ITEMS.getEntries().forEach(holder -> out.accept(new ItemStack(holder.get())));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
