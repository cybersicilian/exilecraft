package com.cybersicilian.exile_wilderness.world.atlas;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

/** Curios's side of {@link AtlasFinder}: loaded only when Curios is. The slot is data (curios/slots/atlas.json). */
final class AtlasCurios {
    private AtlasCurios() {
    }

    static ItemStack find(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(s -> s.getItem() instanceof AtlasItem))
                .map(SlotResult::stack)
                .orElse(ItemStack.EMPTY);
    }
}
