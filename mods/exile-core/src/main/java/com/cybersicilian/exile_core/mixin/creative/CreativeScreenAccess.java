package com.cybersicilian.exile_core.mixin.creative;

import java.util.List;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What the creative tab list ({@code CreativeTabList}) needs of the creative window: its tab pages, the open tab, opening one. */
@Mixin(CreativeModeInventoryScreen.class)
public interface CreativeScreenAccess {
    @Accessor("pages")
    List<CreativeTabsScreenPage> exile$pages();

    @Accessor("selectedTab")
    static CreativeModeTab exile$selectedTab() {
        throw new AssertionError();
    }

    @Invoker("selectTab")
    void exile$selectTab(CreativeModeTab tab);
}
