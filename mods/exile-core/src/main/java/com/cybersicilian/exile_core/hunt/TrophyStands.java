package com.cybersicilian.exile_core.hunt;

import com.cybersicilian.exile_core.storage.ShownThings;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Trophy stands (#367): blocks that put an item on show, such as Supplementaries' pedestal and statue or Mannequins'
 * mannequin and statue ({@code #exile_core:hunt/trophy_stands}). A trophy held by a stand counts as mounted there, like
 * a placed head or banner. A stand is read without knowing its mod ({@link ShownThings}). Stands are only read when a
 * trophy goes up, a town is founded or a player looks, never per tick.
 */
public final class TrophyStands {
    private TrophyStands() {}

    /** The first trophy this stand holds, or {@link ItemStack#EMPTY}. */
    public static ItemStack held(BlockEntity stand) {
        return ShownThings.first(stand, s -> HuntTrophies.species(s).isPresent());
    }
}
