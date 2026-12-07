package com.cybersicilian.exile_tinkers.mixin.client;

import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.tools.layout.StationSlotLayout;
import slimeknights.tconstruct.library.tools.layout.StationSlotLayoutLoader;
import slimeknights.tconstruct.tables.client.inventory.TinkerStationScreen;

/**
 * The Tinker Station (and the Tinkers anvils, same screen) shows no button for a tool it can't build: tools put
 * together by hand on the bench ({@link ToolPlans#byHand}, {@code mixin/ToolBuildingRecipeMixin}) lose their layout
 * here, and so do arrows, which a bench fletches ({@link ToolPlans#offStation}), so the menu never offers a pickaxe
 * or arrow it won't make. Repair and modify and armor keep theirs. The layouts
 * stay loaded; only this list of buttons drops them.
 */
@Mixin(value = TinkerStationScreen.class, remap = false)
abstract class TinkerStationLayoutsMixin {
    @Redirect(method = "init",
            at = @At(value = "INVOKE", target = "Lslimeknights/tconstruct/library/tools/layout/StationSlotLayoutLoader;getSortedSlots()Ljava/util/List;"))
    private List<StationSlotLayout> exile_tinkers$withoutAssembledTools(StationSlotLayoutLoader loader) {
        List<StationSlotLayout> all = loader.getSortedSlots();
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return all;
        }
        Set<Item> byHand = ToolPlans.assembledByHand(connection.getRecipeManager());
        return all.stream()
                .filter(layout -> BuiltInRegistries.ITEM.getOptional(layout.getName()).map(i -> !byHand.contains(i)).orElse(true))
                .toList();
    }
}
