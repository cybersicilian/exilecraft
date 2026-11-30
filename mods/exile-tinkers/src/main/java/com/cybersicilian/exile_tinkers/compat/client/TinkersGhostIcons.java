package com.cybersicilian.exile_tinkers.compat.client;

import com.cybersicilian.exile_core.ui.client.GhostIcons;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.items.SlotItemHandler;
import slimeknights.tconstruct.smeltery.block.entity.HeaterBlockEntity;
import slimeknights.tconstruct.smeltery.menu.AlloyerContainerMenu;
import slimeknights.tconstruct.smeltery.menu.MelterContainerMenu;
import slimeknights.tconstruct.smeltery.menu.SingleItemContainerMenu;

/**
 * Ghost icons for Tinkers' filtered slots that draw nothing while empty (#226; the pack-wide rule in Exile Core's
 * {@link GhostIcons}). Audited against Neo Tinkers' 3.12.1: the Part Builder (pattern and material), the Tinker
 * Station and Anvil (layout icons per tool) and the Modifier Worktable (input patterns) already draw their own, so
 * only solid fuel is left: the Heater's slot, and the Heater's slot as the Melter and Alloyer show it when one sits
 * under them. The Smeltery and Foundry take fuel from tanks, not slots; casting has no screen.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TinkersGhostIcons {
    private TinkersGhostIcons() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) { GhostIcons.register(TinkersGhostIcons::ghosts); }

    @Nullable
    static List<ItemStack> ghosts(AbstractContainerMenu menu, Slot slot) {
        if (!(slot instanceof SlotItemHandler)) return null;
        if (menu instanceof SingleItemContainerMenu m && m.getTile() instanceof HeaterBlockEntity) return GhostIcons.fuel();
        // The Melter's ore slots are item handler slots too; the fuel slot is the one that is not an input.
        if (menu instanceof MelterContainerMenu m && m.isHasFuelSlot() && !Arrays.asList(m.getInputs()).contains(slot)) {
            return GhostIcons.fuel();
        }
        // The Alloyer's inputs are tanks: its one item slot is the Heater's.
        if (menu instanceof AlloyerContainerMenu m && m.isHasFuelSlot()) return GhostIcons.fuel();
        return null;
    }
}
