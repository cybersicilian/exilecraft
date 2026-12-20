package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;

/**
 * The <b>gem staff</b> (#1515): {@link Jewelry#SETTING}, #684's setting part (forged on the row {@code jewel_setting}),
 * on a wand shaft, built at the assembly bench through Tinkers' own tool-building recipe like any other tool. Its trait {@code exile_tinkers:socket} gives the setting's
 * one Apotheosis socket; its loot category ({@link GemStaffCategory}) takes the quartz spell gems, and
 * {@link GemStaves} turns the set gem into a bolt. The worn jewels (ring, pendant, circlet) are {@link Jewelry}'s.
 */
public final class Jewels {
    private Jewels() {
    }

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);

    public static final ToolDefinition GEM_STAFF_DEFINITION = ToolDefinition.create(ExileTinkers.id("gem_staff"));
    public static final DeferredItem<ModifiableItem> GEM_STAFF = ITEMS.register("gem_staff",
            () -> new ModifiableItem(new Item.Properties().stacksTo(1), GEM_STAFF_DEFINITION));

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    /** The creative tab's jewels: the setting in every material with head stats, then the gem staff. */
    public static void fillTab(Consumer<ItemStack> out) {
        Jewelry.SETTING.get().addVariants(out, "");
        ToolBuildHandler.addVariants(out, GEM_STAFF.get(), "");
    }
}
